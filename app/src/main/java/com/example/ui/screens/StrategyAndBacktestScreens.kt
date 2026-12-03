package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.AuditLogEntry
import com.example.core.model.BacktestConfig
import com.example.core.model.BacktestReport
import com.example.core.model.BacktestRun
import com.example.core.model.MarketCategory
import com.example.core.model.Timeframe
import com.example.core.model.TradingStrategy
import com.example.core.model.UserProfile
import com.example.data.firestore.UiState
import com.example.data.market.MarketCatalog
import com.example.domain.strategy.StrategyPresetCatalog
import com.example.ui.components.EquityCurveCanvas
import com.example.ui.components.MetricTile
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalDisclaimerBanner
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnDark
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonBearDark
import com.example.ui.theme.CyanAiAccent
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldBullDark
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletQuant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun StrategyBuilderScreen(
    strategiesState: UiState<List<TradingStrategy>>,
    onSaveStrategy: (TradingStrategy) -> Unit,
    onToggleStrategy: (TradingStrategy, Boolean, Boolean) -> Unit,
    onDeleteStrategy: (String) -> Unit
) {
    val indicatorTypes = listOf(
        "EMA_CROSS",
        "RSI_REVERSAL",
        "MACD_CROSS",
        "BB_BREAKOUT",
        "VWAP_TREND",
        "SMA_CROSS",
        "ATR_BREAKOUT"
    )
    var name by remember { mutableStateOf("Momentum Alpha Strategy") }
    var selectedSymbol by remember { mutableStateOf("BTCUSDT") }
    var selectedTimeframe by remember { mutableStateOf(Timeframe.M15) }
    var selectedIndicator by remember { mutableStateOf("EMA_CROSS") }
    var primaryPeriod by remember { mutableStateOf("9") }
    var secondaryPeriod by remember { mutableStateOf("21") }
    var stopLossPct by remember { mutableStateOf("1.5") }
    var takeProfitPct by remember { mutableStateOf("3.0") }
    var trailingStopPct by remember { mutableStateOf("0.8") }
    var positionSizePct by remember { mutableStateOf("5.0") }

    val activeStrategies = (strategiesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = CyanAiAccent)
                        Text("No-Code Algorithmic Strategy Builder", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Strategy Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("strategy_name_input")
                    )

                    Text("Instrument", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarketCatalog.instruments.take(10).forEach { inst ->
                            FilterChip(
                                selected = selectedSymbol == inst.symbol,
                                onClick = { selectedSymbol = inst.symbol },
                                label = { Text(inst.symbol) }
                            )
                        }
                    }

                    Text("Timeframe", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(Timeframe.M5, Timeframe.M15, Timeframe.H1, Timeframe.H4, Timeframe.D1).forEach { tf ->
                            FilterChip(
                                selected = selectedTimeframe == tf,
                                onClick = { selectedTimeframe = tf },
                                label = { Text(tf.label) }
                            )
                        }
                    }

                    Text("Entry / Exit Logic", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        indicatorTypes.forEach { ind ->
                            FilterChip(
                                selected = selectedIndicator == ind,
                                onClick = { selectedIndicator = ind },
                                label = { Text(ind) }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = primaryPeriod,
                            onValueChange = { primaryPeriod = it },
                            label = { Text("Fast / Primary") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = secondaryPeriod,
                            onValueChange = { secondaryPeriod = it },
                            label = { Text("Slow / Secondary") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stopLossPct,
                            onValueChange = { stopLossPct = it },
                            label = { Text("SL %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = takeProfitPct,
                            onValueChange = { takeProfitPct = it },
                            label = { Text("TP %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = trailingStopPct,
                            onValueChange = { trailingStopPct = it },
                            label = { Text("Trail %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = positionSizePct,
                            onValueChange = { positionSizePct = it },
                            label = { Text("Size %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            val inst = MarketCatalog.findInstrument(selectedSymbol)
                            val p1 = primaryPeriod.toLongOrNull()?.coerceIn(2L, 300L) ?: 9L
                            val p2 = secondaryPeriod.toLongOrNull()?.coerceIn(2L, 300L) ?: 21L
                            val sl = stopLossPct.toDoubleOrNull()?.coerceIn(0.1, 50.0) ?: 1.5
                            val tp = takeProfitPct.toDoubleOrNull()?.coerceIn(0.1, 200.0) ?: 3.0
                            val tr = trailingStopPct.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.8
                            val ps = positionSizePct.toDoubleOrNull()?.coerceIn(0.1, 25.0) ?: 5.0
                            onSaveStrategy(
                                TradingStrategy(
                                    name = name.trim().ifBlank { "$selectedSymbol $selectedIndicator" },
                                    market = inst.market.name,
                                    instrumentSymbol = inst.symbol,
                                    timeframe = selectedTimeframe.code,
                                    indicatorType = selectedIndicator,
                                    primaryPeriod = p1,
                                    secondaryPeriod = p2,
                                    entryRuleSummary = "$selectedIndicator($p1/$p2) bullish alignment on ${inst.symbol} ${selectedTimeframe.label}",
                                    exitRuleSummary = "Inverse signal or SL $sl% / TP $tp% / Trail $tr%",
                                    stopLossPct = sl,
                                    takeProfitPct = tp,
                                    trailingStopPct = tr,
                                    positionSizePct = ps,
                                    active = true,
                                    paperAutoEnabled = false
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_strategy_button")
                    ) {
                        Text("Save Custom Strategy to Cloud", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text("Institutional Strategy Presets (Tap to Clone)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StrategyPresetCatalog.sampleStrategies.forEachIndexed { idx, preset ->
                    OutlinedButton(
                        onClick = { onSaveStrategy(preset) },
                        modifier = Modifier.height(48.dp).testTag("clone_preset_$idx")
                    ) {
                        Text("+ ${preset.name}")
                    }
                }
            }
        }

        item {
            Text("My Saved Strategies (${activeStrategies.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }

        when (strategiesState) {
            is UiState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is UiState.Error -> item { Text(strategiesState.message, color = CrimsonBear) }
            is UiState.Success -> {
                if (strategiesState.data.isEmpty()) {
                    item {
                        TerminalCard {
                            Text(
                                "No strategies saved yet. Clone a preset above or build your own.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(strategiesState.data, key = { it.id }) { strat ->
                        TerminalCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strat.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text("${strat.instrumentSymbol} • ${strat.market} • ${strat.timeframe} • ${strat.indicatorType}", style = MaterialTheme.typography.bodySmall, color = CyanAiAccent)
                                    }
                                    IconButton(onClick = { onDeleteStrategy(strat.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete strategy ${strat.name}", tint = CrimsonBear)
                                    }
                                }
                                Text("Entry: ${strat.entryRuleSummary}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text("Risk: SL ${strat.stopLossPct}% • TP ${strat.takeProfitPct}% • Size ${strat.positionSizePct}%", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Active", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Switch(
                                            checked = strat.active,
                                            onCheckedChange = { onToggleStrategy(strat, it, strat.paperAutoEnabled) }
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Auto-Paper", style = MaterialTheme.typography.bodySmall, color = EmeraldBull)
                                        Switch(
                                            checked = strat.paperAutoEnabled,
                                            onCheckedChange = { onToggleStrategy(strat, strat.active, it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BacktestingScreen(
    strategies: List<TradingStrategy>,
    report: BacktestReport?,
    savedRunsState: UiState<List<BacktestRun>>,
    onRunBacktest: (BacktestConfig) -> Unit
) {
    var selectedSymbol by remember { mutableStateOf("BTCUSDT") }
    var selectedIndicator by remember { mutableStateOf("EMA_CROSS") }
    var selectedTimeframe by remember { mutableStateOf(Timeframe.H1) }
    var selectedStrategyName by remember { mutableStateOf("EMA 9/21 Momentum") }
    var primaryPeriod by remember { mutableStateOf(9) }
    var secondaryPeriod by remember { mutableStateOf(21) }
    var capitalText by remember { mutableStateOf("100000") }
    var commissionBps by remember { mutableStateOf("5") }
    var slippageBps by remember { mutableStateOf("3") }
    var isRunning by remember { mutableStateOf(false) }

    val utcFmt = remember {
        SimpleDateFormat("MM-dd HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Science, contentDescription = null, tint = VioletQuant)
                        Text("Event-Driven Historical Backtesting", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    if (strategies.isNotEmpty()) {
                        Text("Load Saved Strategy", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            strategies.forEach { s ->
                                FilterChip(
                                    selected = selectedStrategyName == s.name,
                                    onClick = {
                                        selectedStrategyName = s.name
                                        selectedSymbol = s.instrumentSymbol
                                        selectedIndicator = s.indicatorType
                                        selectedTimeframe = Timeframe.fromCode(s.timeframe)
                                        primaryPeriod = s.primaryPeriod.toInt()
                                        secondaryPeriod = s.secondaryPeriod.toInt()
                                    },
                                    label = { Text(s.name) }
                                )
                            }
                        }
                    }

                    Text("Test Symbol", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarketCatalog.instruments.take(10).forEach { inst ->
                            FilterChip(
                                selected = selectedSymbol == inst.symbol,
                                onClick = { selectedSymbol = inst.symbol },
                                label = { Text(inst.symbol) }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = capitalText,
                            onValueChange = { capitalText = it },
                            label = { Text("Initial Capital") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = commissionBps,
                            onValueChange = { commissionBps = it },
                            label = { Text("Fee (bps)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                        OutlinedTextField(
                            value = slippageBps,
                            onValueChange = { slippageBps = it },
                            label = { Text("Slip (bps)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    Button(
                        onClick = {
                            isRunning = true
                            val inst = MarketCatalog.findInstrument(selectedSymbol)
                            onRunBacktest(
                                BacktestConfig(
                                    symbol = inst.symbol,
                                    market = inst.market,
                                    strategyName = selectedStrategyName,
                                    indicatorType = selectedIndicator,
                                    primaryPeriod = primaryPeriod,
                                    secondaryPeriod = secondaryPeriod,
                                    timeframe = selectedTimeframe,
                                    initialCapital = capitalText.toDoubleOrNull()?.coerceAtLeast(1000.0) ?: 100_000.0,
                                    positionSizePct = 10.0,
                                    stopLossPct = 1.8,
                                    takeProfitPct = 3.6,
                                    commissionBps = commissionBps.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 5.0,
                                    spreadBps = 2.0,
                                    slippageBps = slippageBps.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 3.0,
                                    fundingBpsPerBar = 0.0
                                )
                            )
                            isRunning = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletQuant, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_backtest_button")
                    ) {
                        Text("Run Zero Look-Ahead Backtest", fontWeight = FontWeight.Bold)
                    }
                    if (isRunning) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }

        if (report != null) {
            item {
                TerminalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${report.config.strategyName} (${report.config.symbol})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        EquityCurveCanvas(equityCurve = report.equityCurve, benchmarkCurve = report.benchmarkCurve)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Green/Red = Strategy Equity", style = MaterialTheme.typography.labelSmall, color = EmeraldBull)
                            Text("Gray = Buy & Hold (${"%.2f".format(report.benchmarkReturnPct)}%)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Net Return",
                        value = "${if (report.netReturnPct >= 0) "+" else ""}${"%.2f".format(report.netReturnPct)}%",
                        subValue = "Net ${"%.2f".format(report.netProfit)}",
                        valueColor = if (report.netReturnPct >= 0) EmeraldBull else CrimsonBear,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Win Rate",
                        value = "${"%.1f".format(report.winRatePct)}%",
                        subValue = "${report.winningTrades}W / ${report.losingTrades}L (${report.totalTrades})",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Max Drawdown",
                        value = "${"%.2f".format(report.maxDrawdownPct)}%",
                        valueColor = CrimsonBear,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Sharpe / Sortino", "${"%.2f".format(report.sharpeRatio)} / ${"%.2f".format(report.sortinoRatio)}", modifier = Modifier.weight(1f))
                    MetricTile("Profit Factor", "${"%.2f".format(report.profitFactor)}", subValue = "Exp ${"%.2f".format(report.expectancy)}", modifier = Modifier.weight(1f))
                    MetricTile("In vs Out-Sample", "${"%.1f".format(report.inSampleReturnPct)}% / ${"%.1f".format(report.outOfSampleReturnPct)}%", modifier = Modifier.weight(1f))
                }
            }

            item {
                TerminalDisclaimerBanner(report.disclaimer)
            }

            item {
                Text("Trade-by-Trade Execution Log (${report.trades.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            items(report.trades.take(25), key = { it.tradeIndex }) { t ->
                TerminalCard {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("#${t.tradeIndex} ${t.side} • ${t.exitReason}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "${utcFmt.format(Date(t.entryTimestampUtc))} -> ${utcFmt.format(Date(t.exitTimestampUtc))} UTC",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Text("In ${"%.2f".format(t.entryPrice)} -> Out ${"%.2f".format(t.exitPrice)} (Fees ${"%.2f".format(t.feesAndSlippage)})", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Text(
                            "${if (t.netPnl >= 0) "+" else ""}${"%.2f".format(t.netPnl)} (${"%.2f".format(t.returnPct)}%)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (t.netPnl >= 0) EmeraldBull else CrimsonBear
                        )
                    }
                }
            }
        }

        if (savedRunsState is UiState.Success && savedRunsState.data.isNotEmpty()) {
            item {
                Text("Saved Backtest Runs (Cloud)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(savedRunsState.data.take(10), key = { it.id }) { run ->
                TerminalCard {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("${run.strategyName} (${run.symbol})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Sharpe ${"%.2f".format(run.sharpeRatio)} • MaxDD ${"%.2f".format(run.maxDrawdownPct)}% • ${run.totalTrades} trades", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Text("${"%.2f".format(run.netReturnPct)}%", style = MaterialTheme.typography.labelLarge, color = if (run.netReturnPct >= 0) EmeraldBull else CrimsonBear)
                    }
                }
            }
        }
    }
}

@Composable
fun AutomatedTradingScreen(
    profile: UserProfile?,
    strategies: List<TradingStrategy>,
    auditLogsState: UiState<List<AuditLogEntry>>,
    isBackgroundWorkerEnabled: Boolean = false,
    onToggleBackgroundWorker: (Boolean) -> Unit = {},
    onSetMode: (String) -> Unit,
    onToggleKillSwitch: (Boolean) -> Unit,
    onRunPaperCycle: () -> Unit,
    onToggleStrategyAuto: (TradingStrategy, Boolean, Boolean) -> Unit
) {
    val killActive = profile?.killSwitchActive ?: false
    val mode = profile?.automatedMode ?: "MANUAL"
    val utcFmt = remember {
        SimpleDateFormat("MM-dd HH:mm:ss 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(borderColor = if (killActive) CrimsonBear else EmeraldBull.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = if (killActive) CrimsonBear else EmeraldBull)
                            Text("Automated Execution Controller", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Surface(
                            color = CrimsonBearDark,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, CrimsonBear.copy(alpha = 0.6f))
                        ) {
                            Text("LIVE LOCKED", style = MaterialTheme.typography.labelSmall, color = CrimsonBear, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                    Text(
                        "Live real-money brokerage execution is locked by default. All automated runs route through the Risk Management Engine and execute in Paper Simulation only. Informational output, not financial advice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mode == "MANUAL",
                            onClick = { onSetMode("MANUAL") },
                            label = { Text("MANUAL") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = mode == "AUTOMATED_PAPER",
                            onClick = { onSetMode("AUTOMATED_PAPER") },
                            label = { Text("AUTOMATED PAPER") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (killActive) CrimsonBearDark else CharcoalElevated, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EMERGENCY KILL SWITCH", style = MaterialTheme.typography.titleSmall, color = if (killActive) CrimsonBear else TextPrimary, fontWeight = FontWeight.Bold)
                            Text("Immediately blocks all manual & automated order execution", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = killActive,
                            onCheckedChange = onToggleKillSwitch,
                            modifier = Modifier.testTag("kill_switch_toggle")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CharcoalElevated, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scheduled Background Auto-Paper (15 min)", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Runs AutomatedPaperWorker via WorkManager when mode is AUTOMATED_PAPER and Kill Switch is off", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = isBackgroundWorkerEnabled,
                            onCheckedChange = onToggleBackgroundWorker,
                            modifier = Modifier.testTag("background_worker_toggle")
                        )
                    }

                    Button(
                        onClick = onRunPaperCycle,
                        enabled = !killActive && mode == "AUTOMATED_PAPER",
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_auto_cycle_button")
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Run Automated Paper Evaluation Cycle", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text("Strategy Auto-Paper Assignments", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        items(strategies, key = { it.id }) { strat ->
            TerminalCard {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strat.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${strat.instrumentSymbol} • ${strat.timeframe} • SL ${strat.stopLossPct}%", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = strat.paperAutoEnabled,
                        onCheckedChange = { onToggleStrategyAuto(strat, strat.active, it) }
                    )
                }
            }
        }

        item {
            Text("Execution & Risk Audit Trail", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        when (auditLogsState) {
            is UiState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is UiState.Error -> item { Text(auditLogsState.message, color = CrimsonBear) }
            is UiState.Success -> {
                items(auditLogsState.data.take(30), key = { it.id }) { log ->
                    val logColor = when (log.severity) {
                        "WARNING" -> AmberWarn
                        "CRITICAL" -> CrimsonBear
                        else -> CyanAiAccent
                    }
                    TerminalCard {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.category} • ${log.eventType}", style = MaterialTheme.typography.labelMedium, color = logColor)
                                Text(
                                    log.createdAt?.toDate()?.let { utcFmt.format(it) } ?: "Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Text(log.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LearningCenterScreen() {
    val modules = listOf(
        Triple(
            "1. Multi-Market Structure & Trading Sessions",
            "Stocks vs Crypto vs FX vs Commodities",
            "NSE/BSE equities settle in INR and operate 09:15–15:30 IST with cash-delivery shorting restrictions, while US NASDAQ/NYSE permit Reg-T margin shorts. Spot Crypto trades 24/7 UTC on continuous order books. Interbank Forex runs Sun 22:00 – Fri 22:00 UTC. TradeMind normalizes every bar into strict UTC epochs to eliminate timezone look-ahead errors."
        ),
        Triple(
            "2. Technical Indicators & Volatility Regimes",
            "Trend, Momentum, Volatility & Volume",
            "EMA(9/21) captures short-term directional momentum, whereas ADX(14) > 25 confirms trend strength vs sideways chop. Wilder's RSI(14) measures momentum exhaustion (30/70). Bollinger Bands (20, 2.0σ) and ATR(14) adapt stop-loss placement dynamically to realized volatility instead of fixed arbitrary ticks."
        ),
        Triple(
            "3. Risk Management & Position Sizing",
            "Preserving Capital Through Drawdowns",
            "Risk-based sizing limits maximum equity loss on a single trade to 1.0% (configurable): Quantity = (Equity × Risk%) / |Entry − StopLoss|. Enforcing a 3.0% daily loss circuit breaker, maximum concurrent positions (5), and an Emergency Kill Switch prevents catastrophic tail-risk compounding."
        ),
        Triple(
            "4. Backtesting Rigor & Overfitting Traps",
            "Sharpe, Sortino, Max Drawdown & Look-Ahead Bias",
            "A realistic event-driven backtest fills signals strictly on subsequent bars using realistic commission, bid-ask spread, and slippage bps. Compare In-Sample vs Out-of-Sample returns and inspect Sortino (downside deviation) alongside Max Drawdown rather than chasing raw win rate."
        ),
        Triple(
            "5. Walk-Forward ML & Algorithmic Compliance",
            "Brier Calibration, Drift & SEBI/Broker Rules",
            "Machine learning probability outputs (Bull/Bear/Neutral) require Brier score calibration and feature-drift checks. Live brokerage automation in India (SEBI) requires registered broker APIs, static IP whitelisting, daily 2FA TOTP authentication, and explicit user opt-in—never automated blindly."
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.School, contentDescription = null, tint = CyanAiAccent, modifier = Modifier.size(28.dp))
                    Column {
                        Text("Quantitative Trading Academy", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text("Institutional foundations for AI-assisted systematic trading", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        items(modules) { (title, subtitle, body) ->
            var expanded by remember { mutableStateOf(true) }
            TerminalCard(modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = EmeraldBull)
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = CyanAiAccent)
                    if (expanded) {
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }
        }
    }
}
