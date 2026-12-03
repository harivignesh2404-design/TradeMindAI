package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.core.model.AuditLogEntry
import com.example.core.model.BacktestRun
import com.example.core.model.BrokerConnection
import com.example.core.model.PaperOrder
import com.example.core.model.PaperPosition
import com.example.core.model.PriceAlert
import com.example.core.model.SavedAiAnalysis
import com.example.core.model.TradingStrategy
import com.example.core.model.UserProfile
import com.example.core.model.WatchlistItem
import com.example.domain.strategy.StrategyPresetCatalog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class TradeMindFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSnapshotsList(
        path: String,
        uid: String,
        query: Query,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val signedUid = requireUserId()
        check(signedUid == uid) { "Signed-in user mismatch" }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val signedUid = requireUserId()
        check(signedUid == uid) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getUserProfileOnce(uid: String): UserProfile? {
        val signedUid = requireUserId()
        check(signedUid == uid)
        val snap = userDoc(uid).get().await()
        return if (snap.exists()) {
            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else null
    }

    suspend fun getOpenPositionsOnce(uid: String): List<PaperPosition> {
        val signedUid = requireUserId()
        check(signedUid == uid)
        return userDoc(uid).collection("paperPositions")
            .get().await()
            .toObjects(PaperPosition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.status == "OPEN" }
    }

    suspend fun getPendingOrdersOnce(uid: String): List<PaperOrder> {
        val signedUid = requireUserId()
        check(signedUid == uid)
        return userDoc(uid).collection("paperOrders")
            .get().await()
            .toObjects(PaperOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.status == "PENDING" }
    }

    suspend fun getStrategiesOnce(uid: String): List<TradingStrategy> {
        val signedUid = requireUserId()
        check(signedUid == uid)
        return userDoc(uid).collection("strategies")
            .get().await()
            .toObjects(TradingStrategy::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    suspend fun ensureUserInitialized(uid: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Trader" },
                    email = email,
                    baseCurrency = "INR",
                    paperInitialCapital = 100_000.0,
                    paperAvailableBalance = 100_000.0,
                    paperRealizedPnl = 0.0,
                    automatedMode = "MANUAL",
                    killSwitchActive = false,
                    riskPerTradePct = 1.0,
                    maxDailyLossPct = 3.0,
                    maxOpenPositions = 5L
                )
                userDoc(uid).set(profile.toCreateMap()).await()

                // Seed initial sample watchlist and sample strategies once per new user
                val batch = db.batch()
                val starterWatchlist = listOf(
                    WatchlistItem(symbol = "NIFTY50", market = "STOCKS", exchange = "NSE", notes = "India benchmark index"),
                    WatchlistItem(symbol = "RELIANCE", market = "STOCKS", exchange = "NSE", notes = "Large-cap energy & retail"),
                    WatchlistItem(symbol = "BTCUSDT", market = "CRYPTO", exchange = "Binance", notes = "Primary crypto benchmark"),
                    WatchlistItem(symbol = "EURUSD", market = "FOREX", exchange = "FX", notes = "G10 liquidity benchmark"),
                    WatchlistItem(symbol = "XAUUSD", market = "COMMODITIES", exchange = "COMEX", notes = "Gold spot hedge")
                )
                starterWatchlist.forEach { item ->
                    val ref = userDoc(uid).collection("watchlists").document(sanitizeDocId("wl_${item.symbol}"))
                    batch.set(ref, item.toCreateMap())
                }
                StrategyPresetCatalog.sampleStrategies.take(3).forEachIndexed { index, strat ->
                    val ref = userDoc(uid).collection("strategies").document("preset_${index + 1}")
                    batch.set(ref, strat.toCreateMap())
                }
                val logRef = userDoc(uid).collection("auditLogs").document("init_${System.currentTimeMillis()}")
                batch.set(
                    logRef,
                    AuditLogEntry(
                        eventType = "ACCOUNT_INITIALIZED",
                        category = "SYSTEM",
                        message = "Paper trading account initialized with ₹100,000.00 INR virtual capital. Live execution locked.",
                        severity = "INFO"
                    ).toCreateMap()
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRiskAndCurrencySettings(
        uid: String,
        baseCurrency: String,
        riskPerTradePct: Double,
        maxDailyLossPct: Double,
        maxOpenPositions: Long
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val validCurrency = if (baseCurrency in listOf("INR", "USD", "EUR", "GBP")) baseCurrency else "INR"
            userDoc(uid).update(
                mapOf(
                    "baseCurrency" to validCurrency,
                    "riskPerTradePct" to riskPerTradePct.coerceIn(0.1, 5.0),
                    "maxDailyLossPct" to maxDailyLossPct.coerceIn(0.5, 10.0),
                    "maxOpenPositions" to maxOpenPositions.coerceIn(1L, 25L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(uid, "RISK_SETTINGS_UPDATED", "RISK", "Updated risk limits: $riskPerTradePct% trade, $maxDailyLossPct% daily max, $maxOpenPositions pos.", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setKillSwitch(uid: String, active: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).update(
                mapOf(
                    "killSwitchActive" to active,
                    "automatedMode" to if (active) "MANUAL" else "MANUAL",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                uid,
                if (active) "KILL_SWITCH_ENGAGED" else "KILL_SWITCH_RELEASED",
                "EXECUTION",
                if (active) "Emergency Kill Switch engaged: automated execution paused & orders blocked." else "Emergency Kill Switch cleared by user.",
                if (active) "CRITICAL" else "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setAutomatedMode(uid: String, mode: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val safeMode = if (mode == "AUTOMATED_PAPER") "AUTOMATED_PAPER" else "MANUAL"
            userDoc(uid).update(
                mapOf(
                    "automatedMode" to safeMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(uid, "AUTOMATION_MODE_CHANGED", "EXECUTION", "Execution mode switched to $safeMode", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetPaperAccount(uid: String, initialCapital: Double, baseCurrency: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val clampedCap = initialCapital.coerceIn(1_000.0, 1_000_000_000.0)
            val openPositions = userDoc(uid).collection("paperPositions").get().await()
            val batch = db.batch()
            openPositions.documents.forEach { doc -> batch.delete(doc.reference) }
            batch.update(
                userDoc(uid),
                mapOf(
                    "baseCurrency" to baseCurrency,
                    "paperInitialCapital" to clampedCap,
                    "paperAvailableBalance" to clampedCap,
                    "paperRealizedPnl" to 0.0,
                    "killSwitchActive" to false,
                    "automatedMode" to "MANUAL",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            appendAuditLog(uid, "PAPER_ACCOUNT_RESET", "PAPER", "Paper trading account reset to $clampedCap $baseCurrency.", "WARNING")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeWatchlist(uid: String): Flow<List<WatchlistItem>> =
        safeSnapshotsList(
            "users/$uid/watchlists",
            uid,
            userDoc(uid).collection("watchlists"),
            WatchlistItem::class.java
        )

    suspend fun addToWatchlist(uid: String, item: WatchlistItem): Result<Unit> {
        val docId = sanitizeDocId("wl_${item.symbol}")
        val path = "users/$uid/watchlists/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val docRef = userDoc(uid).collection("watchlists").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "notes" to item.notes.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(item.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFromWatchlist(uid: String, docId: String): Result<Unit> {
        val path = "users/$uid/watchlists/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            require(docId.isNotBlank())
            userDoc(uid).collection("watchlists").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeStrategies(uid: String): Flow<List<TradingStrategy>> =
        safeSnapshotsList(
            "users/$uid/strategies",
            uid,
            userDoc(uid).collection("strategies"),
            TradingStrategy::class.java
        )

    suspend fun saveStrategy(uid: String, strategy: TradingStrategy): Result<Unit> {
        val docId = if (strategy.id.isNotBlank()) sanitizeDocId(strategy.id) else "strat_${UUID.randomUUID().toString().take(8)}"
        val path = "users/$uid/strategies/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val docRef = userDoc(uid).collection("strategies").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to strategy.name.take(80),
                        "market" to strategy.market.take(32),
                        "instrumentSymbol" to strategy.instrumentSymbol.take(32),
                        "timeframe" to strategy.timeframe.take(16),
                        "indicatorType" to strategy.indicatorType.take(40),
                        "primaryPeriod" to strategy.primaryPeriod.coerceIn(2L, 300L),
                        "secondaryPeriod" to strategy.secondaryPeriod.coerceIn(2L, 300L),
                        "entryRuleSummary" to strategy.entryRuleSummary.take(300),
                        "exitRuleSummary" to strategy.exitRuleSummary.take(300),
                        "stopLossPct" to strategy.stopLossPct.coerceIn(0.1, 50.0),
                        "takeProfitPct" to strategy.takeProfitPct.coerceIn(0.1, 200.0),
                        "trailingStopPct" to strategy.trailingStopPct.coerceIn(0.0, 50.0),
                        "positionSizePct" to strategy.positionSizePct.coerceIn(0.1, 25.0),
                        "maxOpenPositions" to strategy.maxOpenPositions.coerceIn(1L, 20L),
                        "maxDailyLossPct" to strategy.maxDailyLossPct.coerceIn(0.5, 15.0),
                        "active" to strategy.active,
                        "paperAutoEnabled" to strategy.paperAutoEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(strategy.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStrategyFlags(uid: String, strategyId: String, active: Boolean, paperAutoEnabled: Boolean): Result<Unit> {
        val path = "users/$uid/strategies/$strategyId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("strategies").document(strategyId).update(
                mapOf(
                    "active" to active,
                    "paperAutoEnabled" to paperAutoEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStrategy(uid: String, strategyId: String): Result<Unit> {
        val path = "users/$uid/strategies/$strategyId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("strategies").document(strategyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observePaperOrders(uid: String): Flow<List<PaperOrder>> =
        safeSnapshotsList(
            "users/$uid/paperOrders",
            uid,
            userDoc(uid).collection("paperOrders"),
            PaperOrder::class.java
        )

    fun observePaperPositions(uid: String): Flow<List<PaperPosition>> =
        safeSnapshotsList(
            "users/$uid/paperPositions",
            uid,
            userDoc(uid).collection("paperPositions"),
            PaperPosition::class.java
        )

    suspend fun executePaperOrderTransaction(
        uid: String,
        order: PaperOrder,
        fxRateToAccountCurrency: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        auditEventType: String = "PAPER_ORDER_FILLED",
        auditCategory: String = "PAPER"
    ): Result<Unit> {
        val safeOrderId = sanitizeDocId("ord_${order.clientOrderId}")
        val orderPath = "users/$uid/paperOrders/$safeOrderId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val rate = if (fxRateToAccountCurrency > 0.0) fxRateToAccountCurrency else 1.0
            val orderRef = userDoc(uid).collection("paperOrders").document(safeOrderId)
            val posId = sanitizeDocId("pos_${order.symbol}")
            val posRef = userDoc(uid).collection("paperPositions").document(posId)

            db.runTransaction { tx ->
                // Idempotency guard: prevent duplicate order execution
                val existingOrder = tx.get(orderRef)
                if (existingOrder.exists()) {
                    throw IllegalStateException("Duplicate order detected (${order.clientOrderId}).")
                }

                val userSnap = tx.get(userDoc(uid))
                val availBalance = userSnap.getDouble("paperAvailableBalance") ?: 0.0
                val realizedTotal = userSnap.getDouble("paperRealizedPnl") ?: 0.0
                val posSnap = tx.get(posRef)

                val execPrice = if (order.orderType == "MARKET") order.executedPrice else (order.limitPrice ?: order.executedPrice)
                val notionalAccount = order.quantity * execPrice * rate
                val feeAccount = notionalAccount * 0.0005

                if (order.orderType != "MARKET") {
                    // Pending LIMIT or STOP order
                    val pendingOrder = order.copy(
                        status = "PENDING",
                        executedPrice = 0.0,
                        tradingCost = 0.0
                    )
                    tx.set(orderRef, pendingOrder.toCreateMap())
                    return@runTransaction
                }

                val existingPos = if (posSnap.exists()) {
                    posSnap.toObject(PaperPosition::class.java)
                } else null

                if (order.side == "BUY") {
                    if (existingPos != null && existingPos.status == "OPEN" && existingPos.side == "SHORT") {
                        // Cover short position
                        val closeQty = minOf(order.quantity, existingPos.quantity)
                        val pnlAccount = (existingPos.avgEntryPrice - execPrice) * closeQty * rate - feeAccount
                        val marginRelease = existingPos.avgEntryPrice * closeQty * rate
                        val remaining = existingPos.quantity - closeQty
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance + marginRelease + pnlAccount).coerceAtLeast(0.0),
                                "paperRealizedPnl" to (realizedTotal + pnlAccount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (remaining <= 0.00001) {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to 0.0,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "status" to "CLOSED",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to remaining,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    } else {
                        // Open or add to LONG
                        val required = notionalAccount + feeAccount
                        if (required > availBalance) {
                            throw IllegalStateException("Insufficient paper balance for BUY order.")
                        }
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance - required).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (existingPos != null && existingPos.status == "OPEN" && existingPos.side == "LONG") {
                            val newQty = existingPos.quantity + order.quantity
                            val newAvg = ((existingPos.avgEntryPrice * existingPos.quantity) + (execPrice * order.quantity)) / newQty
                            tx.update(
                                posRef,
                                buildMap {
                                    put("quantity", newQty)
                                    put("avgEntryPrice", newAvg)
                                    if (stopLoss != null) put("stopLoss", stopLoss)
                                    if (takeProfit != null) put("takeProfit", takeProfit)
                                    put("updatedAt", FieldValue.serverTimestamp())
                                }
                            )
                        } else if (posSnap.exists()) {
                            tx.update(
                                posRef,
                                buildMap {
                                    put("side", "LONG")
                                    put("quantity", order.quantity)
                                    put("avgEntryPrice", execPrice)
                                    if (stopLoss != null) put("stopLoss", stopLoss)
                                    if (takeProfit != null) put("takeProfit", takeProfit)
                                    if (!order.strategyId.isNullOrBlank()) put("strategyId", order.strategyId.take(64))
                                    put("status", "OPEN")
                                    put("updatedAt", FieldValue.serverTimestamp())
                                }
                            )
                        } else {
                            val newPos = PaperPosition(
                                symbol = order.symbol,
                                market = order.market,
                                exchange = order.exchange,
                                side = "LONG",
                                quantity = order.quantity,
                                avgEntryPrice = execPrice,
                                stopLoss = stopLoss,
                                takeProfit = takeProfit,
                                realizedPnl = 0.0,
                                currency = order.currency,
                                status = "OPEN",
                                strategyId = order.strategyId
                            )
                            tx.set(posRef, newPos.toCreateMap())
                        }
                    }
                } else {
                    // SELL
                    if (existingPos != null && existingPos.status == "OPEN" && existingPos.side == "LONG") {
                        val closeQty = minOf(order.quantity, existingPos.quantity)
                        val proceeds = closeQty * execPrice * rate - feeAccount
                        val pnlAccount = (execPrice - existingPos.avgEntryPrice) * closeQty * rate - feeAccount
                        val remaining = existingPos.quantity - closeQty
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance + proceeds).coerceAtLeast(0.0),
                                "paperRealizedPnl" to (realizedTotal + pnlAccount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (remaining <= 0.00001) {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to 0.0,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "status" to "CLOSED",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to remaining,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    } else {
                        // Open SHORT position
                        val required = notionalAccount + feeAccount
                        if (required > availBalance) {
                            throw IllegalStateException("Insufficient margin balance for SHORT order.")
                        }
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance - required).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (posSnap.exists()) {
                            tx.update(
                                posRef,
                                buildMap {
                                    put("side", "SHORT")
                                    put("quantity", order.quantity)
                                    put("avgEntryPrice", execPrice)
                                    if (stopLoss != null) put("stopLoss", stopLoss)
                                    if (takeProfit != null) put("takeProfit", takeProfit)
                                    if (!order.strategyId.isNullOrBlank()) put("strategyId", order.strategyId.take(64))
                                    put("status", "OPEN")
                                    put("updatedAt", FieldValue.serverTimestamp())
                                }
                            )
                        } else {
                            val newPos = PaperPosition(
                                symbol = order.symbol,
                                market = order.market,
                                exchange = order.exchange,
                                side = "SHORT",
                                quantity = order.quantity,
                                avgEntryPrice = execPrice,
                                stopLoss = stopLoss,
                                takeProfit = takeProfit,
                                realizedPnl = 0.0,
                                currency = order.currency,
                                status = "OPEN",
                                strategyId = order.strategyId
                            )
                            tx.set(posRef, newPos.toCreateMap())
                        }
                    }
                }

                val filledOrder = order.copy(
                    status = "FILLED",
                    executedPrice = execPrice,
                    tradingCost = feeAccount
                )
                tx.set(orderRef, filledOrder.toCreateMap())
            }.await()

            appendAuditLog(
                uid,
                auditEventType,
                auditCategory,
                "${order.side} ${order.quantity} ${order.symbol} @ ${"%.2f".format(order.executedPrice)} ${order.currency} (${order.notes ?: ""})",
                if (auditEventType in listOf("STOP_LOSS", "TAKE_PROFIT")) "WARNING" else "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, orderPath)
            Result.failure(e)
        }
    }

    suspend fun fillPendingPaperOrderTransaction(
        uid: String,
        pendingOrder: PaperOrder,
        fillPrice: Double,
        fxRateToAccountCurrency: Double,
        fillReason: String
    ): Result<Unit> {
        val orderId = pendingOrder.id
        if (orderId.isBlank()) return Result.failure(IllegalArgumentException("Pending order id is blank"))
        val orderPath = "users/$uid/paperOrders/$orderId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val rate = if (fxRateToAccountCurrency > 0.0) fxRateToAccountCurrency else 1.0
            val orderRef = userDoc(uid).collection("paperOrders").document(orderId)
            val posId = sanitizeDocId("pos_${pendingOrder.symbol}")
            val posRef = userDoc(uid).collection("paperPositions").document(posId)

            val notionalAccount = pendingOrder.quantity * fillPrice * rate
            val feeAccount = notionalAccount * 0.0005

            db.runTransaction { tx ->
                val orderSnap = tx.get(orderRef)
                if (!orderSnap.exists() || orderSnap.getString("status") != "PENDING") {
                    throw IllegalStateException("Order $orderId is no longer PENDING.")
                }

                val userSnap = tx.get(userDoc(uid))
                val availBalance = userSnap.getDouble("paperAvailableBalance") ?: 0.0
                val realizedTotal = userSnap.getDouble("paperRealizedPnl") ?: 0.0
                val posSnap = tx.get(posRef)
                val existingPos = if (posSnap.exists()) {
                    posSnap.toObject(PaperPosition::class.java)
                } else null

                if (pendingOrder.side == "BUY") {
                    if (existingPos != null && existingPos.status == "OPEN" && existingPos.side == "SHORT") {
                        val closeQty = minOf(pendingOrder.quantity, existingPos.quantity)
                        val pnlAccount = (existingPos.avgEntryPrice - fillPrice) * closeQty * rate - feeAccount
                        val marginRelease = existingPos.avgEntryPrice * closeQty * rate
                        val remaining = existingPos.quantity - closeQty
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance + marginRelease + pnlAccount).coerceAtLeast(0.0),
                                "paperRealizedPnl" to (realizedTotal + pnlAccount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (remaining <= 0.00001) {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to 0.0,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "status" to "CLOSED",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to remaining,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    } else {
                        val required = notionalAccount + feeAccount
                        if (required > availBalance) {
                            throw IllegalStateException("Insufficient paper balance for pending BUY fill.")
                        }
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance - required).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (existingPos != null && existingPos.status == "OPEN" && existingPos.side == "LONG") {
                            val newQty = existingPos.quantity + pendingOrder.quantity
                            val newAvg = ((existingPos.avgEntryPrice * existingPos.quantity) + (fillPrice * pendingOrder.quantity)) / newQty
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to newQty,
                                    "avgEntryPrice" to newAvg,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else if (posSnap.exists()) {
                            tx.update(
                                posRef,
                                buildMap {
                                    put("side", "LONG")
                                    put("quantity", pendingOrder.quantity)
                                    put("avgEntryPrice", fillPrice)
                                    if (!pendingOrder.strategyId.isNullOrBlank()) put("strategyId", pendingOrder.strategyId.take(64))
                                    put("status", "OPEN")
                                    put("updatedAt", FieldValue.serverTimestamp())
                                }
                            )
                        } else {
                            val newPos = PaperPosition(
                                symbol = pendingOrder.symbol,
                                market = pendingOrder.market,
                                exchange = pendingOrder.exchange,
                                side = "LONG",
                                quantity = pendingOrder.quantity,
                                avgEntryPrice = fillPrice,
                                realizedPnl = 0.0,
                                currency = pendingOrder.currency,
                                status = "OPEN",
                                strategyId = pendingOrder.strategyId
                            )
                            tx.set(posRef, newPos.toCreateMap())
                        }
                    }
                } else {
                    if (existingPos != null && existingPos.status == "OPEN" && existingPos.side == "LONG") {
                        val closeQty = minOf(pendingOrder.quantity, existingPos.quantity)
                        val proceeds = closeQty * fillPrice * rate - feeAccount
                        val pnlAccount = (fillPrice - existingPos.avgEntryPrice) * closeQty * rate - feeAccount
                        val remaining = existingPos.quantity - closeQty
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance + proceeds).coerceAtLeast(0.0),
                                "paperRealizedPnl" to (realizedTotal + pnlAccount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (remaining <= 0.00001) {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to 0.0,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "status" to "CLOSED",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.update(
                                posRef,
                                mapOf(
                                    "quantity" to remaining,
                                    "realizedPnl" to (existingPos.realizedPnl + pnlAccount),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    } else {
                        val required = notionalAccount + feeAccount
                        if (required > availBalance) {
                            throw IllegalStateException("Insufficient margin balance for pending SHORT fill.")
                        }
                        tx.update(
                            userDoc(uid),
                            mapOf(
                                "paperAvailableBalance" to (availBalance - required).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (posSnap.exists()) {
                            tx.update(
                                posRef,
                                buildMap {
                                    put("side", "SHORT")
                                    put("quantity", pendingOrder.quantity)
                                    put("avgEntryPrice", fillPrice)
                                    if (!pendingOrder.strategyId.isNullOrBlank()) put("strategyId", pendingOrder.strategyId.take(64))
                                    put("status", "OPEN")
                                    put("updatedAt", FieldValue.serverTimestamp())
                                }
                            )
                        } else {
                            val newPos = PaperPosition(
                                symbol = pendingOrder.symbol,
                                market = pendingOrder.market,
                                exchange = pendingOrder.exchange,
                                side = "SHORT",
                                quantity = pendingOrder.quantity,
                                avgEntryPrice = fillPrice,
                                realizedPnl = 0.0,
                                currency = pendingOrder.currency,
                                status = "OPEN",
                                strategyId = pendingOrder.strategyId
                            )
                            tx.set(posRef, newPos.toCreateMap())
                        }
                    }
                }

                val mergedNotes = listOfNotNull(pendingOrder.notes?.takeIf { it.isNotBlank() }, fillReason)
                    .joinToString(" | ")
                    .take(300)
                tx.update(
                    orderRef,
                    mapOf(
                        "status" to "FILLED",
                        "executedPrice" to fillPrice,
                        "tradingCost" to feeAccount,
                        "notes" to mergedNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            appendAuditLog(
                uid,
                "PENDING_ORDER_FILLED",
                "PAPER",
                "$fillReason: ${pendingOrder.side} ${pendingOrder.quantity} ${pendingOrder.symbol} @ ${"%.2f".format(fillPrice)} ${pendingOrder.currency}",
                "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, orderPath)
            Result.failure(e)
        }
    }

    suspend fun cancelPendingOrder(uid: String, orderId: String): Result<Unit> {
        val path = "users/$uid/paperOrders/$orderId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("paperOrders").document(orderId).update(
                mapOf(
                    "status" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeBacktestRuns(uid: String): Flow<List<BacktestRun>> =
        safeSnapshotsList(
            "users/$uid/backtestRuns",
            uid,
            userDoc(uid).collection("backtestRuns"),
            BacktestRun::class.java
        )

    suspend fun saveBacktestRun(uid: String, run: BacktestRun): Result<Unit> {
        val docId = "bt_${UUID.randomUUID().toString().take(8)}"
        val path = "users/$uid/backtestRuns/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("backtestRuns").document(docId).set(run.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAiAnalyses(uid: String): Flow<List<SavedAiAnalysis>> =
        safeSnapshotsList(
            "users/$uid/aiAnalyses",
            uid,
            userDoc(uid).collection("aiAnalyses"),
            SavedAiAnalysis::class.java
        )

    suspend fun saveAiAnalysis(uid: String, analysis: SavedAiAnalysis): Result<Unit> {
        val docId = "ai_${UUID.randomUUID().toString().take(8)}"
        val path = "users/$uid/aiAnalyses/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("aiAnalyses").document(docId).set(analysis.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAlerts(uid: String): Flow<List<PriceAlert>> =
        safeSnapshotsList(
            "users/$uid/alerts",
            uid,
            userDoc(uid).collection("alerts"),
            PriceAlert::class.java
        )

    suspend fun addAlert(uid: String, alert: PriceAlert): Result<Unit> {
        val docId = "alt_${UUID.randomUUID().toString().take(8)}"
        val path = "users/$uid/alerts/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("alerts").document(docId).set(alert.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAlert(uid: String, alertId: String, active: Boolean): Result<Unit> {
        val path = "users/$uid/alerts/$alertId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("alerts").document(alertId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(uid: String, alertId: String): Result<Unit> {
        val path = "users/$uid/alerts/$alertId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            userDoc(uid).collection("alerts").document(alertId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeBrokerConnections(uid: String): Flow<List<BrokerConnection>> =
        safeSnapshotsList(
            "users/$uid/brokerConnections",
            uid,
            userDoc(uid).collection("brokerConnections"),
            BrokerConnection::class.java
        )

    suspend fun upsertBrokerConnection(uid: String, docId: String, conn: BrokerConnection): Result<Unit> {
        val safeId = sanitizeDocId(docId)
        val path = "users/$uid/brokerConnections/$safeId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val ref = userDoc(uid).collection("brokerConnections").document(safeId)
            val snap = ref.get().await()
            // Live execution remains disabled unless verified; environmentMode constrained to SANDBOX or LIVE_DISABLED
            val safeEnv = if (conn.environmentMode == "SANDBOX") "SANDBOX" else "LIVE_DISABLED"
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "environmentMode" to safeEnv,
                        "connected" to conn.connected,
                        "liveTradingOptIn" to conn.liveTradingOptIn,
                        "complianceVerified" to conn.complianceVerified,
                        "apiKeyLabel" to conn.apiKeyLabel.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(conn.copy(environmentMode = safeEnv).toCreateMap()).await()
            }
            appendAuditLog(uid, "BROKER_CONFIG_UPDATED", "BROKER", "Updated ${conn.brokerName} ($safeEnv, connected=${conn.connected})", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(uid: String): Flow<List<AuditLogEntry>> =
        safeSnapshotsList(
            "users/$uid/auditLogs",
            uid,
            userDoc(uid).collection("auditLogs"),
            AuditLogEntry::class.java
        )

    suspend fun appendAuditLog(
        uid: String,
        eventType: String,
        category: String,
        message: String,
        severity: String = "INFO"
    ): Result<Unit> {
        val docId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val path = "users/$uid/auditLogs/$docId"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val entry = AuditLogEntry(
                eventType = eventType,
                category = category,
                message = message,
                severity = severity
            )
            userDoc(uid).collection("auditLogs").document(docId).set(entry.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "doc" }
}
