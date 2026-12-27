package com.northfield.coastrunway.ui

import android.app.Activity
import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.northfield.coastrunway.data.ai.FirebaseBrokerageStatementParser
import com.northfield.coastrunway.data.billing.AppTier
import com.northfield.coastrunway.data.billing.EntitlementRepository
import com.northfield.coastrunway.data.billing.EntitlementState
import com.northfield.coastrunway.data.local.CoastRunwayDatabase
import com.northfield.coastrunway.data.preferences.ThemePreference
import com.northfield.coastrunway.data.preferences.UserPreferencesRepository
import com.northfield.coastrunway.data.sync.CloudSyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeEntitlementRepository : EntitlementRepository {
    private val _state = MutableStateFlow(EntitlementState())
    override val state: StateFlow<EntitlementState> = _state.asStateFlow()

    override fun initialize() = Unit

    override fun refreshPurchases() = Unit

    override fun restorePurchases() {
        _state.update { it.copy(statusMessage = "Restored test purchases.") }
    }

    override fun launchPurchase(activity: Activity, productId: String) {
        _state.update { it.copy(hasPlayProPurchase = true, tier = AppTier.PRO) }
    }

    override fun setProPreviewEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                proPreviewEnabled = enabled,
                tier = if (enabled) AppTier.PRO else AppTier.FREE,
            )
        }
    }

    override fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class CoastRunwayUiAndBillingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: CoastRunwayDatabase
    private lateinit var viewModel: CoastRunwayViewModel

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, CoastRunwayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(app)
        viewModel = CoastRunwayViewModel(
            application = app,
            deps = CoastRunwayDependencies(
                entitlementRepository = FakeEntitlementRepository(),
                preferencesRepository = prefs,
                scenarioDao = db.scenarioDao(),
                portfolioSnapshotDao = db.portfolioSnapshotDao(),
                statementParser = FirebaseBrokerageStatementParser(app),
                cloudSyncRepository = CloudSyncRepository(app, prefs),
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `initial workbench renders canvas toggle ledger and crash dock controls`() {
        composeRule.setContent { CoastRunwayRoot(viewModel = viewModel) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("coastrunway_root").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_freedom_headline").assertIsDisplayed()
        composeRule.onNodeWithTag("sequence_fan_chart").assertIsDisplayed()

        composeRule.onNodeWithTag("toggle_ledger").performClick()
        composeRule.waitForIdle()
        assertEquals(CanvasViewMode.LEDGER, viewModel.uiState.value.canvasViewMode)
        try {
            composeRule.onNodeWithTag("year_by_year_ledger").assertIsDisplayed()
        } catch (e: AssertionError) {
            throw AssertionError(
                "Ledger not displayed. Root tree:\n${composeRule.onRoot().printToString()}",
                e,
            )
        }
        composeRule.onNodeWithTag("toggle_fan_chart").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sequence_fan_chart").assertIsDisplayed()

        composeRule.onNodeWithTag("dock_tab_crash").performClick()
        val initialCrashAge = viewModel.uiState.value.activeInput.crashAge
        composeRule.onNodeWithTag("crash_age_inc").performClick()
        composeRule.waitForIdle()
        assertEquals(initialCrashAge + 1, viewModel.uiState.value.activeInput.crashAge)
    }

    @Test
    fun `pro preview unlocks comparison matrix and sample ai parser`() {
        composeRule.setContent { CoastRunwayRoot(viewModel = viewModel) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("header_pro_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pro_studio_title").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_preview_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Expected isPro=true after switch, state=${viewModel.uiState.value.entitlement}",
            viewModel.uiState.value.isPro,
        )

        viewModel.closeSheet()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("header_compare_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compare_sheet_title").assertIsDisplayed()
        try {
            composeRule.onNodeWithTag("apply_mode_barista").performScrollTo().performClick()
        } catch (e: AssertionError) {
            throw AssertionError(
                "apply_mode_barista missing. isPro=${viewModel.uiState.value.isPro}, " +
                    "mode=${viewModel.uiState.value.activeInput.fireMode}. Tree:\n" +
                    composeRule.onRoot(useUnmergedTree = true).printToString(),
                e,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("header_ai_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parse_sample_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_parse_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("apply_ai_allocation_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(318_500.0, viewModel.uiState.value.activeInput.currentPortfolio, 1.0)
    }

    @Test
    fun `dark theme preference renders cleanly without errors`() {
        viewModel.setThemePreference(ThemePreference.DARK)
        composeRule.setContent { CoastRunwayRoot(viewModel = viewModel) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kpi_survival_badge").assertIsDisplayed()
    }
}
