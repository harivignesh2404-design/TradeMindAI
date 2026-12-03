package com.example.domain.broker

data class BrokerAdapterSpec(
    val id: String,
    val brokerName: String,
    val region: String,
    val marketScope: String,
    val supportedOrderTypes: List<String>,
    val sandboxSupported: Boolean,
    val regulatoryFramework: String,
    val requiredSecretNames: List<String>
)

object BrokerAdapterRegistry {
    val adapters: List<BrokerAdapterSpec> = listOf(
        BrokerAdapterSpec(
            id = "zerodha_kite",
            brokerName = "Zerodha Kite Connect",
            region = "India",
            marketScope = "NSE / BSE Equities & F&O",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "SL", "SL-M"),
            sandboxSupported = false,
            regulatoryFramework = "SEBI Algo Circular & NSE/BSE Static IP / Daily 2FA TOTP",
            requiredSecretNames = listOf("ZERODHA_KITE_API_KEY", "ZERODHA_ACCESS_TOKEN")
        ),
        BrokerAdapterSpec(
            id = "upstox",
            brokerName = "Upstox Pro API v2",
            region = "India",
            marketScope = "NSE / BSE / MCX",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "SL", "SL-M"),
            sandboxSupported = true,
            regulatoryFramework = "SEBI OAuth2 + Exchange Algo Tagging",
            requiredSecretNames = listOf("UPSTOX_CLIENT_ID", "UPSTOX_ACCESS_TOKEN")
        ),
        BrokerAdapterSpec(
            id = "dhan",
            brokerName = "DhanHQ Trading API",
            region = "India",
            marketScope = "NSE / BSE / MCX",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP_LOSS"),
            sandboxSupported = true,
            regulatoryFramework = "SEBI Regulated Broker API",
            requiredSecretNames = listOf("DHAN_CLIENT_ID", "DHAN_ACCESS_TOKEN")
        ),
        BrokerAdapterSpec(
            id = "angel_one",
            brokerName = "Angel One SmartAPI",
            region = "India",
            marketScope = "NSE / BSE / MCX",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOPLOSS_LIMIT"),
            sandboxSupported = false,
            regulatoryFramework = "SEBI SmartAPI OAuth + MPIN/TOTP",
            requiredSecretNames = listOf("ANGEL_API_KEY", "ANGEL_JWT_TOKEN")
        ),
        BrokerAdapterSpec(
            id = "binance",
            brokerName = "Binance Spot / Testnet",
            region = "Global Crypto",
            marketScope = "Crypto Spot (Derivatives Geo-Restricted)",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP_LOSS_LIMIT"),
            sandboxSupported = true,
            regulatoryFramework = "HMAC-SHA256 Signed Requests + Spot Compliance",
            requiredSecretNames = listOf("BINANCE_API_KEY", "BINANCE_API_SECRET")
        ),
        BrokerAdapterSpec(
            id = "coinbase",
            brokerName = "Coinbase Advanced Trade",
            region = "US / Global Crypto",
            marketScope = "Crypto Spot",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP_LIMIT"),
            sandboxSupported = true,
            regulatoryFramework = "OAuth2 / JWT Ed25519 Key + US Compliance",
            requiredSecretNames = listOf("COINBASE_KEY_NAME", "COINBASE_PRIVATE_KEY")
        ),
        BrokerAdapterSpec(
            id = "kraken",
            brokerName = "Kraken Spot REST / WS",
            region = "Global Crypto",
            marketScope = "Crypto Spot",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP_LOSS"),
            sandboxSupported = false,
            regulatoryFramework = "API Key + Nonce Window Signing",
            requiredSecretNames = listOf("KRAKEN_API_KEY", "KRAKEN_PRIVATE_KEY")
        ),
        BrokerAdapterSpec(
            id = "oanda",
            brokerName = "OANDA v20 Practice / Live",
            region = "Global Forex & Metals",
            marketScope = "FX Pairs & Metals CFD",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP"),
            sandboxSupported = true,
            regulatoryFramework = "CFTC / FCA / MAS Leverage Caps",
            requiredSecretNames = listOf("OANDA_API_TOKEN", "OANDA_ACCOUNT_ID")
        ),
        BrokerAdapterSpec(
            id = "interactive_brokers",
            brokerName = "Interactive Brokers Client Portal",
            region = "US / International Equities",
            marketScope = "NYSE / NASDAQ / Global Stocks",
            supportedOrderTypes = listOf("MARKET", "LIMIT", "STOP", "TRAIL"),
            sandboxSupported = true,
            regulatoryFramework = "SEC / FINRA / Reg-T & PDT Enforcement",
            requiredSecretNames = listOf("IBKR_GATEWAY_SESSION", "IBKR_ACCOUNT_ID")
        )
    )
}
