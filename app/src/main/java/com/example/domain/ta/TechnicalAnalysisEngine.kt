package com.example.domain.ta

import com.example.core.model.Candle
import com.example.core.model.IndicatorSeries
import com.example.core.model.TechnicalSnapshot
import com.example.core.model.Timeframe
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

object TechnicalAnalysisEngine {

    fun sma(values: List<Double>, period: Int): List<Double?> {
        if (period <= 0 || values.isEmpty()) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) result[i] = sum / period
        }
        return result
    }

    fun ema(values: List<Double>, period: Int): List<Double?> {
        if (period <= 0 || values.size < period) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        val multiplier = 2.0 / (period + 1)
        var initialSum = 0.0
        for (i in 0 until period) initialSum += values[i]
        var prevEma = initialSum / period
        result[period - 1] = prevEma
        for (i in period until values.size) {
            prevEma = (values[i] - prevEma) * multiplier + prevEma
            result[i] = prevEma
        }
        return result
    }

    fun rsi(closes: List<Double>, period: Int = 14): List<Double?> {
        if (period <= 0 || closes.size <= period) return List(closes.size) { null }
        val result = MutableList<Double?>(closes.size) { null }
        var avgGain = 0.0
        var avgLoss = 0.0
        for (i in 1..period) {
            val change = closes[i] - closes[i - 1]
            if (change > 0) avgGain += change else avgLoss += abs(change)
        }
        avgGain /= period
        avgLoss /= period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        for (i in (period + 1) until closes.size) {
            val change = closes[i] - closes[i - 1]
            val gain = if (change > 0) change else 0.0
            val loss = if (change < 0) abs(change) else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }

    data class MacdResult(
        val macdLine: List<Double?>,
        val signalLine: List<Double?>,
        val histogram: List<Double?>
    )

    fun macd(
        closes: List<Double>,
        fastPeriod: Int = 12,
        slowPeriod: Int = 26,
        signalPeriod: Int = 9
    ): MacdResult {
        val fast = ema(closes, fastPeriod)
        val slow = ema(closes, slowPeriod)
        val macdLine = MutableList<Double?>(closes.size) { null }
        val validMacdValues = mutableListOf<Double>()
        val validIndices = mutableListOf<Int>()
        for (i in closes.indices) {
            val f = fast[i]
            val s = slow[i]
            if (f != null && s != null) {
                val m = f - s
                macdLine[i] = m
                validMacdValues.add(m)
                validIndices.add(i)
            }
        }
        val signalLine = MutableList<Double?>(closes.size) { null }
        val histogram = MutableList<Double?>(closes.size) { null }
        val sigEma = ema(validMacdValues, signalPeriod)
        for (k in validIndices.indices) {
            val idx = validIndices[k]
            val sig = sigEma[k]
            signalLine[idx] = sig
            if (sig != null && macdLine[idx] != null) {
                histogram[idx] = macdLine[idx]!! - sig
            }
        }
        return MacdResult(macdLine, signalLine, histogram)
    }

    data class BollingerResult(
        val upper: List<Double?>,
        val middle: List<Double?>,
        val lower: List<Double?>
    )

    fun bollingerBands(closes: List<Double>, period: Int = 20, stdDevMult: Double = 2.0): BollingerResult {
        val middle = sma(closes, period)
        val upper = MutableList<Double?>(closes.size) { null }
        val lower = MutableList<Double?>(closes.size) { null }
        if (period <= 0 || closes.size < period) return BollingerResult(upper, middle, lower)
        for (i in (period - 1) until closes.size) {
            val mean = middle[i] ?: continue
            var variance = 0.0
            for (j in (i - period + 1)..i) {
                variance += (closes[j] - mean).pow(2)
            }
            val stdDev = sqrt(variance / period)
            upper[i] = mean + stdDevMult * stdDev
            lower[i] = mean - stdDevMult * stdDev
        }
        return BollingerResult(upper, middle, lower)
    }

    fun atr(candles: List<Candle>, period: Int = 14): List<Double?> {
        if (period <= 0 || candles.size <= period) return List(candles.size) { null }
        val tr = DoubleArray(candles.size)
        tr[0] = candles[0].high - candles[0].low
        for (i in 1 until candles.size) {
            val h = candles[i].high
            val l = candles[i].low
            val pc = candles[i - 1].close
            tr[i] = max(h - l, max(abs(h - pc), abs(l - pc)))
        }
        val result = MutableList<Double?>(candles.size) { null }
        var sum = 0.0
        for (i in 1..period) sum += tr[i]
        var prevAtr = sum / period
        result[period] = prevAtr
        for (i in (period + 1) until candles.size) {
            prevAtr = (prevAtr * (period - 1) + tr[i]) / period
            result[i] = prevAtr
        }
        return result
    }

    data class KeltnerResult(val upper: List<Double?>, val lower: List<Double?>)

    fun keltnerChannels(candles: List<Candle>, period: Int = 20, multiplier: Double = 1.5): KeltnerResult {
        val closes = candles.map { it.close }
        val emaMid = ema(closes, period)
        val atrVals = atr(candles, period)
        val upper = MutableList<Double?>(candles.size) { null }
        val lower = MutableList<Double?>(candles.size) { null }
        for (i in candles.indices) {
            val mid = emaMid[i]
            val a = atrVals[i]
            if (mid != null && a != null) {
                upper[i] = mid + multiplier * a
                lower[i] = mid - multiplier * a
            }
        }
        return KeltnerResult(upper, lower)
    }

    data class StochasticResult(val k: List<Double?>, val d: List<Double?>)

    fun stochastic(candles: List<Candle>, kPeriod: Int = 14, dPeriod: Int = 3): StochasticResult {
        val kVals = MutableList<Double?>(candles.size) { null }
        if (kPeriod <= 0 || candles.size < kPeriod) {
            return StochasticResult(kVals, List(candles.size) { null })
        }
        for (i in (kPeriod - 1) until candles.size) {
            val window = candles.subList(i - kPeriod + 1, i + 1)
            val hh = window.maxOf { it.high }
            val ll = window.minOf { it.low }
            val range = hh - ll
            kVals[i] = if (range == 0.0) 50.0 else ((candles[i].close - ll) / range) * 100.0
        }
        val dVals = MutableList<Double?>(candles.size) { null }
        for (i in (kPeriod + dPeriod - 2) until candles.size) {
            val sub = (i - dPeriod + 1..i).mapNotNull { kVals[it] }
            if (sub.size == dPeriod) dVals[i] = sub.average()
        }
        return StochasticResult(kVals, dVals)
    }

    data class AdxResult(val adx: List<Double?>, val plusDi: List<Double?>, val minusDi: List<Double?>)

    fun adx(candles: List<Candle>, period: Int = 14): AdxResult {
        val n = candles.size
        val empty = List<Double?>(n) { null }
        if (period <= 0 || n < period * 2 + 1) return AdxResult(empty, empty, empty)

        val tr = DoubleArray(n)
        val plusDm = DoubleArray(n)
        val minusDm = DoubleArray(n)
        for (i in 1 until n) {
            val hDiff = candles[i].high - candles[i - 1].high
            val lDiff = candles[i - 1].low - candles[i].low
            plusDm[i] = if (hDiff > lDiff && hDiff > 0) hDiff else 0.0
            minusDm[i] = if (lDiff > hDiff && lDiff > 0) lDiff else 0.0
            tr[i] = max(
                candles[i].high - candles[i].low,
                max(abs(candles[i].high - candles[i - 1].close), abs(candles[i].low - candles[i - 1].close))
            )
        }

        val plusDiList = MutableList<Double?>(n) { null }
        val minusDiList = MutableList<Double?>(n) { null }
        val dxList = MutableList<Double?>(n) { null }
        val adxList = MutableList<Double?>(n) { null }

        var smoothTr = (1..period).sumOf { tr[it] }
        var smoothPlus = (1..period).sumOf { plusDm[it] }
        var smoothMinus = (1..period).sumOf { minusDm[it] }

        for (i in period until n) {
            if (i > period) {
                smoothTr = smoothTr - (smoothTr / period) + tr[i]
                smoothPlus = smoothPlus - (smoothPlus / period) + plusDm[i]
                smoothMinus = smoothMinus - (smoothMinus / period) + minusDm[i]
            }
            val pDi = if (smoothTr == 0.0) 0.0 else (smoothPlus / smoothTr) * 100.0
            val mDi = if (smoothTr == 0.0) 0.0 else (smoothMinus / smoothTr) * 100.0
            plusDiList[i] = pDi
            minusDiList[i] = mDi
            val diSum = pDi + mDi
            dxList[i] = if (diSum == 0.0) 0.0 else (abs(pDi - mDi) / diSum) * 100.0
        }

        val firstAdxIdx = period * 2 - 1
        if (firstAdxIdx < n) {
            val initialDx = (period..firstAdxIdx).mapNotNull { dxList[it] }
            if (initialDx.isNotEmpty()) {
                var prevAdx = initialDx.average()
                adxList[firstAdxIdx] = prevAdx
                for (i in (firstAdxIdx + 1) until n) {
                    val dx = dxList[i] ?: continue
                    prevAdx = ((prevAdx * (period - 1)) + dx) / period
                    adxList[i] = prevAdx
                }
            }
        }
        return AdxResult(adxList, plusDiList, minusDiList)
    }

    fun cci(candles: List<Candle>, period: Int = 20): List<Double?> {
        val res = MutableList<Double?>(candles.size) { null }
        if (period <= 0 || candles.size < period) return res
        val tp = candles.map { (it.high + it.low + it.close) / 3.0 }
        val tpSma = sma(tp, period)
        for (i in (period - 1) until candles.size) {
            val mean = tpSma[i] ?: continue
            var meanDev = 0.0
            for (j in (i - period + 1)..i) meanDev += abs(tp[j] - mean)
            meanDev /= period
            res[i] = if (meanDev == 0.0) 0.0 else (tp[i] - mean) / (0.015 * meanDev)
        }
        return res
    }

    fun williamsR(candles: List<Candle>, period: Int = 14): List<Double?> {
        val res = MutableList<Double?>(candles.size) { null }
        if (period <= 0 || candles.size < period) return res
        for (i in (period - 1) until candles.size) {
            val window = candles.subList(i - period + 1, i + 1)
            val hh = window.maxOf { it.high }
            val ll = window.minOf { it.low }
            val range = hh - ll
            res[i] = if (range == 0.0) -50.0 else ((hh - candles[i].close) / range) * -100.0
        }
        return res
    }

    fun roc(closes: List<Double>, period: Int = 12): List<Double?> {
        val res = MutableList<Double?>(closes.size) { null }
        if (period <= 0 || closes.size <= period) return res
        for (i in period until closes.size) {
            val prev = closes[i - period]
            res[i] = if (prev == 0.0) 0.0 else ((closes[i] - prev) / prev) * 100.0
        }
        return res
    }

    fun vwap(candles: List<Candle>): List<Double?> {
        val res = MutableList<Double?>(candles.size) { null }
        var cumPv = 0.0
        var cumVol = 0.0
        for (i in candles.indices) {
            val c = candles[i]
            val tp = (c.high + c.low + c.close) / 3.0
            val v = max(c.volume, 0.0)
            cumPv += tp * v
            cumVol += v
            res[i] = if (cumVol > 0.0) cumPv / cumVol else tp
        }
        return res
    }

    fun obv(candles: List<Candle>): List<Double> {
        if (candles.isEmpty()) return emptyList()
        val res = MutableList(candles.size) { 0.0 }
        for (i in 1 until candles.size) {
            res[i] = when {
                candles[i].close > candles[i - 1].close -> res[i - 1] + candles[i].volume
                candles[i].close < candles[i - 1].close -> res[i - 1] - candles[i].volume
                else -> res[i - 1]
            }
        }
        return res
    }

    fun mfi(candles: List<Candle>, period: Int = 14): List<Double?> {
        val res = MutableList<Double?>(candles.size) { null }
        if (period <= 0 || candles.size <= period) return res
        val tp = candles.map { (it.high + it.low + it.close) / 3.0 }
        val rawFlow = candles.mapIndexed { i, c -> tp[i] * c.volume }
        for (i in period until candles.size) {
            var posFlow = 0.0
            var negFlow = 0.0
            for (j in (i - period + 1)..i) {
                if (tp[j] > tp[j - 1]) posFlow += rawFlow[j]
                else if (tp[j] < tp[j - 1]) negFlow += rawFlow[j]
            }
            res[i] = if (negFlow == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + posFlow / negFlow))
        }
        return res
    }

    fun parabolicSar(
        candles: List<Candle>,
        step: Double = 0.02,
        maxAf: Double = 0.20
    ): List<Double?> {
        if (candles.size < 2) return List(candles.size) { null }
        val res = MutableList<Double?>(candles.size) { null }
        var isUpTrend = candles[1].close >= candles[0].close
        var af = step
        var ep = if (isUpTrend) candles[1].high else candles[1].low
        var sar = if (isUpTrend) candles[0].low else candles[0].high
        res[0] = sar
        for (i in 1 until candles.size) {
            val c = candles[i]
            sar += af * (ep - sar)
            if (isUpTrend) {
                sar = min(sar, min(candles[i - 1].low, c.low))
                if (c.low < sar) {
                    isUpTrend = false
                    sar = ep
                    ep = c.low
                    af = step
                } else if (c.high > ep) {
                    ep = c.high
                    af = min(af + step, maxAf)
                }
            } else {
                sar = max(sar, max(candles[i - 1].high, c.high))
                if (c.high > sar) {
                    isUpTrend = true
                    sar = ep
                    ep = c.high
                    af = step
                } else if (c.low < ep) {
                    ep = c.low
                    af = min(af + step, maxAf)
                }
            }
            res[i] = sar
        }
        return res
    }

    fun historicalVolatilityPct(closes: List<Double>, period: Int = 20): Double? {
        if (closes.size <= period || period <= 1) return null
        val recent = closes.takeLast(period + 1)
        val returns = (1 until recent.size).mapNotNull { i ->
            val prev = recent[i - 1]
            if (prev > 0.0 && recent[i] > 0.0) ln(recent[i] / prev) else null
        }
        if (returns.size < 2) return null
        val mean = returns.average()
        val variance = returns.sumOf { (it - mean).pow(2) } / (returns.size - 1)
        return sqrt(variance) * sqrt(252.0) * 100.0
    }

    fun detectSupportResistance(candles: List<Candle>): Pair<List<Double>, List<Double>> {
        if (candles.size < 5) return emptyList<Double>() to emptyList()
        val supports = mutableListOf<Double>()
        val resistances = mutableListOf<Double>()
        val latest = candles.last().close
        for (i in 2 until candles.size - 2) {
            val low = candles[i].low
            val high = candles[i].high
            if (low <= candles[i - 1].low && low <= candles[i - 2].low &&
                low <= candles[i + 1].low && low <= candles[i + 2].low
            ) {
                supports.add(low)
            }
            if (high >= candles[i - 1].high && high >= candles[i - 2].high &&
                high >= candles[i + 1].high && high >= candles[i + 2].high
            ) {
                resistances.add(high)
            }
        }
        val nearSupports = supports.filter { it <= latest }.sortedDescending().distinct().take(3)
        val nearResistances = resistances.filter { it >= latest }.sorted().distinct().take(3)
        return nearSupports to nearResistances
    }

    fun detectCandlestickPatterns(candles: List<Candle>): List<String> {
        if (candles.size < 2) return emptyList()
        val patterns = mutableListOf<String>()
        val cur = candles.last()
        val prev = candles[candles.size - 2]
        val body = abs(cur.close - cur.open)
        val range = max(cur.high - cur.low, 1e-9)
        val upperWick = cur.high - max(cur.open, cur.close)
        val lowerWick = min(cur.open, cur.close) - cur.low

        if (body / range <= 0.12) patterns.add("Doji Indecision")
        if (lowerWick > body * 2.0 && upperWick < body * 0.6) patterns.add("Hammer / Pin Bar")
        if (upperWick > body * 2.0 && lowerWick < body * 0.6) patterns.add("Shooting Star")
        if (prev.close < prev.open && cur.close > cur.open &&
            cur.open <= prev.close && cur.close >= prev.open
        ) {
            patterns.add("Bullish Engulfing")
        }
        if (prev.close > prev.open && cur.close < cur.open &&
            cur.open >= prev.close && cur.close <= prev.open
        ) {
            patterns.add("Bearish Engulfing")
        }
        return patterns.ifEmpty { listOf("No Dominant Reversal Pattern") }
    }

    fun analyze(
        symbol: String,
        timeframe: Timeframe,
        candles: List<Candle>,
        rsiPeriod: Int = 14,
        fastEmaPeriod: Int = 9,
        slowEmaPeriod: Int = 21
    ): TechnicalSnapshot {
        val closes = candles.map { it.close }
        val sma20List = sma(closes, 20)
        val ema9List = ema(closes, fastEmaPeriod)
        val ema21List = ema(closes, slowEmaPeriod)
        val ema50List = ema(closes, 50)
        val bb = bollingerBands(closes, 20, 2.0)
        val kc = keltnerChannels(candles, 20, 1.5)
        val sar = parabolicSar(candles)
        val vwapList = vwap(candles)
        val rsiList = rsi(closes, rsiPeriod)
        val macdRes = macd(closes)
        val stochRes = stochastic(candles)
        val adxRes = adx(candles)
        val cciList = cci(candles)
        val williamsList = williamsR(candles)
        val rocList = roc(closes)
        val atrList = atr(candles)
        val obvList = obv(candles)
        val mfiList = mfi(candles)
        val volMa20 = sma(candles.map { it.volume }, 20)

        val (supports, resistances) = detectSupportResistance(candles)
        val patterns = detectCandlestickPatterns(candles)

        val e9 = ema9List.lastOrNull()
        val e21 = ema21List.lastOrNull()
        val prevE9 = ema9List.getOrNull(ema9List.size - 2)
        val prevE21 = ema21List.getOrNull(ema21List.size - 2)
        val maCross = when {
            e9 == null || e21 == null || prevE9 == null || prevE21 == null -> "Insufficient Data"
            prevE9 <= prevE21 && e9 > e21 -> "Bullish EMA Crossover"
            prevE9 >= prevE21 && e9 < e21 -> "Bearish EMA Crossover"
            e9 > e21 -> "Bullish Alignment (EMA$fastEmaPeriod > EMA$slowEmaPeriod)"
            else -> "Bearish Alignment (EMA$fastEmaPeriod < EMA$slowEmaPeriod)"
        }

        val latestClose = closes.lastOrNull() ?: 0.0
        val lookbackHigh = candles.dropLast(1).takeLast(20).maxOfOrNull { it.high }
        val lookbackLow = candles.dropLast(1).takeLast(20).minOfOrNull { it.low }
        val breakout = when {
            lookbackHigh != null && latestClose > lookbackHigh -> "20-Bar Resistance Breakout"
            lookbackLow != null && latestClose < lookbackLow -> "20-Bar Support Breakdown"
            else -> "Inside 20-Bar Range"
        }

        val trendSlope = if (closes.size >= 15) {
            val first = closes[closes.size - 15]
            val deltaPct = if (first != 0.0) ((latestClose - first) / first) * 100.0 else 0.0
            when {
                deltaPct > 1.0 -> "Ascending (+${"%.2f".format(deltaPct)}%)"
                deltaPct < -1.0 -> "Descending (${"%.2f".format(deltaPct)}%)"
                else -> "Consolidating (${"%.2f".format(deltaPct)}%)"
            }
        } else {
            "Insufficient Bars"
        }

        return TechnicalSnapshot(
            symbol = symbol,
            timeframe = timeframe,
            candleCount = candles.size,
            latestClose = latestClose,
            sma20 = sma20List.lastOrNull(),
            ema9 = e9,
            ema21 = e21,
            ema50 = ema50List.lastOrNull(),
            rsi14 = rsiList.lastOrNull(),
            macdLine = macdRes.macdLine.lastOrNull(),
            macdSignal = macdRes.signalLine.lastOrNull(),
            macdHistogram = macdRes.histogram.lastOrNull(),
            adx14 = adxRes.adx.lastOrNull(),
            atr14 = atrList.lastOrNull(),
            historicalVolatilityPct = historicalVolatilityPct(closes, 20),
            bollingerUpper = bb.upper.lastOrNull(),
            bollingerLower = bb.lower.lastOrNull(),
            vwap = vwapList.lastOrNull(),
            mfi14 = mfiList.lastOrNull(),
            stochK = stochRes.k.lastOrNull(),
            cci20 = cciList.lastOrNull(),
            williamsR14 = williamsList.lastOrNull(),
            roc12 = rocList.lastOrNull(),
            supportLevels = supports,
            resistanceLevels = resistances,
            detectedPatterns = patterns,
            maCrossoverSignal = maCross,
            breakoutState = breakout,
            trendlineSlope = trendSlope,
            series = IndicatorSeries(
                sma20 = sma20List,
                ema9 = ema9List,
                ema21 = ema21List,
                ema50 = ema50List,
                bollingerUpper = bb.upper,
                bollingerMiddle = bb.middle,
                bollingerLower = bb.lower,
                keltnerUpper = kc.upper,
                keltnerLower = kc.lower,
                parabolicSar = sar,
                vwap = vwapList,
                rsi14 = rsiList,
                macdLine = macdRes.macdLine,
                macdSignal = macdRes.signalLine,
                macdHistogram = macdRes.histogram,
                stochK = stochRes.k,
                stochD = stochRes.d,
                adx14 = adxRes.adx,
                plusDi14 = adxRes.plusDi,
                minusDi14 = adxRes.minusDi,
                cci20 = cciList,
                williamsR14 = williamsList,
                roc12 = rocList,
                atr14 = atrList,
                obv = obvList,
                mfi14 = mfiList,
                volumeMa20 = volMa20
            )
        )
    }
}
