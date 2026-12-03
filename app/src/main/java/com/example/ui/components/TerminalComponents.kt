package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.Candle
import com.example.core.model.DataFeedSource
import com.example.core.model.IndicatorSeries
import com.example.core.model.MarketInstrument
import com.example.core.model.MarketQuote
import com.example.core.model.SignalAction
import com.example.data.market.MarketCatalog
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnDark
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonBearDark
import com.example.ui.theme.CyanAiAccent
import com.example.ui.theme.CyanAiDark
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldBullDark
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletQuant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalTopBar(
    title: String,
    activeAlertsCount: Int,
    killSwitchActive: Boolean,
    feedSource: DataFeedSource,
    onMenuClick: () -> Unit,
    onSearchClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = NavySurface,
            titleContentColor = TextPrimary
        ),
        navigationIcon = {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.testTag("nav_drawer_button")
            ) {
                Icon(Icons.Filled.Menu, contentDescription = "Open Terminal Navigation")
            }
        },
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                if (killSwitchActive) CrimsonBear
                                else if (feedSource.isLive) EmeraldBull
                                else AmberWarn,
                                CircleShape
                            )
                    )
                    Text(
                        text = if (killSwitchActive) "KILL SWITCH ACTIVE" else "${feedSource.label} • PAPER MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (killSwitchActive) CrimsonBear else TextSecondary
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onSearchClick, modifier = Modifier.testTag("global_search_button")) {
                Icon(Icons.Filled.Search, contentDescription = "Global Instrument Search", tint = TextPrimary)
            }
            IconButton(onClick = onRefreshClick, modifier = Modifier.testTag("refresh_market_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh Market Feeds", tint = CyanAiAccent)
            }
            IconButton(onClick = onAlertsClick, modifier = Modifier.testTag("top_alerts_button")) {
                BadgedBox(
                    badge = {
                        if (activeAlertsCount > 0) {
                            Badge(containerColor = CrimsonBear, contentColor = TextPrimary) {
                                Text("$activeAlertsCount")
                            }
                        }
                    }
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = "Alerts & Notifications", tint = TextPrimary)
                }
            }
        }
    )
}

@Composable
fun TerminalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = CharcoalBorder,
    containerColor: Color = CharcoalPanel,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        content()
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    subValue: String? = null,
    valueColor: Color = TextPrimary,
    modifier: Modifier = Modifier
) {
    TerminalCard(modifier = modifier, containerColor = CharcoalElevated) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subValue.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subValue, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            }
        }
    }
}

@Composable
fun FeedBadge(feedSource: DataFeedSource) {
    val (bg, fg) = when (feedSource) {
        DataFeedSource.LIVE_PUBLIC_API -> EmeraldBullDark to EmeraldBull
        DataFeedSource.DEMO_SYNTHETIC -> AmberWarnDark to AmberWarn
        DataFeedSource.CACHED_FALLBACK -> CyanAiDark to CyanAiAccent
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f))
    ) {
        Text(
            text = feedSource.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun SignalBadge(action: SignalAction) {
    val (bg, fg) = when (action) {
        SignalAction.BUY -> EmeraldBullDark to EmeraldBull
        SignalAction.SELL -> CrimsonBearDark to CrimsonBear
        SignalAction.HOLD -> AmberWarnDark to AmberWarn
        SignalAction.NO_TRADE -> CharcoalElevated to TextMuted
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.6f))
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TerminalDisclaimerBanner(text: String) {
    Surface(
        color = CharcoalElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
fun CandlestickChartCanvas(
    candles: List<Candle>,
    series: IndicatorSeries?,
    showEmaOverlay: Boolean = true,
    showBollingerOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    val displayCandles = remember(candles) { candles.takeLast(60) }
    val offsetCount = max(0, candles.size - displayCandles.size)
    var inspectedIndex by remember(displayCandles) { mutableStateOf<Int?>(null) }

    Column(modifier = modifier) {
        if (displayCandles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(NavyDeep, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("Waiting for verified OHLCV bars...", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
            return
        }

        val inspectedCandle = inspectedIndex?.let { displayCandles.getOrNull(it) } ?: displayCandles.last()
        val utcFmt = remember {
            SimpleDateFormat("MM-dd HH:mm 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "O ${"%.2f".format(inspectedCandle.open)}  H ${"%.2f".format(inspectedCandle.high)}  L ${"%.2f".format(inspectedCandle.low)}  C ${"%.2f".format(inspectedCandle.close)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (inspectedCandle.isBullish) EmeraldBull else CrimsonBear
            )
            Text(
                text = utcFmt.format(Date(inspectedCandle.timestampUtcMillis)),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(NavyDeep, RoundedCornerShape(10.dp))
                .pointerInput(displayCandles) {
                    detectTapGestures { offset ->
                        val step = size.width.toFloat() / max(1, displayCandles.size)
                        val idx = (offset.x / step).toInt().coerceIn(0, displayCandles.lastIndex)
                        inspectedIndex = idx
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val w = size.width
                val h = size.height
                val chartH = h * 0.78f
                val volTop = h * 0.82f
                val volH = h * 0.18f

                var minPrice = displayCandles.minOf { it.low }
                var maxPrice = displayCandles.maxOf { it.high }
                if (showBollingerOverlay && series != null) {
                    for (k in displayCandles.indices) {
                        val gi = offsetCount + k
                        series.bollingerUpper.getOrNull(gi)?.let { maxPrice = max(maxPrice, it) }
                        series.bollingerLower.getOrNull(gi)?.let { minPrice = min(minPrice, it) }
                    }
                }
                val priceRange = max(maxPrice - minPrice, 1e-6)
                val maxVol = max(displayCandles.maxOf { it.volume }, 1.0)

                // Grid lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                for (g in 0..3) {
                    val gy = chartH * (g / 3f)
                    drawLine(
                        color = CharcoalBorder.copy(alpha = 0.6f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f,
                        pathEffect = dash
                    )
                }

                val slotW = w / displayCandles.size
                val candleBodyW = max(2f, slotW * 0.62f)

                fun priceToY(p: Double): Float =
                    chartH - (((p - minPrice) / priceRange).toFloat() * chartH)

                displayCandles.forEachIndexed { idx, c ->
                    val cx = idx * slotW + slotW / 2f
                    val color = if (c.isBullish) EmeraldBull else CrimsonBear

                    // Wick
                    drawLine(
                        color = color,
                        start = Offset(cx, priceToY(c.high)),
                        end = Offset(cx, priceToY(c.low)),
                        strokeWidth = 1.5f
                    )

                    // Body
                    val topY = priceToY(max(c.open, c.close))
                    val botY = priceToY(min(c.open, c.close))
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - candleBodyW / 2f, topY),
                        size = Size(candleBodyW, max(2f, botY - topY))
                    )

                    // Volume bar
                    val vHeight = ((c.volume / maxVol).toFloat() * volH).coerceAtLeast(2f)
                    drawRect(
                        color = color.copy(alpha = 0.45f),
                        topLeft = Offset(cx - candleBodyW / 2f, volTop + (volH - vHeight)),
                        size = Size(candleBodyW, vHeight)
                    )
                }

                // Overlay helpers
                fun drawSeriesLine(values: List<Double?>?, lineColor: Color, stroke: Float = 2f) {
                    if (values == null) return
                    val path = Path()
                    var started = false
                    for (k in displayCandles.indices) {
                        val v = values.getOrNull(offsetCount + k) ?: continue
                        val x = k * slotW + slotW / 2f
                        val y = priceToY(v)
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                    if (started) {
                        drawPath(path = path, color = lineColor, style = Stroke(width = stroke))
                    }
                }

                if (showEmaOverlay && series != null) {
                    drawSeriesLine(series.ema9, CyanAiAccent, 2.2f)
                    drawSeriesLine(series.ema21, AmberWarn, 2.2f)
                }
                if (showBollingerOverlay && series != null) {
                    drawSeriesLine(series.bollingerUpper, VioletQuant.copy(alpha = 0.7f), 1.5f)
                    drawSeriesLine(series.bollingerLower, VioletQuant.copy(alpha = 0.7f), 1.5f)
                }

                // Crosshair
                inspectedIndex?.let { sel ->
                    if (sel in displayCandles.indices) {
                        val cx = sel * slotW + slotW / 2f
                        drawLine(
                            color = TextSecondary.copy(alpha = 0.65f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, h),
                            strokeWidth = 1f,
                            pathEffect = dash
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EquityCurveCanvas(
    equityCurve: List<Double>,
    benchmarkCurve: List<Double>,
    modifier: Modifier = Modifier
) {
    if (equityCurve.size < 2) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .background(NavyDeep, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val allVals = equityCurve + benchmarkCurve
            val minV = allVals.minOrNull() ?: 0.0
            val maxV = allVals.maxOrNull() ?: 1.0
            val range = max(maxV - minV, 1e-6)

            fun plot(vals: List<Double>, color: Color, width: Float) {
                val path = Path()
                vals.forEachIndexed { idx, v ->
                    val x = (idx.toFloat() / max(1, vals.lastIndex)) * w
                    val y = h - (((v - minV) / range).toFloat() * h)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = color, style = Stroke(width = width))
            }

            plot(benchmarkCurve, TextMuted.copy(alpha = 0.7f), 2f)
            val eqColor = if ((equityCurve.lastOrNull() ?: 0.0) >= (equityCurve.firstOrNull() ?: 0.0)) {
                EmeraldBull
            } else {
                CrimsonBear
            }
            plot(equityCurve, eqColor, 3f)
        }
    }
}

@Composable
fun GlobalSearchDialog(
    quotes: Map<String, MarketQuote>,
    onSelectInstrument: (MarketInstrument) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim()
        if (q.isBlank()) MarketCatalog.instruments
        else MarketCatalog.instruments.filter {
            it.symbol.contains(q, ignoreCase = true) ||
                it.displayName.contains(q, ignoreCase = true) ||
                it.exchange.contains(q, ignoreCase = true) ||
                it.market.label.contains(q, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalPanel,
        title = { Text("Global Multi-Market Search", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search NSE, NASDAQ, Crypto, FX, Gold...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("global_search_input")
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.symbol }) { inst ->
                        val q = quotes[inst.symbol]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CharcoalElevated, RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelectInstrument(inst)
                                    onDismiss()
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${inst.symbol} • ${inst.exchange}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(inst.displayName, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${"%.2f".format(q?.currentPrice ?: inst.referencePrice)} ${inst.currency}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary
                                )
                                FeedBadge(q?.feedSource ?: inst.feedSource)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
