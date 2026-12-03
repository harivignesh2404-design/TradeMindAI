package com.example.core.model

data class IndicatorSeries(
    val sma20: List<Double?>,
    val ema9: List<Double?>,
    val ema21: List<Double?>,
    val ema50: List<Double?>,
    val bollingerUpper: List<Double?>,
    val bollingerMiddle: List<Double?>,
    val bollingerLower: List<Double?>,
    val keltnerUpper: List<Double?>,
    val keltnerLower: List<Double?>,
    val parabolicSar: List<Double?>,
    val vwap: List<Double?>,
    val rsi14: List<Double?>,
    val macdLine: List<Double?>,
    val macdSignal: List<Double?>,
    val macdHistogram: List<Double?>,
    val stochK: List<Double?>,
    val stochD: List<Double?>,
    val adx14: List<Double?>,
    val plusDi14: List<Double?>,
    val minusDi14: List<Double?>,
    val cci20: List<Double?>,
    val williamsR14: List<Double?>,
    val roc12: List<Double?>,
    val atr14: List<Double?>,
    val obv: List<Double>,
    val mfi14: List<Double?>,
    val volumeMa20: List<Double?>
)

data class TechnicalSnapshot(
    val symbol: String,
    val timeframe: Timeframe,
    val candleCount: Int,
    val latestClose: Double,
    val sma20: Double?,
    val ema9: Double?,
    val ema21: Double?,
    val ema50: Double?,
    val rsi14: Double?,
    val macdLine: Double?,
    val macdSignal: Double?,
    val macdHistogram: Double?,
    val adx14: Double?,
    val atr14: Double?,
    val historicalVolatilityPct: Double?,
    val bollingerUpper: Double?,
    val bollingerLower: Double?,
    val vwap: Double?,
    val mfi14: Double?,
    val stochK: Double?,
    val cci20: Double?,
    val williamsR14: Double?,
    val roc12: Double?,
    val supportLevels: List<Double>,
    val resistanceLevels: List<Double>,
    val detectedPatterns: List<String>,
    val maCrossoverSignal: String,
    val breakoutState: String,
    val trendlineSlope: String,
    val series: IndicatorSeries
)

enum class SignalAction(val label: String) {
    BUY("BUY"),
    SELL("SELL"),
    HOLD("HOLD"),
    NO_TRADE("NO TRADE")
}

data class TradingSignal(
    val id: String,
    val symbol: String,
    val market: MarketCategory,
    val exchange: String,
    val verifiedPrice: Double,
    val currency: String,
    val dataTimestampUtc: Long,
    val signalTimestampUtc: Long,
    val timeframe: Timeframe,
    val action: SignalAction,
    val confidenceScore: Int,
    val confidenceDefinition: String,
    val supportingIndicators: List<String>,
    val entryCondition: String,
    val stopLoss: Double,
    val targetLevels: List<Double>,
    val riskRewardRatio: Double,
    val invalidationCondition: String,
    val strategyExplanation: String,
    val feedSource: DataFeedSource
)

data class MlPredictionResult(
    val symbol: String,
    val market: MarketCategory,
    val timeframe: Timeframe,
    val modelName: String,
    val modelVersion: String,
    val predictionHorizon: String,
    val trainingPeriodSummary: String,
    val dataTimestampUtc: Long,
    val bullishProbability: Double,
    val bearishProbability: Double,
    val neutralProbability: Double,
    val volatilityForecastPct: Double,
    val marketRegime: String,
    val anomalyScore: Double,
    val anomalyDetected: Boolean,
    val walkForwardAccuracyPct: Double,
    val outOfSamplePrecisionPct: Double,
    val brierScore: Double,
    val featureImportances: List<Pair<String, Double>>,
    val driftStatus: String,
    val limitations: String
)

data class BacktestConfig(
    val symbol: String,
    val market: MarketCategory,
    val strategyName: String,
    val indicatorType: String,
    val primaryPeriod: Int,
    val secondaryPeriod: Int,
    val timeframe: Timeframe,
    val initialCapital: Double,
    val positionSizePct: Double,
    val stopLossPct: Double,
    val takeProfitPct: Double,
    val commissionBps: Double,
    val spreadBps: Double,
    val slippageBps: Double,
    val fundingBpsPerBar: Double
)

data class BacktestTrade(
    val tradeIndex: Int,
    val side: String,
    val entryTimestampUtc: Long,
    val exitTimestampUtc: Long,
    val entryPrice: Double,
    val exitPrice: Double,
    val quantity: Double,
    val grossPnl: Double,
    val feesAndSlippage: Double,
    val netPnl: Double,
    val returnPct: Double,
    val exitReason: String
)

data class BacktestReport(
    val config: BacktestConfig,
    val totalTrades: Int,
    val winningTrades: Int,
    val losingTrades: Int,
    val winRatePct: Double,
    val netProfit: Double,
    val netReturnPct: Double,
    val benchmarkReturnPct: Double,
    val profitFactor: Double,
    val maxDrawdownPct: Double,
    val sharpeRatio: Double,
    val sortinoRatio: Double,
    val avgWin: Double,
    val avgLoss: Double,
    val expectancy: Double,
    val riskRewardRatio: Double,
    val equityCurve: List<Double>,
    val benchmarkCurve: List<Double>,
    val inSampleReturnPct: Double,
    val outOfSampleReturnPct: Double,
    val trades: List<BacktestTrade>,
    val disclaimer: String
)

sealed interface RiskEvaluationResult {
    data class Approved(
        val recommendedQuantity: Double,
        val riskAmountInAccountCurrency: Double,
        val estimatedCostInAccountCurrency: Double,
        val exposureAfterTradePct: Double
    ) : RiskEvaluationResult

    data class Rejected(
        val reasons: List<String>
    ) : RiskEvaluationResult
}

data class AiMarketAnalysis(
    val instrument: String,
    val market: String,
    val timeframe: String,
    val dataTimestamp: String,
    val marketTrend: String,
    val sentiment: String,
    val technicalObservations: List<String>,
    val supportLevels: List<String>,
    val resistanceLevels: List<String>,
    val potentialSetup: String,
    val riskFactors: List<String>,
    val invalidationConditions: List<String>,
    val explanation: String
)

data class ChatMessage(
    val id: String,
    val role: String,
    val content: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
