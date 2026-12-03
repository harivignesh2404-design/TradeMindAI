package com.example.core.model

enum class MarketCategory(val label: String, val shortLabel: String) {
    ALL("All Markets", "ALL"),
    STOCKS("Stocks", "STOCKS"),
    CRYPTO("Cryptocurrency", "CRYPTO"),
    FOREX("Forex", "FOREX"),
    COMMODITIES("Commodities", "COMMODITIES")
}

enum class Timeframe(
    val code: String,
    val label: String,
    val intervalMillis: Long,
    val binanceInterval: String
) {
    M1("1m", "1m", 60_000L, "1m"),
    M5("5m", "5m", 300_000L, "5m"),
    M15("15m", "15m", 900_000L, "15m"),
    M30("30m", "30m", 1_800_000L, "30m"),
    H1("1h", "1h", 3_600_000L, "1h"),
    H4("4h", "4h", 14_400_000L, "4h"),
    D1("1d", "1D", 86_400_000L, "1d"),
    W1("1w", "1W", 604_800_000L, "1w"),
    MO1("1M", "1M", 2_592_000_000L, "1M");

    companion object {
        fun fromCode(code: String): Timeframe =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: H1
    }
}

enum class DataFeedSource(val label: String, val isLive: Boolean) {
    LIVE_PUBLIC_API("LIVE API", true),
    DEMO_SYNTHETIC("DEMO FEED", false),
    CACHED_FALLBACK("CACHED", false)
}

enum class MarketSessionStatus(val label: String) {
    OPEN("Market Open"),
    PRE_MARKET("Pre-Market"),
    CLOSED("Market Closed"),
    CONTINUOUS_24_7("24/7 Continuous")
}

data class ExchangeMetadata(
    val exchangeCode: String,
    val name: String,
    val timezoneId: String,
    val tradingHoursSummary: String,
    val supportsShortSelling: Boolean,
    val supportedOrderTypes: List<String>,
    val feeBps: Double,
    val regulatoryNotes: String
)

data class MarketInstrument(
    val symbol: String,
    val displayName: String,
    val market: MarketCategory,
    val exchange: String,
    val currency: String,
    val providerName: String,
    val feedSource: DataFeedSource,
    val referencePrice: Double,
    val contractMultiplier: Double = 1.0,
    val tickSize: Double = 0.01,
    val marketCapLabel: String = "N/A",
    val supportedTimeframes: List<Timeframe> = Timeframe.entries,
    val supportsShortSelling: Boolean = true,
    val isIndex: Boolean = false
)

data class Candle(
    val timestampUtcMillis: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
) {
    val isBullish: Boolean get() = close >= open
}

data class OrderBookLevel(
    val price: Double,
    val quantity: Double
)

data class OrderBookSnapshot(
    val symbol: String,
    val bids: List<OrderBookLevel>,
    val asks: List<OrderBookLevel>,
    val timestampUtcMillis: Long,
    val spreadPct: Double
)

data class MarketQuote(
    val symbol: String,
    val market: MarketCategory,
    val exchange: String,
    val currency: String,
    val currentPrice: Double,
    val previousClose: Double,
    val changePercent: Double,
    val dailyHigh: Double,
    val dailyLow: Double,
    val volume: Double,
    val marketCapLabel: String,
    val annualizedVolatilityPct: Double,
    val timestampUtcMillis: Long,
    val feedSource: DataFeedSource,
    val providerName: String,
    val sessionStatus: MarketSessionStatus,
    val isStale: Boolean = false,
    val spreadBps: Double = 2.0
)

data class ProviderHealth(
    val providerName: String,
    val marketScope: String,
    val status: String,
    val latencyMs: Long,
    val isLiveConfigured: Boolean,
    val lastCheckedUtcMillis: Long,
    val notes: String
)
