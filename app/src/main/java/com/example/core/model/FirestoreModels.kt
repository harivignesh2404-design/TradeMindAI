package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Trader",
    val email: String = "",
    val baseCurrency: String = "INR",
    val paperInitialCapital: Double = 100_000.0,
    val paperAvailableBalance: Double = 100_000.0,
    val paperRealizedPnl: Double = 0.0,
    val automatedMode: String = "MANUAL",
    val killSwitchActive: Boolean = false,
    val riskPerTradePct: Double = 1.0,
    val maxDailyLossPct: Double = 3.0,
    val maxOpenPositions: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(80).ifBlank { "Trader" },
        "email" to email.take(120),
        "baseCurrency" to baseCurrency,
        "paperInitialCapital" to paperInitialCapital,
        "paperAvailableBalance" to paperAvailableBalance,
        "paperRealizedPnl" to paperRealizedPnl,
        "automatedMode" to automatedMode,
        "killSwitchActive" to killSwitchActive,
        "riskPerTradePct" to riskPerTradePct,
        "maxDailyLossPct" to maxDailyLossPct,
        "maxOpenPositions" to maxOpenPositions,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val market: String = "STOCKS",
    val exchange: String = "NSE",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("symbol", symbol.take(32))
        put("market", market.take(32))
        put("exchange", exchange.take(32))
        if (notes.isNotBlank()) put("notes", notes.take(300))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TradingStrategy(
    @DocumentId val id: String = "",
    val name: String = "",
    val market: String = "STOCKS",
    val instrumentSymbol: String = "",
    val timeframe: String = "15m",
    val indicatorType: String = "EMA_CROSS",
    val primaryPeriod: Long = 9L,
    val secondaryPeriod: Long = 21L,
    val entryRuleSummary: String = "",
    val exitRuleSummary: String = "",
    val stopLossPct: Double = 1.5,
    val takeProfitPct: Double = 3.0,
    val trailingStopPct: Double = 0.8,
    val positionSizePct: Double = 5.0,
    val maxOpenPositions: Long = 5L,
    val maxDailyLossPct: Double = 3.0,
    val active: Boolean = true,
    val paperAutoEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.take(80),
        "market" to market.take(32),
        "instrumentSymbol" to instrumentSymbol.take(32),
        "timeframe" to timeframe.take(16),
        "indicatorType" to indicatorType.take(40),
        "primaryPeriod" to primaryPeriod.coerceIn(2L, 300L),
        "secondaryPeriod" to secondaryPeriod.coerceIn(2L, 300L),
        "entryRuleSummary" to entryRuleSummary.take(300),
        "exitRuleSummary" to exitRuleSummary.take(300),
        "stopLossPct" to stopLossPct.coerceIn(0.1, 50.0),
        "takeProfitPct" to takeProfitPct.coerceIn(0.1, 200.0),
        "trailingStopPct" to trailingStopPct.coerceIn(0.0, 50.0),
        "positionSizePct" to positionSizePct.coerceIn(0.1, 25.0),
        "maxOpenPositions" to maxOpenPositions.coerceIn(1L, 20L),
        "maxDailyLossPct" to maxDailyLossPct.coerceIn(0.5, 15.0),
        "active" to active,
        "paperAutoEnabled" to paperAutoEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PaperOrder(
    @DocumentId val id: String = "",
    val clientOrderId: String = "",
    val symbol: String = "",
    val market: String = "",
    val exchange: String = "",
    val side: String = "BUY",
    val orderType: String = "MARKET",
    val quantity: Double = 0.0,
    val limitPrice: Double? = null,
    val stopPrice: Double? = null,
    val executedPrice: Double = 0.0,
    val tradingCost: Double = 0.0,
    val status: String = "FILLED",
    val strategyId: String? = null,
    val currency: String = "INR",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("clientOrderId", clientOrderId.take(64))
        put("symbol", symbol.take(32))
        put("market", market.take(32))
        put("exchange", exchange.take(32))
        put("side", side)
        put("orderType", orderType)
        put("quantity", quantity)
        if (limitPrice != null && limitPrice >= 0.0) put("limitPrice", limitPrice)
        if (stopPrice != null && stopPrice >= 0.0) put("stopPrice", stopPrice)
        put("executedPrice", executedPrice)
        put("tradingCost", tradingCost)
        put("status", status)
        if (!strategyId.isNullOrBlank()) put("strategyId", strategyId.take(64))
        put("currency", currency.take(8))
        if (!notes.isNullOrBlank()) put("notes", notes.take(300))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class PaperPosition(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val market: String = "",
    val exchange: String = "",
    val side: String = "LONG",
    val quantity: Double = 0.0,
    val avgEntryPrice: Double = 0.0,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val realizedPnl: Double = 0.0,
    val currency: String = "INR",
    val status: String = "OPEN",
    val strategyId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("symbol", symbol.take(32))
        put("market", market.take(32))
        put("exchange", exchange.take(32))
        put("side", side)
        put("quantity", quantity)
        put("avgEntryPrice", avgEntryPrice)
        if (stopLoss != null && stopLoss >= 0.0) put("stopLoss", stopLoss)
        if (takeProfit != null && takeProfit >= 0.0) put("takeProfit", takeProfit)
        put("realizedPnl", realizedPnl)
        put("currency", currency.take(8))
        put("status", status)
        if (!strategyId.isNullOrBlank()) put("strategyId", strategyId.take(64))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class BacktestRun(
    @DocumentId val id: String = "",
    val strategyName: String = "",
    val symbol: String = "",
    val market: String = "",
    val timeframe: String = "",
    val initialCapital: Double = 100_000.0,
    val netProfit: Double = 0.0,
    val netReturnPct: Double = 0.0,
    val winRatePct: Double = 0.0,
    val maxDrawdownPct: Double = 0.0,
    val sharpeRatio: Double = 0.0,
    val sortinoRatio: Double = 0.0,
    val profitFactor: Double = 0.0,
    val totalTrades: Long = 0L,
    val expectancy: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "strategyName" to strategyName.take(80),
        "symbol" to symbol.take(32),
        "market" to market.take(32),
        "timeframe" to timeframe.take(16),
        "initialCapital" to initialCapital,
        "netProfit" to netProfit,
        "netReturnPct" to netReturnPct,
        "winRatePct" to winRatePct.coerceIn(0.0, 100.0),
        "maxDrawdownPct" to maxDrawdownPct.coerceIn(0.0, 100.0),
        "sharpeRatio" to sharpeRatio,
        "sortinoRatio" to sortinoRatio,
        "profitFactor" to profitFactor,
        "totalTrades" to totalTrades.coerceAtLeast(0L),
        "expectancy" to expectancy,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SavedAiAnalysis(
    @DocumentId val id: String = "",
    val instrument: String = "",
    val market: String = "",
    val timeframe: String = "",
    val dataTimestamp: String = "",
    val marketTrend: String = "",
    val sentiment: String = "",
    val potentialSetup: String = "",
    val explanation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "instrument" to instrument.take(32),
        "market" to market.take(32),
        "timeframe" to timeframe.take(16),
        "dataTimestamp" to dataTimestamp.take(64),
        "marketTrend" to marketTrend.take(64),
        "sentiment" to sentiment.take(64),
        "potentialSetup" to potentialSetup.take(400),
        "explanation" to explanation.take(4000),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PriceAlert(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val market: String = "",
    val conditionType: String = "PRICE_ABOVE",
    val thresholdValue: Double = 0.0,
    val active: Boolean = true,
    val triggered: Boolean = false,
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "symbol" to symbol.take(32),
        "market" to market.take(32),
        "conditionType" to conditionType.take(40),
        "thresholdValue" to thresholdValue,
        "active" to active,
        "triggered" to triggered,
        "message" to message.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class BrokerConnection(
    @DocumentId val id: String = "",
    val brokerName: String = "",
    val marketScope: String = "",
    val environmentMode: String = "LIVE_DISABLED",
    val connected: Boolean = false,
    val liveTradingOptIn: Boolean = false,
    val complianceVerified: Boolean = false,
    val apiKeyLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "brokerName" to brokerName.take(64),
        "marketScope" to marketScope.take(64),
        "environmentMode" to environmentMode,
        "connected" to connected,
        "liveTradingOptIn" to liveTradingOptIn,
        "complianceVerified" to complianceVerified,
        "apiKeyLabel" to apiKeyLabel.take(80),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val eventType: String = "",
    val category: String = "",
    val message: String = "",
    val severity: String = "INFO",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "eventType" to eventType.take(64),
        "category" to category.take(40),
        "message" to message.take(500),
        "severity" to severity,
        "createdAt" to FieldValue.serverTimestamp()
    )
}
