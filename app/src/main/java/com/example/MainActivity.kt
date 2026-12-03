package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.model.MarketCategory
import com.example.data.ai.GeminiAiRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOut
import com.example.data.firestore.TradeMindFirestoreRepository
import com.example.data.firestore.UiState
import com.example.data.market.MarketDataRepository
import com.example.ui.components.GlobalSearchDialog
import com.example.ui.components.TerminalTopBar
import com.example.ui.navigation.TerminalRoute
import com.example.ui.screens.AiAnalystScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutomatedTradingScreen
import com.example.ui.screens.BacktestingScreen
import com.example.ui.screens.BrokerConnectionsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InstrumentDetailScreen
import com.example.ui.screens.LandingOverviewScreen
import com.example.ui.screens.LearningCenterScreen
import com.example.ui.screens.MarketsOverviewScreen
import com.example.ui.screens.MlPredictionsScreen
import com.example.ui.screens.PaperTradingScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.ScreenerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StrategyBuilderScreen
import com.example.ui.screens.TechnicalAnalysisScreen
import com.example.ui.screens.TradingHistoryScreen
import com.example.ui.screens.TradingSignalsScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CyanAiAccent
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TradeMindTheme
import com.example.ui.viewmodel.TradeMindViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            TradeMindTheme {
                TradeMindAppRoot()
            }
        }
    }
}

@Composable
private fun TradeMindAppRoot() {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(currentUser!!.uid) {
            TradeMindTerminalHost(user = currentUser!!)
        }
    }
}

@Composable
private fun TradeMindTerminalHost(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradeMindViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                TradeMindViewModel(
                    firestoreRepo = TradeMindFirestoreRepository(context),
                    marketRepo = MarketDataRepository(),
                    aiRepo = GeminiAiRepository(),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Trader",
                    userEmail = user.email ?: "",
                    appContext = context.applicationContext
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkStops()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val watchlistState by viewModel.watchlistState.collectAsStateWithLifecycle()
    val strategiesState by viewModel.strategiesState.collectAsStateWithLifecycle()
    val paperOrdersState by viewModel.paperOrdersState.collectAsStateWithLifecycle()
    val paperPositionsState by viewModel.paperPositionsState.collectAsStateWithLifecycle()
    val backtestRunsState by viewModel.backtestRunsState.collectAsStateWithLifecycle()
    val aiAnalysesState by viewModel.aiAnalysesState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val brokerConnectionsState by viewModel.brokerConnectionsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

    val selectedMarket by viewModel.selectedMarket.collectAsStateWithLifecycle()
    val selectedInstrument by viewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val isLoadingMarket by viewModel.isLoadingMarket.collectAsStateWithLifecycle()
    val candles by viewModel.candles.collectAsStateWithLifecycle()
    val candleFeedSource by viewModel.candleFeedSource.collectAsStateWithLifecycle()
    val orderBook by viewModel.orderBook.collectAsStateWithLifecycle()
    val technicalSnapshot by viewModel.technicalSnapshot.collectAsStateWithLifecycle()
    val mlPrediction by viewModel.mlPrediction.collectAsStateWithLifecycle()
    val activeSignal by viewModel.activeSignal.collectAsStateWithLifecycle()
    val allSignals by viewModel.allSignals.collectAsStateWithLifecycle()
    val providerHealth by viewModel.providerHealth.collectAsStateWithLifecycle()
    val aiAnalystState by viewModel.aiAnalystState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val backtestReport by viewModel.backtestReport.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val savedScreenerFilter by viewModel.savedScreenerFilter.collectAsStateWithLifecycle()
    val isBackgroundWorkerEnabled by viewModel.isBackgroundAutomationEnabled.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val positions = (paperPositionsState as? UiState.Success)?.data.orEmpty()
    val orders = (paperOrdersState as? UiState.Success)?.data.orEmpty()
    val strategies = (strategiesState as? UiState.Success)?.data.orEmpty()
    val alerts = (alertsState as? UiState.Success)?.data.orEmpty()
    val activeAlertsCount = alerts.count { it.active }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteName = navBackStackEntry?.destination?.route ?: TerminalRoute.DASHBOARD.route
    val currentTerminalRoute = TerminalRoute.entries.firstOrNull { it.route == currentRouteName } ?: TerminalRoute.DASHBOARD

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    var showSearchDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    fun navigateTo(route: TerminalRoute) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showSearchDialog) {
        GlobalSearchDialog(
            quotes = quotes,
            onSelectInstrument = { inst ->
                viewModel.selectInstrument(inst.symbol)
                navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
            },
            onDismiss = { showSearchDialog = false }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = NavySurface,
                drawerContentColor = TextPrimary,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text("TradeMind AI", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Intelligent Markets. Smarter Decisions.", style = MaterialTheme.typography.labelSmall, color = CyanAiAccent)
                    }
                    HorizontalDivider(color = CharcoalBorder, modifier = Modifier.padding(vertical = 8.dp))

                    val grouped = TerminalRoute.entries.groupBy { it.section }
                    grouped.forEach { (section, routes) ->
                        Text(
                            text = section.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        routes.forEach { dest ->
                            NavigationDrawerItem(
                                label = { Text(dest.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(dest.icon, contentDescription = dest.title) },
                                selected = currentTerminalRoute == dest,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navigateTo(dest)
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = CharcoalElevated,
                                    selectedTextColor = CyanAiAccent,
                                    selectedIconColor = CyanAiAccent,
                                    unselectedTextColor = TextSecondary,
                                    unselectedIconColor = TextSecondary
                                ),
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                                    .testTag("drawer_item_${dest.route}")
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(NavyDeep)) {
            val isWideLayout = maxWidth >= 840.dp

            Scaffold(
                containerColor = NavyDeep,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TerminalTopBar(
                        title = currentTerminalRoute.title,
                        activeAlertsCount = activeAlertsCount,
                        killSwitchActive = profile?.killSwitchActive ?: false,
                        feedSource = candleFeedSource,
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onSearchClick = { showSearchDialog = true },
                        onAlertsClick = { navigateTo(TerminalRoute.ALERTS) },
                        onRefreshClick = { viewModel.refreshAllMarketData() }
                    )
                },
                bottomBar = {
                    if (!isWideLayout) {
                        NavigationBar(containerColor = NavySurface, contentColor = TextPrimary) {
                            TerminalRoute.bottomBarDestinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentTerminalRoute == dest,
                                    onClick = { navigateTo(dest) },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.title.split(" ").first(), maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyanAiAccent,
                                        selectedTextColor = CyanAiAccent,
                                        indicatorColor = CharcoalElevated,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideLayout) {
                        NavigationRail(containerColor = NavySurface, contentColor = TextPrimary) {
                            Spacer(Modifier.height(8.dp))
                            TerminalRoute.bottomBarDestinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentTerminalRoute == dest,
                                    onClick = { navigateTo(dest) },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.title.split(" ").first(), maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CyanAiAccent,
                                        selectedTextColor = CyanAiAccent,
                                        indicatorColor = CharcoalElevated,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = TerminalRoute.DASHBOARD.route
                        ) {
                            composable(TerminalRoute.LANDING.route) {
                                LandingOverviewScreen(onNavigate = ::navigateTo)
                            }
                            composable(TerminalRoute.DASHBOARD.route) {
                                DashboardScreen(
                                    selectedMarket = selectedMarket,
                                    selectedInstrument = selectedInstrument,
                                    selectedTimeframe = selectedTimeframe,
                                    quotes = quotes,
                                    candles = candles,
                                    candleFeedSource = candleFeedSource,
                                    isLoadingMarket = isLoadingMarket,
                                    technicalSnapshot = technicalSnapshot,
                                    activeSignal = activeSignal,
                                    profile = profile,
                                    positions = positions,
                                    strategies = strategies,
                                    alerts = alerts,
                                    fxRateToAccount = viewModel::fxRateToAccountCurrency,
                                    onSelectMarket = viewModel::selectMarketCategory,
                                    onSelectInstrument = viewModel::selectInstrument,
                                    onSelectTimeframe = viewModel::selectTimeframe,
                                    onOpenInstrumentDetail = { navigateTo(TerminalRoute.INSTRUMENT_DETAIL) },
                                    onNavigate = ::navigateTo
                                )
                            }
                            composable(TerminalRoute.MARKETS.route) {
                                MarketsOverviewScreen(
                                    quotes = quotes,
                                    providerHealth = providerHealth,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    },
                                    onRefreshHealth = viewModel::refreshProviderHealth
                                )
                            }
                            composable(TerminalRoute.INSTRUMENT_DETAIL.route) {
                                InstrumentDetailScreen(
                                    instrument = selectedInstrument,
                                    quote = quotes[selectedInstrument.symbol],
                                    candles = candles,
                                    feedSource = candleFeedSource,
                                    orderBook = orderBook,
                                    snapshot = technicalSnapshot,
                                    timeframe = selectedTimeframe,
                                    onSelectTimeframe = viewModel::selectTimeframe,
                                    onAddWatchlist = { viewModel.addToWatchlist(selectedInstrument) },
                                    onOpenPaperTrading = { navigateTo(TerminalRoute.PAPER_TRADING) },
                                    onOpenAiAnalyst = { navigateTo(TerminalRoute.AI_ANALYST) }
                                )
                            }
                            composable(TerminalRoute.AI_ANALYST.route) {
                                AiAnalystScreen(
                                    instrument = selectedInstrument,
                                    timeframe = selectedTimeframe,
                                    aiAnalystState = aiAnalystState,
                                    savedAnalysesState = aiAnalysesState,
                                    onRunAnalysis = viewModel::runGeminiAnalysis
                                )
                            }
                            composable(TerminalRoute.TRADING_SIGNALS.route) {
                                TradingSignalsScreen(
                                    signals = allSignals,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    }
                                )
                            }
                            composable(TerminalRoute.ML_PREDICTIONS.route) {
                                MlPredictionsScreen(prediction = mlPrediction)
                            }
                            composable(TerminalRoute.TECHNICAL_ANALYSIS.route) {
                                TechnicalAnalysisScreen(
                                    instrument = selectedInstrument,
                                    candles = candles,
                                    snapshot = technicalSnapshot
                                )
                            }
                            composable(TerminalRoute.STOCK_SCREENER.route) {
                                ScreenerScreen(
                                    marketCategory = MarketCategory.STOCKS,
                                    quotes = quotes,
                                    savedFilter = savedScreenerFilter,
                                    onSaveFilter = viewModel::saveScreenerFilter,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    }
                                )
                            }
                            composable(TerminalRoute.CRYPTO_SCREENER.route) {
                                ScreenerScreen(
                                    marketCategory = MarketCategory.CRYPTO,
                                    quotes = quotes,
                                    savedFilter = savedScreenerFilter,
                                    onSaveFilter = viewModel::saveScreenerFilter,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    }
                                )
                            }
                            composable(TerminalRoute.FOREX_SCREENER.route) {
                                ScreenerScreen(
                                    marketCategory = MarketCategory.FOREX,
                                    quotes = quotes,
                                    savedFilter = savedScreenerFilter,
                                    onSaveFilter = viewModel::saveScreenerFilter,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    }
                                )
                            }
                            composable(TerminalRoute.COMMODITY_SCREENER.route) {
                                ScreenerScreen(
                                    marketCategory = MarketCategory.COMMODITIES,
                                    quotes = quotes,
                                    savedFilter = savedScreenerFilter,
                                    onSaveFilter = viewModel::saveScreenerFilter,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    }
                                )
                            }
                            composable(TerminalRoute.STRATEGY_BUILDER.route) {
                                StrategyBuilderScreen(
                                    strategiesState = strategiesState,
                                    onSaveStrategy = viewModel::saveStrategy,
                                    onToggleStrategy = viewModel::toggleStrategy,
                                    onDeleteStrategy = viewModel::deleteStrategy
                                )
                            }
                            composable(TerminalRoute.BACKTESTING.route) {
                                BacktestingScreen(
                                    strategies = strategies,
                                    report = backtestReport,
                                    savedRunsState = backtestRunsState,
                                    onRunBacktest = viewModel::runBacktest
                                )
                            }
                            composable(TerminalRoute.PAPER_TRADING.route) {
                                PaperTradingScreen(
                                    selectedSymbol = selectedInstrument.symbol,
                                    quotes = quotes,
                                    profile = profile,
                                    positions = positions,
                                    orders = orders,
                                    fxRateToAccount = viewModel::fxRateToAccountCurrency,
                                    onSelectSymbol = viewModel::selectInstrument,
                                    onPlaceOrder = { sym, side, type, qty, lim, stp, sl, tp, slip, spread ->
                                        viewModel.placePaperOrder(
                                            symbol = sym,
                                            side = side,
                                            orderType = type,
                                            quantity = qty,
                                            limitPrice = lim,
                                            stopPrice = stp,
                                            stopLossPrice = sl,
                                            takeProfitPrice = tp,
                                            slippagePct = slip,
                                            spreadPct = spread
                                        )
                                    },
                                    onCancelOrder = viewModel::cancelPendingOrder,
                                    onResetAccount = viewModel::resetPaperAccount
                                )
                            }
                            composable(TerminalRoute.AUTOMATED_TRADING.route) {
                                AutomatedTradingScreen(
                                    profile = profile,
                                    strategies = strategies,
                                    auditLogsState = auditLogsState,
                                    isBackgroundWorkerEnabled = isBackgroundWorkerEnabled,
                                    onToggleBackgroundWorker = viewModel::toggleBackgroundAutomation,
                                    onSetMode = viewModel::setAutomatedMode,
                                    onToggleKillSwitch = viewModel::toggleKillSwitch,
                                    onRunPaperCycle = viewModel::runAutomatedPaperCycle,
                                    onToggleStrategyAuto = viewModel::toggleStrategy
                                )
                            }
                            composable(TerminalRoute.PORTFOLIO.route) {
                                PortfolioScreen(
                                    profile = profile,
                                    positions = positions,
                                    quotes = quotes,
                                    fxRateToAccount = viewModel::fxRateToAccountCurrency
                                )
                            }
                            composable(TerminalRoute.WATCHLIST.route) {
                                WatchlistScreen(
                                    watchlistState = watchlistState,
                                    quotes = quotes,
                                    onSelectInstrument = { sym ->
                                        viewModel.selectInstrument(sym)
                                        navigateTo(TerminalRoute.INSTRUMENT_DETAIL)
                                    },
                                    onAddInstrument = viewModel::addToWatchlist,
                                    onRemove = viewModel::removeFromWatchlist
                                )
                            }
                            composable(TerminalRoute.ALERTS.route) {
                                AlertsScreen(
                                    selectedSymbol = selectedInstrument.symbol,
                                    alertsState = alertsState,
                                    quotes = quotes,
                                    onAddAlert = viewModel::addPriceAlert,
                                    onToggleAlert = viewModel::toggleAlert,
                                    onDeleteAlert = viewModel::deleteAlert
                                )
                            }
                            composable(TerminalRoute.TRADING_HISTORY.route) {
                                TradingHistoryScreen(
                                    ordersState = paperOrdersState,
                                    auditLogsState = auditLogsState
                                )
                            }
                            composable(TerminalRoute.AI_ASSISTANT.route) {
                                AiAssistantScreen(
                                    messages = chatMessages,
                                    isStreaming = isChatStreaming,
                                    errorMessage = chatError,
                                    onSendMessage = viewModel::sendAssistantMessage
                                )
                            }
                            composable(TerminalRoute.LEARNING_CENTER.route) {
                                LearningCenterScreen()
                            }
                            composable(TerminalRoute.BROKER_CONNECTIONS.route) {
                                BrokerConnectionsScreen(
                                    connectionsState = brokerConnectionsState,
                                    onSaveConnection = viewModel::updateBrokerConnection
                                )
                            }
                            composable(TerminalRoute.SETTINGS.route) {
                                SettingsScreen(
                                    profile = profile,
                                    userEmail = user.email ?: "",
                                    onSaveRiskSettings = viewModel::updateRiskSettings,
                                    onSignOut = { signOut(credentialManager, scope) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
