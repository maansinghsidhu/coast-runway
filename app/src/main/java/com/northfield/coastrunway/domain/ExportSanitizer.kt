package com.northfield.coastrunway.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.roundToLong

@Serializable
data class CoastRunwayBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val scenarios: List<SimulationInput>,
)

object ExportSanitizer {
    const val MAX_IMPORT_BYTES: Long = 5L * 1024L * 1024L
    const val MAX_IMPORT_SCENARIOS: Int = 100

    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val dangerousPrefixChars = charArrayOf('=', '+', '-', '@', '\t', '\r')

    fun sanitizeCsvCell(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ')
        val trimmedStart = cleaned.trimStart()
        val needsFormulaNeutralization =
            startsWithDangerousChar(cleaned) || startsWithDangerousChar(trimmedStart)
        val neutralized = if (needsFormulaNeutralization) "'$cleaned" else cleaned
        val mustQuote = neutralized.contains(',') ||
            neutralized.contains('"') ||
            neutralized.contains('\'') ||
            needsFormulaNeutralization
        return if (mustQuote) {
            "\"${neutralized.replace("\"", "\"\"")}\""
        } else {
            neutralized
        }
    }

    private fun startsWithDangerousChar(value: String): Boolean =
        value.isNotEmpty() && value.first() in dangerousPrefixChars

    fun buildCsvSchedule(result: SimulationResult): String {
        val sb = StringBuilder(4096)
        val header = listOf(
            "Scenario",
            "Age",
            "CalendarYear",
            "P10_Real_USD",
            "P50_Median_Real_USD",
            "P90_Real_USD",
            "CoastCurve_Real_USD",
            "AnnualDraw_Real_USD",
            "GuaranteedIncome_Real_USD",
            "FeeTaxDrag_Real_USD",
            "GuardrailStatus",
        ).joinToString(",") { sanitizeCsvCell(it) }
        sb.appendLine(header)

        val safeName = sanitizeCsvCell(result.input.name)
        for (pt in result.yearlyPoints) {
            val row = listOf(
                safeName,
                pt.age.toString(),
                pt.calendarYear.toString(),
                pt.p10Real.roundToLong().toString(),
                pt.p50Real.roundToLong().toString(),
                pt.p90Real.roundToLong().toString(),
                pt.coastCurveReal.roundToLong().toString(),
                pt.annualDrawReal.roundToLong().toString(),
                pt.guaranteedIncomeReal.roundToLong().toString(),
                pt.taxAndFeeDragReal.roundToLong().toString(),
                sanitizeCsvCell(pt.guardrailStatus),
            ).joinToString(",")
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun buildPlainTextSummary(result: SimulationResult): String = buildString {
        appendLine("CoastRunway Actuarial Runway Report")
        appendLine("Scenario: ${result.input.name} (${result.input.fireMode.name})")
        appendLine(
            String.format(
                Locale.US,
                "Coast-FIRE Progress: %.1f%% (Target Today: $%,.0f)",
                result.coastProgressPct,
                result.coastFireTargetToday,
            ),
        )
        appendLine("Freedom Age: ${result.coastFreedomAge} (${result.coastFreedomYear})")
        appendLine(
            String.format(
                Locale.US,
                "Survival Odds (1,000 paths): %.1f%% (Crash Age %d @ -%.0f%%)",
                result.survivalOddsPct,
                result.input.crashAge,
                result.input.crashDepthPct,
            ),
        )
        appendLine(
            String.format(
                Locale.US,
                "Safe Monthly Draw: $%,.0f/mo | Median Terminal Wealth: $%,.0f",
                result.safeMonthlyDrawAtRetirement,
                result.medianTerminalWealth,
            ),
        )
        appendLine()
        appendLine("Age | Year | P10 | P50 Median | P90 | Status")
        result.yearlyPoints.filterIndexed { index, pt ->
            index % 5 == 0 || pt.isCrashYear || pt.age == result.input.targetRetirementAge
        }.forEach { pt ->
            appendLine(
                String.format(
                    Locale.US,
                    "%3d | %4d | $%,9.0f | $%,10.0f | $%,10.0f | %s",
                    pt.age,
                    pt.calendarYear,
                    pt.p10Real,
                    pt.p50Real,
                    pt.p90Real,
                    pt.guardrailStatus,
                ),
            )
        }
    }

    fun encodeBackupJson(
        scenarios: List<SimulationInput>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val bounded = scenarios.take(MAX_IMPORT_SCENARIOS)
        return jsonCodec.encodeToString(
            CoastRunwayBackupPayload.serializer(),
            CoastRunwayBackupPayload(
                exportedAtEpochMs = nowEpochMs,
                scenarios = bounded,
            ),
        )
    }

    fun decodeBackupJson(rawJson: String, byteLength: Long = rawJson.length.toLong()): List<SimulationInput> {
        require(byteLength in 1..MAX_IMPORT_BYTES) {
            "Import payload exceeds maximum allowed size (${MAX_IMPORT_BYTES / (1024 * 1024)} MB)."
        }
        val parsed = jsonCodec.decodeFromString(CoastRunwayBackupPayload.serializer(), rawJson)
        require(parsed.scenarios.size <= MAX_IMPORT_SCENARIOS) {
            "Import contains ${parsed.scenarios.size} scenarios (limit: $MAX_IMPORT_SCENARIOS)."
        }
        return parsed.scenarios.map { RetirementSimulator.normalize(it) }
    }
}
