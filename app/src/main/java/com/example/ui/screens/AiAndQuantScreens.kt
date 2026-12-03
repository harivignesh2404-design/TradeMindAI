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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.AiMarketAnalysis
import com.example.core.model.ChatMessage
import com.example.core.model.MarketCategory
import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.MlPredictionResult
import com.example.core.model.SavedAiAnalysis
import com.example.core.model.Timeframe
import com.example.core.model.TradingSignal
import com.example.data.firestore.UiState
import com.example.data.market.MarketCatalog
import com.example.ui.components.FeedBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.SignalBadge
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalDisclaimerBanner
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CyanAiAccent
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletQuant

@Composable
fun AiAnalystScreen(
    instrument: MarketInstrument,
    timeframe: Timeframe,
    aiAnalystState: UiState<AiMarketAnalysis>?,
    savedAnalysesState: UiState<List<SavedAiAnalysis>>,
    onRunAnalysis: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanAiAccent)
                        Text("Gemini AI Market Analyst", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    Text(
                        "Target: ${instrument.symbol} (${instrument.market.label}) • ${timeframe.label} • Feed: ${instrument.feedSource.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onRunAnalysis,
                        enabled = aiAnalystState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAiAccent, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().testTag("run_gemini_analysis_button")
                    ) {
                        if (aiAnalystState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NavyDeep, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Streaming Gemini Analysis...")
                        } else {
                            Text("Generate Structured Gemini Analysis")
                        }
                    }
                }
            }
        }

        when (aiAnalystState) {
            is UiState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = CyanAiAccent) }
            is UiState.Error -> item {
                TerminalCard(borderColor = CrimsonBear) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Analysis Error", style = MaterialTheme.typography.titleMedium, color = CrimsonBear)
                        Spacer(Modifier.height(4.dp))
                        Text(aiAnalystState.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }
            is UiState.Success -> {
                val a = aiAnalystState.data
                item {
                    TerminalCard(borderColor = CyanAiAccent.copy(alpha = 0.6f)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${a.instrument} (${a.timeframe})", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text("${a.marketTrend} • ${a.sentiment}", style = MaterialTheme.typography.labelLarge, color = EmeraldBull)
                            }
                            Text("Data Timestamp: ${a.dataTimestamp}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text("Potential Setup", style = MaterialTheme.typography.labelMedium, color = CyanAiAccent)
                            Text(a.potentialSetup, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

                            Text("Verified Technical Observations", style = MaterialTheme.typography.labelMedium, color = CyanAiAccent)
                            a.technicalObservations.forEach { obs ->
                                Text("• $obs", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Supports", style = MaterialTheme.typography.labelMedium, color = EmeraldBull)
                                    a.supportLevels.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = TextPrimary) }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Resistances", style = MaterialTheme.typography.labelMedium, color = CrimsonBear)
                                    a.resistanceLevels.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = TextPrimary) }
                                }
                            }

                            Text("Risk Factors & Missing Data", style = MaterialTheme.typography.labelMedium, color = AmberWarn)
                            a.riskFactors.forEach { rf -> Text("• $rf", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }

                            Text("Invalidation Conditions", style = MaterialTheme.typography.labelMedium, color = CrimsonBear)
                            a.invalidationConditions.forEach { inv -> Text("• $inv", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }

                            Text("Explanation", style = MaterialTheme.typography.labelMedium, color = CyanAiAccent)
                            Text(a.explanation, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            }
            null -> item {
                TerminalDisclaimerBanner("Gemini analyzes only verified platform indicator snapshots and cannot submit broker orders.")
            }
        }

        item {
            Text("Saved AI Analysis History", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        when (savedAnalysesState) {
            is UiState.Success -> {
                items(savedAnalysesState.data, key = { it.id }) { item ->
                    TerminalCard {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.instrument} (${item.timeframe})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(item.marketTrend, style = MaterialTheme.typography.labelSmall, color = CyanAiAccent)
                            }
                            Text(item.potentialSetup, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
            else -> {}
        }
    }
}

@Composable
fun MlPredictionsScreen(
    prediction: MlPredictionResult?
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (prediction == null) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return@LazyColumn
        }

        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = VioletQuant)
                        Text("${prediction.symbol} — ML Regime & Probability", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    Text("${prediction.modelName} (${prediction.modelVersion})", style = MaterialTheme.typography.bodySmall, color = CyanAiAccent)
                    Text("Horizon: ${prediction.predictionHorizon} • ${prediction.trainingPeriodSummary}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Bullish Prob", "${(prediction.bullishProbability * 100).toInt()}%", valueColor = EmeraldBull, modifier = Modifier.weight(1f))
                MetricTile("Neutral Prob", "${(prediction.neutralProbability * 100).toInt()}%", valueColor = AmberWarn, modifier = Modifier.weight(1f))
                MetricTile("Bearish Prob", "${(prediction.bearishProbability * 100).toInt()}%", valueColor = CrimsonBear, modifier = Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Market Regime", prediction.marketRegime, valueColor = VioletQuant, modifier = Modifier.weight(1f))
                MetricTile("Vol Forecast", "${"%.1f".format(prediction.volatilityForecastPct)}%", subValue = "Annualized", modifier = Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Walk-Forward Acc", "${"%.1f".format(prediction.walkForwardAccuracyPct)}%", subValue = "OOS Precision ${"%.1f".format(prediction.outOfSamplePrecisionPct)}%", modifier = Modifier.weight(1f))
                MetricTile("Brier / Drift", "${"%.3f".format(prediction.brierScore)} • ${prediction.driftStatus}", subValue = "Anomaly Z=${"%.2f".format(prediction.anomalyScore)}", valueColor = if (prediction.anomalyDetected) AmberWarn else EmeraldBull, modifier = Modifier.weight(1f))
            }
        }

        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Feature Contributions", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    prediction.featureImportances.forEach { (feat, w) ->
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(feat, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text("${(w * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = CyanAiAccent)
                            }
                            LinearProgressIndicator(progress = { w.toFloat() }, modifier = Modifier.fillMaxWidth(), color = VioletQuant)
                        }
                    }
                }
            }
        }

        item {
            TerminalDisclaimerBanner(prediction.limitations)
        }
    }
}

@Composable
fun TradingSignalsScreen(
    signals: List<TradingSignal>,
    onSelectInstrument: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalDisclaimerBanner("Signals combine deterministic TA, price action, regime, and ML estimates. Stale/missing data enforces NO TRADE.")
        }
        if (signals.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        items(signals, key = { it.id }) { sig ->
            TerminalCard(modifier = Modifier.fillMaxWidth().clickable { onSelectInstrument(sig.symbol) }) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${sig.symbol} (${sig.exchange})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${sig.market.label} • ${sig.timeframe.label} • ${"%.2f".format(sig.verifiedPrice)} ${sig.currency}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FeedBadge(sig.feedSource)
                            SignalBadge(sig.action)
                        }
                    }
                    Text("Confidence: ${sig.confidenceScore}/100 • Stop: ${"%.2f".format(sig.stopLoss)} • Targets: ${sig.targetLevels.joinToString(" / ") { "%.2f".format(it) }} • R:R ${"%.2f".format(sig.riskRewardRatio)}", style = MaterialTheme.typography.labelMedium, color = CyanAiAccent)
                    Text("Entry: ${sig.entryCondition}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    if (sig.supportingIndicators.isNotEmpty()) {
                        Text("Evidence: ${sig.supportingIndicators.joinToString("; ")}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Text("Invalidation: ${sig.invalidationCondition}", style = MaterialTheme.typography.bodySmall, color = CrimsonBear)
                    Text(sig.confidenceDefinition, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}

@Composable
fun ScreenerScreen(
    marketCategory: MarketCategory,
    quotes: Map<String, MarketQuote>,
    savedFilter: String,
    onSaveFilter: (String) -> Unit,
    onSelectInstrument: (String) -> Unit
) {
    var activeFilter by remember(marketCategory) { mutableStateOf("ALL") }
    val filters = when (marketCategory) {
        MarketCategory.STOCKS -> listOf("ALL", "GAINERS", "LOSERS", "HIGH_VOL", "NSE_BSE", "US_EQUITY")
        MarketCategory.CRYPTO -> listOf("ALL", "GAINERS", "HIGH_VOL", "HIGH_VOLATILITY")
        MarketCategory.FOREX -> listOf("ALL", "GAINERS", "LOW_SPREAD")
        MarketCategory.COMMODITIES -> listOf("ALL", "GAINERS", "ENERGY_METALS")
        MarketCategory.ALL -> listOf("ALL", "GAINERS", "LOSERS")
    }

    val instruments = remember(marketCategory, activeFilter, quotes) {
        val base = MarketCatalog.instruments.filter { it.market == marketCategory }
        when (activeFilter) {
            "GAINERS" -> base.sortedByDescending { quotes[it.symbol]?.changePercent ?: 0.0 }
            "LOSERS" -> base.sortedBy { quotes[it.symbol]?.changePercent ?: 0.0 }
            "HIGH_VOL" -> base.sortedByDescending { quotes[it.symbol]?.volume ?: 0.0 }
            "HIGH_VOLATILITY" -> base.sortedByDescending { quotes[it.symbol]?.annualizedVolatilityPct ?: 0.0 }
            "NSE_BSE" -> base.filter { it.exchange in listOf("NSE", "BSE") }
            "US_EQUITY" -> base.filter { it.exchange in listOf("NASDAQ", "NYSE") }
            "LOW_SPREAD" -> base.sortedBy { quotes[it.symbol]?.spreadBps ?: 99.0 }
            else -> base
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${marketCategory.label} Screener", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Button(onClick = { onSaveFilter("${marketCategory.shortLabel}:$activeFilter") }) {
                    Text("Save Filter")
                }
            }
            if (savedFilter != "ALL") {
                Text("Saved Preset: $savedFilter", style = MaterialTheme.typography.labelSmall, color = CyanAiAccent)
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { f ->
                    FilterChip(selected = activeFilter == f, onClick = { activeFilter = f }, label = { Text(f) })
                }
            }
        }
        items(instruments, key = { it.symbol }) { inst ->
            val q = quotes[inst.symbol]
            val chg = q?.changePercent ?: 0.0
            TerminalCard(modifier = Modifier.fillMaxWidth().clickable { onSelectInstrument(inst.symbol) }) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${inst.symbol} (${inst.exchange})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("${inst.displayName} • Cap ${inst.marketCapLabel}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            "Vol ${"%.0f".format(q?.volume ?: 0.0)} • AnnVol ${"%.1f".format(q?.annualizedVolatilityPct ?: 0.0)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${"%.2f".format(q?.currentPrice ?: inst.referencePrice)} ${inst.currency}", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("${if (chg >= 0) "+" else ""}${"%.2f".format(chg)}%", style = MaterialTheme.typography.labelMedium, color = if (chg >= 0) EmeraldBull else CrimsonBear)
                        FeedBadge(q?.feedSource ?: inst.feedSource)
                    }
                }
            }
        }
    }
}

@Composable
fun AiAssistantScreen(
    messages: List<ChatMessage>,
    isStreaming: Boolean,
    errorMessage: String?,
    onSendMessage: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    val quickPrompts = listOf(
        "Analyze current active instrument",
        "Evaluate my paper trading risk",
        "Explain Sharpe ratio vs Sortino ratio",
        "Help me design an EMA crossover strategy"
    )

    Column(modifier = Modifier.fillMaxSize().background(NavyDeep).padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { qp ->
                FilterChip(
                    selected = false,
                    onClick = { if (!isStreaming) onSendMessage(qp) },
                    label = { Text(qp, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (isUser) CyanAiAccent.copy(alpha = 0.16f) else CharcoalPanel,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isUser) CyanAiAccent.copy(0.5f) else CharcoalBorder),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                if (isUser) "YOU" else "TRADEMIND ASSISTANT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) CyanAiAccent else EmeraldBull,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                msg.content.ifBlank { "Thinking..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonBear, modifier = Modifier.size(16.dp))
                Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = CrimsonBear)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask TradeMind Assistant...") },
                modifier = Modifier.weight(1f).testTag("assistant_input_field"),
                maxLines = 3
            )
            IconButton(
                onClick = {
                    val text = input.trim()
                    if (text.isNotBlank() && !isStreaming) {
                        input = ""
                        onSendMessage(text)
                    }
                },
                enabled = !isStreaming && input.isNotBlank(),
                modifier = Modifier
                    .size(50.dp)
                    .background(CyanAiAccent, RoundedCornerShape(12.dp))
                    .testTag("assistant_send_button")
            ) {
                if (isStreaming) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NavyDeep, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to TradeMind Assistant", tint = NavyDeep)
                }
            }
        }
    }
}
