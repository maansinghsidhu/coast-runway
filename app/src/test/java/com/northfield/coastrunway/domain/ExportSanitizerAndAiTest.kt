package com.northfield.coastrunway.domain

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.northfield.coastrunway.data.ai.BrokerageAllocationSanitizer
import com.northfield.coastrunway.data.ai.FirebaseBrokerageStatementParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExportSanitizerAndAiTest {

    @Test
    fun `csv cell sanitizer neutralizes formula injection prefixes`() {
        assertEquals("\"'=CMD('calc')\"", ExportSanitizer.sanitizeCsvCell("=CMD('calc')"))
        assertEquals("\"'+1+1\"", ExportSanitizer.sanitizeCsvCell("+1+1"))
        assertEquals("\"'-2*3\"", ExportSanitizer.sanitizeCsvCell("-2*3"))
        assertEquals("\"'@SUM(A1:A2)\"", ExportSanitizer.sanitizeCsvCell("@SUM(A1:A2)"))
        assertEquals("\"'  =HYPERLINK()\"", ExportSanitizer.sanitizeCsvCell("  =HYPERLINK()"))
        assertEquals("Nordic Baseline", ExportSanitizer.sanitizeCsvCell("Nordic Baseline"))
    }

    @Test
    fun `backup json round-trips and enforces scenario and byte limits`() {
        val presets = ScenarioPresets.defaults()
        val json = ExportSanitizer.encodeBackupJson(presets, nowEpochMs = 123456L)
        val decoded = ExportSanitizer.decodeBackupJson(json)

        assertEquals(presets.size, decoded.size)
        assertEquals(presets.first().name, decoded.first().name)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `backup decoder rejects oversized import payloads`() {
        ExportSanitizer.decodeBackupJson("{}", byteLength = ExportSanitizer.MAX_IMPORT_BYTES + 1L)
    }

    @Test
    fun `brokerage sanitizer strips markdown fences and normalizes weights to 100 percent`() {
        val raw = """
            ```json
            {
              "institutionName": "Fidelity Core",
              "totalPortfolioValue": 412000.0,
              "equitiesWeightPct": 45.0,
              "bondsWeightPct": 45.0,
              "cashWeightPct": 10.0,
              "weightedExpenseRatioPct": 0.04,
              "dividendYieldPct": 1.8,
              "suggestedNominalReturnPct": 7.2,
              "suggestedVolatilityPct": 11.4,
              "holdings": []
            }
            ```
        """.trimIndent()

        val parsed = BrokerageAllocationSanitizer.parseAndNormalize(raw)
        assertEquals("Fidelity Core", parsed.institutionName)
        assertEquals(100.0, parsed.equitiesWeightPct + parsed.bondsWeightPct + parsed.cashWeightPct, 0.01)
    }

    @Test
    fun `sample statement parser produces valid normalized allocation`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val parser = FirebaseBrokerageStatementParser(app)
        val sample = parser.parseSampleStatement()

        assertTrue(sample.usedOfflineFallback)
        assertTrue(sample.allocation.totalPortfolioValue > 100_000.0)
        assertEquals(4, sample.allocation.holdings.size)
    }
}
