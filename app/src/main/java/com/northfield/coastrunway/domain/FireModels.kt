package com.northfield.coastrunway.domain

import kotlinx.serialization.Serializable

@Serializable
enum class FireMode {
    COAST,
    BARISTA,
    FULL_FIRE,
}

@Serializable
data class SimulationInput(
    val id: String = "baseline",
    val name: String = "Nordic Baseline",
    val fireMode: FireMode = FireMode.COAST,
    val currentAge: Int = 33,
    val targetRetirementAge: Int = 58,
    val lifeExpectancyAge: Int = 90,
    val currentPortfolio: Double = 240_000.0,
    val monthlyContribution: Double = 1_500.0,
    val expectedNominalReturnPct: Double = 7.8,
    val volatilityStdDevPct: Double = 14.5,
    val inflationPct: Double = 2.6,
    val expenseRatioPct: Double = 0.08,
    val taxDragPct: Double = 0.35,
    val annualRetirementSpending: Double = 64_000.0,
    val safeWithdrawalRatePct: Double = 4.0,
    val baristaMonthlyIncome: Double = 1_800.0,
    val baristaYearsAfterCoast: Int = 10,
    val guardrailsEnabled: Boolean = true,
    val guardrailBandPct: Double = 20.0,
    val guardrailStepPct: Double = 10.0,
    val crashAge: Int = 58,
    val crashDepthPct: Double = 32.0,
    val crashRecoveryYears: Int = 2,
    val pensionStartAge: Int = 67,
    val pensionMonthlyBenefit: Double = 1_650.0,
    val dividendYieldPct: Double = 1.6,
    val equitiesPct: Double = 80.0,
    val bondsPct: Double = 15.0,
    val cashPct: Double = 5.0,
    val windfallAge: Int = 45,
    val windfallAmount: Double = 0.0,
    val seed: Long = 202604L,
)

data class YearlyProjectionPoint(
    val age: Int,
    val calendarYear: Int,
    val p10Real: Double,
    val p25Real: Double,
    val p50Real: Double,
    val p75Real: Double,
    val p90Real: Double,
    val coastCurveReal: Double,
    val baristaCurveReal: Double,
    val annualDrawReal: Double,
    val guaranteedIncomeReal: Double,
    val taxAndFeeDragReal: Double,
    val guardrailStatus: String,
    val isCrashYear: Boolean,
)

data class SimulationResult(
    val input: SimulationInput,
    val realReturnPct: Double,
    val fullFireNumber: Double,
    val coastFireTargetToday: Double,
    val coastProgressPct: Double,
    val coastFreedomAge: Int,
    val coastFreedomYear: Int,
    val alreadyCoastFire: Boolean,
    val baristaFireNumber: Double,
    val safeMonthlyDrawAtRetirement: Double,
    val survivalOddsPct: Double,
    val baselineSurvivalOddsNoCrashPct: Double,
    val medianTerminalWealth: Double,
    val p10TerminalWealth: Double,
    val guardrailAdjustmentsCount: Int,
    val yearlyPoints: List<YearlyProjectionPoint>,
    val computeTimeMicros: Long,
)

data class ScenarioComparisonRow(
    val mode: FireMode,
    val label: String,
    val targetPortfolio: Double,
    val freedomAge: Int,
    val survivalOddsPct: Double,
    val safeMonthlyDraw: Double,
    val medianTerminalWealth: Double,
)
