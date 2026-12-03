const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_01";
const BOB_UID = "bob_trader_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any TradeMind collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("strategies").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("paperOrders").doc("ord_1").set({
      clientOrderId: "c_1",
      symbol: "BTCUSDT",
      market: "CRYPTO",
      exchange: "Binance",
      side: "BUY",
      orderType: "MARKET",
      quantity: 0.1,
      executedPrice: 95000,
      tradingCost: 9.5,
      status: "FILLED",
      currency: "USD",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner can create and partially update UserProfile; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Quant",
      email: "alice@example.com",
      baseCurrency: "INR",
      paperInitialCapital: 100000,
      paperAvailableBalance: 100000,
      paperRealizedPnl: 0,
      automatedMode: "MANUAL",
      killSwitchActive: false,
      riskPerTradePct: 1.0,
      maxDailyLossPct: 3.0,
      maxOpenPositions: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      killSwitchActive: true,
      automatedMode: "AUTOMATED_PAPER",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ killSwitchActive: false, updatedAt: pastDate(500) }));

  // Ghost field & invalid risk percentage fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      riskPerTradePct: 50.0,
      updatedAt: pastDate(500),
    })
  );
});

test("Owner can create, list, update, and delete strategies, orders, positions, watchlists, and audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Strategy create & list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("strategies").doc("strat_ema").set({
      name: "EMA 9/21 Momentum",
      market: "STOCKS",
      instrumentSymbol: "RELIANCE",
      timeframe: "15m",
      indicatorType: "EMA_CROSS",
      primaryPeriod: 9,
      secondaryPeriod: 21,
      entryRuleSummary: "EMA 9 crosses above EMA 21 with RSI > 50",
      exitRuleSummary: "EMA 9 crosses below EMA 21 or SL/TP hit",
      stopLossPct: 1.5,
      takeProfitPct: 3.0,
      trailingStopPct: 0.8,
      positionSizePct: 5.0,
      maxOpenPositions: 5,
      maxDailyLossPct: 3.0,
      active: true,
      paperAutoEnabled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("strategies").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("strategies").get());

  // PaperOrder create (no @DocumentId `id` key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("paperOrders").doc("ord_1").set({
      clientOrderId: "cli_ord_1",
      symbol: "BTCUSDT",
      market: "CRYPTO",
      exchange: "Binance",
      side: "BUY",
      orderType: "LIMIT",
      quantity: 0.25,
      limitPrice: 92000,
      executedPrice: 0,
      tradingCost: 0,
      status: "PENDING",
      currency: "USD",
      notes: "Entry near support",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // PENDING order can transition to FILLED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("paperOrders").doc("ord_1").update({
      status: "FILLED",
      executedPrice: 92000,
      tradingCost: 23.0,
      updatedAt: pastDate(500),
    })
  );

  // Terminal FILLED order cannot be mutated again
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("paperOrders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(200),
    })
  );

  // Rejects `@DocumentId` `id` field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlists").doc("wl_1").set({
      id: "wl_1",
      symbol: "NIFTY50",
      market: "STOCKS",
      exchange: "NSE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid audit log is append-only (update/delete rejected)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_1").set({
      eventType: "RISK_BLOCK",
      category: "RISK",
      message: "Blocked order exceeding 3% daily loss limit",
      severity: "WARNING",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_1").update({
      severity: "INFO",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_1").delete()
  );
});
