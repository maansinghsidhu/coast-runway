package com.northfield.coastrunway.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.northfield.coastrunway.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTier {
    FREE,
    PRO,
}

object ProProductIds {
    const val MONTHLY = "coastrunway_pro_monthly"
    const val YEARLY = "coastrunway_pro_yearly"
    const val LIFETIME = "coastrunway_pro_lifetime"
}

data class ProOffering(
    val productId: String,
    val title: String,
    val formattedPrice: String,
    val isSubscription: Boolean,
    val isBestValue: Boolean = false,
    val productDetails: ProductDetails? = null,
    val offerToken: String? = null,
)

data class EntitlementState(
    val tier: AppTier = AppTier.FREE,
    val hasPlayProPurchase: Boolean = false,
    val proPreviewEnabled: Boolean = false,
    val hasPendingPurchase: Boolean = false,
    val isBillingLive: Boolean = false,
    val statusMessage: String? = null,
    val offerings: List<ProOffering> = defaultOfferings(),
) {
    companion object {
        fun defaultOfferings(): List<ProOffering> = listOf(
            ProOffering(
                productId = ProProductIds.YEARLY,
                title = "Annual Pro",
                formattedPrice = "$34.99/yr",
                isSubscription = true,
                isBestValue = true,
            ),
            ProOffering(
                productId = ProProductIds.MONTHLY,
                title = "Monthly Pro",
                formattedPrice = "$4.99/mo",
                isSubscription = true,
            ),
            ProOffering(
                productId = ProProductIds.LIFETIME,
                title = "Lifetime Unlock",
                formattedPrice = "$59.99",
                isSubscription = false,
            ),
        )
    }
}

interface EntitlementRepository {
    val state: StateFlow<EntitlementState>

    fun initialize()

    fun refreshPurchases()

    fun restorePurchases()

    fun launchPurchase(activity: Activity, productId: String)

    fun setProPreviewEnabled(enabled: Boolean)

    fun clearStatusMessage()
}

class BillingEntitlementRepository(
    context: Context,
    private val preferencesRepository: UserPreferencesRepository,
) : EntitlementRepository {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(EntitlementState())
    override val state: StateFlow<EntitlementState> = _state.asStateFlow()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                handlePurchases(purchases.orEmpty(), notifyIfEmpty = false)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(statusMessage = "Purchase cancelled.") }
            }
            else -> {
                _state.update {
                    it.copy(statusMessage = "Play Billing unavailable (${billingResult.debugMessage}).")
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build(),
        )
        .build()

    @Volatile
    private var initialized = false

    override fun initialize() {
        if (initialized) return
        initialized = true
        scope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                val allowPreview = com.northfield.coastrunway.BuildConfig.DEBUG && prefs.proPreviewEnabled
                _state.update { current ->
                    val effectiveTier = if (current.hasPlayProPurchase || allowPreview) {
                        AppTier.PRO
                    } else {
                        AppTier.FREE
                    }
                    current.copy(
                        proPreviewEnabled = allowPreview,
                        tier = effectiveTier,
                    )
                }
            }
        }
        connectAndQuery()
    }

    private fun connectAndQuery() {
        runCatching {
            if (billingClient.isReady) {
                queryProductCatalog()
                queryActivePurchases(notifyIfEmpty = false)
                return
            }
            billingClient.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                            _state.update { it.copy(isBillingLive = true) }
                            queryProductCatalog()
                            queryActivePurchases(notifyIfEmpty = false)
                        } else {
                            _state.update { it.copy(isBillingLive = false) }
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        _state.update { it.copy(isBillingLive = false) }
                    }
                },
            )
        }.onFailure {
            _state.update { it.copy(isBillingLive = false) }
        }
    }

    override fun refreshPurchases() {
        if (!billingClient.isReady) {
            connectAndQuery()
        } else {
            queryActivePurchases(notifyIfEmpty = false)
        }
    }

    override fun restorePurchases() {
        if (!billingClient.isReady) {
            _state.update {
                it.copy(statusMessage = "Google Play Billing is not connected on this device yet.")
            }
            connectAndQuery()
            return
        }
        queryActivePurchases(notifyIfEmpty = true)
    }

    override fun launchPurchase(activity: Activity, productId: String) {
        val offering = _state.value.offerings.firstOrNull { it.productId == productId }
        val details = offering?.productDetails
        if (!billingClient.isReady || details == null) {
            _state.update {
                it.copy(
                    statusMessage = "Play Store catalog is offline. Use Pro Preview to test Pro features.",
                )
            }
            return
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (offering.isSubscription && !offering.offerToken.isNullOrBlank()) {
            productParamsBuilder.setOfferToken(offering.offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update { it.copy(statusMessage = "Unable to launch checkout (${result.debugMessage}).") }
        }
    }

    override fun setProPreviewEnabled(enabled: Boolean) {
        if (!com.northfield.coastrunway.BuildConfig.DEBUG) return
        scope.launch {
            preferencesRepository.setProPreviewEnabled(enabled)
            _state.update { current ->
                val tier = if (current.hasPlayProPurchase || enabled) AppTier.PRO else AppTier.FREE
                val msg = if (enabled) {
                    "Pro Preview enabled for offline evaluation."
                } else {
                    "Switched to Free Tier."
                }
                current.copy(
                    proPreviewEnabled = enabled,
                    tier = tier,
                    statusMessage = msg,
                )
            }
        }
    }

    override fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    private fun queryProductCatalog() {
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ProProductIds.YEARLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ProProductIds.MONTHLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            )
            .build()

        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ProProductIds.LIFETIME)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()

        billingClient.queryProductDetailsAsync(subsParams) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                mergeProductDetails(detailsResult.productDetailsList)
            }
        }
        billingClient.queryProductDetailsAsync(inAppParams) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                mergeProductDetails(detailsResult.productDetailsList)
            }
        }
    }

    private fun mergeProductDetails(detailsList: List<ProductDetails>) {
        if (detailsList.isEmpty()) return
        val byId = detailsList.associateBy { it.productId }
        _state.update { current ->
            val updated = current.offerings.map { existing ->
                val live = byId[existing.productId] ?: return@map existing
                if (existing.isSubscription) {
                    val offer = live.subscriptionOfferDetails?.firstOrNull()
                    val phase = offer?.pricingPhases?.pricingPhaseList?.firstOrNull()
                    existing.copy(
                        formattedPrice = phase?.formattedPrice ?: existing.formattedPrice,
                        productDetails = live,
                        offerToken = offer?.offerToken,
                    )
                } else {
                    existing.copy(
                        formattedPrice = live.oneTimePurchaseOfferDetails?.formattedPrice ?: existing.formattedPrice,
                        productDetails = live,
                    )
                }
            }
            current.copy(offerings = updated)
        }
    }

    private fun queryActivePurchases(notifyIfEmpty: Boolean) {
        val allFound = mutableListOf<Purchase>()
        val subsQuery = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val inAppQuery = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(subsQuery) { subsResult, subsPurchases ->
            if (subsResult.responseCode == BillingClient.BillingResponseCode.OK) {
                allFound += subsPurchases
            }
            billingClient.queryPurchasesAsync(inAppQuery) { inAppResult, inAppPurchases ->
                if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    allFound += inAppPurchases
                }
                handlePurchases(allFound, notifyIfEmpty = notifyIfEmpty)
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, notifyIfEmpty: Boolean) {
        val proIds = setOf(ProProductIds.MONTHLY, ProProductIds.YEARLY, ProProductIds.LIFETIME)
        val relevant = purchases.filter { purchase -> purchase.products.any { it in proIds } }
        val hasPending = relevant.any { it.purchaseState == Purchase.PurchaseState.PENDING }
        val purchased = relevant.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }

        purchased.filter { !it.isAcknowledged }.forEach { purchase ->
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(ackParams) { }
        }

        val hasActive = purchased.isNotEmpty()
        _state.update { current ->
            val effectiveTier = if (hasActive || current.proPreviewEnabled) AppTier.PRO else AppTier.FREE
            val msg = when {
                hasPending -> "Purchase is pending Google Play confirmation."
                hasActive && notifyIfEmpty -> "CoastRunway Pro purchases restored."
                !hasActive && notifyIfEmpty -> "No prior CoastRunway Pro purchases found."
                else -> current.statusMessage
            }
            current.copy(
                hasPlayProPurchase = hasActive,
                hasPendingPurchase = hasPending,
                tier = effectiveTier,
                statusMessage = msg,
            )
        }
    }
}
