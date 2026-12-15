const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const ALICE_DRAMA_ID = "DR-82519473";
const BOB_UID = "bob_456";
const BOB_DRAMA_ID = "DR-91402218";
const ADMIN_EMAIL = "amlakkdwat@gmail.com";
const ADMIN_UID = "admin_001";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("series").where("status", "==", "published").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("topup_packages").where("active", "==", true).get());
  await assertFails(unauthDb.collection("wallet_transactions").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("topup_requests").doc("req_1").set({ userId: ALICE_UID }));
});

test("Customer profile: atomic DRAMA ID reservation, immutability, no self-balance edit, PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Cannot create profile with non-zero YUAN or without drama_ids reservation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      displayName: "Alice",
      email: "alice@example.com",
      yuanBalance: 999,
      yuanSpent: 0,
      accountStatus: "active",
      lastWatchedPositionMs: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Atomic profile creation + DRAMA ID reservation succeeds
  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("drama_ids").doc(ALICE_DRAMA_ID), {
    dramaId: ALICE_DRAMA_ID,
    userId: ALICE_UID,
    createdAt: pastDate(),
  });
  createBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    displayName: "Alice",
    email: "alice@example.com",
    yuanBalance: 0,
    yuanSpent: 0,
    accountStatus: "active",
    lastWatchedPositionMs: 0,
    createdAt: pastDate(),
    updatedAt: pastDate(),
  });
  await assertSucceeds(createBatch.commit());

  // Bob cannot claim the same DRAMA ID
  const conflictBatch = bobDb.batch();
  conflictBatch.set(bobDb.collection("drama_ids").doc(ALICE_DRAMA_ID), {
    dramaId: ALICE_DRAMA_ID,
    userId: BOB_UID,
    createdAt: pastDate(1000),
  });
  conflictBatch.set(bobDb.collection("users").doc(BOB_UID), {
    userId: BOB_UID,
    dramaId: ALICE_DRAMA_ID,
    displayName: "Bob",
    email: "bob@example.com",
    yuanBalance: 0,
    yuanSpent: 0,
    accountStatus: "active",
    lastWatchedPositionMs: 0,
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertFails(conflictBatch.commit());

  // Alice cannot change her DRAMA ID once assigned
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dramaId: "DR-00000001",
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot self-increment YUAN balance
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      yuanBalance: 500,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Alice can update her displayName & lastWatchedPositionMs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "أليس",
      lastWatchedSeriesId: "series_1",
      lastWatchedEpisodeId: "ep_1",
      lastWatchedPositionMs: 12500,
      updatedAt: pastDate(1000),
    })
  );
});

test("Pay-per-view watch sessions: allows new watch charge, blocks duplicates, blocks negative balance and frozen users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      displayName: "Alice",
      email: "alice@example.com",
      yuanBalance: 70,
      yuanSpent: 0,
      accountStatus: "active",
      lastWatchedPositionMs: 0,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
    await db.collection("channels").doc("ch_1").set({
      ownerId: BOB_UID,
      name: "استوديو النخبة",
      description: "قناة مسلسلات",
      followersCount: 0,
      seriesCount: 1,
      status: "active",
      createdAt: pastDate(8000),
      updatedAt: pastDate(8000),
    });
    await db.collection("series").doc("ser_1").set({
      ownerId: BOB_UID,
      channelId: "ch_1",
      channelName: "استوديو النخبة",
      title: "ليالي القمر",
      description: "قصة",
      coverUrl: "https://example.com/c.jpg",
      category: "دراما",
      viewsCount: 0,
      heartsCount: 0,
      heartGoal: 50000,
      episodesCount: 1,
      status: "published",
      createdAt: pastDate(7000),
      updatedAt: pastDate(7000),
    });
    await db.collection("episodes").doc("ep_3").set({
      seriesId: "ser_1",
      seriesTitle: "ليالي القمر",
      channelId: "ch_1",
      channelName: "استوديو النخبة",
      ownerId: BOB_UID,
      episodeNumber: 3,
      title: "المواجهة",
      videoUrl: "https://example.com/ep3.mp4",
      priceYuan: 25,
      free: false,
      viewsCount: 0,
      heartsCount: 0,
      durationSec: 120,
      status: "published",
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Session 1: 70 -> 45 YUAN (deducts 25)
  const batch1 = aliceDb.batch();
  batch1.update(aliceDb.collection("users").doc(ALICE_UID), {
    yuanBalance: 45,
    yuanSpent: 25,
    lastTxId: "ws_session_1",
    updatedAt: pastDate(3000),
  });
  batch1.set(aliceDb.collection("wallet_transactions").doc("ws_session_1"), {
    referenceNumber: "TX-1111AAAA",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "deduction",
    amount: 25,
    balanceBefore: 70,
    balanceAfter: 45,
    episodeId: "ep_3",
    seriesId: "ser_1",
    episodeTitle: "المواجهة",
    seriesTitle: "ليالي القمر",
    episodeNumber: 3,
    reason: "مشاهدة ليالي القمر - الحلقة 3",
    createdAt: pastDate(3000),
  });
  batch1.set(aliceDb.collection("users").doc(ALICE_UID).collection("purchases").doc("ws_session_1"), {
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    episodeId: "ep_3",
    seriesId: "ser_1",
    episodeTitle: "المواجهة",
    episodeNumber: 3,
    pricePaid: 25,
    balanceAfter: 45,
    referenceNumber: "TX-1111AAAA",
    createdAt: pastDate(3000),
  });
  await assertSucceeds(batch1.commit());

  // Duplicate charge for exact same session ID fails!
  const dupBatch = aliceDb.batch();
  dupBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    yuanBalance: 20,
    yuanSpent: 50,
    lastTxId: "ws_session_1",
    updatedAt: pastDate(2000),
  });
  dupBatch.set(aliceDb.collection("wallet_transactions").doc("ws_session_1"), {
    referenceNumber: "TX-1111AAAA",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "deduction",
    amount: 25,
    balanceBefore: 45,
    balanceAfter: 20,
    episodeId: "ep_3",
    seriesId: "ser_1",
    episodeTitle: "المواجهة",
    seriesTitle: "ليالي القمر",
    episodeNumber: 3,
    reason: "طلب مكرر",
    createdAt: pastDate(2000),
  });
  await assertFails(dupBatch.commit());

  // New Watch Session 2: 45 -> 20 YUAN succeeds!
  const batch2 = aliceDb.batch();
  batch2.update(aliceDb.collection("users").doc(ALICE_UID), {
    yuanBalance: 20,
    yuanSpent: 50,
    lastTxId: "ws_session_2",
    updatedAt: pastDate(1500),
  });
  batch2.set(aliceDb.collection("wallet_transactions").doc("ws_session_2"), {
    referenceNumber: "TX-2222BBBB",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "deduction",
    amount: 25,
    balanceBefore: 45,
    balanceAfter: 20,
    episodeId: "ep_3",
    seriesId: "ser_1",
    episodeTitle: "المواجهة",
    seriesTitle: "ليالي القمر",
    episodeNumber: 3,
    reason: "مشاهدة جديدة - الحلقة 3",
    createdAt: pastDate(1500),
  });
  batch2.set(aliceDb.collection("users").doc(ALICE_UID).collection("purchases").doc("ws_session_2"), {
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    episodeId: "ep_3",
    seriesId: "ser_1",
    episodeTitle: "المواجهة",
    episodeNumber: 3,
    pricePaid: 25,
    balanceAfter: 20,
    referenceNumber: "TX-2222BBBB",
    createdAt: pastDate(1500),
  });
  await assertSucceeds(batch2.commit());

  // Session 3 with insufficient balance (20 < 25 -> negative) fails!
  const batch3 = aliceDb.batch();
  batch3.update(aliceDb.collection("users").doc(ALICE_UID), {
    yuanBalance: -5,
    yuanSpent: 75,
    lastTxId: "ws_session_3",
    updatedAt: pastDate(1000),
  });
  batch3.set(aliceDb.collection("wallet_transactions").doc("ws_session_3"), {
    referenceNumber: "TX-3333CCCC",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "deduction",
    amount: 25,
    balanceBefore: 20,
    balanceAfter: -5,
    episodeId: "ep_3",
    seriesId: "ser_1",
    episodeTitle: "المواجهة",
    seriesTitle: "ليالي القمر",
    episodeNumber: 3,
    reason: "رصيد غير كافٍ",
    createdAt: pastDate(1000),
  });
  await assertFails(batch3.commit());

  // Alice cannot forge a topup or compensation transaction
  await assertFails(
    aliceDb.collection("wallet_transactions").doc("tx_fake").set({
      referenceNumber: "TX-FAKE1234",
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      type: "compensation",
      amount: 1000,
      balanceBefore: 20,
      balanceAfter: 1020,
      reason: "تزوير",
      createdAt: pastDate(500),
    })
  );
});

test("Admin packages, top-up approval ledger, compensation credit, and account freezing", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      displayName: "Alice",
      email: "alice@example.com",
      yuanBalance: 0,
      yuanSpent: 0,
      accountStatus: "active",
      lastWatchedPositionMs: 0,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
    await db.collection("drama_ids").doc(ALICE_DRAMA_ID).set({
      dramaId: ALICE_DRAMA_ID,
      userId: ALICE_UID,
      createdAt: pastDate(10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Admin creates package; Alice cannot
  await assertFails(
    aliceDb.collection("topup_packages").doc("pack_150").set({
      title: "باقة 70 YUAN",
      subtitle: "150 دج",
      amountDzd: 150,
      yuanAmount: 70,
      coinUnits50Dzd: 3,
      active: true,
      sortOrder: 1,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("topup_packages").doc("pack_150").set({
      title: "باقة 70 YUAN",
      subtitle: "150 دج مقابل 70 YUAN",
      amountDzd: 150,
      yuanAmount: 70,
      coinUnits50Dzd: 3,
      active: true,
      sortOrder: 1,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Alice cannot self-approve a top-up request directly
  await assertFails(
    aliceDb.collection("topup_requests").doc("req_fake").set({
      requestNumber: "REQ-99999999",
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      userEmail: "alice@example.com",
      userName: "Alice",
      packageId: "pack_150",
      packageTitle: "باقة 70 YUAN",
      amountDzd: 150,
      yuanAmount: 70,
      paymentReference: "FAKE-123",
      paymentMethod: "Edahabia",
      status: "approved",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Alice queries active packages & submits BaridiMob top-up linked to her DRAMA ID with receiptUrl
  await assertSucceeds(aliceDb.collection("topup_packages").where("active", "==", true).get());
  await assertSucceeds(
    aliceDb.collection("topup_requests").doc("req_1").set({
      requestNumber: "REQ-10000001",
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      userEmail: "alice@example.com",
      userName: "Alice",
      packageId: "pack_150",
      packageTitle: "باقة 70 YUAN",
      amountDzd: 150,
      yuanAmount: 70,
      paymentReference: "BARIDI-88421",
      paymentMethod: "BaridiMob",
      receiptUrl: "https://example.com/receipt1.jpg",
      status: "pending",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Alice cannot update her own pending request to approved
  await assertFails(
    aliceDb.collection("topup_requests").doc("req_1").update({
      status: "approved",
      updatedAt: pastDate(2500),
    })
  );

  // Admin can move pending -> under_review first
  await assertSucceeds(
    realAdminDb.collection("topup_requests").doc("req_1").update({
      status: "under_review",
      adminNote: "جاري التحقق من وصول المبلغ",
      updatedAt: pastDate(2200),
    })
  );

  // Admin approves topup + writes ledger + credits user atomically
  const approveBatch = realAdminDb.batch();
  approveBatch.update(realAdminDb.collection("topup_requests").doc("req_1"), {
    status: "approved",
    adminNote: "تم تأكيد الدفع",
    updatedAt: pastDate(2000),
  });
  approveBatch.update(realAdminDb.collection("users").doc(ALICE_UID), {
    yuanBalance: 70,
    updatedAt: pastDate(2000),
  });
  approveBatch.set(realAdminDb.collection("wallet_transactions").doc("tx_topup_req_1"), {
    referenceNumber: "TX-TOPUP101",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "topup",
    amount: 70,
    balanceBefore: 0,
    balanceAfter: 70,
    reason: "شحن رصيد: باقة 70 YUAN (BARIDI-88421)",
    createdAt: pastDate(2000),
  });
  await assertSucceeds(approveBatch.commit());

  // Re-approving an already approved request fails (prevents double-crediting)
  await assertFails(
    realAdminDb.collection("topup_requests").doc("req_1").update({
      status: "approved",
      updatedAt: pastDate(1500),
    })
  );

  // Admin adds compensation balance + logs reason + freezes Alice's account
  const compBatch = realAdminDb.batch();
  compBatch.update(realAdminDb.collection("users").doc(ALICE_UID), {
    yuanBalance: 100,
    accountStatus: "frozen",
    frozenReason: "مراجعة مخالفة",
    updatedAt: pastDate(1000),
  });
  compBatch.set(realAdminDb.collection("wallet_transactions").doc("tx_comp_1"), {
    referenceNumber: "TX-COMP9999",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "compensation",
    amount: 30,
    balanceBefore: 70,
    balanceAfter: 100,
    reason: "تعويض عن انقطاع البث",
    createdAt: pastDate(1000),
  });
  await assertSucceeds(compBatch.commit());

  // Frozen Alice cannot submit new top-up requests
  await assertFails(
    aliceDb.collection("topup_requests").doc("req_2").set({
      userId: ALICE_UID,
      dramaId: ALICE_DRAMA_ID,
      userEmail: "alice@example.com",
      userName: "Alice",
      packageId: "pack_150",
      packageTitle: "باقة 70 YUAN",
      amountDzd: 150,
      yuanAmount: 70,
      paymentReference: "BARIDI-99999",
      paymentMethod: "BaridiMob",
      status: "pending",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Frozen Alice cannot perform pay-per-view deduction even with sufficient balance (100 YUAN)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("episodes").doc("ep_frozen_test").set({
      seriesId: "ser_1",
      seriesTitle: "ليالي القمر",
      channelId: "ch_1",
      channelName: "استوديو النخبة",
      ownerId: BOB_UID,
      episodeNumber: 3,
      title: "حلقة اختبار التجميد",
      videoUrl: "https://example.com/ep3.mp4",
      priceYuan: 25,
      free: false,
      viewsCount: 0,
      heartsCount: 0,
      durationSec: 120,
      status: "published",
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    });
  });
  const frozenDeductBatch = aliceDb.batch();
  frozenDeductBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    yuanBalance: 75,
    yuanSpent: 25,
    lastTxId: "ws_frozen_blocked",
    updatedAt: pastDate(400),
  });
  frozenDeductBatch.set(aliceDb.collection("wallet_transactions").doc("ws_frozen_blocked"), {
    referenceNumber: "TX-FROZEN1",
    userId: ALICE_UID,
    dramaId: ALICE_DRAMA_ID,
    type: "deduction",
    amount: 25,
    balanceBefore: 100,
    balanceAfter: 75,
    episodeId: "ep_frozen_test",
    seriesId: "ser_1",
    episodeTitle: "حلقة اختبار التجميد",
    seriesTitle: "ليالي القمر",
    episodeNumber: 3,
    reason: "مشاهدة أثناء التجميد",
    createdAt: pastDate(400),
  });
  await assertFails(frozenDeductBatch.commit());

  // Admin lookup by DRAMA ID works
  await assertSucceeds(realAdminDb.collection("drama_ids").doc(ALICE_DRAMA_ID).get());
  await assertSucceeds(aliceDb.collection("wallet_transactions").where("userId", "==", ALICE_UID).get());
});

test("Exclusive main Admin publishing: blocks normal users, allows Admin to create series, add/hide/draft/reorder/delete episodes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Normal user cannot create a channel
  await assertFails(
    aliceDb.collection("channels").doc("ch_alice").set({
      ownerId: ALICE_UID,
      name: "قناة مخالفة",
      description: "محاولة إنشاء قناة",
      followersCount: 0,
      seriesCount: 0,
      status: "active",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Normal user cannot create a series
  await assertFails(
    aliceDb.collection("series").doc("SERIES999").set({
      ownerId: ALICE_UID,
      channelId: "studio_official",
      channelName: "DRAMA AI",
      title: "مسلسل مستخدم عادي",
      description: "ممنوع",
      coverUrl: "https://example.com/cover.jpg",
      category: "دراما",
      viewsCount: 0,
      heartsCount: 0,
      heartGoal: 50000,
      episodesCount: 0,
      status: "published",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Main Admin creates SERIES001 with 0 episodes initially
  await assertSucceeds(
    realAdminDb.collection("series").doc("SERIES001").set({
      ownerId: ADMIN_UID,
      channelId: "studio_official",
      channelName: "DRAMA AI Studio",
      title: "المحارب الأخير",
      description: "ملحمة درامية مشوقة",
      coverUrl: "https://example.com/warrior_cover.jpg",
      promoImageUrl: "https://example.com/warrior_promo.jpg",
      category: "أكشن",
      viewsCount: 0,
      heartsCount: 0,
      heartGoal: 50000,
      episodesCount: 0,
      status: "published",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Normal user cannot add an episode even to an existing series
  await assertFails(
    aliceDb.collection("episodes").doc("EP999").set({
      seriesId: "SERIES001",
      seriesTitle: "المحارب الأخير",
      channelId: "studio_official",
      channelName: "DRAMA AI Studio",
      ownerId: ALICE_UID,
      episodeNumber: 1,
      title: "حلقة مخترقة",
      videoUrl: "https://example.com/hack.mp4",
      priceYuan: 0,
      free: true,
      viewsCount: 0,
      heartsCount: 0,
      durationSec: 60,
      status: "published",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Main Admin publishes EP001 (free) & draft EP002 (paid 25 YUAN) linked to SERIES001
  await assertSucceeds(
    realAdminDb.collection("episodes").doc("EP001").set({
      seriesId: "SERIES001",
      seriesTitle: "المحارب الأخير",
      channelId: "studio_official",
      channelName: "DRAMA AI Studio",
      ownerId: ADMIN_UID,
      episodeNumber: 1,
      title: "البداية",
      description: "الحلقة الأولى",
      videoUrl: "https://example.com/ep1.mp4",
      thumbnailUrl: "https://example.com/warrior_cover.jpg",
      priceYuan: 0,
      free: true,
      viewsCount: 0,
      heartsCount: 0,
      durationSec: 90,
      videoQuality: "1080p Full HD",
      status: "published",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("episodes").doc("EP002").set({
      seriesId: "SERIES001",
      seriesTitle: "المحارب الأخير",
      channelId: "studio_official",
      channelName: "DRAMA AI Studio",
      ownerId: ADMIN_UID,
      episodeNumber: 2,
      title: "المواجهة (مسودة)",
      videoUrl: "https://example.com/ep2.mp4",
      priceYuan: 25,
      free: false,
      viewsCount: 0,
      heartsCount: 0,
      durationSec: 90,
      status: "draft",
      createdAt: pastDate(2500),
      updatedAt: pastDate(2500),
    })
  );

  // Alice can read published series/episodes, but CANNOT read draft/hidden episodes or delete/edit them
  await assertSucceeds(aliceDb.collection("series").where("status", "==", "published").get());
  await assertSucceeds(aliceDb.collection("episodes").where("status", "==", "published").get());
  await assertFails(aliceDb.collection("episodes").doc("EP002").get());
  await assertFails(aliceDb.collection("episodes").doc("EP001").update({ priceYuan: 0, updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("series").doc("SERIES001").delete());

  // Main Admin updates EP002 number/price and publishes it, then hides and deletes EP001 & SERIES001
  await assertSucceeds(
    realAdminDb.collection("episodes").doc("EP002").update({
      episodeNumber: 3,
      priceYuan: 50,
      status: "published",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("episodes").doc("EP001").update({
      status: "hidden",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("series").doc("SERIES001").update({
      title: "المحارب الأخير - الجزء 1",
      coverUrl: "https://example.com/new_cover.jpg",
      episodesCount: 1,
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(realAdminDb.collection("episodes").doc("EP001").delete());
  await assertSucceeds(realAdminDb.collection("episodes").doc("EP002").delete());
  await assertSucceeds(realAdminDb.collection("series").doc("SERIES001").delete());
});
