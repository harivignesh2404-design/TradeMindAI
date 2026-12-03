package com.example.data.ai

import android.util.Log
import com.example.core.model.AiMarketAnalysis
import com.example.core.model.MarketQuote
import com.example.core.model.MlPredictionResult
import com.example.core.model.TechnicalSnapshot
import com.example.core.model.TradingSignal
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val TAG = "GeminiAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAiRepository {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "instrument" to Schema.string(description = "Instrument symbol"),
            "market" to Schema.string(description = "Market asset class"),
            "timeframe" to Schema.string(description = "Chart timeframe"),
            "data_timestamp" to Schema.string(description = "UTC timestamp of verified input data"),
            "market_trend" to Schema.string(description = "Current structural market trend"),
            "sentiment" to Schema.string(description = "Analytical sentiment label"),
            "technical_observations" to Schema.array(
                items = Schema.string(),
                description = "Factual technical observations strictly grounded in provided indicator values"
            ),
            "support_levels" to Schema.array(
                items = Schema.string(),
                description = "Observed support price levels"
            ),
            "resistance_levels" to Schema.array(
                items = Schema.string(),
                description = "Observed resistance price levels"
            ),
            "potential_setup" to Schema.string(description = "Non-advisory analytical scenario"),
            "risk_factors" to Schema.array(
                items = Schema.string(),
                description = "Key market-specific risks and missing data disclosures"
            ),
            "invalidation_conditions" to Schema.array(
                items = Schema.string(),
                description = "Conditions that invalidate the analytical thesis"
            ),
            "explanation" to Schema.string(description = "Concise synthesis separating verified facts from interpretation")
        )
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val analystSystemInstruction = content {
        text(
            "You are TradeMind AI Analyst inside an institutional multi-market trading terminal. " +
                "Analyze ONLY the verified market quote, OHLCV indicator snapshot, and ML regime stats provided in the prompt. " +
                "Distinguish verified facts from interpretations. Never invent prices or indicator numbers. " +
                "Explicitly disclose if the feed is DEMO_SYNTHETIC vs LIVE_PUBLIC_API, identify uncertainty, " +
                "never make guaranteed-profit claims, and never claim to execute broker orders."
        )
    }

    private val assistantSystemInstruction = content {
        text(
            "You are TradeMind Assistant, an AI quantitative research & education assistant. " +
                "Always state which market and timeframe you are discussing. Use ONLY verified platform metrics provided in the context. " +
                "Do not invent market prices, do not claim to place orders, and never bypass risk limits. " +
                "All analysis is informational software output, not financial advice or a profit guarantee."
        )
    }

    private val primaryAnalystModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = analysisConfig(ThinkingLevel.LOW),
            systemInstruction = analystSystemInstruction
        )
    }

    private val fallbackAnalystModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL),
            systemInstruction = analystSystemInstruction
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = assistantSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateStructuredAnalysis(
        quote: MarketQuote,
        snapshot: TechnicalSnapshot,
        ml: MlPredictionResult,
        signal: TradingSignal
    ): AiMarketAnalysis {
        val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val utcStr = utcFmt.format(Date(quote.timestampUtcMillis))
        val prompt = """
            Analyze the following verified instrument state:
            - Instrument: ${quote.symbol} (${quote.exchange})
            - Market: ${quote.market.label}
            - Timeframe: ${snapshot.timeframe.label}
            - Feed Source: ${quote.feedSource.label} via ${quote.providerName}
            - Verified UTC Timestamp: $utcStr
            - Verified Price: ${quote.currentPrice} ${quote.currency} (24h/Session Change: ${"%.2f".format(quote.changePercent)}%)
            - Daily High/Low: ${quote.dailyHigh} / ${quote.dailyLow}
            - SMA(20): ${snapshot.sma20?.let { "%.2f".format(it) } ?: "N/A"}
            - EMA(9) / EMA(21) / EMA(50): ${snapshot.ema9?.let { "%.2f".format(it) } ?: "N/A"} / ${snapshot.ema21?.let { "%.2f".format(it) } ?: "N/A"} / ${snapshot.ema50?.let { "%.2f".format(it) } ?: "N/A"}
            - RSI(14): ${snapshot.rsi14?.let { "%.2f".format(it) } ?: "N/A"}
            - MACD / Signal / Hist: ${snapshot.macdLine?.let { "%.3f".format(it) } ?: "N/A"} / ${snapshot.macdSignal?.let { "%.3f".format(it) } ?: "N/A"} / ${snapshot.macdHistogram?.let { "%.3f".format(it) } ?: "N/A"}
            - ADX(14): ${snapshot.adx14?.let { "%.2f".format(it) } ?: "N/A"}
            - ATR(14): ${snapshot.atr14?.let { "%.3f".format(it) } ?: "N/A"}
            - Historical Volatility (Ann %): ${snapshot.historicalVolatilityPct?.let { "%.2f".format(it) } ?: "N/A"}
            - Bollinger Bands (Upper/Lower): ${snapshot.bollingerUpper?.let { "%.2f".format(it) } ?: "N/A"} / ${snapshot.bollingerLower?.let { "%.2f".format(it) } ?: "N/A"}
            - VWAP: ${snapshot.vwap?.let { "%.2f".format(it) } ?: "N/A"}
            - MFI(14): ${snapshot.mfi14?.let { "%.1f".format(it) } ?: "N/A"}
            - Support Levels: ${snapshot.supportLevels.joinToString { "%.2f".format(it) }.ifBlank { "None detected in window" }}
            - Resistance Levels: ${snapshot.resistanceLevels.joinToString { "%.2f".format(it) }.ifBlank { "None detected in window" }}
            - Candlestick Patterns: ${snapshot.detectedPatterns.joinToString()}
            - MA Crossover State: ${snapshot.maCrossoverSignal}
            - Breakout State: ${snapshot.breakoutState}
            - ML Regime (${ml.modelVersion}): ${ml.marketRegime} (Bull ${(ml.bullishProbability * 100).toInt()}%, Bear ${(ml.bearishProbability * 100).toInt()}%, Walk-Forward Acc ${"%.1f".format(ml.walkForwardAccuracyPct)}%)
            - Deterministic Signal Engine: ${signal.action.label} (Confidence ${signal.confidenceScore}/100, R:R ${"%.2f".format(signal.riskRewardRatio)})
        """.trimIndent()

        val jsonString = runWithFallback(primaryAnalystModel, fallbackAnalystModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty structured analysis response.")
        }

        val obj = JSONObject(jsonString)
        fun arrToList(key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }

        return AiMarketAnalysis(
            instrument = obj.optString("instrument", quote.symbol),
            market = obj.optString("market", quote.market.label),
            timeframe = obj.optString("timeframe", snapshot.timeframe.label),
            dataTimestamp = obj.optString("data_timestamp", utcStr),
            marketTrend = obj.optString("market_trend", "Neutral"),
            sentiment = obj.optString("sentiment", "Balanced"),
            technicalObservations = arrToList("technical_observations"),
            supportLevels = arrToList("support_levels"),
            resistanceLevels = arrToList("resistance_levels"),
            potentialSetup = obj.optString("potential_setup", ""),
            riskFactors = arrToList("risk_factors"),
            invalidationConditions = arrToList("invalidation_conditions"),
            explanation = obj.optString("explanation", "")
        )
    }

    suspend fun streamAssistantReply(
        userPrompt: String,
        platformContext: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val groundedPrompt = """
            VERIFIED PLATFORM CONTEXT:
            $platformContext

            USER QUESTION:
            $userPrompt
        """.trimIndent()

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(groundedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialUpdate(buffer.toString())
                }
            }
            buffer.toString().also {
                if (it.isBlank()) throw IllegalStateException("Assistant returned an empty response.")
            }
        }
    }
}
