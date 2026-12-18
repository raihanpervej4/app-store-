const { onRequest } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-raihanxs-21354347-5983-4ec3-9c1a-23fb57b6f97a";
const db = getFirestore(DATABASE_ID);

/**
 * HTTPS Cloud Function: verifyUnlockCode
 * Verifies the user's Firebase Auth ID token, validates the single-use unlock code
 * against the user and purchased app inside an atomic Firestore transaction,
 * marks the code as used, unlocks the order, and issues a verified purchase + license.
 */
exports.verifyUnlockCode = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ unlocked: false, message: "Method not allowed" });
    return;
  }

  const authHeader = req.headers.authorization || "";
  const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
  if (!idToken) {
    res.status(401).json({ unlocked: false, message: "Missing Firebase Auth token" });
    return;
  }

  let decoded;
  try {
    decoded = await admin.auth().verifyIdToken(idToken);
  } catch (err) {
    res.status(401).json({ unlocked: false, message: "Invalid Firebase Auth token" });
    return;
  }

  const uid = decoded.uid;
  const email = decoded.email || "";
  const rawCode = String(req.body?.code || "").trim().toUpperCase();
  const targetAppId = req.body?.appId ? String(req.body.appId).trim() : null;

  if (!rawCode || !/^[A-Z0-9-]{8,64}$/.test(rawCode)) {
    res.status(400).json({ unlocked: false, message: "Invalid unlock code format" });
    return;
  }

  try {
    const result = await db.runTransaction(async (tx) => {
      const codeRef = db.collection("unlock_codes").doc(rawCode);
      const codeSnap = await tx.get(codeRef);
      if (!codeSnap.exists) {
        throw new Error("Unlock code not found.");
      }
      const codeData = codeSnap.data();

      if (codeData.userId !== uid) {
        throw new Error("This unlock code is bound to a different user account.");
      }
      if (targetAppId && codeData.appId !== targetAppId) {
        throw new Error(`This unlock code is for ${codeData.appName}, not this application.`);
      }
      if (codeData.status === "used") {
        throw new Error("This activation code has already been redeemed.");
      }
      if (codeData.status !== "active") {
        throw new Error("This activation code has been revoked or disabled.");
      }

      const orderRef = db.collection("whatsapp_orders").doc(codeData.orderId);
      const orderSnap = await tx.get(orderRef);
      if (!orderSnap.exists) {
        throw new Error("Associated order record was not found.");
      }
      const orderData = orderSnap.data();
      if (orderData.status !== "approved") {
        throw new Error(`Order status is '${orderData.status}' and cannot be unlocked.`);
      }

      const now = FieldValue.serverTimestamp();
      const licenseToken = `RXLIC-${rawCode.replace(/[^A-Z0-9]/g, "")}-${uid.slice(0, 6).toUpperCase()}`;
      const receiptNumber = `RXWA-${codeData.orderId.slice(-8).toUpperCase()}`;

      tx.update(codeRef, {
        status: "used",
        usedByUid: uid,
        usedAt: now,
        updatedAt: now,
      });

      tx.update(orderRef, {
        status: "unlocked",
        updatedAt: now,
      });

      const purchaseRef = db.collection("purchases").doc(codeData.orderId);
      tx.set(purchaseRef, {
        userId: uid,
        userEmail: email,
        appId: codeData.appId,
        appName: codeData.appName,
        pricingModel: orderData.pricingModel || "paid",
        amountInr: codeData.amountInr || 0,
        paymentMethod: "whatsapp_manual",
        gatewayProvider: "whatsapp_admin",
        gatewayOrderId: codeData.orderId,
        gatewayPaymentId: rawCode,
        status: "verified",
        receiptNumber,
        createdAt: now,
        updatedAt: now,
      });

      const licenseRef = db.collection("app_licenses").doc(`${uid}_${codeData.appId}`);
      tx.set(licenseRef, {
        userId: uid,
        appId: codeData.appId,
        packageName: codeData.packageName,
        purchaseId: codeData.orderId,
        unlockCode: rawCode,
        licenseToken,
        licenseStatus: "active",
        offlineGraceDays: 30,
        createdAt: now,
        updatedAt: now,
      });

      const notifRef = db.collection("users").document(uid).collection("notifications").doc();
      tx.set(notifRef, {
        userId: uid,
        title: `${codeData.appName} Unlocked`,
        message: `Activation code ${rawCode} verified. Premium access granted.`,
        type: "license",
        targetAppId: codeData.appId,
        read: false,
        createdAt: now,
      });

      return {
        appId: codeData.appId,
        appName: codeData.appName,
        licenseToken,
        receiptNumber,
      };
    });

    res.status(200).json({
      unlocked: true,
      ...result,
      message: `${result.appName} unlocked successfully!`,
    });
  } catch (err) {
    res.status(400).json({
      unlocked: false,
      message: err.message || "Unlock verification failed",
    });
  }
});
