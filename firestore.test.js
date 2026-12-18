const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN1_UID = "admin_raihan";
const ADMIN1_EMAIL = "raihanpervej4@gmail.com";
const ADMIN2_UID = "admin_rejuan";
const ADMIN2_EMAIL = "rejuanm518@gmail.com";
const USER_UID = "user_bob";
const USER_EMAIL = "bob.user@gmail.com";
const OTHER_UID = "user_alice";
const OTHER_EMAIL = "alice.user@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAppPayload(createdByUid, status = "published") {
  const now = new Date(Date.now() - 1000);
  return {
    name: "Nova AI Studio",
    packageName: "com.raihanx.novaai",
    shortDescription: "Next-gen mobile AI productivity suite",
    fullDescription: "A complete offline-capable and cloud-assisted mobile workspace built for creators.",
    categoryId: "cat_ai",
    categoryName: "AI Applications",
    developerName: "RaihanX Labs",
    iconResKey: "icon_ai",
    accentColorHex: "#00C896",
    screenshots: ["https://cdn.example.com/s1.png", "https://cdn.example.com/s2.png"],
    versionName: "2.1.0",
    versionCode: 21,
    fileSizeBytes: 24500000,
    minAndroidVersion: "Android 8.0+",
    signingCertSha256: "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
    apkChecksumSha256: "11223344556677889900aabbccddeeff11223344556677889900aabbccddeeff",
    permissionsList: ["INTERNET", "CAMERA"],
    changelog: "Initial marketplace launch",
    pricingModel: "free",
    priceInr: 0,
    discountPercent: 0,
    status,
    featured: true,
    editorsChoice: true,
    trending: true,
    recommended: true,
    downloadCount: 0,
    averageRating: 0,
    reviewCount: 0,
    purchaseCount: 0,
    createdByUid,
    createdAt: now,
    updatedAt: now,
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Admin Authorization: both verified admin emails have full publish & customization rights", async () => {
  const admin1Db = testEnv.authenticatedContext(ADMIN1_UID, {
    email: ADMIN1_EMAIL,
    email_verified: true,
  }).firestore();
  const admin2Db = testEnv.authenticatedContext(ADMIN2_UID, {
    email: ADMIN2_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    admin1Db.collection("applications").doc("app_nova").set(validAppPayload(ADMIN1_UID, "draft"))
  );

  // Admin 2 can update & publish Admin 1's app
  await assertSucceeds(
    admin2Db.collection("applications").doc("app_nova").update({
      status: "published",
      publishedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin 2 can write immutable audit log
  await assertSucceeds(
    admin2Db.collection("admin_logs").doc("log_1").set({
      adminUid: ADMIN2_UID,
      adminEmail: ADMIN2_EMAIL,
      action: "PUBLISH_APP",
      targetCollection: "applications",
      targetId: "app_nova",
      summary: "Published Nova AI Studio",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Even Admins cannot modify or delete audit logs
  await assertFails(admin1Db.collection("admin_logs").doc("log_1").delete());
  await assertFails(admin1Db.collection("admin_logs").doc("log_1").update({ summary: "Tampered" }));
});

test("Email Spoofing & Unauthorized User: unverified admin email and normal Gmail are denied admin writes", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN1_EMAIL,
    email_verified: false,
  }).firestore();

  const normalDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(
    spoofedDb.collection("applications").doc("app_spoof").set(validAppPayload("spoof_uid", "published"))
  );
  await assertFails(
    normalDb.collection("applications").doc("app_user").set(validAppPayload(USER_UID, "published"))
  );
  await assertFails(
    normalDb.collection("categories").doc("cat_hack").set({
      name: "Hack",
      slug: "hack",
      iconName: "star",
      accentHex: "#FF0000",
      sortOrder: 1,
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    normalDb.collection("store_settings").doc("live_config").set({
      storeName: "Hacked",
      tagline: "Hacked",
      themeMode: "dark",
      primaryColorHex: "#000000",
      secondaryColorHex: "#FFFFFF",
      gradientStartHex: "#000000",
      gradientEndHex: "#111111",
      cardCornerRadiusDp: 16,
      cardStyle: "elevated",
      fontScaleLabel: "standard",
      sectionOrder: ["featured"],
      showHeroBanner: true,
      showCategoriesRow: true,
      showFeaturedCollection: true,
      showEditorsChoice: true,
      showTrending: true,
      showGamesSpotlight: true,
      showAiSpotlight: true,
      versionNumber: 1,
      publishedByEmail: USER_EMAIL,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Public Marketplace Query Alignment: normal users can list published apps, cannot scrape drafts", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("applications").doc("app_pub").set(validAppPayload(ADMIN1_UID, "published"));
    await ctx.firestore().collection("applications").doc("app_draft").set(validAppPayload(ADMIN1_UID, "draft"));
  });

  const normalDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN1_UID, {
    email: ADMIN1_EMAIL,
    email_verified: true,
  }).firestore();

  // Filtered query matches rule
  await assertSucceeds(
    normalDb.collection("applications").where("status", "==", "published").get()
  );
  // Unfiltered query denied for normal user
  await assertFails(normalDb.collection("applications").get());
  // Draft direct get denied for normal user
  await assertFails(normalDb.collection("applications").doc("app_draft").get());
  // Admin can list all
  await assertSucceeds(adminDb.collection("applications").get());
});

test("PII Isolation & Role Escalation Guard on user_profiles", async () => {
  const bobDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(OTHER_UID, {
    email: OTHER_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Normal user cannot self-assign admin role
  await assertFails(
    bobDb.collection("user_profiles").doc(USER_UID).set({
      uid: USER_UID,
      email: USER_EMAIL,
      displayName: "Bob",
      role: "admin",
      accountStatus: "active",
      totalSpentInr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Normal user creates valid user profile
  await assertSucceeds(
    bobDb.collection("user_profiles").doc(USER_UID).set({
      uid: USER_UID,
      email: USER_EMAIL,
      displayName: "Bob",
      role: "user",
      accountStatus: "active",
      totalSpentInr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot escalate role on update
  await assertFails(
    bobDb.collection("user_profiles").doc(USER_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot read Bob's profile or list user_profiles
  await assertFails(aliceDb.collection("user_profiles").doc(USER_UID).get());
  await assertFails(aliceDb.collection("user_profiles").get());
});

test("Reviews, Purchases, Licenses & Bookmarks enforce ownership and admin control", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("applications").doc("app_1").set(validAppPayload(ADMIN1_UID, "published"));
  });

  const bobDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(OTHER_UID, {
    email: OTHER_EMAIL,
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN2_UID, {
    email: ADMIN2_EMAIL,
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 1000);

  // Bob writes genuine review
  await assertSucceeds(
    bobDb.collection("reviews").doc("rev_1").set({
      appId: "app_1",
      appName: "Nova AI Studio",
      userId: USER_UID,
      userDisplayName: "Bob",
      rating: 5,
      title: "Fast and clean",
      comment: "Runs smoothly on Android 15.",
      moderationStatus: "approved",
      helpfulCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot overwrite Bob's review
  await assertFails(
    aliceDb.collection("reviews").doc("rev_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin 2 can reply & moderate Bob's review
  await assertSucceeds(
    adminDb.collection("reviews").doc("rev_1").update({
      adminReply: "Thank you for the feedback!",
      adminRepliedBy: ADMIN2_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob's wishlist & license isolation
  await assertSucceeds(
    bobDb.collection("users").doc(USER_UID).collection("wishlists").doc("app_1").set({
      userId: USER_UID,
      appId: "app_1",
      appName: "Nova AI Studio",
      packageName: "com.raihanx.novaai",
      iconResKey: "icon_ai",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(USER_UID).collection("wishlists").get()
  );

  // License creation & Admin revocation
  await assertSucceeds(
    bobDb.collection("app_licenses").doc("lic_1").set({
      userId: USER_UID,
      appId: "app_1",
      packageName: "com.raihanx.novaai",
      purchaseId: "pur_1",
      licenseToken: "RXLIC-1234567890ABCDEF",
      licenseStatus: "active",
      offlineGraceDays: 7,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("app_licenses").doc("lic_1").update({
      licenseStatus: "active",
      offlineGraceDays: 90,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("app_licenses").doc("lic_1").update({
      licenseStatus: "revoked",
      revokedReason: "Refund issued",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Visual Store Customization history and App Versions enforce admin-only writes", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN1_UID, {
    email: ADMIN1_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  const settingsPayload = {
    storeName: "RaihanX Store",
    tagline: "Discover. Download. Experience.",
    themeMode: "dark",
    primaryColorHex: "#00B887",
    secondaryColorHex: "#2563EB",
    gradientStartHex: "#0F172A",
    gradientEndHex: "#065F46",
    cardCornerRadiusDp: 18,
    cardStyle: "elevated",
    fontScaleLabel: "standard",
    sectionOrder: ["featured", "trending"],
    showHeroBanner: true,
    showCategoriesRow: true,
    showFeaturedCollection: true,
    showEditorsChoice: true,
    showTrending: true,
    showGamesSpotlight: true,
    showAiSpotlight: true,
    versionNumber: 1,
    publishedByEmail: ADMIN1_EMAIL,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(adminDb.collection("store_settings").doc("live_config").set(settingsPayload));
  await assertSucceeds(
    adminDb.collection("store_settings").doc("live_config").collection("history").doc("v1_snap").set(settingsPayload)
  );
  // History is immutable
  await assertFails(
    adminDb.collection("store_settings").doc("live_config").collection("history").doc("v1_snap").delete()
  );
  // Normal user can read live_config but cannot read history or modify live_config
  await assertSucceeds(bobDb.collection("store_settings").doc("live_config").get());
  await assertFails(bobDb.collection("store_settings").doc("live_config").collection("history").get());
  await assertFails(
    bobDb.collection("store_settings").doc("live_config").update({ storeName: "Tampered", updatedAt: now })
  );
});

test("WhatsApp Manual Orders, Single-Use Unlock Codes, Replay Guard, Cross-User Binding & Admin Revocation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const paidApp = validAppPayload(ADMIN1_UID, "published");
    paidApp.name = "Pro Kernel Studio";
    paidApp.packageName = "com.raihanx.prokernel";
    paidApp.pricingModel = "paid";
    paidApp.priceInr = 499;
    await ctx.firestore().collection("applications").doc("app_paid").set(paidApp);
  });

  const bobDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(OTHER_UID, {
    email: OTHER_EMAIL,
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN1_UID, {
    email: ADMIN1_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // 1. Bob CANNOT spoof a paid purchase or license directly without an approved WhatsApp order transaction
  await assertFails(
    bobDb.collection("app_licenses").doc("spoof_lic").set({
      userId: USER_UID,
      appId: "app_paid",
      packageName: "com.raihanx.prokernel",
      purchaseId: "fake_order",
      licenseToken: "RXLIC-SPOOFED1234567890",
      licenseStatus: "active",
      offlineGraceDays: 30,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("purchases").doc("spoof_pur").set({
      userId: USER_UID,
      userEmail: USER_EMAIL,
      appId: "app_paid",
      appName: "Pro Kernel Studio",
      pricingModel: "paid",
      amountInr: 499,
      paymentMethod: "whatsapp_manual",
      gatewayProvider: "whatsapp_admin",
      gatewayOrderId: "fake_order",
      gatewayPaymentId: "FAKE-CODE",
      status: "verified",
      receiptNumber: "RXWA-FAKE1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Bob creates a pending WhatsApp order
  await assertSucceeds(
    bobDb.collection("whatsapp_orders").doc("RXO-1001").set({
      orderId: "RXO-1001",
      userId: USER_UID,
      userEmail: USER_EMAIL,
      userDisplayName: "Bob",
      appId: "app_paid",
      appName: "Pro Kernel Studio",
      packageName: "com.raihanx.prokernel",
      pricingModel: "paid",
      amountInr: 499,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CAN attach a payment reference while pending, but CANNOT self-approve
  await assertSucceeds(
    bobDb.collection("whatsapp_orders").doc("RXO-1001").update({
      paymentReference: "UTR-99887766",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("whatsapp_orders").doc("RXO-1001").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("unlock_codes").doc("RX-FAKE-CODE-0001").set({
      code: "RX-FAKE-CODE-0001",
      orderId: "RXO-1001",
      userId: USER_UID,
      userEmail: USER_EMAIL,
      appId: "app_paid",
      appName: "Pro Kernel Studio",
      packageName: "com.raihanx.prokernel",
      amountInr: 499,
      status: "active",
      issuedByEmail: USER_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Normal users CANNOT list unlock_codes
  await assertFails(bobDb.collection("unlock_codes").get());
  await assertFails(aliceDb.collection("unlock_codes").get());

  // 4. Admin manually approves order and issues single-use unlock code
  const codeId = "RX-ABCD-EFGH-2345";
  await assertSucceeds(
    adminDb.collection("unlock_codes").doc(codeId).set({
      code: codeId,
      orderId: "RXO-1001",
      userId: USER_UID,
      userEmail: USER_EMAIL,
      appId: "app_paid",
      appName: "Pro Kernel Studio",
      packageName: "com.raihanx.prokernel",
      amountInr: 499,
      status: "active",
      issuedByEmail: ADMIN1_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("whatsapp_orders").doc("RXO-1001").update({
      status: "approved",
      unlockCodeId: codeId,
      approvedByEmail: ADMIN1_EMAIL,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 5. Alice (wrong user) CANNOT read or redeem Bob's unlock code
  await assertFails(aliceDb.collection("unlock_codes").doc(codeId).get());
  await assertFails(
    aliceDb.runTransaction(async (tx) => {
      const codeRef = aliceDb.collection("unlock_codes").doc(codeId);
      const orderRef = aliceDb.collection("whatsapp_orders").doc("RXO-1001");
      tx.update(codeRef, {
        status: "used",
        usedByUid: OTHER_UID,
        usedAt: new Date(Date.now() - 300),
        updatedAt: new Date(Date.now() - 300),
      });
      tx.update(orderRef, {
        status: "unlocked",
        updatedAt: new Date(Date.now() - 300),
      });
    })
  );

  // 6. Bob atomically redeems his unlock code -> unlocks app, marks code used, creates purchase + active license
  await assertSucceeds(
    bobDb.runTransaction(async (tx) => {
      const codeRef = bobDb.collection("unlock_codes").doc(codeId);
      const orderRef = bobDb.collection("whatsapp_orders").doc("RXO-1001");
      const purRef = bobDb.collection("purchases").doc("RXO-1001");
      const licRef = bobDb.collection("app_licenses").doc(`${USER_UID}_RXO-1001`);
      const ts = new Date(Date.now() - 200);

      tx.update(codeRef, {
        status: "used",
        usedByUid: USER_UID,
        usedAt: ts,
        updatedAt: ts,
      });
      tx.update(orderRef, {
        status: "unlocked",
        updatedAt: ts,
      });
      tx.set(purRef, {
        userId: USER_UID,
        userEmail: USER_EMAIL,
        appId: "app_paid",
        appName: "Pro Kernel Studio",
        pricingModel: "paid",
        amountInr: 499,
        paymentMethod: "whatsapp_manual",
        gatewayProvider: "whatsapp_admin",
        gatewayOrderId: "RXO-1001",
        gatewayPaymentId: codeId,
        status: "verified",
        receiptNumber: "RXWA-RXO1001",
        createdAt: ts,
        updatedAt: ts,
      });
      tx.set(licRef, {
        userId: USER_UID,
        appId: "app_paid",
        packageName: "com.raihanx.prokernel",
        purchaseId: "RXO-1001",
        unlockCode: codeId,
        licenseToken: "RXLIC-1234567890ABCDEF",
        licenseStatus: "active",
        offlineGraceDays: 30,
        createdAt: ts,
        updatedAt: ts,
      });
    })
  );

  // 7. Duplicate unlock code replay is blocked
  await assertFails(
    bobDb.collection("unlock_codes").doc(codeId).update({
      status: "used",
      usedByUid: USER_UID,
      usedAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // 8. Admin can revoke premium access across code, order, purchase, and license
  await assertSucceeds(
    adminDb.collection("whatsapp_orders").doc("RXO-1001").update({
      status: "revoked",
      adminNote: "Chargeback / verification failed",
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertSucceeds(
    adminDb.collection("unlock_codes").doc(codeId).update({
      status: "revoked",
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertSucceeds(
    adminDb.collection("app_licenses").doc(`${USER_UID}_RXO-1001`).update({
      licenseStatus: "revoked",
      revokedReason: "Revoked by Admin",
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("APK Signature SHA-256 Enforcement and Persistent AppMedia Storage Rules", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN1_UID, {
    email: ADMIN1_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // 1. Draft apps can save without fake placeholder hashes
  const draftPayload = validAppPayload(ADMIN1_UID, "draft");
  draftPayload.signingCertSha256 = "";
  draftPayload.apkChecksumSha256 = "";
  await assertSucceeds(adminDb.collection("applications").doc("app_draft_empty").set(draftPayload));

  // 2. Published apps with fake/pending SHA-256 strings MUST be rejected by rules
  const fakePublished = validAppPayload(ADMIN1_UID, "published");
  fakePublished.signingCertSha256 = "SHA256-CERT-PENDING";
  await assertFails(adminDb.collection("applications").doc("app_fake_cert").set(fakePublished));

  const fakeDigest = validAppPayload(ADMIN1_UID, "published");
  fakeDigest.apkChecksumSha256 = "SHA256-DIGEST-PENDING";
  await assertFails(adminDb.collection("applications").doc("app_fake_digest").set(fakeDigest));

  // 3. AppMedia: admin can upload, signed-in user can read single asset by ID, non-admin cannot write or list
  const mediaId = "media_icon_test_001";
  const mediaPayload = {
    mediaId,
    slot: "icon",
    mimeType: "image/png",
    width: 512,
    height: 512,
    sizeBytes: 24500,
    sha256: "11223344556677889900aabbccddeeff11223344556677889900aabbccddeeff",
    base64Data: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ",
    uploadedByUid: ADMIN1_UID,
    createdAt: now,
  };
  await assertFails(
    bobDb.collection("app_media").doc(mediaId).set({ ...mediaPayload, uploadedByUid: USER_UID })
  );
  await assertSucceeds(adminDb.collection("app_media").doc(mediaId).set(mediaPayload));
  await assertSucceeds(bobDb.collection("app_media").doc(mediaId).get());
  await assertFails(bobDb.collection("app_media").get());
  await assertSucceeds(adminDb.collection("app_media").doc(mediaId).delete());
});



