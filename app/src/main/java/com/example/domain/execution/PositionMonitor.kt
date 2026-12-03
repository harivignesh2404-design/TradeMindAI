package com.example.domain.execution

import com.example.core.model.MarketQuote
import com.example.core.model.PaperOrder
import com.example.core.model.PaperPosition
import com.example.core.model.RiskEvaluationResult
import com.example.core.model.UserProfile
import com.example.data.firestore.TradeMindFirestoreRepository
import com.example.data.market.MarketCatalog
import com.example.data.market.MarketDataRepository
import com.example.domain.risk.RiskManagementEngine
import java.util.UUID

enum class ExitTriggerReason {
    STOP_LOSS,
    TAKE_PROFIT
}

data class StopTargetHit(
    val position: PaperPosition,
    val reason: ExitTriggerReason,
    val triggerPrice: Double,
    val executionPrice: Double
)

data class PendingOrderFill(
    val order: PaperOrder,
    val fillPrice: Double,
    val fillReason: String
)

class PositionMonitor(
    private val firestoreRepo: TradeMindFirestoreRepository,
    private val marketRepo: MarketDataRepository
) {
    companion object {
        fun evaluatePositionExit(position: PaperPosition, quote: MarketQuote?): StopTargetHit? {
            if (quote == null || position.status != "OPEN" || position.quantity <= 0.0) return null
            if (quote.currentPrice <= 0.0 || quote.isStale) return null

            val price = quote.currentPrice
            val isShort = position.side.equals("SHORT", ignoreCase = true)
            val sl = position.stopLoss
            val tp = position.takeProfit

            return if (!isShort) {
                when {
                    sl != null && sl > 0.0 && price <= sl ->
                        StopTargetHit(position, ExitTriggerReason.STOP_LOSS, sl, price)
                    tp != null && tp > 0.0 && price >= tp ->
                        StopTargetHit(position, ExitTriggerReason.TAKE_PROFIT, tp, price)
                    else -> null
                }
            } else {
                when {
                    sl != null && sl > 0.0 && price >= sl ->
                        StopTargetHit(position, ExitTriggerReason.STOP_LOSS, sl, price)
                    tp != null && tp > 0.0 && price <= tp ->
                        StopTargetHit(position, ExitTriggerReason.TAKE_PROFIT, tp, price)
                    else -> null
                }
            }
        }

        fun evaluatePendingOrderFill(order: PaperOrder, quote: MarketQuote?): PendingOrderFill? {
            if (quote == null || order.status != "PENDING" || order.quantity <= 0.0) return null
            if (quote.currentPrice <= 0.0 || quote.isStale) return null

            val price = quote.currentPrice
            val isBuy = order.side.equals("BUY", ignoreCase = true)

            return when (order.orderType.uppercase()) {
                "LIMIT" -> {
                    val limit = order.limitPrice ?: return null
                    if (limit <= 0.0) return null
                    if (isBuy && price <= limit) {
                        PendingOrderFill(order, price, "BUY LIMIT filled <= ${"%.2f".format(limit)}")
                    } else if (!isBuy && price >= limit) {
                        PendingOrderFill(order, price, "SELL LIMIT filled >= ${"%.2f".format(limit)}")
                    } else null
                }
                "STOP" -> {
                    val stop = order.stopPrice ?: return null
                    if (stop <= 0.0) return null
                    if (isBuy && price >= stop) {
                        PendingOrderFill(order, price, "BUY STOP triggered >= ${"%.2f".format(stop)}")
                    } else if (!isBuy && price <= stop) {
                        PendingOrderFill(order, price, "SELL STOP triggered <= ${"%.2f".format(stop)}")
                    } else null
                }
                else -> null
            }
        }
    }

    suspend fun checkStops(uid: String, quotes: Map<String, MarketQuote>): Int {
        val profile = firestoreRepo.getUserProfileOnce(uid) ?: return 0
        val openPositions = firestoreRepo.getOpenPositionsOnce(uid)
        if (openPositions.isEmpty()) return 0

        var closedCount = 0
        for (pos in openPositions) {
            val inst = MarketCatalog.findInstrument(pos.symbol)
            val quote = quotes[pos.symbol] ?: marketRepo.fetchQuote(inst)
            val hit = evaluatePositionExit(pos, quote) ?: continue

            val closeSide = if (pos.side.equals("SHORT", ignoreCase = true)) "BUY" else "SELL"
            val fx = marketRepo.getFxConversionRate(inst.currency, profile.baseCurrency)
            val riskEval = RiskManagementEngine.evaluateOrder(
                profile = profile,
                instrument = inst,
                quote = quote,
                side = closeSide,
                requestedQuantity = pos.quantity,
                stopLossPrice = null,
                openPositions = openPositions,
                dailyRealizedLossInAccountCurrency = profile.paperRealizedPnl,
                fxRateToAccountCurrency = fx
            )

            when (riskEval) {
                is RiskEvaluationResult.Rejected -> {
                    firestoreRepo.appendAuditLog(
                        uid,
                        "RISK_ORDER_BLOCKED",
                        "RISK",
                        "Blocked ${hit.reason.name} exit on ${pos.symbol}: ${riskEval.reasons.joinToString(" | ")}",
                        "WARNING"
                    )
                }
                is RiskEvaluationResult.Approved -> {
                    val closeOrder = PaperOrder(
                        clientOrderId = "trig_${hit.reason.name.lowercase()}_${UUID.randomUUID().toString().take(10)}",
                        symbol = inst.symbol,
                        market = inst.market.name,
                        exchange = inst.exchange,
                        side = closeSide,
                        orderType = "MARKET",
                        quantity = pos.quantity,
                        executedPrice = hit.executionPrice,
                        tradingCost = riskEval.estimatedCostInAccountCurrency,
                        status = "FILLED",
                        strategyId = pos.strategyId,
                        currency = inst.currency,
                        notes = "${hit.reason.name} triggered at ${"%.2f".format(hit.triggerPrice)}"
                    )
                    val res = firestoreRepo.executePaperOrderTransaction(
                        uid = uid,
                        order = closeOrder,
                        fxRateToAccountCurrency = fx,
                        stopLoss = null,
                        takeProfit = null,
                        auditEventType = hit.reason.name,
                        auditCategory = "RISK"
                    )
                    if (res.isSuccess) closedCount++
                }
            }
        }
        return closedCount
    }

    suspend fun checkPendingOrders(uid: String, quotes: Map<String, MarketQuote>): Int {
        val profile = firestoreRepo.getUserProfileOnce(uid) ?: return 0
        val pendingOrders = firestoreRepo.getPendingOrdersOnce(uid)
        if (pendingOrders.isEmpty()) return 0

        val openPositions = firestoreRepo.getOpenPositionsOnce(uid)
        var filledCount = 0

        for (pending in pendingOrders) {
            val inst = MarketCatalog.findInstrument(pending.symbol)
            val quote = quotes[pending.symbol] ?: marketRepo.fetchQuote(inst)
            val fill = evaluatePendingOrderFill(pending, quote) ?: continue

            val fx = marketRepo.getFxConversionRate(inst.currency, profile.baseCurrency)
            val riskEval = RiskManagementEngine.evaluateOrder(
                profile = profile,
                instrument = inst,
                quote = quote,
                side = pending.side,
                requestedQuantity = pending.quantity,
                stopLossPrice = null,
                openPositions = openPositions,
                dailyRealizedLossInAccountCurrency = profile.paperRealizedPnl,
                fxRateToAccountCurrency = fx
            )

            when (riskEval) {
                is RiskEvaluationResult.Rejected -> {
                    firestoreRepo.appendAuditLog(
                        uid,
                        "RISK_ORDER_BLOCKED",
                        "RISK",
                        "Blocked pending ${pending.orderType} fill on ${pending.symbol}: ${riskEval.reasons.joinToString(" | ")}",
                        "WARNING"
                    )
                }
                is RiskEvaluationResult.Approved -> {
                    val res = firestoreRepo.fillPendingPaperOrderTransaction(
                        uid = uid,
                        pendingOrder = pending,
                        fillPrice = fill.fillPrice,
                        fxRateToAccountCurrency = fx,
                        fillReason = fill.fillReason
                    )
                    if (res.isSuccess) filledCount++
                }
            }
        }
        return filledCount
    }

    suspend fun checkStopsAndPendingFills(uid: String, quotes: Map<String, MarketQuote>): Pair<Int, Int> {
        val stopsClosed = checkStops(uid, quotes)
        val pendingFilled = checkPendingOrders(uid, quotes)
        return stopsClosed to pendingFilled
    }
}
