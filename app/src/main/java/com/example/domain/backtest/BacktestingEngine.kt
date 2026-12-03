package com.example.domain.backtest

import com.example.core.model.BacktestConfig
import com.example.core.model.BacktestReport
import com.example.core.model.BacktestTrade
import com.example.core.model.Candle
import com.example.domain.ta.TechnicalAnalysisEngine
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Event-driven chronological backtester with zero look-ahead bias:
 * Signals computed on bar `i` close execute on bar `i + 1` open with spread + slippage + commission.
 */
object BacktestingEngine {

    fun runBacktest(config: BacktestConfig, candles: List<Candle>): BacktestReport {
        if (candles.size < 40) {
            return BacktestReport(
                config = config,
                totalTrades = 0,
                winningTrades = 0,
                losingTrades = 0,
                winRatePct = 0.0,
                netProfit = 0.0,
                netReturnPct = 0.0,
                benchmarkReturnPct = 0.0,
                profitFactor = 0.0,
                maxDrawdownPct = 0.0,
                sharpeRatio = 0.0,
                sortinoRatio = 0.0,
                avgWin = 0.0,
                avgLoss = 0.0,
                expectancy = 0.0,
                riskRewardRatio = 0.0,
                equityCurve = listOf(config.initialCapital),
                benchmarkCurve = listOf(config.initialCapital),
                inSampleReturnPct = 0.0,
                outOfSampleReturnPct = 0.0,
                trades = emptyList(),
                disclaimer = "Insufficient historical bars (<40) to execute event-driven simulation."
            )
        }

        val closes = candles.map { it.close }
        val fastSeries = when (config.indicatorType) {
            "SMA_CROSS" -> TechnicalAnalysisEngine.sma(closes, config.primaryPeriod)
            else -> TechnicalAnalysisEngine.ema(closes, config.primaryPeriod)
        }
        val slowSeries = when (config.indicatorType) {
            "SMA_CROSS" -> TechnicalAnalysisEngine.sma(closes, config.secondaryPeriod)
            else -> TechnicalAnalysisEngine.ema(closes, config.secondaryPeriod)
        }
        val rsiSeries = TechnicalAnalysisEngine.rsi(closes, max(2, config.primaryPeriod))
        val macdRes = TechnicalAnalysisEngine.macd(closes)
        val bb = TechnicalAnalysisEngine.bollingerBands(closes, max(5, config.primaryPeriod), 2.0)

        var cash = config.initialCapital
        var positionQty = 0.0
        var entryPrice = 0.0
        var entryTime = 0L
        var stopPrice = 0.0
        var targetPrice = 0.0
        var entryFee = 0.0

        val equityCurve = mutableListOf<Double>()
        val benchmarkCurve = mutableListOf<Double>()
        val barReturns = mutableListOf<Double>()
        val trades = mutableListOf<BacktestTrade>()

        val firstClose = candles[25].close
        var peakEquity = config.initialCapital
        var maxDrawdownPct = 0.0
        var prevEquity = config.initialCapital

        val costFraction = (config.commissionBps + config.spreadBps * 0.5 + config.slippageBps) / 10_000.0
        val fundingFraction = config.fundingBpsPerBar / 10_000.0

        val splitIndex = (candles.size * 0.7).toInt()
        var inSampleEquity = config.initialCapital

        for (i in 25 until candles.size - 1) {
            val bar = candles[i]
            val nextBar = candles[i + 1]

            // Check stop-loss / take-profit intra-bar on current bar if position open
            if (positionQty > 0.0) {
                if (fundingFraction > 0.0) {
                    cash -= positionQty * bar.close * fundingFraction
                }
                val slHit = bar.low <= stopPrice
                val tpHit = bar.high >= targetPrice
                if (slHit || tpHit) {
                    val rawExit = if (slHit) stopPrice else targetPrice
                    val fillExit = rawExit * (1.0 - (config.slippageBps + config.spreadBps * 0.5) / 10_000.0)
                    val exitFee = positionQty * fillExit * (config.commissionBps / 10_000.0)
                    val gross = (fillExit - entryPrice) * positionQty
                    val totalFees = entryFee + exitFee
                    val net = gross - totalFees
                    cash += positionQty * fillExit - exitFee
                    val retPct = if (entryPrice > 0.0) ((fillExit - entryPrice) / entryPrice) * 100.0 else 0.0
                    trades.add(
                        BacktestTrade(
                            tradeIndex = trades.size + 1,
                            side = "LONG",
                            entryTimestampUtc = entryTime,
                            exitTimestampUtc = bar.timestampUtcMillis,
                            entryPrice = entryPrice,
                            exitPrice = fillExit,
                            quantity = positionQty,
                            grossPnl = gross,
                            feesAndSlippage = totalFees,
                            netPnl = net,
                            returnPct = retPct,
                            exitReason = if (slHit) "Stop-Loss" else "Take-Profit"
                        )
                    )
                    positionQty = 0.0
                }
            }

            // Evaluate entry/exit signal at close of bar `i`, fill at open of bar `i + 1` (zero look-ahead)
            val entrySignal = when (config.indicatorType) {
                "RSI_REVERSAL" -> {
                    val r = rsiSeries[i]
                    val prevR = rsiSeries[i - 1]
                    r != null && prevR != null && prevR <= 35.0 && r > 35.0
                }
                "MACD_CROSS" -> {
                    val m = macdRes.macdLine[i]
                    val s = macdRes.signalLine[i]
                    val pm = macdRes.macdLine[i - 1]
                    val ps = macdRes.signalLine[i - 1]
                    m != null && s != null && pm != null && ps != null && pm <= ps && m > s
                }
                "BB_BREAKOUT" -> {
                    val up = bb.upper[i]
                    up != null && bar.close > up
                }
                else -> {
                    val f = fastSeries[i]
                    val s = slowSeries[i]
                    val pf = fastSeries[i - 1]
                    val ps = slowSeries[i - 1]
                    f != null && s != null && pf != null && ps != null && pf <= ps && f > s
                }
            }

            val exitSignal = when (config.indicatorType) {
                "RSI_REVERSAL" -> (rsiSeries[i] ?: 50.0) > 68.0
                "MACD_CROSS" -> {
                    val m = macdRes.macdLine[i]
                    val s = macdRes.signalLine[i]
                    m != null && s != null && m < s
                }
                "BB_BREAKOUT" -> {
                    val mid = bb.middle[i]
                    mid != null && bar.close < mid
                }
                else -> {
                    val f = fastSeries[i]
                    val s = slowSeries[i]
                    f != null && s != null && f < s
                }
            }

            if (positionQty == 0.0 && entrySignal) {
                val alloc = cash * (config.positionSizePct / 100.0)
                val fillEntry = nextBar.open * (1.0 + costFraction)
                if (fillEntry > 0.0 && alloc > 0.0) {
                    val qty = alloc / (fillEntry * (1.0 + config.commissionBps / 10_000.0))
                    val fee = qty * fillEntry * (config.commissionBps / 10_000.0)
                    if (qty * fillEntry + fee <= cash) {
                        cash -= (qty * fillEntry + fee)
                        positionQty = qty
                        entryPrice = fillEntry
                        entryTime = nextBar.timestampUtcMillis
                        entryFee = fee
                        stopPrice = fillEntry * (1.0 - config.stopLossPct / 100.0)
                        targetPrice = fillEntry * (1.0 + config.takeProfitPct / 100.0)
                    }
                }
            } else if (positionQty > 0.0 && exitSignal) {
                val fillExit = nextBar.open * (1.0 - costFraction)
                val exitFee = positionQty * fillExit * (config.commissionBps / 10_000.0)
                val gross = (fillExit - entryPrice) * positionQty
                val totalFees = entryFee + exitFee
                val net = gross - totalFees
                cash += positionQty * fillExit - exitFee
                val retPct = if (entryPrice > 0.0) ((fillExit - entryPrice) / entryPrice) * 100.0 else 0.0
                trades.add(
                    BacktestTrade(
                        tradeIndex = trades.size + 1,
                        side = "LONG",
                        entryTimestampUtc = entryTime,
                        exitTimestampUtc = nextBar.timestampUtcMillis,
                        entryPrice = entryPrice,
                        exitPrice = fillExit,
                        quantity = positionQty,
                        grossPnl = gross,
                        feesAndSlippage = totalFees,
                        netPnl = net,
                        returnPct = retPct,
                        exitReason = "Strategy Exit Signal"
                    )
                )
                positionQty = 0.0
            }

            val equity = cash + positionQty * nextBar.close
            equityCurve.add(equity)
            val bench = if (firstClose > 0.0) config.initialCapital * (nextBar.close / firstClose) else config.initialCapital
            benchmarkCurve.add(bench)

            if (i == splitIndex) {
                inSampleEquity = equity
            }

            if (prevEquity > 0.0) {
                barReturns.add((equity - prevEquity) / prevEquity)
            }
            prevEquity = equity
            if (equity > peakEquity) peakEquity = equity
            if (peakEquity > 0.0) {
                val dd = ((peakEquity - equity) / peakEquity) * 100.0
                maxDrawdownPct = max(maxDrawdownPct, dd)
            }
        }

        // Liquidate any open position on final bar for mark-to-market accounting
        if (positionQty > 0.0) {
            val last = candles.last()
            val fillExit = last.close * (1.0 - costFraction)
            val exitFee = positionQty * fillExit * (config.commissionBps / 10_000.0)
            val gross = (fillExit - entryPrice) * positionQty
            val totalFees = entryFee + exitFee
            cash += positionQty * fillExit - exitFee
            trades.add(
                BacktestTrade(
                    tradeIndex = trades.size + 1,
                    side = "LONG",
                    entryTimestampUtc = entryTime,
                    exitTimestampUtc = last.timestampUtcMillis,
                    entryPrice = entryPrice,
                    exitPrice = fillExit,
                    quantity = positionQty,
                    grossPnl = gross,
                    feesAndSlippage = totalFees,
                    netPnl = gross - totalFees,
                    returnPct = ((fillExit - entryPrice) / entryPrice) * 100.0,
                    exitReason = "End of Window Close"
                )
            )
            if (equityCurve.isNotEmpty()) equityCurve[equityCurve.lastIndex] = cash
        }

        val finalEquity = equityCurve.lastOrNull() ?: config.initialCapital
        val netProfit = finalEquity - config.initialCapital
        val netReturnPct = (netProfit / config.initialCapital) * 100.0
        val benchReturnPct = if (benchmarkCurve.isNotEmpty()) {
            ((benchmarkCurve.last() - config.initialCapital) / config.initialCapital) * 100.0
        } else 0.0

        val wins = trades.filter { it.netPnl > 0.0 }
        val losses = trades.filter { it.netPnl <= 0.0 }
        val winRate = if (trades.isNotEmpty()) (wins.size.toDouble() / trades.size) * 100.0 else 0.0
        val grossWin = wins.sumOf { it.netPnl }
        val grossLoss = abs(losses.sumOf { it.netPnl })
        val profitFactor = when {
            grossLoss > 0.0 -> grossWin / grossLoss
            grossWin > 0.0 -> 9.99
            else -> 0.0
        }
        val avgWin = if (wins.isNotEmpty()) grossWin / wins.size else 0.0
        val avgLoss = if (losses.isNotEmpty()) grossLoss / losses.size else 0.0
        val expectancy = if (trades.isNotEmpty()) trades.sumOf { it.netPnl } / trades.size else 0.0
        val rr = if (avgLoss > 0.0) avgWin / avgLoss else 0.0

        val meanRet = if (barReturns.isNotEmpty()) barReturns.average() else 0.0
        val stdRet = if (barReturns.size > 1) {
            sqrt(barReturns.sumOf { (it - meanRet).pow(2) } / (barReturns.size - 1))
        } else 0.0
        val downRet = barReturns.filter { it < 0.0 }
        val downStd = if (downRet.size > 1) {
            sqrt(downRet.sumOf { it.pow(2) } / downRet.size)
        } else 0.0

        val sharpe = if (stdRet > 0.0) (meanRet / stdRet) * sqrt(252.0) else 0.0
        val sortino = if (downStd > 0.0) (meanRet / downStd) * sqrt(252.0) else 0.0

        val inSampleRet = ((inSampleEquity - config.initialCapital) / config.initialCapital) * 100.0
        val oosRet = if (inSampleEquity > 0.0) ((finalEquity - inSampleEquity) / inSampleEquity) * 100.0 else 0.0

        return BacktestReport(
            config = config,
            totalTrades = trades.size,
            winningTrades = wins.size,
            losingTrades = losses.size,
            winRatePct = winRate,
            netProfit = netProfit,
            netReturnPct = netReturnPct,
            benchmarkReturnPct = benchReturnPct,
            profitFactor = min(profitFactor, 99.9),
            maxDrawdownPct = maxDrawdownPct,
            sharpeRatio = sharpe,
            sortinoRatio = sortino,
            avgWin = avgWin,
            avgLoss = avgLoss,
            expectancy = expectancy,
            riskRewardRatio = rr,
            equityCurve = equityCurve,
            benchmarkCurve = benchmarkCurve,
            inSampleReturnPct = inSampleRet,
            outOfSampleReturnPct = oosRet,
            trades = trades,
            disclaimer = "Historical simulation includes commission, spread, and slippage. Past backtest performance does not guarantee future results."
        )
    }
}
