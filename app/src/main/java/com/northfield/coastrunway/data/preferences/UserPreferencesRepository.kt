package com.northfield.coastrunway.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.coastRunwayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "coast_runway_prefs",
)

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

data class UserPreferencesState(
    val dynamicColorEnabled: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val selectedScenarioId: String = "baseline",
    val proPreviewEnabled: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val widgetCoastProgressPct: Double = 46.0,
    val widgetFreedomAge: Int = 48,
    val widgetFreedomYear: Int = 2041,
    val widgetSafeMonthlyDraw: Double = 4_850.0,
    val widgetScenarioName: String = "Nordic Baseline",
)

class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.coastRunwayDataStore

    val preferencesFlow: Flow<UserPreferencesState> = dataStore.data
        .map { prefs -> prefs.toState() }
        .flowOn(Dispatchers.IO)

    suspend fun getSnapshot(): UserPreferencesState = withContext(Dispatchers.IO) {
        dataStore.data.first().toState()
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
        }
    }

    suspend fun setThemePreference(mode: ThemePreference) {
        withContext(Dispatchers.IO) {
            dataStore.edit { it[KEY_THEME_MODE] = mode.name }
        }
    }

    suspend fun setSelectedScenarioId(id: String) {
        withContext(Dispatchers.IO) {
            dataStore.edit { it[KEY_SELECTED_SCENARIO_ID] = id }
        }
    }

    suspend fun setProPreviewEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            dataStore.edit { it[KEY_PRO_PREVIEW] = enabled }
        }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        withContext(Dispatchers.IO) {
            dataStore.edit { it[KEY_LAST_SYNC_MS] = epochMs }
        }
    }

    suspend fun updateWidgetMetrics(
        scenarioName: String,
        coastProgressPct: Double,
        freedomAge: Int,
        freedomYear: Int,
        safeMonthlyDraw: Double,
    ) {
        withContext(Dispatchers.IO) {
            dataStore.edit { prefs ->
                prefs[KEY_WIDGET_SCENARIO_NAME] = scenarioName
                prefs[KEY_WIDGET_COAST_PCT] = coastProgressPct
                prefs[KEY_WIDGET_FREEDOM_AGE] = freedomAge
                prefs[KEY_WIDGET_FREEDOM_YEAR] = freedomYear
                prefs[KEY_WIDGET_MONTHLY_DRAW] = safeMonthlyDraw
            }
        }
    }

    private fun Preferences.toState(): UserPreferencesState = UserPreferencesState(
        dynamicColorEnabled = this[KEY_DYNAMIC_COLOR] ?: false,
        themePreference = runCatching {
            ThemePreference.valueOf(this[KEY_THEME_MODE] ?: ThemePreference.SYSTEM.name)
        }.getOrDefault(ThemePreference.SYSTEM),
        selectedScenarioId = this[KEY_SELECTED_SCENARIO_ID] ?: "baseline",
        proPreviewEnabled = this[KEY_PRO_PREVIEW] ?: false,
        lastSyncEpochMs = this[KEY_LAST_SYNC_MS] ?: 0L,
        widgetCoastProgressPct = this[KEY_WIDGET_COAST_PCT] ?: 46.0,
        widgetFreedomAge = this[KEY_WIDGET_FREEDOM_AGE] ?: 48,
        widgetFreedomYear = this[KEY_WIDGET_FREEDOM_YEAR] ?: 2041,
        widgetSafeMonthlyDraw = this[KEY_WIDGET_MONTHLY_DRAW] ?: 4_850.0,
        widgetScenarioName = this[KEY_WIDGET_SCENARIO_NAME] ?: "Nordic Baseline",
    )

    companion object {
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_SELECTED_SCENARIO_ID = stringPreferencesKey("selected_scenario_id")
        private val KEY_PRO_PREVIEW = booleanPreferencesKey("pro_preview_enabled")
        private val KEY_LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
        private val KEY_WIDGET_COAST_PCT = doublePreferencesKey("widget_coast_pct")
        private val KEY_WIDGET_FREEDOM_AGE = intPreferencesKey("widget_freedom_age")
        private val KEY_WIDGET_FREEDOM_YEAR = intPreferencesKey("widget_freedom_year")
        private val KEY_WIDGET_MONTHLY_DRAW = doublePreferencesKey("widget_monthly_draw")
        private val KEY_WIDGET_SCENARIO_NAME = stringPreferencesKey("widget_scenario_name")
    }
}
