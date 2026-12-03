package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.ui.graphics.vector.ImageVector

enum class TerminalRoute(
    val route: String,
    val title: String,
    val section: String,
    val icon: ImageVector
) {
    LANDING("landing", "Platform Overview", "Core", Icons.Filled.Home),
    DASHBOARD("dashboard", "Dashboard", "Core", Icons.Filled.Dashboard),
    MARKETS("markets", "Markets", "Core", Icons.Filled.CandlestickChart),
    INSTRUMENT_DETAIL("instrument_detail", "Instrument Detail", "Core", Icons.AutoMirrored.Filled.ShowChart),
    AI_ANALYST("ai_analyst", "AI Analyst", "Intelligence", Icons.Filled.AutoAwesome),
    TRADING_SIGNALS("trading_signals", "AI Trading Signals", "Intelligence", Icons.Filled.Speed),
    ML_PREDICTIONS("ml_predictions", "ML Predictions", "Intelligence", Icons.Filled.Psychology),
    TECHNICAL_ANALYSIS("technical_analysis", "Technical Analysis", "Intelligence", Icons.Filled.Analytics),
    STOCK_SCREENER("stock_screener", "Stock Screener", "Screeners", Icons.Filled.Timeline),
    CRYPTO_SCREENER("crypto_screener", "Crypto Screener", "Screeners", Icons.Filled.CurrencyBitcoin),
    FOREX_SCREENER("forex_screener", "Forex Screener", "Screeners", Icons.Filled.CurrencyExchange),
    COMMODITY_SCREENER("commodity_screener", "Commodity Screener", "Screeners", Icons.Filled.OilBarrel),
    STRATEGY_BUILDER("strategy_builder", "Strategy Builder", "Algorithms", Icons.Filled.Build),
    BACKTESTING("backtesting", "Backtesting", "Algorithms", Icons.Filled.Science),
    PAPER_TRADING("paper_trading", "Paper Trading", "Execution", Icons.Filled.ReceiptLong),
    AUTOMATED_TRADING("automated_trading", "Automated Trading", "Execution", Icons.Filled.PlayCircle),
    PORTFOLIO("portfolio", "Portfolio", "Account", Icons.Filled.AccountBalanceWallet),
    WATCHLIST("watchlist", "Watchlist", "Account", Icons.Filled.Bookmark),
    ALERTS("alerts", "Alerts", "Account", Icons.Filled.NotificationsActive),
    TRADING_HISTORY("trading_history", "Trading History", "Account", Icons.Filled.History),
    AI_ASSISTANT("ai_assistant", "AI Assistant", "Intelligence", Icons.Filled.SmartToy),
    LEARNING_CENTER("learning_center", "Learning Center", "Platform", Icons.Filled.School),
    BROKER_CONNECTIONS("broker_connections", "Broker Connections", "Platform", Icons.Filled.AccountBalance),
    SETTINGS("settings", "Settings", "Platform", Icons.Filled.Settings);

    companion object {
        val bottomBarDestinations = listOf(DASHBOARD, MARKETS, AI_ANALYST, PAPER_TRADING, PORTFOLIO)
    }
}
