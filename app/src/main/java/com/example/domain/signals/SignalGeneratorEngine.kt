package com.example.domain.signals

import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.MlPredictionResult
import com.example.core.model.SignalAction
import com.example.core.model.TechnicalSnapshot
import com.example.core.model.TradingSignal
import com.example.domain.risk.RiskManagementEngine
import kotlin.math.max

object SignalGeneratorEngine {

    fun generateSignal(
        instrument: MarketInstrument,
        quote: MarketQuote?,
        snapshot: TechnicalSnapshot,
        mlPrediction: MlPredictionResult
    ): TradingSignal {
        val now = System.currentTimeMillis()
        if (quote == null || quote.isStale || snapshot.candleCount < 30 || quote.currentPrice <= 0.0) {
            return TradingSignal(
                id = "sig_${instrument.symbol}_${snapshot.timeframe.code}",
                symbol = instrument.symbol,
                market = instrument.market,
                exchange = instrument.exchange,
                verifiedPrice = quote?.currentPrice ?: 0.0,
                currency = instrument.currency,
                dataTimestampUtc = quote?.timestampUtcMillis ?: now,
                signalTimestampUtc = now,
                timeframe = snapshot.timeframe,
                action = SignalAction.NO_TRADE,
                confidenceScore = 0,
                confidenceDefinition = "Score disabled: data stale, missing, or insufficient historical bars (<30).",
                supportingIndicators = emptyList(),
                entryCondition = "No trade permitted until verified feed resumes.",
                stopLoss = 0.0,
                targetLevels = emptyList(),
                riskRewardRatio = 0.0,
                invalidationCondition = "Stale/insufficient market data",
                strategyExplanation = "Deterministic signal gate refused generation due to missing or stale data.",
                feedSource = quote?.feedSource ?: instrument.feedSource
            )
        }

        var bullScore = 0
        var bearScore = 0
        val evidence = mutableListOf<String>()

        val e9 = snapshot.ema9
        val e21 = snapshot.ema21
        if (e9 != null && e21 != null) {
            if (e9 > e21) {
                bullScore += 22
                evidence.add("EMA9 > EMA21 bullish structure")
            } else {
                bearScore += 22
                evidence.add("EMA9 < EMA21 bearish structure")
            }
        }

        val rsi = snapshot.rsi14
        if (rsi != null) {
            when {
                rsi in 52.0..70.0 -> {
                    bullScore += 18
                    evidence.add("RSI(14) at ${"%.1f".format(rsi)} bullish momentum")
                }
                rsi < 32.0 -> {
                    bullScore += 14
                    evidence.add("RSI(14) at ${"%.1f".format(rsi)} oversold mean-reversion zone")
                }
                rsi in 30.0..48.0 -> {
                    bearScore += 18
                    evidence.add("RSI(14) at ${"%.1f".format(rsi)} bearish pressure")
                }
                rsi > 74.0 -> {
                    bearScore += 14
                    evidence.add("RSI(14) at ${"%.1f".format(rsi)} overbought exhaustion")
                }
            }
        }

        val macdHist = snapshot.macdHistogram
        if (macdHist != null) {
            if (macdHist > 0) {
                bullScore += 18
                evidence.add("MACD histogram positive (+${"%.3f".format(macdHist)})")
            } else {
                bearScore += 18
                evidence.add("MACD histogram negative (${"%.3f".format(macdHist)})")
            }
        }

        val vwap = snapshot.vwap
        if (vwap != null) {
            if (quote.currentPrice >= vwap) {
                bullScore += 12
                evidence.add("Price holding above VWAP (${"%.2f".format(vwap)})")
            } else {
                bearScore += 12
                evidence.add("Price trading below VWAP (${"%.2f".format(vwap)})")
            }
        }

        if (mlPrediction.bullishProbability > mlPrediction.bearishProbability + 0.08) {
            bullScore += 15
            evidence.add("ML ensemble favors upside (${(mlPrediction.bullishProbability * 100).toInt()}%)")
        } else if (mlPrediction.bearishProbability > mlPrediction.bullishProbability + 0.08) {
            bearScore += 15
            evidence.add("ML ensemble favors downside (${(mlPrediction.bearishProbability * 100).toInt()}%)")
        }

        val netDiff = bullScore - bearScore
        val action = when {
            netDiff >= 24 -> SignalAction.BUY
            netDiff <= -24 && instrument.supportsShortSelling -> SignalAction.SELL
            netDiff <= -24 && !instrument.supportsShortSelling -> SignalAction.HOLD
            else -> SignalAction.HOLD
        }

        val confidence = max(bullScore, bearScore).coerceIn(25, 92)
        val atr = snapshot.atr14 ?: (quote.currentPrice * 0.015)
        val sl = if (action == SignalAction.SELL) {
            quote.currentPrice + atr * 1.6
        } else {
            max(instrument.tickSize, quote.currentPrice - atr * 1.6)
        }
        val t1 = if (action == SignalAction.SELL) {
            max(instrument.tickSize, quote.currentPrice - atr * 2.6)
        } else {
            quote.currentPrice + atr * 2.6
        }
        val t2 = if (action == SignalAction.SELL) {
            max(instrument.tickSize, quote.currentPrice - atr * 4.0)
        } else {
            quote.currentPrice + atr * 4.0
        }
        val rr = RiskManagementEngine.calculateRiskReward(quote.currentPrice, sl, t1)

        val invalidation = if (action == SignalAction.SELL) {
            "Close above ${"%.2f".format(sl)} or EMA9 crossing back above EMA21"
        } else {
            "Close below ${"%.2f".format(sl)} or RSI breaking below 40"
        }

        return TradingSignal(
            id = "sig_${instrument.symbol}_${snapshot.timeframe.code}",
            symbol = instrument.symbol,
            market = instrument.market,
            exchange = instrument.exchange,
            verifiedPrice = quote.currentPrice,
            currency = instrument.currency,
            dataTimestampUtc = quote.timestampUtcMillis,
            signalTimestampUtc = now,
            timeframe = snapshot.timeframe,
            action = action,
            confidenceScore = confidence,
            confidenceDefinition = "Weighted deterministic confluence (EMA 22%, RSI 18%, MACD 18%, VWAP 12%, ML Regime 15%). Not a profit guarantee.",
            supportingIndicators = evidence,
            entryCondition = if (action == SignalAction.HOLD) {
                "Mixed confluence — wait for breakout or EMA alignment"
            } else {
                "${action.label} near verified price ${"%.2f".format(quote.currentPrice)} ${instrument.currency}"
            },
            stopLoss = sl,
            targetLevels = listOf(t1, t2),
            riskRewardRatio = rr,
            invalidationCondition = invalidation,
            strategyExplanation = "Signal derived deterministically from ${snapshot.candleCount} verified ${snapshot.timeframe.label} bars (${mlPrediction.marketRegime}).",
            feedSource = quote.feedSource
        )
    }
}
