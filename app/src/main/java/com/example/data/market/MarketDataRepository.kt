package com.example.data.market

import com.example.core.model.Candle
import com.example.core.model.DataFeedSource
import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.OrderBookSnapshot
import com.example.core.model.ProviderHealth
import com.example.core.model.Timeframe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.ConcurrentHashMap

class MarketDataRepository(
    private val binanceAdapter: BinancePublicMarketAdapter = BinancePublicMarketAdapter(),
    private val frankfurterAdapter: FrankfurterFxAdapter = FrankfurterFxAdapter(),
    private val demoAdapter: DemoSyntheticMarketAdapter = DemoSyntheticMarketAdapter()
) {
    private val quoteCache = ConcurrentHashMap<String, MarketQuote>()
    private val candleCache = ConcurrentHashMap<String, Pair<Long, List<Candle>>>()
    @Volatile
    private var cachedUsdToInr: Double = 84.65

    suspend fun getUsdToInr(): Double {
        cachedUsdToInr = frankfurterAdapter.fetchUsdToInrRate()
        return cachedUsdToInr
    }

    fun getFxConversionRate(fromCurrency: String, toCurrency: String): Double {
        if (fromCurrency.equals(toCurrency, ignoreCase = true)) return 1.0
        return when {
            fromCurrency == "USD" && toCurrency == "INR" -> cachedUsdToInr
            fromCurrency == "INR" && toCurrency == "USD" -> 1.0 / cachedUsdToInr
            fromCurrency == "USD" && toCurrency == "EUR" -> 0.94
            fromCurrency == "EUR" && toCurrency == "USD" -> 1.06
            fromCurrency == "USD" && toCurrency == "GBP" -> 0.79
            fromCurrency == "GBP" && toCurrency == "USD" -> 1.27
            else -> 1.0
        }
    }

    suspend fun fetchAllQuotes(): List<MarketQuote> = coroutineScope {
        MarketCatalog.instruments.map { instrument ->
            async { fetchQuote(instrument) }
        }.awaitAll()
    }

    suspend fun fetchQuote(instrument: MarketInstrument): MarketQuote {
        val liveQuote = when (instrument.feedSource) {
            DataFeedSource.LIVE_PUBLIC_API -> {
                if (instrument.exchange == "Binance") {
                    binanceAdapter.fetchQuote(instrument)
                } else {
                    frankfurterAdapter.fetchQuote(instrument)
                }
            }
            else -> null
        }

        if (liveQuote != null) {
            quoteCache[instrument.symbol] = liveQuote
            return liveQuote
        }

        val cached = quoteCache[instrument.symbol]
        if (cached != null && (System.currentTimeMillis() - cached.timestampUtcMillis) < 300_000L) {
            return cached.copy(feedSource = DataFeedSource.CACHED_FALLBACK)
        }

        val demo = demoAdapter.fetchQuote(instrument)
        val labeled = if (instrument.feedSource == DataFeedSource.LIVE_PUBLIC_API) {
            demo.copy(
                feedSource = DataFeedSource.DEMO_SYNTHETIC,
                providerName = "${instrument.providerName} (Offline Demo Fallback)"
            )
        } else {
            demo
        }
        quoteCache[instrument.symbol] = labeled
        return labeled
    }

    suspend fun fetchCandles(
        instrument: MarketInstrument,
        timeframe: Timeframe,
        limit: Int = 120
    ): Pair<List<Candle>, DataFeedSource> {
        val key = "${instrument.symbol}_${timeframe.code}"
        val now = System.currentTimeMillis()
        val cached = candleCache[key]
        if (cached != null && (now - cached.first) < 15_000L) {
            return cached.second to instrument.feedSource
        }

        if (instrument.feedSource == DataFeedSource.LIVE_PUBLIC_API && instrument.exchange == "Binance") {
            val live = binanceAdapter.fetchCandles(instrument, timeframe, limit)
            if (live.size >= 30) {
                candleCache[key] = now to live
                return live to DataFeedSource.LIVE_PUBLIC_API
            }
        }

        val demo = demoAdapter.fetchCandles(instrument, timeframe, limit)
        candleCache[key] = now to demo
        return demo to DataFeedSource.DEMO_SYNTHETIC
    }

    suspend fun fetchOrderBook(instrument: MarketInstrument): OrderBookSnapshot? {
        if (instrument.feedSource == DataFeedSource.LIVE_PUBLIC_API && instrument.exchange == "Binance") {
            binanceAdapter.fetchOrderBook(instrument)?.let { return it }
        }
        return demoAdapter.fetchOrderBook(instrument)
    }

    suspend fun checkAllProviderHealth(): List<ProviderHealth> = coroutineScope {
        listOf(
            async { binanceAdapter.checkHealth() },
            async { frankfurterAdapter.checkHealth() },
            async { demoAdapter.checkHealth() },
            async {
                ProviderHealth(
                    providerName = "Zerodha Kite / Upstox / Dhan / Angel One",
                    marketScope = "Indian Equities (NSE / BSE)",
                    status = "CREDENTIALS NOT SET",
                    latencyMs = -1,
                    isLiveConfigured = false,
                    lastCheckedUtcMillis = System.currentTimeMillis(),
                    notes = "Configure broker OAuth/API secrets to enable live NSE/BSE feed."
                )
            },
            async {
                ProviderHealth(
                    providerName = "Polygon / Twelve Data / OANDA",
                    marketScope = "US Equities, Forex & Commodities",
                    status = "CREDENTIALS NOT SET",
                    latencyMs = -1,
                    isLiveConfigured = false,
                    lastCheckedUtcMillis = System.currentTimeMillis(),
                    notes = "Using clearly labeled demo feed until provider key is configured."
                )
            }
        ).awaitAll()
    }
}
