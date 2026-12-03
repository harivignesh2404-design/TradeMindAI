package com.example.domain.risk

import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.PaperPosition
import com.example.core.model.RiskEvaluationResult
import com.example.core.model.UserProfile
import kotlin.math.abs

object RiskManagementEngine {

    const val MIN_RISK_PER_TRADE_PCT = 0.1
    const val MAX_RISK_PER_TRADE_PCT = 5.0
    const val MIN_DAILY_LOSS_PCT = 0.5
    const val MAX_DAILY_LOSS_PCT = 10.0

    fun evaluateOrder(
        profile: UserProfile,
        instrument: MarketInstrument,
        quote: MarketQuote?,
        side: String,
        requestedQuantity: Double,
        stopLossPrice: Double?,
        openPositions: List<PaperPosition>,
        dailyRealizedLossInAccountCurrency: Double,
        fxRateToAccountCurrency: Double
    ): RiskEvaluationResult {
        val reasons = mutableListOf<String>()

        if (profile.killSwitchActive) {
            reasons.add("Emergency kill switch is active. Disable kill switch before placing orders.")
        }
        if (quote == null || quote.currentPrice <= 0.0) {
            reasons.add("Verified market quote unavailable for ${instrument.symbol}.")
        } else if (quote.isStale) {
            reasons.add("Market data for ${instrument.symbol} is stale; order rejected by risk gate.")
        }
        if (requestedQuantity <= 0.0) {
            reasons.add("Order quantity must be greater than zero.")
        }

        val price = quote?.currentPrice ?: 0.0
        val rate = if (fxRateToAccountCurrency > 0.0) fxRateToAccountCurrency else 1.0
        val notionalInAccountCurrency = requestedQuantity * price * instrument.contractMultiplier * rate

        val isClosingExistingLong = side == "SELL" && openPositions.any {
            it.symbol == instrument.symbol && it.side == "LONG" && it.status == "OPEN"
        }
        val isClosingExistingShort = side == "BUY" && openPositions.any {
            it.symbol == instrument.symbol && it.side == "SHORT" && it.status == "OPEN"
        }
        val isOpeningNewPosition = !isClosingExistingLong && !isClosingExistingShort

        if (isOpeningNewPosition) {
            if (side == "SELL" && !instrument.supportsShortSelling) {
                reasons.add("Short selling is not permitted on ${instrument.exchange} spot/delivery for ${instrument.symbol}.")
            }

            if (openPositions.count { it.status == "OPEN" } >= profile.maxOpenPositions.toInt()) {
                reasons.add("Maximum open positions limit (${profile.maxOpenPositions}) reached.")
            }

            val maxDailyLossAmount = profile.paperInitialCapital * (profile.maxDailyLossPct / 100.0)
            if (dailyRealizedLossInAccountCurrency <= -maxDailyLossAmount) {
                reasons.add(
                    "Daily loss limit (${profile.maxDailyLossPct}%) breached. Trading halted until next session."
                )
            }

            val estimatedFees = notionalInAccountCurrency * 0.0005
            if (notionalInAccountCurrency + estimatedFees > profile.paperAvailableBalance) {
                reasons.add(
                    "Insufficient available balance (${"%.2f".format(profile.paperAvailableBalance)} ${profile.baseCurrency}) for order notional ${"%.2f".format(notionalInAccountCurrency)}."
                )
            }

            val totalEquity = profile.paperAvailableBalance + openPositions
                .filter { it.status == "OPEN" }
                .sumOf { it.quantity * it.avgEntryPrice }
            val maxSingleExposure = totalEquity * 0.45
            if (totalEquity > 0.0 && notionalInAccountCurrency > maxSingleExposure) {
                reasons.add("Concentration limit exceeded: single position exceeds 45% of portfolio equity.")
            }

            if (stopLossPrice != null && stopLossPrice > 0.0 && price > 0.0) {
                val riskPerUnit = abs(price - stopLossPrice) * instrument.contractMultiplier * rate
                val totalRiskAmount = riskPerUnit * requestedQuantity
                val maxTradeRisk = totalEquity * (profile.riskPerTradePct / 100.0) * 2.5
                if (totalEquity > 0.0 && totalRiskAmount > maxTradeRisk) {
                    reasons.add(
                        "Trade stop-loss risk (${"%.2f".format(totalRiskAmount)}) exceeds risk ceiling (${"%.2f".format(maxTradeRisk)})."
                    )
                }
            }
        }

        if (reasons.isNotEmpty()) {
            return RiskEvaluationResult.Rejected(reasons)
        }

        val equityBase = maxOf(profile.paperAvailableBalance, profile.paperInitialCapital)
        val riskBudget = equityBase * (profile.riskPerTradePct / 100.0)
        val slDistance = if (stopLossPrice != null && stopLossPrice > 0.0 && price > 0.0) {
            abs(price - stopLossPrice)
        } else {
            price * 0.015
        }
        val recommendedQty = if (slDistance > 0.0 && rate > 0.0) {
            riskBudget / (slDistance * instrument.contractMultiplier * rate)
        } else {
            requestedQuantity
        }
        val exposurePct = if (equityBase > 0.0) (notionalInAccountCurrency / equityBase) * 100.0 else 0.0

        return RiskEvaluationResult.Approved(
            recommendedQuantity = recommendedQty,
            riskAmountInAccountCurrency = riskBudget,
            estimatedCostInAccountCurrency = notionalInAccountCurrency * 0.0005,
            exposureAfterTradePct = exposurePct
        )
    }

    fun calculateRiskReward(entry: Double, stopLoss: Double, target: Double): Double {
        val risk = abs(entry - stopLoss)
        if (risk <= 0.0) return 0.0
        val reward = abs(target - entry)
        return reward / risk
    }

    fun applySlippageAndSpread(
        basePrice: Double,
        side: String,
        slippagePct: Double = 0.05,
        spreadPct: Double = 0.02
    ): Double {
        if (basePrice <= 0.0) return basePrice
        val totalImpact = (slippagePct.coerceAtLeast(0.0) + spreadPct.coerceAtLeast(0.0)) / 100.0
        return if (side.equals("BUY", ignoreCase = true)) {
            basePrice * (1.0 + totalImpact)
        } else {
            (basePrice * (1.0 - totalImpact)).coerceAtLeast(0.000001)
        }
    }
}
