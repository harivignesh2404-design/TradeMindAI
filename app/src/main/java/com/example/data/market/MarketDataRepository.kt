package com.example.data.market

import com.example.core.model.Candle
import com.example.core.model.DataFeedSource
import com.example.core.model.MarketCategory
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
    private val yahooAdapter: YahooFinanceAdapter = YahooFinanceAdapter(),
    private val frankfurterAdapter: FrankfurterFxAdapter = FrankfurterFxAdapter(),
    private val demoAdapter: DemoSyntheticMarketAdapter = DemoSyntheticMarketAdapter()
) {
    private val quoteCache = ConcurrentHashMap<String, MarketQuote>()
    private val candleCache = ConcurrentHashMap<String, Triple<Long, List<Candle>, DataFeedSource>>()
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
                if (instrument.market == MarketCategory.CRYPTO || instrument.exchange == "Binance") {
                    binanceAdapter.fetchQuote(instrument)
                } else {
                    yahooAdapter.fetchQuote(instrument)
                        ?: if (instrument.market == MarketCategory.FOREX) {
                            frankfurterAdapter.fetchQuote(instrument)
                        } else null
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
            return cached.copy(
                feedSource = DataFeedSource.CACHED_FALLBACK,
                providerName = "${cached.providerName} (Cached)"
            )
        }

        val demo = demoAdapter.fetchQuote(instrument)
        val labeled = demo.copy(
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            providerName = "${instrument.providerName} (Offline Demo Fallback)"
        )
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
            return cached.second to cached.third
        }

        if (instrument.feedSource == DataFeedSource.LIVE_PUBLIC_API) {
            val live = if (instrument.market == MarketCategory.CRYPTO || instrument.exchange == "Binance") {
                binanceAdapter.fetchCandles(instrument, timeframe, limit)
            } else {
                yahooAdapter.fetchCandles(instrument, timeframe, limit)
            }
            if (live.size >= 30) {
                candleCache[key] = Triple(now, live, DataFeedSource.LIVE_PUBLIC_API)
                return live to DataFeedSource.LIVE_PUBLIC_API
            }
        }

        val demo = demoAdapter.fetchCandles(instrument, timeframe, limit)
        candleCache[key] = Triple(now, demo, DataFeedSource.DEMO_SYNTHETIC)
        return demo to DataFeedSource.DEMO_SYNTHETIC
    }

    suspend fun fetchOrderBook(instrument: MarketInstrument): OrderBookSnapshot? {
        if (instrument.feedSource == DataFeedSource.LIVE_PUBLIC_API &&
            (instrument.market == MarketCategory.CRYPTO || instrument.exchange == "Binance")
        ) {
            binanceAdapter.fetchOrderBook(instrument)?.let { return it }
        }
        return demoAdapter.fetchOrderBook(instrument)
    }

    suspend fun checkAllProviderHealth(): List<ProviderHealth> = coroutineScope {
        listOf(
            async { yahooAdapter.checkHealth() },
            async { binanceAdapter.checkHealth() },
            async { frankfurterAdapter.checkHealth() },
            async { demoAdapter.checkHealth() },
            async {
                ProviderHealth(
                    providerName = "Zerodha Kite / Upstox / Dhan / Angel One",
                    marketScope = "Indian Equities (NSE / BSE) Execution",
                    status = "SANDBOX ONLY",
                    latencyMs = -1,
                    isLiveConfigured = false,
                    lastCheckedUtcMillis = System.currentTimeMillis(),
                    notes = "Quotes via Yahoo Finance; configure broker credentials in Broker Connections for sandbox testing."
                )
            }
        ).awaitAll()
    }
}
