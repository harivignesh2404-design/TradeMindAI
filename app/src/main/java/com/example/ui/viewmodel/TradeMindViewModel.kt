package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AiMarketAnalysis
import com.example.core.model.AuditLogEntry
import com.example.core.model.BacktestConfig
import com.example.core.model.BacktestReport
import com.example.core.model.BacktestRun
import com.example.core.model.BrokerConnection
import com.example.core.model.Candle
import com.example.core.model.ChatMessage
import com.example.core.model.DataFeedSource
import com.example.core.model.MarketCategory
import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.MlPredictionResult
import com.example.core.model.OrderBookSnapshot
import com.example.core.model.PaperOrder
import com.example.core.model.PaperPosition
import com.example.core.model.PriceAlert
import com.example.core.model.ProviderHealth
import com.example.core.model.RiskEvaluationResult
import com.example.core.model.SavedAiAnalysis
import com.example.core.model.TechnicalSnapshot
import com.example.core.model.Timeframe
import com.example.core.model.TradingSignal
import com.example.core.model.TradingStrategy
import com.example.core.model.UserProfile
import com.example.core.model.WatchlistItem
import com.example.data.ai.GeminiAiRepository
import com.example.data.firestore.TradeMindFirestoreRepository
import com.example.data.firestore.UiState
import com.example.data.market.MarketCatalog
import com.example.data.market.MarketDataRepository
import com.example.domain.backtest.BacktestingEngine
import com.example.domain.execution.PositionMonitor
import com.example.domain.ml.MlPredictionEngine
import com.example.domain.risk.RiskManagementEngine
import com.example.domain.signals.SignalGeneratorEngine
import com.example.domain.ta.TechnicalAnalysisEngine
import com.example.worker.AutomatedPaperScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class TradeMindViewModel(
    private val firestoreRepo: TradeMindFirestoreRepository,
    private val marketRepo: MarketDataRepository,
    private val aiRepo: GeminiAiRepository,
    val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val appContext: Context? = null
) : ViewModel() {

    companion object {
        private const val TAG = "TradeMindVM"
        private const val STOP_TIMEOUT_MS = 5000L
        const val DEFAULT_SLIPPAGE_PCT = 0.05
        const val DEFAULT_SPREAD_PCT = 0.02
    }

    private val positionMonitor = PositionMonitor(firestoreRepo, marketRepo)

    private fun <T> observeWrapped(flow: kotlinx.coroutines.flow.Flow<T>, label: String): StateFlow<UiState<T>> =
        flow
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        observeWrapped(firestoreRepo.observeUserProfile(currentUserId), "profile")

    val watchlistState: StateFlow<UiState<List<WatchlistItem>>> =
        observeWrapped(firestoreRepo.observeWatchlist(currentUserId), "watchlist")

    val strategiesState: StateFlow<UiState<List<TradingStrategy>>> =
        observeWrapped(firestoreRepo.observeStrategies(currentUserId), "strategies")

    val paperOrdersState: StateFlow<UiState<List<PaperOrder>>> =
        observeWrapped(firestoreRepo.observePaperOrders(currentUserId), "paperOrders")

    val paperPositionsState: StateFlow<UiState<List<PaperPosition>>> =
        observeWrapped(firestoreRepo.observePaperPositions(currentUserId), "paperPositions")

    val backtestRunsState: StateFlow<UiState<List<BacktestRun>>> =
        observeWrapped(firestoreRepo.observeBacktestRuns(currentUserId), "backtestRuns")

    val aiAnalysesState: StateFlow<UiState<List<SavedAiAnalysis>>> =
        observeWrapped(firestoreRepo.observeAiAnalyses(currentUserId), "aiAnalyses")

    val alertsState: StateFlow<UiState<List<PriceAlert>>> =
        observeWrapped(firestoreRepo.observeAlerts(currentUserId), "alerts")

    val brokerConnectionsState: StateFlow<UiState<List<BrokerConnection>>> =
        observeWrapped(firestoreRepo.observeBrokerConnections(currentUserId), "brokerConnections")

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> =
        observeWrapped(firestoreRepo.observeAuditLogs(currentUserId), "auditLogs")

    private val _selectedMarket = MutableStateFlow(MarketCategory.ALL)
    val selectedMarket: StateFlow<MarketCategory> = _selectedMarket.asStateFlow()

    private val _selectedInstrument = MutableStateFlow(MarketCatalog.findInstrument("BTCUSDT"))
    val selectedInstrument: StateFlow<MarketInstrument> = _selectedInstrument.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(Timeframe.H1)
    val selectedTimeframe: StateFlow<Timeframe> = _selectedTimeframe.asStateFlow()

    private val _quotes = MutableStateFlow<Map<String, MarketQuote>>(emptyMap())
    val quotes: StateFlow<Map<String, MarketQuote>> = _quotes.asStateFlow()

    private val _isLoadingMarket = MutableStateFlow(true)
    val isLoadingMarket: StateFlow<Boolean> = _isLoadingMarket.asStateFlow()

    private val _candles = MutableStateFlow<List<Candle>>(emptyList())
    val candles: StateFlow<List<Candle>> = _candles.asStateFlow()

    private val _candleFeedSource = MutableStateFlow(DataFeedSource.DEMO_SYNTHETIC)
    val candleFeedSource: StateFlow<DataFeedSource> = _candleFeedSource.asStateFlow()

    private val _orderBook = MutableStateFlow<OrderBookSnapshot?>(null)
    val orderBook: StateFlow<OrderBookSnapshot?> = _orderBook.asStateFlow()

    private val _technicalSnapshot = MutableStateFlow<TechnicalSnapshot?>(null)
    val technicalSnapshot: StateFlow<TechnicalSnapshot?> = _technicalSnapshot.asStateFlow()

    private val _mlPrediction = MutableStateFlow<MlPredictionResult?>(null)
    val mlPrediction: StateFlow<MlPredictionResult?> = _mlPrediction.asStateFlow()

    private val _activeSignal = MutableStateFlow<TradingSignal?>(null)
    val activeSignal: StateFlow<TradingSignal?> = _activeSignal.asStateFlow()

    private val _allSignals = MutableStateFlow<List<TradingSignal>>(emptyList())
    val allSignals: StateFlow<List<TradingSignal>> = _allSignals.asStateFlow()

    private val _providerHealth = MutableStateFlow<List<ProviderHealth>>(emptyList())
    val providerHealth: StateFlow<List<ProviderHealth>> = _providerHealth.asStateFlow()

    private val _aiAnalystState = MutableStateFlow<UiState<AiMarketAnalysis>?>(null)
    val aiAnalystState: StateFlow<UiState<AiMarketAnalysis>?> = _aiAnalystState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                id = "welcome",
                role = "assistant",
                content = "TradeMind Assistant ready. Ask about any tracked market, technical indicators, portfolio risk, strategy design, or backtest metrics."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _backtestReport = MutableStateFlow<BacktestReport?>(null)
    val backtestReport: StateFlow<BacktestReport?> = _backtestReport.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _savedScreenerFilter = MutableStateFlow("ALL")
    val savedScreenerFilter: StateFlow<String> = _savedScreenerFilter.asStateFlow()

    val isBackgroundAutomationEnabled: StateFlow<Boolean> = if (appContext != null) {
        AutomatedPaperScheduler.isScheduledFlow(appContext)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = false
            )
    } else {
        MutableStateFlow(false).asStateFlow()
    }

    init {
        viewModelScope.launch {
            firestoreRepo.ensureUserInitialized(currentUserId, userDisplayName, userEmail)
            marketRepo.getUsdToInr()
            refreshMarketDataInternal()
            refreshProviderHealth()
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun selectMarketCategory(category: MarketCategory) {
        _selectedMarket.value = category
    }

    fun selectInstrument(symbol: String) {
        val inst = MarketCatalog.findInstrument(symbol)
        _selectedInstrument.value = inst
        viewModelScope.launch {
            loadInstrumentAnalytics(inst, _selectedTimeframe.value)
        }
    }

    fun selectTimeframe(timeframe: Timeframe) {
        _selectedTimeframe.value = timeframe
        viewModelScope.launch {
            loadInstrumentAnalytics(_selectedInstrument.value, timeframe)
        }
    }

    fun refreshAllMarketData() {
        viewModelScope.launch {
            refreshMarketDataInternal()
        }
    }

    private suspend fun refreshMarketDataInternal() {
        _isLoadingMarket.value = true
        try {
            val list = marketRepo.fetchAllQuotes()
            val quotesMap = list.associateBy { it.symbol }
            _quotes.value = quotesMap
            loadInstrumentAnalytics(_selectedInstrument.value, _selectedTimeframe.value)
            refreshMultiMarketSignals(list)

            val (stopsClosed, pendingFilled) = positionMonitor.checkStopsAndPendingFills(currentUserId, quotesMap)
            if (stopsClosed > 0 || pendingFilled > 0) {
                val parts = buildList {
                    if (stopsClosed > 0) add("$stopsClosed SL/TP exit(s)")
                    if (pendingFilled > 0) add("$pendingFilled pending order fill(s)")
                }
                _statusBanner.value = "Execution Engine processed ${parts.joinToString(" & ")}."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed refreshing market data", e)
            _statusBanner.value = "Market refresh error: ${e.localizedMessage ?: "Network issue"}"
        } finally {
            _isLoadingMarket.value = false
        }
    }

    fun checkStops() {
        viewModelScope.launch {
            try {
                val quotesMap = _quotes.value.ifEmpty {
                    val fetched = marketRepo.fetchAllQuotes().associateBy { it.symbol }
                    _quotes.value = fetched
                    fetched
                }
                val closed = positionMonitor.checkStops(currentUserId, quotesMap)
                if (closed > 0) {
                    _statusBanner.value = "Position Monitor closed $closed position(s) at SL/TP."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "checkStops skipped/failed", e)
            }
        }
    }

    private suspend fun loadInstrumentAnalytics(instrument: MarketInstrument, timeframe: Timeframe) {
        val (loadedCandles, source) = marketRepo.fetchCandles(instrument, timeframe, 140)
        _candles.value = loadedCandles
        _candleFeedSource.value = source
        _orderBook.value = marketRepo.fetchOrderBook(instrument)

        val quote = _quotes.value[instrument.symbol] ?: marketRepo.fetchQuote(instrument)
        val snap = TechnicalAnalysisEngine.analyze(instrument.symbol, timeframe, loadedCandles)
        val ml = MlPredictionEngine.predict(instrument.symbol, instrument.market, timeframe, loadedCandles, snap)
        val sig = SignalGeneratorEngine.generateSignal(instrument, quote, snap, ml)

        _technicalSnapshot.value = snap
        _mlPrediction.value = ml
        _activeSignal.value = sig
    }

    private suspend fun refreshMultiMarketSignals(quotesList: List<MarketQuote>) {
        val signals = quotesList.take(10).map { quote ->
            val inst = MarketCatalog.findInstrument(quote.symbol)
            val (c, _) = marketRepo.fetchCandles(inst, Timeframe.H1, 90)
            val snap = TechnicalAnalysisEngine.analyze(inst.symbol, Timeframe.H1, c)
            val ml = MlPredictionEngine.predict(inst.symbol, inst.market, Timeframe.H1, c, snap)
            SignalGeneratorEngine.generateSignal(inst, quote, snap, ml)
        }
        _allSignals.value = signals
    }

    fun refreshProviderHealth() {
        viewModelScope.launch {
            _providerHealth.value = marketRepo.checkAllProviderHealth()
        }
    }

    fun runGeminiAnalysis() {
        val inst = _selectedInstrument.value
        val quote = _quotes.value[inst.symbol]
        val snap = _technicalSnapshot.value
        val ml = _mlPrediction.value
        val sig = _activeSignal.value
        if (quote == null || snap == null || ml == null || sig == null) {
            _aiAnalystState.value = UiState.Error("Market data is still loading for ${inst.symbol}.")
            return
        }
        viewModelScope.launch {
            _aiAnalystState.value = UiState.Loading
            try {
                val analysis = aiRepo.generateStructuredAnalysis(quote, snap, ml, sig)
                _aiAnalystState.value = UiState.Success(analysis)
                firestoreRepo.saveAiAnalysis(
                    currentUserId,
                    SavedAiAnalysis(
                        instrument = analysis.instrument,
                        market = analysis.market,
                        timeframe = analysis.timeframe,
                        dataTimestamp = analysis.dataTimestamp,
                        marketTrend = analysis.marketTrend,
                        sentiment = analysis.sentiment,
                        potentialSetup = analysis.potentialSetup,
                        explanation = analysis.explanation
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini structured analysis timed out", e)
                _aiAnalystState.value = UiState.Error("Gemini analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini structured analysis failed", e)
                _aiAnalystState.value = UiState.Error(e.localizedMessage ?: "Gemini analysis failed.")
            }
        }
    }

    fun sendAssistantMessage(userText: String) {
        if (userText.isBlank() || _isChatStreaming.value) return
        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), role = "user", content = userText.trim())
        val assistantId = UUID.randomUUID().toString()
        _chatMessages.value = _chatMessages.value + userMsg + ChatMessage(id = assistantId, role = "assistant", content = "")
        _isChatStreaming.value = true
        _chatError.value = null

        val profile = (profileState.value as? UiState.Success)?.data
        val positions = (paperPositionsState.value as? UiState.Success)?.data.orEmpty().filter { it.status == "OPEN" }
        val inst = _selectedInstrument.value
        val quote = _quotes.value[inst.symbol]
        val snap = _technicalSnapshot.value
        val sig = _activeSignal.value
        val bt = _backtestReport.value

        val contextSummary = buildString {
            appendLine("Active Instrument: ${inst.symbol} (${inst.market.label}, ${inst.exchange}), Timeframe: ${_selectedTimeframe.value.label}")
            if (quote != null) {
                appendLine("Verified Price: ${quote.currentPrice} ${quote.currency}, Change: ${"%.2f".format(quote.changePercent)}%, Feed: ${quote.feedSource.label}")
            }
            if (snap != null) {
                appendLine("Indicators: RSI=${snap.rsi14?.let { "%.1f".format(it) } ?: "N/A"}, EMA9=${snap.ema9?.let { "%.2f".format(it) } ?: "N/A"}, EMA21=${snap.ema21?.let { "%.2f".format(it) } ?: "N/A"}, MACD Hist=${snap.macdHistogram?.let { "%.3f".format(it) } ?: "N/A"}")
            }
            if (sig != null) {
                appendLine("Signal Engine: ${sig.action.label} (Confidence ${sig.confidenceScore}/100, SL=${"%.2f".format(sig.stopLoss)}, R:R=${"%.2f".format(sig.riskRewardRatio)})")
            }
            if (profile != null) {
                appendLine("Paper Account: ${profile.baseCurrency}, Available=${"%.2f".format(profile.paperAvailableBalance)}, RealizedPnL=${"%.2f".format(profile.paperRealizedPnl)}, OpenPositions=${positions.size}/${profile.maxOpenPositions}, KillSwitch=${profile.killSwitchActive}")
            }
            if (bt != null) {
                appendLine("Last Backtest (${bt.config.strategyName} on ${bt.config.symbol}): NetReturn=${"%.2f".format(bt.netReturnPct)}%, WinRate=${"%.1f".format(bt.winRatePct)}%, MaxDD=${"%.2f".format(bt.maxDrawdownPct)}%, Sharpe=${"%.2f".format(bt.sharpeRatio)}")
            }
        }

        viewModelScope.launch {
            try {
                val finalReply = aiRepo.streamAssistantReply(userText.trim(), contextSummary) { partial ->
                    _chatMessages.value = _chatMessages.value.map {
                        if (it.id == assistantId) it.copy(content = partial) else it
                    }
                }
                _chatMessages.value = _chatMessages.value.map {
                    if (it.id == assistantId) it.copy(content = finalReply) else it
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant stream timed out", e)
                _chatError.value = "Assistant response timed out. Please try again."
                _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantId && it.content.isBlank() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant stream failed", e)
                _chatError.value = e.localizedMessage ?: "Assistant failed."
                _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantId && it.content.isBlank() }
            } finally {
                _isChatStreaming.value = false
            }
        }
    }

    fun placePaperOrder(
        symbol: String,
        side: String,
        orderType: String,
        quantity: Double,
        limitPrice: Double?,
        stopPrice: Double?,
        stopLossPrice: Double?,
        takeProfitPrice: Double?,
        strategyId: String? = null,
        slippagePct: Double = DEFAULT_SLIPPAGE_PCT,
        spreadPct: Double = DEFAULT_SPREAD_PCT
    ) {
        viewModelScope.launch {
            submitPaperOrder(
                symbol = symbol,
                side = side,
                orderType = orderType,
                quantity = quantity,
                limitPrice = limitPrice,
                stopPrice = stopPrice,
                stopLossPrice = stopLossPrice,
                takeProfitPrice = takeProfitPrice,
                strategyId = strategyId,
                slippagePct = slippagePct,
                spreadPct = spreadPct
            )
        }
    }

    private suspend fun submitPaperOrder(
        symbol: String,
        side: String,
        orderType: String,
        quantity: Double,
        limitPrice: Double?,
        stopPrice: Double?,
        stopLossPrice: Double?,
        takeProfitPrice: Double?,
        strategyId: String? = null,
        slippagePct: Double = DEFAULT_SLIPPAGE_PCT,
        spreadPct: Double = DEFAULT_SPREAD_PCT
    ): Boolean {
        val profile = firestoreRepo.getUserProfileOnce(currentUserId)
            ?: (profileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile not loaded yet."
            return false
        }
        val inst = MarketCatalog.findInstrument(symbol)
        val quote = _quotes.value[symbol] ?: marketRepo.fetchQuote(inst)
        val openPositions = firestoreRepo.getOpenPositionsOnce(currentUserId)
        val fxRate = marketRepo.getFxConversionRate(inst.currency, profile.baseCurrency)

        val basePrice = quote.currentPrice
        val execPrice = if (orderType == "MARKET") {
            RiskManagementEngine.applySlippageAndSpread(basePrice, side, slippagePct, spreadPct)
        } else {
            basePrice
        }
        val evalQuote = if (orderType == "MARKET") quote.copy(currentPrice = execPrice) else quote

        val riskCheck = RiskManagementEngine.evaluateOrder(
            profile = profile,
            instrument = inst,
            quote = evalQuote,
            side = side,
            requestedQuantity = quantity,
            stopLossPrice = stopLossPrice,
            openPositions = openPositions,
            dailyRealizedLossInAccountCurrency = profile.paperRealizedPnl,
            fxRateToAccountCurrency = fxRate
        )

        return when (riskCheck) {
            is RiskEvaluationResult.Rejected -> {
                val reasonText = riskCheck.reasons.joinToString(" | ")
                _statusBanner.value = "Risk Gate Blocked: $reasonText"
                firestoreRepo.appendAuditLog(
                    currentUserId,
                    "RISK_ORDER_BLOCKED",
                    "RISK",
                    "Blocked $side $quantity $symbol: $reasonText",
                    "WARNING"
                )
                false
            }
            is RiskEvaluationResult.Approved -> {
                val notesPrefix = if (strategyId != null) "Automated paper execution" else "Manual paper order"
                val slippageNote = if (orderType == "MARKET") {
                    "Slippage ${"%.2f".format(slippagePct)}%, Spread ${"%.2f".format(spreadPct)}%"
                } else {
                    "Pending $orderType (configured slippage ${"%.2f".format(slippagePct)}%)"
                }
                val order = PaperOrder(
                    clientOrderId = UUID.randomUUID().toString().take(16),
                    symbol = inst.symbol,
                    market = inst.market.name,
                    exchange = inst.exchange,
                    side = side,
                    orderType = orderType,
                    quantity = quantity,
                    limitPrice = limitPrice,
                    stopPrice = stopPrice,
                    executedPrice = if (orderType == "MARKET") execPrice else 0.0,
                    tradingCost = riskCheck.estimatedCostInAccountCurrency,
                    status = if (orderType == "MARKET") "FILLED" else "PENDING",
                    strategyId = strategyId,
                    currency = inst.currency,
                    notes = "$notesPrefix | $slippageNote"
                )
                val res = firestoreRepo.executePaperOrderTransaction(
                    uid = currentUserId,
                    order = order,
                    fxRateToAccountCurrency = fxRate,
                    stopLoss = stopLossPrice,
                    takeProfit = takeProfitPrice
                )
                _statusBanner.value = if (res.isSuccess) {
                    val priceLabel = if (orderType == "MARKET") execPrice else (limitPrice ?: stopPrice ?: execPrice)
                    "Order ${order.status}: $side $quantity ${inst.symbol} @ ${"%.2f".format(priceLabel)}"
                } else {
                    "Order failed: ${res.exceptionOrNull()?.localizedMessage ?: "Transaction error"}"
                }
                res.isSuccess
            }
        }
    }

    fun runAutomatedPaperCycle() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (profile.killSwitchActive) {
            _statusBanner.value = "Automation halted: Emergency Kill Switch is active."
            return
        }
        if (profile.automatedMode != "AUTOMATED_PAPER") {
            _statusBanner.value = "Switch Automation Mode to AUTOMATED_PAPER first."
            return
        }
        val activeStrategies = (strategiesState.value as? UiState.Success)?.data
            .orEmpty()
            .filter { it.active && it.paperAutoEnabled }

        if (activeStrategies.isEmpty()) {
            _statusBanner.value = "No strategies have Auto-Paper enabled."
            return
        }

        viewModelScope.launch {
            var evaluated = 0
            var ordersAttempted = 0
            for (strat in activeStrategies) {
                val inst = MarketCatalog.findInstrument(strat.instrumentSymbol)
                val quote = _quotes.value[inst.symbol] ?: marketRepo.fetchQuote(inst)
                val tf = Timeframe.fromCode(strat.timeframe)
                val (c, _) = marketRepo.fetchCandles(inst, tf, 100)
                val snap = TechnicalAnalysisEngine.analyze(
                    inst.symbol, tf, c,
                    fastEmaPeriod = strat.primaryPeriod.toInt(),
                    slowEmaPeriod = strat.secondaryPeriod.toInt()
                )
                val ml = MlPredictionEngine.predict(inst.symbol, inst.market, tf, c, snap)
                val sig = SignalGeneratorEngine.generateSignal(inst, quote, snap, ml)
                evaluated++
                if (sig.action.name in listOf("BUY", "SELL")) {
                    val fx = marketRepo.getFxConversionRate(inst.currency, profile.baseCurrency)
                    val riskBudget = profile.paperAvailableBalance * (profile.riskPerTradePct / 100.0)
                    val qty = (riskBudget / (quote.currentPrice * fx * (strat.stopLossPct / 100.0))).coerceAtLeast(0.01)
                    val roundedQty = kotlin.math.round(qty * 100.0) / 100.0
                    val executed = submitPaperOrder(
                        symbol = inst.symbol,
                        side = sig.action.name,
                        orderType = "MARKET",
                        quantity = roundedQty,
                        limitPrice = null,
                        stopPrice = null,
                        stopLossPrice = sig.stopLoss,
                        takeProfitPrice = sig.targetLevels.firstOrNull(),
                        strategyId = strat.id
                    )
                    if (executed) ordersAttempted++
                }
            }
            firestoreRepo.appendAuditLog(
                currentUserId,
                "AUTO_PAPER_CYCLE",
                "EXECUTION",
                "Evaluated $evaluated auto-paper strategies; $ordersAttempted order proposals routed through Risk Engine.",
                "INFO"
            )
            if (ordersAttempted == 0) {
                _statusBanner.value = "Evaluated $evaluated strategies: conditions currently HOLD/neutral."
            }
        }
    }

    fun toggleBackgroundAutomation(enabled: Boolean) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            if (enabled) {
                AutomatedPaperScheduler.schedule(ctx)
                firestoreRepo.appendAuditLog(
                    currentUserId,
                    "BACKGROUND_WORKER_ENABLED",
                    "EXECUTION",
                    "Scheduled 15-minute WorkManager AutomatedPaperWorker (paper-only, risk-gated).",
                    "INFO"
                )
                _statusBanner.value = "Background Auto-Paper Worker scheduled (every 15 min)."
            } else {
                AutomatedPaperScheduler.cancel(ctx)
                firestoreRepo.appendAuditLog(
                    currentUserId,
                    "BACKGROUND_WORKER_DISABLED",
                    "EXECUTION",
                    "Cancelled WorkManager AutomatedPaperWorker.",
                    "INFO"
                )
                _statusBanner.value = "Background Auto-Paper Worker disabled."
            }
        }
    }

    fun runBacktest(config: BacktestConfig) {
        viewModelScope.launch {
            val inst = MarketCatalog.findInstrument(config.symbol)
            val (c, _) = marketRepo.fetchCandles(inst, config.timeframe, 220)
            val report = BacktestingEngine.runBacktest(config, c)
            _backtestReport.value = report
            firestoreRepo.saveBacktestRun(
                currentUserId,
                BacktestRun(
                    strategyName = config.strategyName,
                    symbol = config.symbol,
                    market = config.market.name,
                    timeframe = config.timeframe.code,
                    initialCapital = config.initialCapital,
                    netProfit = report.netProfit,
                    netReturnPct = report.netReturnPct,
                    winRatePct = report.winRatePct,
                    maxDrawdownPct = report.maxDrawdownPct,
                    sharpeRatio = report.sharpeRatio,
                    sortinoRatio = report.sortinoRatio,
                    profitFactor = report.profitFactor,
                    totalTrades = report.totalTrades.toLong(),
                    expectancy = report.expectancy
                )
            )
        }
    }

    fun addToWatchlist(instrument: MarketInstrument) {
        viewModelScope.launch {
            val res = firestoreRepo.addToWatchlist(
                currentUserId,
                WatchlistItem(
                    symbol = instrument.symbol,
                    market = instrument.market.name,
                    exchange = instrument.exchange,
                    notes = instrument.displayName
                )
            )
            _statusBanner.value = if (res.isSuccess) "Added ${instrument.symbol} to Watchlist" else "Failed adding to watchlist"
        }
    }

    fun removeFromWatchlist(docId: String) {
        viewModelScope.launch { firestoreRepo.removeFromWatchlist(currentUserId, docId) }
    }

    fun saveStrategy(strategy: TradingStrategy) {
        viewModelScope.launch {
            val res = firestoreRepo.saveStrategy(currentUserId, strategy)
            _statusBanner.value = if (res.isSuccess) "Saved strategy: ${strategy.name}" else "Failed saving strategy"
        }
    }

    fun toggleStrategy(strategy: TradingStrategy, active: Boolean, autoPaper: Boolean) {
        viewModelScope.launch {
            firestoreRepo.toggleStrategyFlags(currentUserId, strategy.id, active, autoPaper)
        }
    }

    fun deleteStrategy(strategyId: String) {
        viewModelScope.launch { firestoreRepo.deleteStrategy(currentUserId, strategyId) }
    }

    fun cancelPendingOrder(orderId: String) {
        viewModelScope.launch { firestoreRepo.cancelPendingOrder(currentUserId, orderId) }
    }

    fun toggleKillSwitch(active: Boolean) {
        viewModelScope.launch {
            firestoreRepo.setKillSwitch(currentUserId, active)
            _statusBanner.value = if (active) "KILL SWITCH ENGAGED: Automated trading halted" else "Kill Switch cleared"
        }
    }

    fun setAutomatedMode(mode: String) {
        viewModelScope.launch { firestoreRepo.setAutomatedMode(currentUserId, mode) }
    }

    fun updateRiskSettings(currency: String, riskPct: Double, dailyLossPct: Double, maxPos: Long) {
        viewModelScope.launch {
            val res = firestoreRepo.updateRiskAndCurrencySettings(currentUserId, currency, riskPct, dailyLossPct, maxPos)
            _statusBanner.value = if (res.isSuccess) "Risk & currency settings saved" else "Failed updating settings"
        }
    }

    fun resetPaperAccount(initialCapital: Double, currency: String) {
        viewModelScope.launch {
            val res = firestoreRepo.resetPaperAccount(currentUserId, initialCapital, currency)
            _statusBanner.value = if (res.isSuccess) "Paper account reset to $initialCapital $currency" else "Reset failed"
        }
    }

    fun addPriceAlert(symbol: String, market: String, conditionType: String, threshold: Double) {
        viewModelScope.launch {
            val alert = PriceAlert(
                symbol = symbol,
                market = market,
                conditionType = conditionType,
                thresholdValue = threshold,
                active = true,
                triggered = false,
                message = "$symbol $conditionType ${"%.2f".format(threshold)}"
            )
            val res = firestoreRepo.addAlert(currentUserId, alert)
            _statusBanner.value = if (res.isSuccess) "Alert armed for $symbol" else "Failed creating alert"
        }
    }

    fun toggleAlert(alertId: String, active: Boolean) {
        viewModelScope.launch { firestoreRepo.toggleAlert(currentUserId, alertId, active) }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch { firestoreRepo.deleteAlert(currentUserId, alertId) }
    }

    fun updateBrokerConnection(
        brokerId: String,
        brokerName: String,
        marketScope: String,
        sandboxMode: Boolean,
        connected: Boolean,
        liveOptIn: Boolean,
        complianceVerified: Boolean,
        keyLabel: String
    ) {
        viewModelScope.launch {
            val conn = BrokerConnection(
                brokerName = brokerName,
                marketScope = marketScope,
                environmentMode = if (sandboxMode) "SANDBOX" else "LIVE_DISABLED",
                connected = connected,
                liveTradingOptIn = liveOptIn,
                complianceVerified = complianceVerified,
                apiKeyLabel = keyLabel
            )
            firestoreRepo.upsertBrokerConnection(currentUserId, brokerId, conn)
            _statusBanner.value = "Updated adapter $brokerName (${conn.environmentMode})"
        }
    }

    fun saveScreenerFilter(filterName: String) {
        _savedScreenerFilter.value = filterName
        _statusBanner.value = "Saved screener preset: $filterName"
    }

    fun fxRateToAccountCurrency(fromCurrency: String, toCurrency: String): Double =
        marketRepo.getFxConversionRate(fromCurrency, toCurrency)
}
