package com.northfield.coastrunway.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.northfield.coastrunway.BuildConfig
import com.northfield.coastrunway.data.ai.BrokerageParseOutcome
import com.northfield.coastrunway.data.ai.FirebaseBrokerageStatementParser
import com.northfield.coastrunway.data.ai.ParsedBrokerageAllocation
import com.northfield.coastrunway.data.billing.AppTier
import com.northfield.coastrunway.data.billing.BillingEntitlementRepository
import com.northfield.coastrunway.data.billing.EntitlementRepository
import com.northfield.coastrunway.data.billing.EntitlementState
import com.northfield.coastrunway.data.export.PdfRunwayExporter
import com.northfield.coastrunway.data.local.CoastRunwayDatabase
import com.northfield.coastrunway.data.local.PortfolioSnapshotDao
import com.northfield.coastrunway.data.local.PortfolioSnapshotEntity
import com.northfield.coastrunway.data.local.ScenarioDao
import com.northfield.coastrunway.data.local.ScenarioEntity
import com.northfield.coastrunway.data.preferences.ThemePreference
import com.northfield.coastrunway.data.preferences.UserPreferencesRepository
import com.northfield.coastrunway.data.preferences.UserPreferencesState
import com.northfield.coastrunway.data.sync.CloudSyncRepository
import com.northfield.coastrunway.data.sync.CloudSyncState
import com.northfield.coastrunway.domain.ExportSanitizer
import com.northfield.coastrunway.domain.FireMode
import com.northfield.coastrunway.domain.RetirementSimulator
import com.northfield.coastrunway.domain.ScenarioComparisonRow
import com.northfield.coastrunway.domain.ScenarioPresets
import com.northfield.coastrunway.domain.SimulationInput
import com.northfield.coastrunway.domain.SimulationResult
import com.northfield.coastrunway.widget.CoastRunwayGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

enum class DockTab {
    COAST_INPUTS,
    WITHDRAWAL_CRASH,
    MILESTONES_TAX,
}

enum class CanvasViewMode {
    FAN_CHART,
    LEDGER,
}

enum class WorkbenchSheet {
    COMPARE,
    AI_IMPORT,
    EXPORT,
    PRO_STUDIO,
    SCENARIO_PICKER,
}

sealed interface AiParseUiState {
    data object Idle : AiParseUiState

    data object Loading : AiParseUiState

    data class Success(
        val allocation: ParsedBrokerageAllocation,
        val usedOfflineFallback: Boolean,
    ) : AiParseUiState

    data class Error(val message: String) : AiParseUiState
}

data class CoastRunwayUiState(
    val activeInput: SimulationInput = SimulationInput(),
    val simulationResult: SimulationResult = RetirementSimulator.simulate(SimulationInput()),
    val savedScenarios: List<SimulationInput> = ScenarioPresets.defaults(),
    val comparisonRows: List<ScenarioComparisonRow> = ScenarioPresets.buildComparisonMatrix(SimulationInput()),
    val activeDockTab: DockTab = DockTab.COAST_INPUTS,
    val canvasViewMode: CanvasViewMode = CanvasViewMode.FAN_CHART,
    val activeSheet: WorkbenchSheet? = null,
    val entitlement: EntitlementState = EntitlementState(),
    val cloudSync: CloudSyncState = CloudSyncState(),
    val preferences: UserPreferencesState = UserPreferencesState(),
    val aiParseState: AiParseUiState = AiParseUiState.Idle,
    val lastGeneratedPdf: File? = null,
    val statusMessage: String? = null,
) {
    val isPro: Boolean
        get() = entitlement.tier == AppTier.PRO
}

data class CoastRunwayDependencies(
    val entitlementRepository: EntitlementRepository,
    val preferencesRepository: UserPreferencesRepository,
    val scenarioDao: ScenarioDao,
    val portfolioSnapshotDao: PortfolioSnapshotDao,
    val statementParser: FirebaseBrokerageStatementParser,
    val cloudSyncRepository: CloudSyncRepository,
) {
    companion object {
        fun createDefault(application: Application): CoastRunwayDependencies {
            val prefs = UserPreferencesRepository(application)
            val db = CoastRunwayDatabase.getInstance(application)
            return CoastRunwayDependencies(
                entitlementRepository = BillingEntitlementRepository(application, prefs),
                preferencesRepository = prefs,
                scenarioDao = db.scenarioDao(),
                portfolioSnapshotDao = db.portfolioSnapshotDao(),
                statementParser = FirebaseBrokerageStatementParser(application),
                cloudSyncRepository = CloudSyncRepository(application, prefs),
            )
        }
    }
}

class CoastRunwayViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
    private val deps: CoastRunwayDependencies,
) : AndroidViewModel(application) {

    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        deps = CoastRunwayDependencies.createDefault(application),
    )

    constructor(application: Application, deps: CoastRunwayDependencies) : this(
        application = application,
        savedStateHandle = SavedStateHandle(),
        deps = deps,
    )

    constructor(application: Application) : this(
        application = application,
        savedStateHandle = SavedStateHandle(),
        deps = CoastRunwayDependencies.createDefault(application),
    )

    private val entitlementRepository: EntitlementRepository = deps.entitlementRepository
    private val preferencesRepository: UserPreferencesRepository = deps.preferencesRepository
    private val scenarioDao: ScenarioDao = deps.scenarioDao
    private val portfolioSnapshotDao: PortfolioSnapshotDao = deps.portfolioSnapshotDao
    private val statementParser: FirebaseBrokerageStatementParser = deps.statementParser
    private val cloudSyncRepository: CloudSyncRepository = deps.cloudSyncRepository

    private val _uiState = MutableStateFlow(restoreInitialState())
    val uiState: StateFlow<CoastRunwayUiState> = _uiState.asStateFlow()

    private var simJob: Job? = null

    private fun restoreInitialState(): CoastRunwayUiState {
        val restoredInput = savedStateHandle.get<String>(KEY_ACTIVE_INPUT_JSON)
            ?.let { raw -> runCatching { stateJson.decodeFromString<SimulationInput>(raw) }.getOrNull() }
            ?.let { RetirementSimulator.normalize(it) }
            ?: SimulationInput()
        val restoredTab = savedStateHandle.get<String>(KEY_DOCK_TAB)
            ?.let { name -> DockTab.entries.firstOrNull { it.name == name } }
            ?: DockTab.COAST_INPUTS
        val restoredCanvas = savedStateHandle.get<String>(KEY_CANVAS_MODE)
            ?.let { name -> CanvasViewMode.entries.firstOrNull { it.name == name } }
            ?: CanvasViewMode.FAN_CHART
        val restoredSheet = savedStateHandle.get<String>(KEY_ACTIVE_SHEET)
            ?.let { name -> WorkbenchSheet.entries.firstOrNull { it.name == name } }
        return CoastRunwayUiState(
            activeInput = restoredInput,
            simulationResult = RetirementSimulator.simulate(restoredInput),
            comparisonRows = ScenarioPresets.buildComparisonMatrix(restoredInput),
            activeDockTab = restoredTab,
            canvasViewMode = restoredCanvas,
            activeSheet = restoredSheet,
        )
    }

    init {
        entitlementRepository.initialize()
        cloudSyncRepository.refreshAuthState()
        seedAndObserveData()
    }

    private fun seedAndObserveData() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (scenarioDao.count() == 0) {
                    val now = System.currentTimeMillis()
                    scenarioDao.upsertAll(
                        ScenarioPresets.defaults().mapIndexed { index, input ->
                            ScenarioEntity.fromDomain(input, now - index * 1_000L)
                        },
                    )
                }
            }
            val savedJson = savedStateHandle.get<String>(KEY_ACTIVE_INPUT_JSON)
            if (savedJson == null) {
                val initialPrefs = preferencesRepository.getSnapshot()
                val stored = withContext(Dispatchers.IO) { scenarioDao.getAll().map { it.toDomain() } }
                val active = stored.firstOrNull { it.id == initialPrefs.selectedScenarioId }
                    ?: stored.firstOrNull()
                    ?: SimulationInput()
                recomputeSimulation(active, persistToPrefs = false)
            }
        }

        viewModelScope.launch {
            scenarioDao.observeAll().collect { entities ->
                val list = entities.map { it.toDomain() }
                if (list.isNotEmpty()) {
                    _uiState.update { it.copy(savedScenarios = list) }
                }
            }
        }
        viewModelScope.launch {
            entitlementRepository.state.collect { ent ->
                _uiState.update { it.copy(entitlement = ent) }
            }
        }
        viewModelScope.launch {
            cloudSyncRepository.state.collect { sync ->
                _uiState.update { it.copy(cloudSync = sync) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    fun handleShortcutAction(action: String?) {
        when (action) {
            ACTION_CRASH_STRESS -> selectDockTab(DockTab.WITHDRAWAL_CRASH)
            ACTION_COMPARE -> openSheet(WorkbenchSheet.COMPARE)
        }
    }

    fun onResume() {
        entitlementRepository.refreshPurchases()
        cloudSyncRepository.refreshAuthState()
    }

    fun selectDockTab(tab: DockTab) {
        savedStateHandle[KEY_DOCK_TAB] = tab.name
        _uiState.update { it.copy(activeDockTab = tab) }
    }

    fun setCanvasViewMode(mode: CanvasViewMode) {
        savedStateHandle[KEY_CANVAS_MODE] = mode.name
        _uiState.update { it.copy(canvasViewMode = mode) }
    }

    fun openSheet(sheet: WorkbenchSheet) {
        savedStateHandle[KEY_ACTIVE_SHEET] = sheet.name
        _uiState.update { it.copy(activeSheet = sheet) }
    }

    fun closeSheet() {
        savedStateHandle.remove<String>(KEY_ACTIVE_SHEET)
        _uiState.update { it.copy(activeSheet = null) }
    }

    fun updateSimulationInput(transform: (SimulationInput) -> SimulationInput) {
        val updated = RetirementSimulator.normalize(transform(_uiState.value.activeInput))
        savedStateHandle[KEY_ACTIVE_INPUT_JSON] = stateJson.encodeToString(updated)
        _uiState.update { it.copy(activeInput = updated) }
        recomputeSimulation(updated, persistToPrefs = true)
    }

    private fun recomputeSimulation(input: SimulationInput, persistToPrefs: Boolean) {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            val (result, matrix) = withContext(Dispatchers.Default) {
                RetirementSimulator.simulate(input) to ScenarioPresets.buildComparisonMatrix(input)
            }
            _uiState.update {
                it.copy(
                    activeInput = result.input,
                    simulationResult = result,
                    comparisonRows = matrix,
                )
            }
            if (persistToPrefs) {
                preferencesRepository.updateWidgetMetrics(
                    scenarioName = result.input.name,
                    coastProgressPct = result.coastProgressPct,
                    freedomAge = result.coastFreedomAge,
                    freedomYear = result.coastFreedomYear,
                    safeMonthlyDraw = result.safeMonthlyDrawAtRetirement,
                )
                runCatching { CoastRunwayGlanceWidget().updateAll(getApplication()) }
            }
        }
    }

    fun selectScenario(scenario: SimulationInput) {
        viewModelScope.launch {
            preferencesRepository.setSelectedScenarioId(scenario.id)
            savedStateHandle[KEY_ACTIVE_INPUT_JSON] = stateJson.encodeToString(scenario)
            savedStateHandle.remove<String>(KEY_ACTIVE_SHEET)
            recomputeSimulation(scenario, persistToPrefs = true)
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    statusMessage = "Loaded ${scenario.name}.",
                )
            }
        }
    }

    fun saveCurrentScenario(customName: String? = null) {
        viewModelScope.launch {
            val current = _uiState.value.activeInput
            val finalInput = if (!customName.isNullOrBlank() && customName.trim() != current.name) {
                current.copy(
                    id = "scn_${UUID.randomUUID().toString().take(8)}",
                    name = customName.trim().take(40),
                )
            } else {
                current
            }
            withContext(Dispatchers.IO) {
                scenarioDao.upsert(ScenarioEntity.fromDomain(finalInput, System.currentTimeMillis()))
            }
            preferencesRepository.setSelectedScenarioId(finalInput.id)
            recomputeSimulation(finalInput, persistToPrefs = true)
            _uiState.update {
                it.copy(statusMessage = "Saved scenario \"${finalInput.name}\".")
            }
        }
    }

    fun deleteScenario(id: String) {
        viewModelScope.launch {
            val scenarios = _uiState.value.savedScenarios
            if (scenarios.size <= 1) {
                _uiState.update { it.copy(statusMessage = "At least one scenario must remain.") }
                return@launch
            }
            withContext(Dispatchers.IO) {
                scenarioDao.deleteById(id)
            }
            if (_uiState.value.activeInput.id == id) {
                val fallback = scenarios.firstOrNull { it.id != id } ?: SimulationInput()
                preferencesRepository.setSelectedScenarioId(fallback.id)
                recomputeSimulation(fallback, persistToPrefs = true)
            }
            _uiState.update { it.copy(statusMessage = "Scenario removed.") }
        }
    }

    fun applyFireMode(mode: FireMode) {
        updateSimulationInput { it.copy(fireMode = mode) }
    }

    fun parseBrokerageUri(uri: Uri) {
        viewModelScope.launch {
            val prefs = preferencesRepository.getSnapshot()
            val canUsePro = _uiState.value.isPro ||
                (BuildConfig.DEBUG && prefs.proPreviewEnabled)
            if (!canUsePro) {
                openSheet(WorkbenchSheet.PRO_STUDIO)
                return@launch
            }
            _uiState.update { it.copy(aiParseState = AiParseUiState.Loading) }
            when (val outcome = statementParser.parseDocument(uri)) {
                is BrokerageParseOutcome.Success -> {
                    saveSnapshot(outcome.allocation, outcome.rawJson)
                    _uiState.update {
                        it.copy(
                            aiParseState = AiParseUiState.Success(
                                allocation = outcome.allocation,
                                usedOfflineFallback = outcome.usedOfflineFallback,
                            ),
                        )
                    }
                }
                is BrokerageParseOutcome.Failure -> {
                    _uiState.update { it.copy(aiParseState = AiParseUiState.Error(outcome.reason)) }
                }
            }
        }
    }

    fun parseSampleBrokerageStatement() {
        if (!_uiState.value.isPro) {
            openSheet(WorkbenchSheet.PRO_STUDIO)
            return
        }
        viewModelScope.launch {
            val sample = statementParser.parseSampleStatement()
            _uiState.update {
                it.copy(
                    aiParseState = AiParseUiState.Success(
                        allocation = sample.allocation,
                        usedOfflineFallback = true,
                    ),
                )
            }
            saveSnapshot(sample.allocation, sample.rawJson)
        }
    }

    fun applyParsedAllocation(allocation: ParsedBrokerageAllocation) {
        updateSimulationInput { current ->
            current.copy(
                currentPortfolio = allocation.totalPortfolioValue,
                equitiesPct = allocation.equitiesWeightPct,
                bondsPct = allocation.bondsWeightPct,
                cashPct = allocation.cashWeightPct,
                expenseRatioPct = allocation.weightedExpenseRatioPct,
                dividendYieldPct = allocation.dividendYieldPct,
                expectedNominalReturnPct = allocation.suggestedNominalReturnPct,
                volatilityStdDevPct = allocation.suggestedVolatilityPct,
            )
        }
        savedStateHandle.remove<String>(KEY_ACTIVE_SHEET)
        _uiState.update {
            it.copy(
                activeSheet = null,
                statusMessage = "Applied ${allocation.institutionName} portfolio & expense ratio.",
            )
        }
    }

    private suspend fun saveSnapshot(allocation: ParsedBrokerageAllocation, rawJson: String) {
        withContext(Dispatchers.IO) {
            portfolioSnapshotDao.upsert(
                PortfolioSnapshotEntity(
                    id = "snap_${System.currentTimeMillis()}",
                    sourceLabel = allocation.institutionName,
                    totalValue = allocation.totalPortfolioValue,
                    equitiesPct = allocation.equitiesWeightPct,
                    bondsPct = allocation.bondsWeightPct,
                    cashPct = allocation.cashWeightPct,
                    weightedExpenseRatioPct = allocation.weightedExpenseRatioPct,
                    dividendYieldPct = allocation.dividendYieldPct,
                    holdingsSummaryJson = rawJson.take(4096),
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun buildCsvExportText(): String = ExportSanitizer.buildCsvSchedule(_uiState.value.simulationResult)

    fun buildPlainTextExport(): String = ExportSanitizer.buildPlainTextSummary(_uiState.value.simulationResult)

    fun buildBackupJson(): String = ExportSanitizer.encodeBackupJson(_uiState.value.savedScenarios)

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val bytes = resolver.openInputStream(uri)?.use { stream ->
                        val data = stream.readBytes()
                        require(data.size <= ExportSanitizer.MAX_IMPORT_BYTES) {
                            "Backup file exceeds 5 MB safety limit."
                        }
                        data
                    } ?: error("Cannot read selected file.")
                    ExportSanitizer.decodeBackupJson(String(bytes, Charsets.UTF_8), bytes.size.toLong())
                }
            }
            result.onSuccess { imported ->
                withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    scenarioDao.upsertAll(
                        imported.mapIndexed { idx, s -> ScenarioEntity.fromDomain(s, now - idx * 50L) },
                    )
                }
                imported.firstOrNull()?.let { selectScenario(it) }
                _uiState.update { it.copy(statusMessage = "Imported ${imported.size} scenarios safely.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Invalid backup JSON.") }
            }
        }
    }

    fun generateProPdfReport(onReady: (File) -> Unit) {
        if (!_uiState.value.isPro) {
            openSheet(WorkbenchSheet.PRO_STUDIO)
            return
        }
        viewModelScope.launch {
            runCatching {
                PdfRunwayExporter.writeRunwayReportPdf(getApplication(), _uiState.value.simulationResult)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        lastGeneratedPdf = file,
                        statusMessage = "Generated multi-page PDF report: ${file.name}",
                    )
                }
                onReady(file)
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "PDF export failed: ${err.message}") }
            }
        }
    }

    fun launchProPurchase(activity: Activity, productId: String) {
        entitlementRepository.launchPurchase(activity, productId)
    }

    fun restorePurchases() {
        entitlementRepository.restorePurchases()
    }

    fun setProPreviewEnabled(enabled: Boolean) {
        entitlementRepository.setProPreviewEnabled(enabled)
    }

    fun signInGoogle(activityContext: Context) {
        viewModelScope.launch {
            cloudSyncRepository.signInWithGoogle(activityContext)
        }
    }

    fun signOutGoogle() {
        cloudSyncRepository.signOut()
    }

    fun syncToCloud() {
        if (!_uiState.value.isPro) {
            openSheet(WorkbenchSheet.PRO_STUDIO)
            return
        }
        viewModelScope.launch {
            cloudSyncRepository.syncScenariosToCloud(_uiState.value.savedScenarios)
        }
    }

    fun restoreFromCloud() {
        if (!_uiState.value.isPro) {
            openSheet(WorkbenchSheet.PRO_STUDIO)
            return
        }
        viewModelScope.launch {
            val restored = cloudSyncRepository.restoreScenariosFromCloud() ?: return@launch
            withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                scenarioDao.upsertAll(
                    restored.mapIndexed { idx, s -> ScenarioEntity.fromDomain(s, now - idx * 50L) },
                )
            }
            restored.firstOrNull()?.let { selectScenario(it) }
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColorEnabled(enabled)
        }
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch {
            preferencesRepository.setThemePreference(pref)
        }
    }

    fun clearStatusMessage() {
        entitlementRepository.clearStatusMessage()
        _uiState.update { it.copy(statusMessage = null) }
    }

    companion object {
        const val ACTION_CRASH_STRESS = "com.northfield.coastrunway.ACTION_CRASH_STRESS"
        const val ACTION_COMPARE = "com.northfield.coastrunway.ACTION_COMPARE"
        private const val KEY_ACTIVE_INPUT_JSON = "active_input_json"
        private const val KEY_DOCK_TAB = "active_dock_tab"
        private const val KEY_CANVAS_MODE = "canvas_view_mode"
        private const val KEY_ACTIVE_SHEET = "active_sheet"
        private val stateJson = Json { ignoreUnknownKeys = true }
    }
}
