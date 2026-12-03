package com.example.data.market

import com.example.core.model.DataFeedSource
import com.example.core.model.ExchangeMetadata
import com.example.core.model.MarketCategory
import com.example.core.model.MarketInstrument
import com.example.core.model.Timeframe

object MarketCatalog {

    val exchanges: Map<String, ExchangeMetadata> = mapOf(
        "NSE" to ExchangeMetadata(
            exchangeCode = "NSE",
            name = "National Stock Exchange of India",
            timezoneId = "Asia/Kolkata",
            tradingHoursSummary = "09:15 - 15:30 IST (Mon-Fri)",
            supportsShortSelling = false,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 5.0,
            regulatoryNotes = "SEBI algorithmic execution & static IP rules apply for live brokerage."
        ),
        "BSE" to ExchangeMetadata(
            exchangeCode = "BSE",
            name = "Bombay Stock Exchange",
            timezoneId = "Asia/Kolkata",
            tradingHoursSummary = "09:15 - 15:30 IST (Mon-Fri)",
            supportsShortSelling = false,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 5.0,
            regulatoryNotes = "SEBI regulated equity cash & derivatives venue."
        ),
        "NASDAQ" to ExchangeMetadata(
            exchangeCode = "NASDAQ",
            name = "NASDAQ Global Select",
            timezoneId = "America/New_York",
            tradingHoursSummary = "09:30 - 16:00 EST (Mon-Fri)",
            supportsShortSelling = true,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 2.0,
            regulatoryNotes = "SEC / FINRA Pattern Day Trader & Reg-T margin checks."
        ),
        "NYSE" to ExchangeMetadata(
            exchangeCode = "NYSE",
            name = "New York Stock Exchange",
            timezoneId = "America/New_York",
            tradingHoursSummary = "09:30 - 16:00 EST (Mon-Fri)",
            supportsShortSelling = true,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 2.0,
            regulatoryNotes = "SEC / FINRA equity rules."
        ),
        "Binance" to ExchangeMetadata(
            exchangeCode = "Binance",
            name = "Binance Spot Public Feed",
            timezoneId = "UTC",
            tradingHoursSummary = "24/7 Continuous UTC",
            supportsShortSelling = false,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 10.0,
            regulatoryNotes = "Spot only; derivatives restricted by jurisdiction."
        ),
        "FX" to ExchangeMetadata(
            exchangeCode = "FX",
            name = "Global Interbank FX (ECB / OANDA Spec)",
            timezoneId = "UTC",
            tradingHoursSummary = "Sun 22:00 - Fri 22:00 UTC",
            supportsShortSelling = true,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 1.5,
            regulatoryNotes = "OTC Spot FX; leverage capped per jurisdiction."
        ),
        "COMEX" to ExchangeMetadata(
            exchangeCode = "COMEX",
            name = "Commodities Spot / Futures Benchmark",
            timezoneId = "America/New_York",
            tradingHoursSummary = "Sun 18:00 - Fri 17:00 EST",
            supportsShortSelling = true,
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            feeBps = 4.0,
            regulatoryNotes = "CFTC / MCX commodity contract specifications."
        )
    )

    val instruments: List<MarketInstrument> = listOf(
        // Indian Stocks (NSE / BSE)
        MarketInstrument(
            symbol = "NIFTY50",
            displayName = "NIFTY 50 Index",
            market = MarketCategory.STOCKS,
            exchange = "NSE",
            currency = "INR",
            providerName = "NSE Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 24350.0,
            tickSize = 0.05,
            marketCapLabel = "Index",
            supportsShortSelling = false,
            isIndex = true
        ),
        MarketInstrument(
            symbol = "RELIANCE",
            displayName = "Reliance Industries Ltd",
            market = MarketCategory.STOCKS,
            exchange = "NSE",
            currency = "INR",
            providerName = "NSE Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 1318.50,
            tickSize = 0.05,
            marketCapLabel = "₹17.8T",
            supportsShortSelling = false
        ),
        MarketInstrument(
            symbol = "TCS",
            displayName = "Tata Consultancy Services",
            market = MarketCategory.STOCKS,
            exchange = "NSE",
            currency = "INR",
            providerName = "NSE Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 4145.0,
            tickSize = 0.05,
            marketCapLabel = "₹15.0T",
            supportsShortSelling = false
        ),
        MarketInstrument(
            symbol = "HDFCBANK",
            displayName = "HDFC Bank Ltd",
            market = MarketCategory.STOCKS,
            exchange = "BSE",
            currency = "INR",
            providerName = "BSE Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 1762.40,
            tickSize = 0.05,
            marketCapLabel = "₹13.4T",
            supportsShortSelling = false
        ),
        // US Stocks (NASDAQ / NYSE)
        MarketInstrument(
            symbol = "NVDA",
            displayName = "NVIDIA Corporation",
            market = MarketCategory.STOCKS,
            exchange = "NASDAQ",
            currency = "USD",
            providerName = "US Equity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 142.80,
            tickSize = 0.01,
            marketCapLabel = "$3.49T",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "AAPL",
            displayName = "Apple Inc.",
            market = MarketCategory.STOCKS,
            exchange = "NASDAQ",
            currency = "USD",
            providerName = "US Equity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 234.60,
            tickSize = 0.01,
            marketCapLabel = "$3.56T",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "SPY",
            displayName = "SPDR S&P 500 ETF",
            market = MarketCategory.STOCKS,
            exchange = "NYSE",
            currency = "USD",
            providerName = "US Equity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 602.15,
            tickSize = 0.01,
            marketCapLabel = "$615B",
            supportsShortSelling = true,
            isIndex = true
        ),
        // Cryptocurrency (Live Binance Public Spot API)
        MarketInstrument(
            symbol = "BTCUSDT",
            displayName = "Bitcoin / Tether",
            market = MarketCategory.CRYPTO,
            exchange = "Binance",
            currency = "USD",
            providerName = "Binance Public API",
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            referencePrice = 96500.0,
            tickSize = 0.01,
            marketCapLabel = "$1.91T",
            supportsShortSelling = false
        ),
        MarketInstrument(
            symbol = "ETHUSDT",
            displayName = "Ethereum / Tether",
            market = MarketCategory.CRYPTO,
            exchange = "Binance",
            currency = "USD",
            providerName = "Binance Public API",
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            referencePrice = 3680.0,
            tickSize = 0.01,
            marketCapLabel = "$443B",
            supportsShortSelling = false
        ),
        MarketInstrument(
            symbol = "SOLUSDT",
            displayName = "Solana / Tether",
            market = MarketCategory.CRYPTO,
            exchange = "Binance",
            currency = "USD",
            providerName = "Binance Public API",
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            referencePrice = 228.50,
            tickSize = 0.01,
            marketCapLabel = "$108B",
            supportsShortSelling = false
        ),
        // Forex (Live Frankfurter ECB Reference + Intraday Feed)
        MarketInstrument(
            symbol = "EURUSD",
            displayName = "Euro / US Dollar",
            market = MarketCategory.FOREX,
            exchange = "FX",
            currency = "USD",
            providerName = "Frankfurter ECB FX",
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            referencePrice = 1.0585,
            tickSize = 0.0001,
            marketCapLabel = "Major FX",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "USDINR",
            displayName = "US Dollar / Indian Rupee",
            market = MarketCategory.FOREX,
            exchange = "FX",
            currency = "INR",
            providerName = "Frankfurter ECB FX",
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            referencePrice = 84.65,
            tickSize = 0.0025,
            marketCapLabel = "INR Pair",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "GBPUSD",
            displayName = "British Pound / US Dollar",
            market = MarketCategory.FOREX,
            exchange = "FX",
            currency = "USD",
            providerName = "Frankfurter ECB FX",
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            referencePrice = 1.2690,
            tickSize = 0.0001,
            marketCapLabel = "Major FX",
            supportsShortSelling = true
        ),
        // Commodities
        MarketInstrument(
            symbol = "XAUUSD",
            displayName = "Gold Spot (oz)",
            market = MarketCategory.COMMODITIES,
            exchange = "COMEX",
            currency = "USD",
            providerName = "Commodity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 2648.50,
            tickSize = 0.10,
            marketCapLabel = "Precious Metal",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "XAGUSD",
            displayName = "Silver Spot (oz)",
            market = MarketCategory.COMMODITIES,
            exchange = "COMEX",
            currency = "USD",
            providerName = "Commodity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 31.15,
            tickSize = 0.01,
            marketCapLabel = "Precious Metal",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "WTI",
            displayName = "WTI Crude Oil (bbl)",
            market = MarketCategory.COMMODITIES,
            exchange = "COMEX",
            currency = "USD",
            providerName = "Commodity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 69.85,
            tickSize = 0.01,
            marketCapLabel = "Energy",
            supportsShortSelling = true
        ),
        MarketInstrument(
            symbol = "NATGAS",
            displayName = "Henry Hub Natural Gas",
            market = MarketCategory.COMMODITIES,
            exchange = "COMEX",
            currency = "USD",
            providerName = "Commodity Demo Feed",
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            referencePrice = 3.12,
            tickSize = 0.005,
            marketCapLabel = "Energy",
            supportsShortSelling = true
        )
    )

    fun findInstrument(symbol: String): MarketInstrument =
        instruments.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) } ?: instruments.first()
}
