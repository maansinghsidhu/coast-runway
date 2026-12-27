package com.northfield.coastrunway.data.sync

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.northfield.coastrunway.BuildConfig
import com.northfield.coastrunway.data.preferences.UserPreferencesRepository
import com.northfield.coastrunway.domain.ExportSanitizer
import com.northfield.coastrunway.domain.SimulationInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

data class CloudSyncState(
    val isFirebaseAvailable: Boolean = false,
    val signedInUid: String? = null,
    val signedInEmail: String? = null,
    val isBusy: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val statusMessage: String? = null,
)

class CloudSyncRepository(
    context: Context,
    private val preferencesRepository: UserPreferencesRepository,
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(CloudSyncState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    fun refreshAuthState() {
        val firebaseAvailable = FirebaseApp.getApps(appContext).isNotEmpty()
        if (!firebaseAvailable) {
            _state.update {
                it.copy(
                    isFirebaseAvailable = false,
                    signedInUid = null,
                    signedInEmail = null,
                )
            }
            return
        }
        val auth = tenantAuth()
        val user = auth?.currentUser
        _state.update {
            it.copy(
                isFirebaseAvailable = true,
                signedInUid = user?.uid,
                signedInEmail = user?.email,
            )
        }
    }

    @SuppressLint("DiscouragedApi")
    suspend fun signInWithGoogle(activityContext: Context): Boolean {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            _state.update {
                it.copy(
                    statusMessage = "Cloud sync is disabled offline without google-services.json.",
                )
            }
            return false
        }
        val clientIdRes = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName,
        )
        val serverClientId = if (clientIdRes != 0) appContext.getString(clientIdRes) else ""
        if (serverClientId.isBlank()) {
            _state.update {
                it.copy(
                    statusMessage = "OAuth Web Client ID is not configured in google-services.json yet.",
                )
            }
            return false
        }

        _state.update { it.copy(isBusy = true, statusMessage = null) }
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(activityContext, request)
            val googleToken = GoogleIdTokenCredential.createFrom(result.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleToken.idToken, null)
            val auth = tenantAuth() ?: error("FirebaseAuth unavailable")
            val authResult = auth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
            _state.update {
                it.copy(
                    isBusy = false,
                    signedInUid = user?.uid,
                    signedInEmail = user?.email,
                    statusMessage = "Signed in as ${user?.email ?: user?.uid}.",
                )
            }
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: androidx.credentials.exceptions.GetCredentialException) {
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Google Sign-In cancelled: ${e.message ?: "Cancelled"}",
                )
            }
            false
        } catch (e: FirebaseException) {
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Firebase Auth unavailable: ${e.message ?: "Error"}",
                )
            }
            false
        } catch (e: IllegalStateException) {
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Google Sign-In unavailable: ${e.message ?: "Error"}",
                )
            }
            false
        }
    }

    fun signOut() {
        runCatching { tenantAuth()?.signOut() }
        _state.update {
            it.copy(
                signedInUid = null,
                signedInEmail = null,
                statusMessage = "Signed out of cloud sync.",
            )
        }
    }

    suspend fun syncScenariosToCloud(scenarios: List<SimulationInput>): Boolean = withContext(Dispatchers.IO) {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            _state.update { it.copy(statusMessage = "Cloud sync unavailable offline.") }
            return@withContext false
        }
        val uid = tenantAuth()?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _state.update { it.copy(statusMessage = "Sign in with Google first to sync scenarios.") }
            return@withContext false
        }
        _state.update { it.copy(isBusy = true, statusMessage = null) }
        return@withContext try {
            val db = namedFirestore() ?: error("Firestore unavailable")
            val now = System.currentTimeMillis()
            val payloadJson = ExportSanitizer.encodeBackupJson(scenarios, now)
            db.collection("users")
                .document(uid)
                .collection("backups")
                .document("latest_scenarios")
                .set(
                    mapOf(
                        "schemaVersion" to 1,
                        "updatedAtEpochMs" to now,
                        "payloadJson" to payloadJson,
                        "scenarioCount" to scenarios.size,
                    ),
                    SetOptions.merge(),
                )
                .await()

            scenarios.take(ExportSanitizer.MAX_IMPORT_SCENARIOS).forEach { scenario ->
                db.collection("users")
                    .document(uid)
                    .collection("records")
                    .document("fire_scenarios")
                    .collection("items")
                    .document(scenario.id)
                    .set(
                        mapOf(
                            "name" to scenario.name,
                            "fireMode" to scenario.fireMode.name,
                            "currentAge" to scenario.currentAge,
                            "targetRetirementAge" to scenario.targetRetirementAge,
                            "currentPortfolio" to scenario.currentPortfolio,
                            "annualRetirementSpending" to scenario.annualRetirementSpending,
                            "crashAge" to scenario.crashAge,
                            "updatedAtEpochMs" to now,
                        ),
                        SetOptions.merge(),
                    )
                    .await()
            }

            preferencesRepository.setLastSyncEpochMs(now)
            _state.update {
                it.copy(
                    isBusy = false,
                    lastSyncEpochMs = now,
                    statusMessage = "Synced ${scenarios.size} scenarios (${BuildConfig.FIRESTORE_DATABASE_ID}).",
                )
            }
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseException) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Cloud sync failed: ${e.message ?: "Network error"}")
            }
            false
        } catch (e: IOException) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Cloud sync failed: ${e.message ?: "Network error"}")
            }
            false
        } catch (e: IllegalStateException) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Cloud sync failed: ${e.message ?: "State error"}")
            }
            false
        }
    }

    suspend fun restoreScenariosFromCloud(): List<SimulationInput>? = withContext(Dispatchers.IO) {
        if (FirebaseApp.getApps(appContext).isEmpty()) return@withContext null
        val uid = tenantAuth()?.currentUser?.uid ?: return@withContext null
        _state.update { it.copy(isBusy = true, statusMessage = null) }
        return@withContext try {
            val db = namedFirestore() ?: return@withContext null
            val doc = db.collection("users")
                .document(uid)
                .collection("backups")
                .document("latest_scenarios")
                .get()
                .await()
            val payloadJson = doc.getString("payloadJson")
            if (payloadJson.isNullOrBlank()) {
                _state.update { it.copy(isBusy = false, statusMessage = "No cloud backup found yet.") }
                return@withContext null
            }
            val restored = ExportSanitizer.decodeBackupJson(payloadJson)
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Restored ${restored.size} scenarios from cloud backup.",
                )
            }
            restored
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseException) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Cloud restore failed: ${e.message ?: "Error"}")
            }
            null
        } catch (e: IllegalArgumentException) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Cloud backup invalid: ${e.message ?: "Error"}")
            }
            null
        } catch (e: IllegalStateException) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Cloud restore failed: ${e.message ?: "Error"}")
            }
            null
        }
    }

    private fun tenantAuth(): FirebaseAuth? = runCatching {
        FirebaseAuth.getInstance().apply {
            setTenantId(BuildConfig.FIREBASE_TENANT_ID)
        }
    }.getOrNull()

    private fun namedFirestore(): FirebaseFirestore? = runCatching {
        FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            BuildConfig.FIRESTORE_DATABASE_ID,
        )
    }.getOrNull()
}
