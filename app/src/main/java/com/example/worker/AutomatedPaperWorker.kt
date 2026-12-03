package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.model.PaperOrder
import com.example.core.model.RiskEvaluationResult
import com.example.core.model.Timeframe
import com.example.data.firestore.TradeMindFirestoreRepository
import com.example.data.market.MarketCatalog
import com.example.data.market.MarketDataRepository
import com.example.domain.execution.PositionMonitor
import com.example.domain.ml.MlPredictionEngine
import com.example.domain.risk.RiskManagementEngine
import com.example.domain.signals.SignalGeneratorEngine
import com.example.domain.ta.TechnicalAnalysisEngine
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.round

class AutomatedPaperWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "AutomatedPaperWorker"
        private const val DEFAULT_SLIPPAGE_PCT = 0.05
        private const val DEFAULT_SPREAD_PCT = 0.02
    }

    override suspend fun doWork(): Result {
        return try {
            if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                FirebaseApp.initializeApp(applicationContext)
            }
            val uid = Firebase.auth.currentUser?.uid ?: return Result.success()

            val firestoreRepo = TradeMindFirestoreRepository(applicationContext)
            val marketRepo = MarketDataRepository()
            val positionMonitor = PositionMonitor(firestoreRepo, marketRepo)

            val profile = firestoreRepo.getUserProfileOnce(uid) ?: return Result.success()
            marketRepo.getUsdToInr()
            val quotesMap = marketRepo.fetchAllQuotes().associateBy { it.symbol }

            // Always monitor stop-loss / take-profit exits and pending fills during periodic wakeups
            positionMonitor.checkStopsAndPendingFills(uid, quotesMap)

            if (profile.killSwitchActive || profile.automatedMode != "AUTOMATED_PAPER") {
                return Result.success()
            }

            val activeStrategies = firestoreRepo.getStrategiesOnce(uid)
                .filter { it.active && it.paperAutoEnabled }

            if (activeStrategies.isEmpty()) {
                return Result.success()
            }

            var evaluated = 0
            var ordersExecuted = 0

            for (strat in activeStrategies) {
                val latestProfile = firestoreRepo.getUserProfileOnce(uid) ?: break
                if (latestProfile.killSwitchActive || latestProfile.automatedMode != "AUTOMATED_PAPER") {
                    break
                }

                val inst = MarketCatalog.findInstrument(strat.instrumentSymbol)
                val quote = quotesMap[inst.symbol] ?: marketRepo.fetchQuote(inst)
                val tf = Timeframe.fromCode(strat.timeframe)
                val (candles, _) = marketRepo.fetchCandles(inst, tf, 100)
                val snap = TechnicalAnalysisEngine.analyze(
                    inst.symbol, tf, candles,
                    fastEmaPeriod = strat.primaryPeriod.toInt(),
                    slowEmaPeriod = strat.secondaryPeriod.toInt()
                )
                val ml = MlPredictionEngine.predict(inst.symbol, inst.market, tf, candles, snap)
                val sig = SignalGeneratorEngine.generateSignal(inst, quote, snap, ml)
                evaluated++

                if (sig.action.name in listOf("BUY", "SELL")) {
                    val fx = marketRepo.getFxConversionRate(inst.currency, latestProfile.baseCurrency)
                    val riskBudget = latestProfile.paperAvailableBalance * (latestProfile.riskPerTradePct / 100.0)
                    val qty = (riskBudget / (quote.currentPrice * fx * (strat.stopLossPct / 100.0))).coerceAtLeast(0.01)
                    val roundedQty = round(qty * 100.0) / 100.0

                    val execPrice = RiskManagementEngine.applySlippageAndSpread(
                        basePrice = quote.currentPrice,
                        side = sig.action.name,
                        slippagePct = DEFAULT_SLIPPAGE_PCT,
                        spreadPct = DEFAULT_SPREAD_PCT
                    )
                    val openPositions = firestoreRepo.getOpenPositionsOnce(uid)
                    val riskEval = RiskManagementEngine.evaluateOrder(
                        profile = latestProfile,
                        instrument = inst,
                        quote = quote.copy(currentPrice = execPrice),
                        side = sig.action.name,
                        requestedQuantity = roundedQty,
                        stopLossPrice = sig.stopLoss,
                        openPositions = openPositions,
                        dailyRealizedLossInAccountCurrency = latestProfile.paperRealizedPnl,
                        fxRateToAccountCurrency = fx
                    )

                    when (riskEval) {
                        is RiskEvaluationResult.Rejected -> {
                            firestoreRepo.appendAuditLog(
                                uid,
                                "RISK_ORDER_BLOCKED",
                                "RISK",
                                "Worker blocked ${sig.action.name} $roundedQty ${inst.symbol}: ${riskEval.reasons.joinToString(" | ")}",
                                "WARNING"
                            )
                        }
                        is RiskEvaluationResult.Approved -> {
                            val order = PaperOrder(
                                clientOrderId = "wrk_${UUID.randomUUID().toString().take(12)}",
                                symbol = inst.symbol,
                                market = inst.market.name,
                                exchange = inst.exchange,
                                side = sig.action.name,
                                orderType = "MARKET",
                                quantity = roundedQty,
                                executedPrice = execPrice,
                                tradingCost = riskEval.estimatedCostInAccountCurrency,
                                status = "FILLED",
                                strategyId = strat.id,
                                currency = inst.currency,
                                notes = "Scheduled Auto-Paper Worker | Slippage ${"%.2f".format(DEFAULT_SLIPPAGE_PCT)}%, Spread ${"%.2f".format(DEFAULT_SPREAD_PCT)}%"
                            )
                            val txRes = firestoreRepo.executePaperOrderTransaction(
                                uid = uid,
                                order = order,
                                fxRateToAccountCurrency = fx,
                                stopLoss = sig.stopLoss,
                                takeProfit = sig.targetLevels.firstOrNull()
                            )
                            if (txRes.isSuccess) ordersExecuted++
                        }
                    }
                }
            }

            firestoreRepo.appendAuditLog(
                uid,
                "AUTO_PAPER_WORKER_CYCLE",
                "EXECUTION",
                "Scheduled WorkManager cycle evaluated $evaluated auto-paper strategies; $ordersExecuted orders filled in paper mode.",
                "INFO"
            )
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AutomatedPaperWorker run failed", e)
            Result.retry()
        }
    }
}

object AutomatedPaperScheduler {
    const val WORK_NAME = "trademind_automated_paper_worker"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<AutomatedPaperWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    fun isScheduledFlow(context: Context): Flow<Boolean> =
        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWorkFlow(WORK_NAME)
            .map { infos ->
                infos.any {
                    it.state == WorkInfo.State.ENQUEUED ||
                        it.state == WorkInfo.State.RUNNING ||
                        it.state == WorkInfo.State.BLOCKED
                }
            }
}
