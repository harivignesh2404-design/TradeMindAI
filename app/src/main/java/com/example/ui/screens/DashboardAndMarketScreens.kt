package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.Candle
import com.example.core.model.DataFeedSource
import com.example.core.model.MarketCategory
import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.OrderBookSnapshot
import com.example.core.model.PaperPosition
import com.example.core.model.PriceAlert
import com.example.core.model.ProviderHealth
import com.example.core.model.TechnicalSnapshot
import com.example.core.model.Timeframe
import com.example.core.model.TradingSignal
import com.example.core.model.TradingStrategy
import com.example.core.model.UserProfile
import com.example.core.model.WatchlistItem
import com.example.data.firestore.UiState
import com.example.data.market.MarketCatalog
import com.example.ui.components.CandlestickChartCanvas
import com.example.ui.components.FeedBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.SignalBadge
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalDisclaimerBanner
import com.example.ui.navigation.TerminalRoute
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CyanAiAccent
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun LandingOverviewScreen(
    onNavigate: (TerminalRoute) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_terminal_hero),
                    contentDescription = "TradeMind AI Terminal Art",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(NavyDeep.copy(0.2f), NavyDeep.copy(0.95f))))
                )
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text("TRADEMIND AI", style = MaterialTheme.typography.labelMedium, color = EmeraldBull)
                    Text("Intelligent Markets. Smarter Decisions.", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("Multi-Asset Algorithmic & Gemini Intelligence Ecosystem", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        item {
            Text("Quick Launch Modules", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }

        val modules = listOf(
            Triple(TerminalRoute.DASHBOARD, "Multi-Market Dashboard", "Live/Demo quotes, portfolio KPIs & interactive candlestick terminal"),
            Triple(TerminalRoute.AI_ANALYST, "Gemini AI Analyst", "Schema-validated technical intelligence with risk & invalidation"),
            Triple(TerminalRoute.STRATEGY_BUILDER, "Strategy Builder", "No-code algorithmic condition builder + 7 institutional presets"),
            Triple(TerminalRoute.BACKTESTING, "Historical Backtesting", "Event-driven simulation with spread, slippage, Sharpe & Sortino"),
            Triple(TerminalRoute.PAPER_TRADING, "Paper Trading Engine", "₹1,00,000 configurable virtual capital & Risk Gate enforcement"),
            Triple(TerminalRoute.BROKER_CONNECTIONS, "Broker Architecture", "9 modular India/Crypto/FX/US adapters (live disabled by default)")
        )

        items(modules) { (route, title, subtitle) ->
            TerminalCard(
                modifier = Modifier.fillMaxWidth().clickable { onNavigate(route) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(route.icon, contentDescription = title, tint = CyanAiAccent, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            TerminalDisclaimerBanner("Software & analytical platform only. Not financial advice. Live broker execution remains locked until compliance verification.")
        }
    }
}

@Composable
fun DashboardScreen(
    selectedMarket: MarketCategory,
    selectedInstrument: MarketInstrument,
    selectedTimeframe: Timeframe,
    quotes: Map<String, MarketQuote>,
    candles: List<Candle>,
    candleFeedSource: DataFeedSource,
    isLoadingMarket: Boolean,
    technicalSnapshot: TechnicalSnapshot?,
    activeSignal: TradingSignal?,
    profile: UserProfile?,
    positions: List<PaperPosition>,
    strategies: List<TradingStrategy>,
    alerts: List<PriceAlert>,
    fxRateToAccount: (String, String) -> Double,
    onSelectMarket: (MarketCategory) -> Unit,
    onSelectInstrument: (String) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onOpenInstrumentDetail: () -> Unit,
    onNavigate: (TerminalRoute) -> Unit
) {
    var showEmaOverlay by remember { mutableStateOf(true) }
    var showBbOverlay by remember { mutableStateOf(false) }

    val baseCurrency = profile?.baseCurrency ?: "INR"
    val openPositions = positions.filter { it.status == "OPEN" }
    val investedValue = openPositions.sumOf { pos ->
        val px = quotes[pos.symbol]?.currentPrice ?: pos.avgEntryPrice
        pos.quantity * px * fxRateToAccount(pos.currency, baseCurrency)
    }
    val unrealizedPnl = openPositions.sumOf { pos ->
        val px = quotes[pos.symbol]?.currentPrice ?: pos.avgEntryPrice
        val diff = if (pos.side == "LONG") (px - pos.avgEntryPrice) else (pos.avgEntryPrice - px)
        diff * pos.quantity * fxRateToAccount(pos.currency, baseCurrency)
    }
    val availBalance = profile?.paperAvailableBalance ?: 100_000.0
    val realizedPnl = profile?.paperRealizedPnl ?: 0.0
    val totalEquity = availBalance + investedValue
    val initialCap = profile?.paperInitialCapital ?: 100_000.0
    val totalReturnPct = if (initialCap > 0) ((totalEquity - initialCap) / initialCap) * 100.0 else 0.0

    val filteredInstruments = remember(selectedMarket) {
        if (selectedMarket == MarketCategory.ALL) MarketCatalog.instruments
        else MarketCatalog.instruments.filter { it.market == selectedMarket }
    }
    val activeQuote = quotes[selectedInstrument.symbol]

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isLoadingMarket) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CyanAiAccent) }
        }

        // Market Category Selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MarketCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedMarket == cat,
                        onClick = { onSelectMarket(cat) },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanAiAccent.copy(alpha = 0.2f),
                            selectedLabelColor = CyanAiAccent
                        ),
                        modifier = Modifier.testTag("market_chip_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Dashboard Portfolio KPIs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Portfolio Equity",
                        value = "${"%.2f".format(totalEquity)} $baseCurrency",
                        subValue = "Return ${if (totalReturnPct >= 0) "+" else ""}${"%.2f".format(totalReturnPct)}%",
                        valueColor = if (totalReturnPct >= 0) EmeraldBull else CrimsonBear,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Available Capital",
                        value = "${"%.2f".format(availBalance)} $baseCurrency",
                        subValue = "Invested ${"%.0f".format(investedValue)}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Unrealized / Realized",
                        value = "${if (unrealizedPnl >= 0) "+" else ""}${"%.2f".format(unrealizedPnl)}",
                        subValue = "Realized ${if (realizedPnl >= 0) "+" else ""}${"%.2f".format(realizedPnl)}",
                        valueColor = if (unrealizedPnl >= 0) EmeraldBull else CrimsonBear,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Engine Status",
                        value = "${openPositions.size} Pos • ${strategies.count { it.active }} Strat",
                        subValue = "${alerts.count { it.active }} Alerts • ${profile?.automatedMode ?: "MANUAL"}",
                        valueColor = CyanAiAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Horizontal Ticker Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredInstruments, key = { it.symbol }) { inst ->
                    val q = quotes[inst.symbol]
                    val isSel = inst.symbol == selectedInstrument.symbol
                    val chg = q?.changePercent ?: 0.0
                    TerminalCard(
                        borderColor = if (isSel) CyanAiAccent else CharcoalBorder,
                        modifier = Modifier
                            .width(172.dp)
                            .clickable { onSelectInstrument(inst.symbol) }
                            .testTag("ticker_card_${inst.symbol}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(inst.symbol, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                FeedBadge(q?.feedSource ?: inst.feedSource)
                            }
                            Text(inst.exchange, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${"%.2f".format(q?.currentPrice ?: inst.referencePrice)} ${inst.currency}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "${if (chg >= 0) "+" else ""}${"%.2f".format(chg)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chg >= 0) EmeraldBull else CrimsonBear
                            )
                        }
                    }
                }
            }
        }

        // Interactive Candlestick Chart Card
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${selectedInstrument.symbol} (${selectedInstrument.exchange})",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                FeedBadge(candleFeedSource)
                            }
                            Text(
                                text = "${"%.2f".format(activeQuote?.currentPrice ?: selectedInstrument.referencePrice)} ${selectedInstrument.currency} • Vol ${"%.0f".format(activeQuote?.volume ?: 0.0)} • AnnVol ${"%.1f".format(activeQuote?.annualizedVolatilityPct ?: 0.0)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Text(
                                text = "Feed: ${activeQuote?.providerName ?: selectedInstrument.providerName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (candleFeedSource.isLive) EmeraldBull else AmberWarn
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenInstrumentDetail,
                            modifier = Modifier.testTag("open_instrument_detail_btn")
                        ) {
                            Text("Inspect")
                        }
                    }

                    // Timeframes
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Timeframe.entries.forEach { tf ->
                            FilterChip(
                                selected = selectedTimeframe == tf,
                                onClick = { onSelectTimeframe(tf) },
                                label = { Text(tf.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Overlay toggles
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = showEmaOverlay, onCheckedChange = { showEmaOverlay = it })
                            Spacer(Modifier.width(4.dp))
                            Text("EMA 9/21", style = MaterialTheme.typography.bodySmall, color = CyanAiAccent)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = showBbOverlay, onCheckedChange = { showBbOverlay = it })
                            Spacer(Modifier.width(4.dp))
                            Text("Bollinger", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }

                    CandlestickChartCanvas(
                        candles = candles,
                        series = technicalSnapshot?.series,
                        showEmaOverlay = showEmaOverlay,
                        showBollingerOverlay = showBbOverlay
                    )
                }
            }
        }

        // Active Signal & Quick Action Row
        item {
            activeSignal?.let { sig ->
                TerminalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Deterministic Signal (${sig.timeframe.label})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            SignalBadge(sig.action)
                        }
                        Text(
                            "Confidence: ${sig.confidenceScore}/100 • Stop: ${"%.2f".format(sig.stopLoss)} • Target: ${sig.targetLevels.firstOrNull()?.let { "%.2f".format(it) } ?: "N/A"} • R:R ${"%.2f".format(sig.riskRewardRatio)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigate(TerminalRoute.AI_ANALYST) },
                                modifier = Modifier.weight(1f).testTag("dash_ai_analyst_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = CyanAiAccent, contentColor = NavyDeep)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("AI Analyst")
                            }
                            Button(
                                onClick = { onNavigate(TerminalRoute.PAPER_TRADING) },
                                modifier = Modifier.weight(1f).testTag("dash_paper_trade_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = NavyDeep)
                            ) {
                                Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Paper Order")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MarketsOverviewScreen(
    quotes: Map<String, MarketQuote>,
    providerHealth: List<ProviderHealth>,
    onSelectInstrument: (String) -> Unit,
    onRefreshHealth: () -> Unit
) {
    val utcFmt = remember {
        SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Data Provider Health & Connectivity", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                IconButton(onClick = onRefreshHealth) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Check Provider Health", tint = CyanAiAccent)
                }
            }
        }
        items(providerHealth) { ph ->
            TerminalCard {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ph.providerName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = if (ph.latencyMs >= 0) "${ph.status} (${ph.latencyMs}ms)" else ph.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ph.status == "ONLINE") EmeraldBull else AmberWarn
                        )
                    }
                    Text(ph.marketScope, style = MaterialTheme.typography.bodySmall, color = CyanAiAccent)
                    Text(ph.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        item {
            Text("Multi-Market Instruments & Exchange Hours", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        items(MarketCatalog.instruments, key = { it.symbol }) { inst ->
            val q = quotes[inst.symbol]
            val ex = MarketCatalog.exchanges[inst.exchange]
            val chg = q?.changePercent ?: 0.0
            TerminalCard(modifier = Modifier.fillMaxWidth().clickable { onSelectInstrument(inst.symbol) }) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inst.symbol} — ${inst.displayName}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${inst.market.label} • ${inst.exchange} • ${ex?.tradingHoursSummary ?: ""}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("Provider: ${q?.providerName ?: inst.providerName}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        FeedBadge(q?.feedSource ?: inst.feedSource)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${"%.2f".format(q?.currentPrice ?: inst.referencePrice)} ${inst.currency} (${if (chg >= 0) "+" else ""}${"%.2f".format(chg)}%)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (chg >= 0) EmeraldBull else CrimsonBear
                        )
                        Text(
                            "UTC ${utcFmt.format(Date(q?.timestampUtcMillis ?: System.currentTimeMillis()))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InstrumentDetailScreen(
    instrument: MarketInstrument,
    quote: MarketQuote?,
    candles: List<Candle>,
    feedSource: DataFeedSource,
    orderBook: OrderBookSnapshot?,
    snapshot: TechnicalSnapshot?,
    timeframe: Timeframe,
    onSelectTimeframe: (Timeframe) -> Unit,
    onAddWatchlist: () -> Unit,
    onOpenPaperTrading: () -> Unit,
    onOpenAiAnalyst: () -> Unit
) {
    val ex = MarketCatalog.exchanges[instrument.exchange]
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${instrument.symbol} • ${instrument.displayName}", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                            Text("${instrument.exchange} • ${instrument.market.label} • Shorting: ${if (instrument.supportsShortSelling) "Permitted" else "Restricted"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("Provider: ${quote?.providerName ?: instrument.providerName}", style = MaterialTheme.typography.labelSmall, color = if (feedSource.isLive) EmeraldBull else AmberWarn)
                        }
                        FeedBadge(feedSource)
                    }
                    Text(
                        "${"%.2f".format(quote?.currentPrice ?: instrument.referencePrice)} ${instrument.currency}",
                        style = MaterialTheme.typography.displaySmall,
                        color = if ((quote?.changePercent ?: 0.0) >= 0) EmeraldBull else CrimsonBear
                    )
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Timeframe.entries.forEach { tf ->
                            FilterChip(selected = tf == timeframe, onClick = { onSelectTimeframe(tf) }, label = { Text(tf.label) })
                        }
                    }
                    CandlestickChartCanvas(candles = candles, series = snapshot?.series)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenPaperTrading, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = NavyDeep)) {
                            Text("Paper Trade")
                        }
                        Button(onClick = onOpenAiAnalyst, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CyanAiAccent, contentColor = NavyDeep)) {
                            Text("AI Analyze")
                        }
                        OutlinedButton(onClick = onAddWatchlist) {
                            Icon(Icons.Filled.Bookmark, contentDescription = "Add to Watchlist")
                        }
                    }
                }
            }
        }

        if (orderBook != null) {
            item {
                TerminalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Order Book Depth (Spread ${"%.3f".format(orderBook.spreadPct)}%)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("BIDS", style = MaterialTheme.typography.labelSmall, color = EmeraldBull)
                                orderBook.bids.forEach { lvl ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${"%.2f".format(lvl.price)}", style = MaterialTheme.typography.labelMedium, color = EmeraldBull)
                                        Text("${"%.2f".format(lvl.quantity)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ASKS", style = MaterialTheme.typography.labelSmall, color = CrimsonBear)
                                orderBook.asks.forEach { lvl ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${"%.2f".format(lvl.price)}", style = MaterialTheme.typography.labelMedium, color = CrimsonBear)
                                        Text("${"%.2f".format(lvl.quantity)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (ex != null) {
            item {
                TerminalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Exchange & Contract Specification", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("${ex.name} (${ex.timezoneId})", style = MaterialTheme.typography.bodySmall, color = CyanAiAccent)
                        Text("Hours: ${ex.tradingHoursSummary} | Fee Est: ${ex.feeBps} bps | Tick: ${instrument.tickSize}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(ex.regulatoryNotes, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun TechnicalAnalysisScreen(
    instrument: MarketInstrument,
    candles: List<Candle>,
    snapshot: TechnicalSnapshot?
) {
    var rsiPeriod by remember { mutableStateOf(14) }
    var fastEma by remember { mutableStateOf(9) }
    var slowEma by remember { mutableStateOf(21) }
    val customSnapshot = remember(candles, rsiPeriod, fastEma, slowEma) {
        if (candles.isNotEmpty()) {
            com.example.domain.ta.TechnicalAnalysisEngine.analyze(
                instrument.symbol,
                snapshot?.timeframe ?: Timeframe.H1,
                candles,
                rsiPeriod = rsiPeriod,
                fastEmaPeriod = fastEma,
                slowEmaPeriod = slowEma
            )
        } else snapshot
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quantitative Technical Engine — ${instrument.symbol}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("Configurable Periods (RSI=$rsiPeriod, FastEMA=$fastEma, SlowEMA=$slowEma)", style = MaterialTheme.typography.bodySmall, color = CyanAiAccent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 14, 21).forEach { p ->
                            FilterChip(selected = rsiPeriod == p, onClick = { rsiPeriod = p }, label = { Text("RSI $p") })
                        }
                        listOf(9 to 21, 12 to 26, 20 to 50).forEach { (f, s) ->
                            FilterChip(
                                selected = fastEma == f && slowEma == s,
                                onClick = { fastEma = f; slowEma = s },
                                label = { Text("EMA $f/$s") }
                            )
                        }
                    }
                }
            }
        }

        if (customSnapshot != null) {
            val rows = listOf(
                "TREND" to listOf(
                    "SMA(20)" to (customSnapshot.sma20?.let { "%.2f".format(it) } ?: "N/A"),
                    "EMA($fastEma / $slowEma)" to "${customSnapshot.ema9?.let { "%.2f".format(it) } ?: "N/A"} / ${customSnapshot.ema21?.let { "%.2f".format(it) } ?: "N/A"}",
                    "EMA(50)" to (customSnapshot.ema50?.let { "%.2f".format(it) } ?: "N/A"),
                    "MACD / Signal" to "${customSnapshot.macdLine?.let { "%.3f".format(it) } ?: "N/A"} / ${customSnapshot.macdSignal?.let { "%.3f".format(it) } ?: "N/A"}",
                    "ADX(14)" to (customSnapshot.adx14?.let { "%.2f".format(it) } ?: "N/A"),
                    "Parabolic SAR" to (customSnapshot.series.parabolicSar.lastOrNull()?.let { "%.2f".format(it) } ?: "N/A")
                ),
                "MOMENTUM" to listOf(
                    "RSI($rsiPeriod)" to (customSnapshot.rsi14?.let { "%.2f".format(it) } ?: "N/A"),
                    "Stochastic %K" to (customSnapshot.stochK?.let { "%.2f".format(it) } ?: "N/A"),
                    "CCI(20)" to (customSnapshot.cci20?.let { "%.2f".format(it) } ?: "N/A"),
                    "Williams %R(14)" to (customSnapshot.williamsR14?.let { "%.2f".format(it) } ?: "N/A"),
                    "ROC(12)" to (customSnapshot.roc12?.let { "%.2f%%".format(it) } ?: "N/A")
                ),
                "VOLATILITY & VOLUME" to listOf(
                    "Bollinger (U / L)" to "${customSnapshot.bollingerUpper?.let { "%.2f".format(it) } ?: "N/A"} / ${customSnapshot.bollingerLower?.let { "%.2f".format(it) } ?: "N/A"}",
                    "ATR(14)" to (customSnapshot.atr14?.let { "%.3f".format(it) } ?: "N/A"),
                    "Historical Vol (Ann)" to (customSnapshot.historicalVolatilityPct?.let { "%.2f%%".format(it) } ?: "N/A"),
                    "VWAP" to (customSnapshot.vwap?.let { "%.2f".format(it) } ?: "N/A"),
                    "Money Flow Index(14)" to (customSnapshot.mfi14?.let { "%.2f".format(it) } ?: "N/A")
                ),
                "PRICE ACTION" to listOf(
                    "MA Crossover" to customSnapshot.maCrossoverSignal,
                    "Breakout State" to customSnapshot.breakoutState,
                    "Trendline Slope" to customSnapshot.trendlineSlope,
                    "Candlestick Patterns" to customSnapshot.detectedPatterns.joinToString(),
                    "Supports" to customSnapshot.supportLevels.joinToString { "%.2f".format(it) }.ifBlank { "None in window" },
                    "Resistances" to customSnapshot.resistanceLevels.joinToString { "%.2f".format(it) }.ifBlank { "None in window" }
                )
            )

            items(rows) { (sectionTitle, metrics) ->
                TerminalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(sectionTitle, style = MaterialTheme.typography.labelLarge, color = CyanAiAccent)
                        metrics.forEach { (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(v, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WatchlistScreen(
    watchlistState: UiState<List<WatchlistItem>>,
    quotes: Map<String, MarketQuote>,
    onSelectInstrument: (String) -> Unit,
    onAddInstrument: (MarketInstrument) -> Unit,
    onRemove: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Quick Add Instrument", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MarketCatalog.instruments, key = { it.symbol }) { inst ->
                    OutlinedButton(onClick = { onAddInstrument(inst) }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(inst.symbol)
                    }
                }
            }
        }

        when (watchlistState) {
            is UiState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is UiState.Error -> item { Text(watchlistState.message, color = CrimsonBear) }
            is UiState.Success -> {
                if (watchlistState.data.isEmpty()) {
                    item {
                        TerminalCard {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Bookmark, contentDescription = null, tint = CyanAiAccent, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Watchlist is empty. Tap an instrument above to track it.", color = TextSecondary)
                            }
                        }
                    }
                } else {
                    items(watchlistState.data, key = { it.id }) { item ->
                        val q = quotes[item.symbol]
                        val chg = q?.changePercent ?: 0.0
                        TerminalCard(modifier = Modifier.fillMaxWidth().clickable { onSelectInstrument(item.symbol) }) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.symbol} (${item.exchange})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("${item.market} • ${item.notes}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        q?.let { "${"%.2f".format(it.currentPrice)} ${it.currency}" } ?: "—",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                    Text(
                                        "${if (chg >= 0) "+" else ""}${"%.2f".format(chg)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (chg >= 0) EmeraldBull else CrimsonBear
                                    )
                                }
                                IconButton(onClick = { onRemove(item.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove from Watchlist", tint = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
