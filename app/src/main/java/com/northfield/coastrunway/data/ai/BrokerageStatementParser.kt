package com.northfield.coastrunway.data.ai

import android.content.Context
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

@Serializable
data class BrokerageHolding(
    val ticker: String,
    val assetClass: String,
    val weightPct: Double,
    val expenseRatioPct: Double = 0.05,
)

@Serializable
data class ParsedBrokerageAllocation(
    val institutionName: String = "Brokerage Portfolio",
    val totalPortfolioValue: Double = 240_000.0,
    val equitiesWeightPct: Double = 80.0,
    val bondsWeightPct: Double = 15.0,
    val cashWeightPct: Double = 5.0,
    val weightedExpenseRatioPct: Double = 0.08,
    val dividendYieldPct: Double = 1.65,
    val suggestedNominalReturnPct: Double = 7.9,
    val suggestedVolatilityPct: Double = 14.2,
    val holdings: List<BrokerageHolding> = emptyList(),
)

sealed interface BrokerageParseOutcome {
    data class Success(
        val allocation: ParsedBrokerageAllocation,
        val usedOfflineFallback: Boolean,
        val rawJson: String,
    ) : BrokerageParseOutcome

    data class Failure(val reason: String) : BrokerageParseOutcome
}

object BrokerageAllocationSanitizer {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseAndNormalize(rawJson: String): ParsedBrokerageAllocation {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = json.decodeFromString(ParsedBrokerageAllocation.serializer(), cleaned)
        val eq = parsed.equitiesWeightPct.coerceIn(0.0, 100.0)
        val bd = parsed.bondsWeightPct.coerceIn(0.0, 100.0)
        val ca = parsed.cashWeightPct.coerceIn(0.0, 100.0)
        val sum = eq + bd + ca
        val (normEq, normBd, normCa) = if (sum > 0.0) {
            Triple(eq / sum * 100.0, bd / sum * 100.0, ca / sum * 100.0)
        } else {
            Triple(80.0, 15.0, 5.0)
        }
        return parsed.copy(
            institutionName = parsed.institutionName.ifBlank { "Brokerage Statement" }.take(64),
            totalPortfolioValue = parsed.totalPortfolioValue.coerceIn(1_000.0, 100_000_000.0),
            equitiesWeightPct = normEq,
            bondsWeightPct = normBd,
            cashWeightPct = normCa,
            weightedExpenseRatioPct = parsed.weightedExpenseRatioPct.coerceIn(0.0, 5.0),
            dividendYieldPct = parsed.dividendYieldPct.coerceIn(0.0, 12.0),
            suggestedNominalReturnPct = parsed.suggestedNominalReturnPct.coerceIn(2.0, 14.0),
            suggestedVolatilityPct = parsed.suggestedVolatilityPct.coerceIn(2.0, 30.0),
            holdings = parsed.holdings.take(30),
        )
    }
}

class FirebaseBrokerageStatementParser(context: Context) {
    private val appContext = context.applicationContext

    suspend fun parseDocument(uri: Uri): BrokerageParseOutcome = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/pdf"
        if (mimeType !in SUPPORTED_MIME_TYPES) {
            return@withContext BrokerageParseOutcome.Failure(
                "Unsupported file type ($mimeType). Choose a PDF or PNG/JPEG statement.",
            )
        }

        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val buffer = stream.readBytes()
                if (buffer.size > MAX_DOCUMENT_BYTES) {
                    return@withContext BrokerageParseOutcome.Failure(
                        "Statement exceeds 10 MB inline parsing limit.",
                    )
                }
                buffer
            }
        }.getOrNull() ?: return@withContext BrokerageParseOutcome.Failure("Unable to read selected document.")

        if (FirebaseApp.getApps(appContext).isEmpty()) {
            return@withContext BrokerageParseOutcome.Failure(
                "Firebase AI Logic is not provisioned in this offline build. Try the sample statement parser below.",
            )
        }

        try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODEL_NAME,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.1f
                },
            )
            val prompt = content {
                inlineData(bytes, mimeType)
                text(EXTRACTION_PROMPT)
            }
            val response = model.generateContent(prompt)
            val text = response.text.orEmpty()
            if (text.isBlank()) {
                return@withContext BrokerageParseOutcome.Failure("Gemini returned an empty response.")
            }
            val normalized = BrokerageAllocationSanitizer.parseAndNormalize(text)
            BrokerageParseOutcome.Success(
                allocation = normalized,
                usedOfflineFallback = false,
                rawJson = text,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseAIException) {
            BrokerageParseOutcome.Failure("AI statement parse failed: ${e.message ?: "Gemini error"}")
        } catch (e: FirebaseException) {
            BrokerageParseOutcome.Failure("AI statement parse failed: ${e.message ?: "Firebase error"}")
        } catch (e: SerializationException) {
            BrokerageParseOutcome.Failure("AI output format invalid: ${e.message ?: "JSON error"}")
        } catch (e: IOException) {
            BrokerageParseOutcome.Failure("Network error reading statement: ${e.message ?: "IO error"}")
        }
    }

    fun parseSampleStatement(): BrokerageParseOutcome.Success {
        val sampleJson = """
            {
              "institutionName": "Vanguard Brokerage Sample",
              "totalPortfolioValue": 318500.0,
              "equitiesWeightPct": 82.0,
              "bondsWeightPct": 14.0,
              "cashWeightPct": 4.0,
              "weightedExpenseRatioPct": 0.06,
              "dividendYieldPct": 1.72,
              "suggestedNominalReturnPct": 8.1,
              "suggestedVolatilityPct": 14.8,
              "holdings": [
                {"ticker": "VTI", "assetClass": "US Equities", "weightPct": 58.0, "expenseRatioPct": 0.03},
                {"ticker": "VXUS", "assetClass": "Intl Equities", "weightPct": 24.0, "expenseRatioPct": 0.07},
                {"ticker": "BND", "assetClass": "Total Bond", "weightPct": 14.0, "expenseRatioPct": 0.03},
                {"ticker": "VMFXX", "assetClass": "Treasury Cash", "weightPct": 4.0, "expenseRatioPct": 0.11}
              ]
            }
        """.trimIndent()
        return BrokerageParseOutcome.Success(
            allocation = BrokerageAllocationSanitizer.parseAndNormalize(sampleJson),
            usedOfflineFallback = true,
            rawJson = sampleJson,
        )
    }

    companion object {
        const val MODEL_NAME = "gemini-2.5-flash"
        private const val MAX_DOCUMENT_BYTES = 10 * 1024 * 1024
        private val SUPPORTED_MIME_TYPES = setOf(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/webp",
        )
        private const val EXTRACTION_PROMPT = """
            Extract the brokerage portfolio summary into strict JSON matching this schema:
            {
              "institutionName": string,
              "totalPortfolioValue": number,
              "equitiesWeightPct": number,
              "bondsWeightPct": number,
              "cashWeightPct": number,
              "weightedExpenseRatioPct": number,
              "dividendYieldPct": number,
              "suggestedNominalReturnPct": number,
              "suggestedVolatilityPct": number,
              "holdings": [{"ticker": string, "assetClass": string, "weightPct": number, "expenseRatioPct": number}]
            }
            Ensure equitiesWeightPct + bondsWeightPct + cashWeightPct totals 100.
        """
    }
}
