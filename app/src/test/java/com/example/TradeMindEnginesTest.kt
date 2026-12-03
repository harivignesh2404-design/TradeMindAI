package com.example

import com.example.core.model.BacktestConfig
import com.example.core.model.Candle
import com.example.core.model.DataFeedSource
import com.example.core.model.MarketCategory
import com.example.core.model.MarketQuote
import com.example.core.model.MarketSessionStatus
import com.example.core.model.PaperOrder
import com.example.core.model.PaperPosition
import com.example.core.model.RiskEvaluationResult
import com.example.core.model.SignalAction
import com.example.core.model.Timeframe
import com.example.core.model.UserProfile
import com.example.data.market.MarketCatalog
import com.example.data.market.YahooFinanceAdapter
import com.example.domain.backtest.BacktestingEngine
import com.example.domain.execution.ExitTriggerReason
import com.example.domain.execution.PositionMonitor
import com.example.domain.ml.MlPredictionEngine
import com.example.domain.risk.RiskManagementEngine
import com.example.domain.signals.SignalGeneratorEngine
import com.example.domain.ta.TechnicalAnalysisEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class TradeMindEnginesTest {

    private fun sampleCandles(count: Int, basePrice: Double = 100.0): List<Candle> {
        val start = 1_700_000_000_000L
        return (0 until count).map { i ->
            val trend = i * 0.45 + sin(i * 0.35) * 3.0
            val open = basePrice + trend
            val close = open + if (i % 3 == 0) -0.4 else 0.7
            val high = maxOf(open, close) + 1.2
            val low = minOf(open, close) - 1.1
            Candle(
                timestampUtcMillis = start + i * 3_600_000L,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 10_000.0 + i * 150.0
            )
        }
    }

    @Test
    fun `technical analysis handles empty and single bar gracefully`() {
        val emptySnap = TechnicalAnalysisEngine.analyze("BTCUSDT", Timeframe.H1, emptyList())
        assertEquals(0, emptySnap.candleCount)
        assertNull(emptySnap.sma20)
        assertNull(emptySnap.rsi14)

        val singleSnap = TechnicalAnalysisEngine.analyze("BTCUSDT", Timeframe.H1, sampleCandles(1))
        assertEquals(1, singleSnap.candleCount)
        assertNull(singleSnap.sma20)
        assertNull(singleSnap.macdLine)
    }

    @Test
    fun `technical analysis computes bounded RSI and valid Bollinger bands`() {
        val candles = sampleCandles(80)
        val snap = TechnicalAnalysisEngine.analyze("BTCUSDT", Timeframe.H1, candles)
        assertNotNull(snap.sma20)
        assertNotNull(snap.ema9)
        assertNotNull(snap.ema21)
        assertNotNull(snap.rsi14)
        assertTrue(snap.rsi14!! in 0.0..100.0)
        assertNotNull(snap.bollingerUpper)
        assertNotNull(snap.bollingerLower)
        assertTrue(snap.bollingerUpper!! > snap.bollingerLower!!)
        assertNotNull(snap.atr14)
        assertTrue(snap.atr14!! > 0.0)
    }

    @Test
    fun `risk engine rejects kill switch, stale feed, shorting on NSE cash, and max positions`() {
        val nseInst = MarketCatalog.findInstrument("RELIANCE")
        val freshQuote = MarketQuote(
            symbol = "RELIANCE",
            market = MarketCategory.STOCKS,
            exchange = "NSE",
            currency = "INR",
            currentPrice = 1300.0,
            previousClose = 1290.0,
            changePercent = 0.77,
            dailyHigh = 1310.0,
            dailyLow = 1285.0,
            volume = 500_000.0,
            marketCapLabel = "₹17.8T",
            annualizedVolatilityPct = 18.0,
            timestampUtcMillis = System.currentTimeMillis(),
            feedSource = DataFeedSource.DEMO_SYNTHETIC,
            providerName = "NSE Demo Feed",
            sessionStatus = MarketSessionStatus.OPEN,
            isStale = false
        )

        val killProfile = UserProfile(userId = "u1", killSwitchActive = true)
        val killRes = RiskManagementEngine.evaluateOrder(
            profile = killProfile,
            instrument = nseInst,
            quote = freshQuote,
            side = "BUY",
            requestedQuantity = 10.0,
            stopLossPrice = 1270.0,
            openPositions = emptyList(),
            dailyRealizedLossInAccountCurrency = 0.0,
            fxRateToAccountCurrency = 1.0
        )
        assertTrue(killRes is RiskEvaluationResult.Rejected)

        val baseProfile = UserProfile(userId = "u1", maxOpenPositions = 2, paperAvailableBalance = 100_000.0)
        val staleRes = RiskManagementEngine.evaluateOrder(
            profile = baseProfile,
            instrument = nseInst,
            quote = freshQuote.copy(isStale = true),
            side = "BUY",
            requestedQuantity = 10.0,
            stopLossPrice = 1270.0,
            openPositions = emptyList(),
            dailyRealizedLossInAccountCurrency = 0.0,
            fxRateToAccountCurrency = 1.0
        )
        assertTrue(staleRes is RiskEvaluationResult.Rejected)

        val shortNseRes = RiskManagementEngine.evaluateOrder(
            profile = baseProfile,
            instrument = nseInst,
            quote = freshQuote,
            side = "SELL",
            requestedQuantity = 10.0,
            stopLossPrice = 1330.0,
            openPositions = emptyList(),
            dailyRealizedLossInAccountCurrency = 0.0,
            fxRateToAccountCurrency = 1.0
        )
        assertTrue(shortNseRes is RiskEvaluationResult.Rejected)

        val maxPosRes = RiskManagementEngine.evaluateOrder(
            profile = baseProfile,
            instrument = nseInst,
            quote = freshQuote,
            side = "BUY",
            requestedQuantity = 5.0,
            stopLossPrice = 1280.0,
            openPositions = listOf(
                PaperPosition(id = "p1", symbol = "TCS", status = "OPEN"),
                PaperPosition(id = "p2", symbol = "HDFCBANK", status = "OPEN")
            ),
            dailyRealizedLossInAccountCurrency = 0.0,
            fxRateToAccountCurrency = 1.0
        )
        assertTrue(maxPosRes is RiskEvaluationResult.Rejected)

        val approved = RiskManagementEngine.evaluateOrder(
            profile = baseProfile,
            instrument = nseInst,
            quote = freshQuote,
            side = "BUY",
            requestedQuantity = 10.0,
            stopLossPrice = 1270.0,
            openPositions = emptyList(),
            dailyRealizedLossInAccountCurrency = 0.0,
            fxRateToAccountCurrency = 1.0
        )
        assertTrue(approved is RiskEvaluationResult.Approved)
    }

    @Test
    fun `backtesting engine handles insufficient bars and runs chronological simulation`() {
        val cfg = BacktestConfig(
            symbol = "BTCUSDT",
            market = MarketCategory.CRYPTO,
            strategyName = "EMA Test",
            indicatorType = "EMA_CROSS",
            primaryPeriod = 9,
            secondaryPeriod = 21,
            timeframe = Timeframe.H1,
            initialCapital = 100_000.0,
            positionSizePct = 15.0,
            stopLossPct = 2.0,
            takeProfitPct = 4.0,
            commissionBps = 5.0,
            spreadBps = 2.0,
            slippageBps = 3.0,
            fundingBpsPerBar = 0.0
        )
        val shortRun = BacktestingEngine.runBacktest(cfg, sampleCandles(15))
        assertEquals(0, shortRun.totalTrades)

        val fullRun = BacktestingEngine.runBacktest(cfg, sampleCandles(180))
        assertTrue(fullRun.equityCurve.size > 10)
        assertTrue(fullRun.maxDrawdownPct >= 0.0)
    }

    @Test
    fun `ml prediction and signal generator enforce insufficient and stale data gates`() {
        val candles = sampleCandles(100)
        val snap = TechnicalAnalysisEngine.analyze("BTCUSDT", Timeframe.H1, candles)
        val ml = MlPredictionEngine.predict("BTCUSDT", MarketCategory.CRYPTO, Timeframe.H1, candles, snap)
        val probSum = ml.bullishProbability + ml.bearishProbability + ml.neutralProbability
        assertTrue(probSum in 0.98..1.02)

        val insufficientMl = MlPredictionEngine.predict("BTCUSDT", MarketCategory.CRYPTO, Timeframe.H1, sampleCandles(10), snap)
        assertEquals("INSUFFICIENT_DATA", insufficientMl.marketRegime)

        val inst = MarketCatalog.findInstrument("BTCUSDT")
        val staleSignal = SignalGeneratorEngine.generateSignal(
            instrument = inst,
            quote = MarketQuote(
                symbol = "BTCUSDT",
                market = MarketCategory.CRYPTO,
                exchange = "Binance",
                currency = "USD",
                currentPrice = 95_000.0,
                previousClose = 94_000.0,
                changePercent = 1.0,
                dailyHigh = 95_500.0,
                dailyLow = 93_800.0,
                volume = 10_000.0,
                marketCapLabel = "$1.9T",
                annualizedVolatilityPct = 45.0,
                timestampUtcMillis = System.currentTimeMillis(),
                feedSource = DataFeedSource.LIVE_PUBLIC_API,
                providerName = "Binance Public API",
                sessionStatus = MarketSessionStatus.CONTINUOUS_24_7,
                isStale = true
            ),
            snapshot = snap,
            mlPrediction = ml
        )
        assertEquals(SignalAction.NO_TRADE, staleSignal.action)
    }

    private fun testQuote(symbol: String, price: Double, stale: Boolean = false): MarketQuote =
        MarketQuote(
            symbol = symbol,
            market = MarketCategory.STOCKS,
            exchange = "NASDAQ",
            currency = "USD",
            currentPrice = price,
            previousClose = price,
            changePercent = 0.0,
            dailyHigh = price * 1.01,
            dailyLow = price * 0.99,
            volume = 100_000.0,
            marketCapLabel = "$1T",
            annualizedVolatilityPct = 20.0,
            timestampUtcMillis = System.currentTimeMillis(),
            feedSource = DataFeedSource.LIVE_PUBLIC_API,
            providerName = "Yahoo Finance",
            sessionStatus = MarketSessionStatus.OPEN,
            isStale = stale
        )

    @Test
    fun `position monitor triggers stop-loss for long and short positions`() {
        val longPos = PaperPosition(
            id = "pos_1",
            symbol = "AAPL",
            side = "LONG",
            quantity = 10.0,
            avgEntryPrice = 220.0,
            stopLoss = 210.0,
            takeProfit = 240.0,
            status = "OPEN"
        )
        assertNull(PositionMonitor.evaluatePositionExit(longPos, testQuote("AAPL", 215.0)))
        assertNull(PositionMonitor.evaluatePositionExit(longPos, testQuote("AAPL", 205.0, stale = true)))

        val longSlHit = PositionMonitor.evaluatePositionExit(longPos, testQuote("AAPL", 209.5))
        assertNotNull(longSlHit)
        assertEquals(ExitTriggerReason.STOP_LOSS, longSlHit!!.reason)
        assertEquals(209.5, longSlHit.executionPrice, 0.0001)

        val shortPos = PaperPosition(
            id = "pos_2",
            symbol = "NVDA",
            side = "SHORT",
            quantity = 5.0,
            avgEntryPrice = 140.0,
            stopLoss = 148.0,
            takeProfit = 125.0,
            status = "OPEN"
        )
        assertNull(PositionMonitor.evaluatePositionExit(shortPos, testQuote("NVDA", 142.0)))
        val shortSlHit = PositionMonitor.evaluatePositionExit(shortPos, testQuote("NVDA", 148.0))
        assertNotNull(shortSlHit)
        assertEquals(ExitTriggerReason.STOP_LOSS, shortSlHit!!.reason)
        assertEquals(148.0, shortSlHit.executionPrice, 0.0001)
    }

    @Test
    fun `position monitor triggers take-profit for long and short positions`() {
        val longPos = PaperPosition(
            id = "pos_3",
            symbol = "AAPL",
            side = "LONG",
            quantity = 10.0,
            avgEntryPrice = 220.0,
            stopLoss = 210.0,
            takeProfit = 240.0,
            status = "OPEN"
        )
        val longTpHit = PositionMonitor.evaluatePositionExit(longPos, testQuote("AAPL", 241.0))
        assertNotNull(longTpHit)
        assertEquals(ExitTriggerReason.TAKE_PROFIT, longTpHit!!.reason)
        assertEquals(241.0, longTpHit.executionPrice, 0.0001)

        val shortPos = PaperPosition(
            id = "pos_4",
            symbol = "NVDA",
            side = "SHORT",
            quantity = 5.0,
            avgEntryPrice = 140.0,
            stopLoss = 148.0,
            takeProfit = 125.0,
            status = "OPEN"
        )
        val shortTpHit = PositionMonitor.evaluatePositionExit(shortPos, testQuote("NVDA", 124.5))
        assertNotNull(shortTpHit)
        assertEquals(ExitTriggerReason.TAKE_PROFIT, shortTpHit!!.reason)
        assertEquals(124.5, shortTpHit.executionPrice, 0.0001)
    }

    @Test
    fun `pending limit and stop order fill conditions evaluate accurately`() {
        val buyLimit = PaperOrder(
            id = "ord_bl",
            symbol = "AAPL",
            side = "BUY",
            orderType = "LIMIT",
            quantity = 4.0,
            limitPrice = 215.0,
            status = "PENDING"
        )
        assertNull(PositionMonitor.evaluatePendingOrderFill(buyLimit, testQuote("AAPL", 216.0)))
        val buyLimitFill = PositionMonitor.evaluatePendingOrderFill(buyLimit, testQuote("AAPL", 214.5))
        assertNotNull(buyLimitFill)
        assertEquals(214.5, buyLimitFill!!.fillPrice, 0.0001)

        val sellLimit = PaperOrder(
            id = "ord_sl",
            symbol = "AAPL",
            side = "SELL",
            orderType = "LIMIT",
            quantity = 4.0,
            limitPrice = 230.0,
            status = "PENDING"
        )
        assertNull(PositionMonitor.evaluatePendingOrderFill(sellLimit, testQuote("AAPL", 229.0)))
        val sellLimitFill = PositionMonitor.evaluatePendingOrderFill(sellLimit, testQuote("AAPL", 230.5))
        assertNotNull(sellLimitFill)
        assertEquals(230.5, sellLimitFill!!.fillPrice, 0.0001)

        val buyStop = PaperOrder(
            id = "ord_bs",
            symbol = "AAPL",
            side = "BUY",
            orderType = "STOP",
            quantity = 4.0,
            stopPrice = 235.0,
            status = "PENDING"
        )
        assertNull(PositionMonitor.evaluatePendingOrderFill(buyStop, testQuote("AAPL", 234.0)))
        val buyStopFill = PositionMonitor.evaluatePendingOrderFill(buyStop, testQuote("AAPL", 235.5))
        assertNotNull(buyStopFill)
        assertEquals(235.5, buyStopFill!!.fillPrice, 0.0001)
    }

    @Test
    fun `slippage and spread shifts buy fills higher and sell fills lower`() {
        val base = 1000.0
        val buyFill = RiskManagementEngine.applySlippageAndSpread(base, "BUY", slippagePct = 0.05, spreadPct = 0.02)
        val sellFill = RiskManagementEngine.applySlippageAndSpread(base, "SELL", slippagePct = 0.05, spreadPct = 0.02)

        assertTrue(buyFill > base)
        assertTrue(sellFill < base)
        assertEquals(1000.70, buyFill, 0.001)
        assertEquals(999.30, sellFill, 0.001)
    }

    @Test
    fun `yahoo finance adapter maps NSE BSE US commodity symbols and timeframes`() {
        val adapter = YahooFinanceAdapter()
        assertEquals("RELIANCE.NS", adapter.toYahooSymbol(MarketCatalog.findInstrument("RELIANCE")))
        assertEquals("HDFCBANK.BO", adapter.toYahooSymbol(MarketCatalog.findInstrument("HDFCBANK")))
        assertEquals("^NSEI", adapter.toYahooSymbol(MarketCatalog.findInstrument("NIFTY50")))
        assertEquals("AAPL", adapter.toYahooSymbol(MarketCatalog.findInstrument("AAPL")))
        assertEquals("GC=F", adapter.toYahooSymbol(MarketCatalog.findInstrument("XAUUSD")))
        assertEquals("1m" to "5d", adapter.toYahooIntervalAndRange(Timeframe.M1))
        assertEquals("1d" to "1y", adapter.toYahooIntervalAndRange(Timeframe.D1))
    }
}
