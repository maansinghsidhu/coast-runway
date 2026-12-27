package com.northfield.coastrunway.domain

object ScenarioPresets {
    fun defaults(): List<SimulationInput> = listOf(
        SimulationInput(
            id = "baseline",
            name = "Nordic Baseline",
            fireMode = FireMode.COAST,
            currentAge = 33,
            targetRetirementAge = 58,
            currentPortfolio = 240_000.0,
            monthlyContribution = 1_500.0,
            annualRetirementSpending = 64_000.0,
            crashAge = 58,
            crashDepthPct = 32.0,
        ),
        SimulationInput(
            id = "early_coast_42",
            name = "Early Coast 42",
            fireMode = FireMode.COAST,
            currentAge = 31,
            targetRetirementAge = 60,
            currentPortfolio = 310_000.0,
            monthlyContribution = 2_200.0,
            annualRetirementSpending = 58_000.0,
            crashAge = 60,
            crashDepthPct = 35.0,
        ),
        SimulationInput(
            id = "barista_sabbatical",
            name = "Barista Bridge",
            fireMode = FireMode.BARISTA,
            currentAge = 36,
            targetRetirementAge = 62,
            currentPortfolio = 390_000.0,
            monthlyContribution = 1_100.0,
            baristaMonthlyIncome = 2_200.0,
            annualRetirementSpending = 68_000.0,
            crashAge = 52,
            crashDepthPct = 28.0,
        ),
        SimulationInput(
            id = "conservative_swr",
            name = "3.25% Fortress SWR",
            fireMode = FireMode.FULL_FIRE,
            currentAge = 40,
            targetRetirementAge = 55,
            currentPortfolio = 620_000.0,
            monthlyContribution = 2_800.0,
            safeWithdrawalRatePct = 3.25,
            annualRetirementSpending = 72_000.0,
            crashAge = 55,
            crashDepthPct = 40.0,
        ),
    )

    fun buildComparisonMatrix(base: SimulationInput): List<ScenarioComparisonRow> {
        val coastRes = RetirementSimulator.simulate(base.copy(fireMode = FireMode.COAST))
        val baristaRes = RetirementSimulator.simulate(base.copy(fireMode = FireMode.BARISTA))
        val fullRes = RetirementSimulator.simulate(base.copy(fireMode = FireMode.FULL_FIRE))
        return listOf(
            ScenarioComparisonRow(
                mode = FireMode.COAST,
                label = "Coast-FIRE",
                targetPortfolio = coastRes.coastFireTargetToday,
                freedomAge = coastRes.coastFreedomAge,
                survivalOddsPct = coastRes.survivalOddsPct,
                safeMonthlyDraw = coastRes.safeMonthlyDrawAtRetirement,
                medianTerminalWealth = coastRes.medianTerminalWealth,
            ),
            ScenarioComparisonRow(
                mode = FireMode.BARISTA,
                label = "Barista-FIRE",
                targetPortfolio = baristaRes.baristaFireNumber,
                freedomAge = baristaRes.coastFreedomAge,
                survivalOddsPct = baristaRes.survivalOddsPct,
                safeMonthlyDraw = baristaRes.safeMonthlyDrawAtRetirement,
                medianTerminalWealth = baristaRes.medianTerminalWealth,
            ),
            ScenarioComparisonRow(
                mode = FireMode.FULL_FIRE,
                label = "Full FIRE",
                targetPortfolio = fullRes.fullFireNumber,
                freedomAge = fullRes.coastFreedomAge,
                survivalOddsPct = fullRes.survivalOddsPct,
                safeMonthlyDraw = fullRes.safeMonthlyDrawAtRetirement,
                medianTerminalWealth = fullRes.medianTerminalWealth,
            ),
        )
    }
}
