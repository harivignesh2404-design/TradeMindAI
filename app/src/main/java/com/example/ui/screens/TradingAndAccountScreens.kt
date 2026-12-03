package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.AuditLogEntry
import com.example.core.model.BrokerConnection
import com.example.core.model.MarketCategory
import com.example.core.model.MarketQuote
import com.example.core.model.PaperOrder
import com.example.core.model.PaperPosition
import com.example.core.model.PriceAlert
import com.example.core.model.UserProfile
import com.example.data.firestore.UiState
import com.example.data.market.MarketCatalog
import com.example.domain.broker.BrokerAdapterRegistry
import com.example.ui.components.MetricTile
import com.example.ui.components.TerminalCard
import com.example.ui.components.TerminalDisclaimerBanner
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalPanel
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
import java.util.Locale
import java.util.TimeZone

@Composable
fun PaperTradingScreen(
    selectedSymbol: String,
    quotes: Map<String, MarketQuote>,
    profile: UserProfile?,
    positions: List<PaperPosition>,
    orders: List<PaperOrder>,
    fxRateToAccount: (String, String) -> Double,
    onSelectSymbol: (String) -> Unit,
    onPlaceOrder: (String, String, String, Double, Double?, Double?, Double?, Double?, Double, Double) -> Unit,
    onCancelOrder: (String) -> Unit,
    onResetAccount: (Double, String) -> Unit
) {
    val activeInst = MarketCatalog.findInstrument(selectedSymbol)
    val quote = quotes[activeInst.symbol]
    val livePrice = quote?.currentPrice ?: activeInst.referencePrice
    val currency = profile?.baseCurrency ?: "INR"

    var side by remember { mutableStateOf("BUY") }
    var orderType by remember { mutableStateOf("MARKET") }
    var qtyText by remember { mutableStateOf("1.0") }
    var limitText by remember(selectedSymbol) { mutableStateOf("%.2f".format(livePrice)) }
    var stopText by remember(selectedSymbol) { mutableStateOf("%.2f".format(livePrice)) }
    var slText by remember(selectedSymbol) { mutableStateOf("%.2f".format(livePrice * 0.985)) }
    var tpText by remember(selectedSymbol) { mutableStateOf("%.2f".format(livePrice * 1.03)) }
    var slippageText by remember { mutableStateOf("0.05") }
    var spreadText by remember { mutableStateOf("0.02") }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetCapitalText by remember(profile?.paperInitialCapital) {
        mutableStateOf("%.0f".format(profile?.paperInitialCapital ?: 100_000.0))
    }

    val openPositions = positions.filter { it.status == "OPEN" }
    val pendingOrders = orders.filter { it.status == "PENDING" }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = CharcoalPanel,
            title = { Text("Confirm Paper Account Reset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Resetting clears open/pending simulation state or restores your virtual starting balance in $currency.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = resetCapitalText,
                        onValueChange = { resetCapitalText = it },
                        label = { Text("Initial Virtual Capital ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cap = resetCapitalText.toDoubleOrNull()?.coerceAtLeast(1000.0) ?: 100_000.0
                        onResetAccount(cap, currency)
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonBear, contentColor = TextPrimary)
                ) {
                    Text("Reset Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Available Cash",
                    value = "${"%.2f".format(profile?.paperAvailableBalance ?: 100_000.0)} $currency",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Realized PnL",
                    value = "${"%.2f".format(profile?.paperRealizedPnl ?: 0.0)} $currency",
                    valueColor = if ((profile?.paperRealizedPnl ?: 0.0) >= 0) EmeraldBull else CrimsonBear,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Open Slots",
                    value = "${openPositions.size}/${profile?.maxOpenPositions ?: 5}",
                    modifier = Modifier.weight(0.8f)
                )
            }
        }

        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = EmeraldBull)
                            Text("Paper Order Ticket", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            modifier = Modifier.height(48.dp).testTag("reset_paper_account_button")
                        ) {
                            Text("Reset")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarketCatalog.instruments.forEach { inst ->
                            FilterChip(
                                selected = inst.symbol == activeInst.symbol,
                                onClick = { onSelectSymbol(inst.symbol) },
                                label = { Text(inst.symbol) }
                            )
                        }
                    }

                    Text(
                        "${activeInst.symbol} (${activeInst.exchange}) • Current: ${"%.2f".format(livePrice)} ${activeInst.currency} • Feed: ${quote?.feedSource?.label ?: activeInst.feedSource.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanAiAccent
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = side == "BUY",
                            onClick = { side = "BUY" },
                            label = { Text("BUY / LONG") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = side == "SELL",
                            onClick = { side = "SELL" },
                            label = { Text("SELL / SHORT") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MARKET", "LIMIT", "STOP").forEach { t ->
                            FilterChip(
                                selected = orderType == t,
                                onClick = { orderType = t },
                                label = { Text(t) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text("Quantity") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("paper_order_qty_input")
                        )
                        if (orderType == "LIMIT") {
                            OutlinedTextField(
                                value = limitText,
                                onValueChange = { limitText = it },
                                label = { Text("Limit Price") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (orderType == "STOP") {
                            OutlinedTextField(
                                value = stopText,
                                onValueChange = { stopText = it },
                                label = { Text("Stop Trigger") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = slText,
                            onValueChange = { slText = it },
                            label = { Text("Stop-Loss (${activeInst.currency})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tpText,
                            onValueChange = { tpText = it },
                            label = { Text("Take-Profit (${activeInst.currency})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (orderType == "MARKET") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = slippageText,
                                onValueChange = { slippageText = it },
                                label = { Text("Slippage %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("paper_order_slippage_input")
                            )
                            OutlinedTextField(
                                value = spreadText,
                                onValueChange = { spreadText = it },
                                label = { Text("Spread %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("paper_order_spread_input")
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val qty = qtyText.toDoubleOrNull() ?: 0.0
                            val slip = slippageText.toDoubleOrNull()?.coerceIn(0.0, 5.0) ?: 0.05
                            val spread = spreadText.toDoubleOrNull()?.coerceIn(0.0, 5.0) ?: 0.02
                            onPlaceOrder(
                                activeInst.symbol,
                                side,
                                orderType,
                                qty,
                                if (orderType == "LIMIT") limitText.toDoubleOrNull() else null,
                                if (orderType == "STOP") stopText.toDoubleOrNull() else null,
                                slText.toDoubleOrNull(),
                                tpText.toDoubleOrNull(),
                                slip,
                                spread
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (side == "BUY") EmeraldBull else CrimsonBear,
                            contentColor = if (side == "BUY") NavyDeep else TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("place_paper_order_button")
                    ) {
                        Text("Submit $side $orderType Paper Order (Risk Checked)", fontWeight = FontWeight.Bold)
                    }

                    TerminalDisclaimerBanner("Paper trading simulation only. Slippage, fills, and metrics are informational output, not financial advice.")
                }
            }
        }

        item {
            Text("Open Paper Positions (${openPositions.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        if (openPositions.isEmpty()) {
            item {
                TerminalCard {
                    Text("No open paper positions.", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(openPositions, key = { it.id }) { pos ->
                val mark = quotes[pos.symbol]?.currentPrice ?: pos.avgEntryPrice
                val dir = if (pos.side == "SHORT") -1.0 else 1.0
                val fx = fxRateToAccount(pos.currency, currency)
                val unrealized = (mark - pos.avgEntryPrice) * pos.quantity * dir * fx
                TerminalCard {
                    Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pos.symbol} (${pos.side}) • Qty ${pos.quantity}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Entry ${"%.2f".format(pos.avgEntryPrice)} • Mark ${"%.2f".format(mark)} ${pos.currency}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("SL ${pos.stopLoss?.let { "%.2f".format(it) } ?: "None"} • TP ${pos.takeProfit?.let { "%.2f".format(it) } ?: "None"}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Text(
                            "${if (unrealized >= 0) "+" else ""}${"%.2f".format(unrealized)} $currency",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (unrealized >= 0) EmeraldBull else CrimsonBear
                        )
                    }
                }
            }
        }

        if (pendingOrders.isNotEmpty()) {
            item {
                Text("Pending Limit / Stop Orders (${pendingOrders.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(pendingOrders, key = { it.id }) { ord ->
                TerminalCard {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${ord.side} ${ord.quantity} ${ord.symbol} (${ord.orderType})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Target ${"%.2f".format(ord.limitPrice ?: ord.stopPrice ?: ord.executedPrice)} ${ord.currency}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        OutlinedButton(onClick = { onCancelOrder(ord.id) }, modifier = Modifier.height(48.dp)) {
                            Text("Cancel", color = CrimsonBear)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortfolioScreen(
    profile: UserProfile?,
    positions: List<PaperPosition>,
    quotes: Map<String, MarketQuote>,
    fxRateToAccount: (String, String) -> Double
) {
    val currency = profile?.baseCurrency ?: "INR"
    val cash = profile?.paperAvailableBalance ?: 100_000.0
    val openPositions = positions.filter { it.status == "OPEN" }
    val closedPositions = positions.filter { it.status != "OPEN" }

    var investedValue = 0.0
    var unrealizedTotal = 0.0
    val allocationByMarket = mutableMapOf<String, Double>()

    openPositions.forEach { pos ->
        val mark = quotes[pos.symbol]?.currentPrice ?: pos.avgEntryPrice
        val fx = fxRateToAccount(pos.currency, currency)
        val posVal = mark * pos.quantity * fx
        val dir = if (pos.side == "SHORT") -1.0 else 1.0
        investedValue += posVal
        unrealizedTotal += (mark - pos.avgEntryPrice) * pos.quantity * dir * fx
        allocationByMarket[pos.market] = (allocationByMarket[pos.market] ?: 0.0) + posVal
    }
    val totalEquity = cash + investedValue

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = EmeraldBull)
                        Text("Portfolio Valuation & Exposure", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    Text("${"%.2f".format(totalEquity)} $currency", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Cash", "${"%.2f".format(cash)}", modifier = Modifier.weight(1f))
                        MetricTile("Invested", "${"%.2f".format(investedValue)}", modifier = Modifier.weight(1f))
                        MetricTile(
                            "Unrealized",
                            "${if (unrealizedTotal >= 0) "+" else ""}${"%.2f".format(unrealizedTotal)}",
                            valueColor = if (unrealizedTotal >= 0) EmeraldBull else CrimsonBear,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Multi-Market Allocation", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (totalEquity <= 0.0) {
                        Text("No capital deployed.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    } else {
                        val cashPct = (cash / totalEquity).toFloat().coerceIn(0f, 1f)
                        AllocationBar("CASH ($currency)", cashPct, CyanAiAccent)
                        MarketCategory.entries.filter { it != MarketCategory.ALL }.forEach { cat ->
                            val v = allocationByMarket[cat.name] ?: 0.0
                            if (v > 0.0) {
                                AllocationBar(cat.label, (v / totalEquity).toFloat().coerceIn(0f, 1f), EmeraldBull)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Open Holdings (${openPositions.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        items(openPositions, key = { it.id }) { pos ->
            val mark = quotes[pos.symbol]?.currentPrice ?: pos.avgEntryPrice
            val fx = fxRateToAccount(pos.currency, currency)
            val pnl = (mark - pos.avgEntryPrice) * pos.quantity * (if (pos.side == "SHORT") -1.0 else 1.0) * fx
            TerminalCard {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${pos.symbol} • ${pos.market}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${pos.side} ${pos.quantity} @ ${"%.2f".format(pos.avgEntryPrice)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Text("${if (pnl >= 0) "+" else ""}${"%.2f".format(pnl)} $currency", style = MaterialTheme.typography.labelLarge, color = if (pnl >= 0) EmeraldBull else CrimsonBear)
                }
            }
        }

        if (closedPositions.isNotEmpty()) {
            item {
                Text("Closed Positions (${closedPositions.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(closedPositions, key = { it.id }) { pos ->
                TerminalCard {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${pos.symbol} (${pos.side}) • Closed", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("${"%.2f".format(pos.realizedPnl)} ${pos.currency}", style = MaterialTheme.typography.labelMedium, color = if (pos.realizedPnl >= 0) EmeraldBull else CrimsonBear)
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationBar(label: String, fraction: Float, barColor: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("${"%.1f".format(fraction * 100)}%", style = MaterialTheme.typography.labelSmall, color = barColor)
        }
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = barColor)
    }
}

@Composable
fun TradingHistoryScreen(
    ordersState: UiState<List<PaperOrder>>,
    auditLogsState: UiState<List<AuditLogEntry>>
) {
    val utcFmt = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = CyanAiAccent)
                Text("Paper Order & Execution History", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }
        when (ordersState) {
            is UiState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is UiState.Error -> item { Text(ordersState.message, color = CrimsonBear) }
            is UiState.Success -> {
                if (ordersState.data.isEmpty()) {
                    item {
                        TerminalCard {
                            Text("No orders placed yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(14.dp))
                        }
                    }
                } else {
                    items(ordersState.data, key = { it.id }) { ord ->
                        TerminalCard {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${ord.side} ${ord.quantity} ${ord.symbol} (${ord.orderType})", style = MaterialTheme.typography.titleSmall, color = if (ord.side == "BUY") EmeraldBull else CrimsonBear)
                                    Text(ord.status, style = MaterialTheme.typography.labelMedium, color = CyanAiAccent)
                                }
                                Text("Exec @ ${"%.2f".format(ord.executedPrice)} ${ord.currency} • Fee ${"%.2f".format(ord.tradingCost)}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text(
                                    "${ord.createdAt?.toDate()?.let { utcFmt.format(it) } ?: "Syncing"} • ${ord.notes ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        if (auditLogsState is UiState.Success && auditLogsState.data.isNotEmpty()) {
            item {
                Text("System Audit Log", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(auditLogsState.data.take(15), key = { it.id }) { log ->
                TerminalCard {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${log.eventType} (${log.severity})", style = MaterialTheme.typography.labelMedium, color = VioletQuant)
                        Text(log.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun AlertsScreen(
    selectedSymbol: String,
    alertsState: UiState<List<PriceAlert>>,
    quotes: Map<String, MarketQuote>,
    onAddAlert: (String, String, String, Double) -> Unit,
    onToggleAlert: (String, Boolean) -> Unit,
    onDeleteAlert: (String) -> Unit
) {
    var symbol by remember(selectedSymbol) { mutableStateOf(selectedSymbol) }
    var conditionType by remember { mutableStateOf("PRICE_ABOVE") }
    val defaultThreshold = quotes[symbol]?.currentPrice ?: MarketCatalog.findInstrument(symbol).referencePrice
    var thresholdText by remember(symbol) { mutableStateOf("%.2f".format(defaultThreshold)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = AmberWarn)
                        Text("Price & Indicator Alerts", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarketCatalog.instruments.take(10).forEach { inst ->
                            FilterChip(selected = symbol == inst.symbol, onClick = { symbol = inst.symbol }, label = { Text(inst.symbol) })
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PRICE_ABOVE", "PRICE_BELOW", "RSI_OVERBOUGHT", "RSI_OVERSOLD").forEach { cond ->
                            FilterChip(selected = conditionType == cond, onClick = { conditionType = cond }, label = { Text(cond) })
                        }
                    }
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("Threshold Value") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("alert_threshold_input")
                    )
                    Button(
                        onClick = {
                            val inst = MarketCatalog.findInstrument(symbol)
                            val threshold = thresholdText.toDoubleOrNull() ?: inst.referencePrice
                            onAddAlert(inst.symbol, inst.market.name, conditionType, threshold)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAiAccent, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_alert_button")
                    ) {
                        Text("Arm Cloud Alert", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (alertsState) {
            is UiState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is UiState.Error -> item { Text(alertsState.message, color = CrimsonBear) }
            is UiState.Success -> {
                items(alertsState.data, key = { it.id }) { alert ->
                    TerminalCard {
                        Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${alert.symbol} • ${alert.conditionType}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Threshold: ${"%.2f".format(alert.thresholdValue)} • ${if (alert.triggered) "TRIGGERED" else "ARMED"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = alert.active, onCheckedChange = { onToggleAlert(alert.id, it) })
                                IconButton(onClick = { onDeleteAlert(alert.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete alert", tint = CrimsonBear)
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
fun BrokerConnectionsScreen(
    connectionsState: UiState<List<BrokerConnection>>,
    onSaveConnection: (String, String, String, Boolean, Boolean, Boolean, Boolean, String) -> Unit
) {
    val existingMap = ((connectionsState as? UiState.Success)?.data.orEmpty()).associateBy { it.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavyDeep),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalDisclaimerBanner("Live real-money brokerage execution is disabled by default. Only adapter metadata & sandbox readiness are stored here; never enter raw broker passwords.")
        }
        items(BrokerAdapterRegistry.adapters, key = { it.id }) { spec ->
            val saved = existingMap[spec.id]
            var sandboxMode by remember(saved) { mutableStateOf(saved?.environmentMode == "SANDBOX") }
            var connected by remember(saved) { mutableStateOf(saved?.connected ?: false) }
            var liveOptIn by remember(saved) { mutableStateOf(saved?.liveTradingOptIn ?: false) }
            var complianceChecked by remember(saved) { mutableStateOf(saved?.complianceVerified ?: false) }
            var keyLabel by remember(saved) { mutableStateOf(saved?.apiKeyLabel ?: "") }

            TerminalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = CyanAiAccent)
                            Column {
                                Text(spec.brokerName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("${spec.region} • ${spec.marketScope}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        Surface(
                            color = if (sandboxMode) EmeraldBullDark else CrimsonBearDark,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (sandboxMode) "SANDBOX" else "LIVE LOCKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sandboxMode) EmeraldBull else CrimsonBear,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text("Orders: ${spec.supportedOrderTypes.joinToString()} • Sandbox API: ${if (spec.sandboxSupported) "Yes" else "No"}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("Compliance: ${spec.regulatoryFramework}", style = MaterialTheme.typography.bodySmall, color = AmberWarn)
                    Text("Required Environment Secrets: ${spec.requiredSecretNames.joinToString()}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)

                    OutlinedTextField(
                        value = keyLabel,
                        onValueChange = { keyLabel = it },
                        label = { Text("Credential Alias / Account Label (No Secrets)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Enable Sandbox Adapter", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Switch(checked = sandboxMode, onCheckedChange = { sandboxMode = it; connected = it })
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = complianceChecked, onCheckedChange = { complianceChecked = it })
                        Text("Acknowledge exchange static-IP / 2FA & algorithmic risk policies", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = liveOptIn, onCheckedChange = { liveOptIn = it })
                        Text("Explicit Live-Readiness Opt-In (remains locked in app)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }

                    Button(
                        onClick = {
                            onSaveConnection(
                                spec.id,
                                spec.brokerName,
                                spec.marketScope,
                                sandboxMode,
                                connected,
                                liveOptIn,
                                complianceChecked,
                                keyLabel.ifBlank { "${spec.id}_sandbox" }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CharcoalElevated, contentColor = CyanAiAccent),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Adapter Configuration")
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    userEmail: String,
    onSaveRiskSettings: (String, Double, Double, Long) -> Unit,
    onSignOut: () -> Unit
) {
    var baseCurrency by remember(profile?.baseCurrency) { mutableStateOf(profile?.baseCurrency ?: "INR") }
    var riskPerTrade by remember(profile?.riskPerTradePct) { mutableStateOf("%.2f".format(profile?.riskPerTradePct ?: 1.0)) }
    var maxDailyLoss by remember(profile?.maxDailyLossPct) { mutableStateOf("%.2f".format(profile?.maxDailyLossPct ?: 3.0)) }
    var maxOpenPos by remember(profile?.maxOpenPositions) { mutableStateOf("${profile?.maxOpenPositions ?: 5}") }

    LaunchedEffect(profile?.baseCurrency) {
        if (profile != null) {
            baseCurrency = profile.baseCurrency
            riskPerTrade = "%.2f".format(profile.riskPerTradePct)
            maxDailyLoss = "%.2f".format(profile.maxDailyLossPct)
            maxOpenPos = "${profile.maxOpenPositions}"
        }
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
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = CyanAiAccent)
                        Text("Account & Risk Engine Settings", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    Text("Signed in as: ${profile?.displayName ?: "Trader"} ($userEmail)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)

                    Text("Account Base Currency", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("INR", "USD", "EUR", "GBP").forEach { curr ->
                            FilterChip(
                                selected = baseCurrency == curr,
                                onClick = { baseCurrency = curr },
                                label = { Text(curr) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = riskPerTrade,
                        onValueChange = { riskPerTrade = it },
                        label = { Text("Max Risk Per Trade % (0.1 - 5.0)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maxDailyLoss,
                        onValueChange = { maxDailyLoss = it },
                        label = { Text("Max Daily Loss Limit % (0.5 - 10.0)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maxOpenPos,
                        onValueChange = { maxOpenPos = it },
                        label = { Text("Max Concurrent Open Positions (1 - 25)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveRiskSettings(
                                baseCurrency,
                                riskPerTrade.toDoubleOrNull()?.coerceIn(0.1, 5.0) ?: 1.0,
                                maxDailyLoss.toDoubleOrNull()?.coerceIn(0.5, 10.0) ?: 3.0,
                                maxOpenPos.toLongOrNull()?.coerceIn(1L, 25L) ?: 5L
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_risk_settings_button")
                    ) {
                        Text("Save Risk & Currency Preferences", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            TerminalCard(borderColor = CrimsonBear.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Session & Security", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Cloud data is isolated per verified Google account UID under zero-trust Firestore rules.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonBear, contentColor = TextPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                    ) {
                        Text("Sign Out", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
