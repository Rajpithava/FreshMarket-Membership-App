const crypto = require("crypto");
const admin = require("firebase-admin");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { defineSecret } = require("firebase-functions/params");
const Razorpay = require("razorpay");
const nodemailer = require("nodemailer");

const REGION = "asia-south1";
const DB_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-683530da-40b3-45c5-b560-d531b4f663c6";

const app = admin.initializeApp();
const db = getFirestore(app, DB_ID);

// Stored securely in Firebase Secret Manager (NEVER hardcoded or put in Android app)
const RAZORPAY_KEY_ID = defineSecret("RAZORPAY_KEY_ID");
const RAZORPAY_KEY_SECRET = defineSecret("RAZORPAY_KEY_SECRET");
const SMTP_HOST = defineSecret("SMTP_HOST");
const SMTP_USER = defineSecret("SMTP_USER");
const SMTP_PASS = defineSecret("SMTP_PASS");

// ==================== AUTHORITATIVE PRICING ENGINE ====================

const PLAN_CONFIG = {
  BASIC:    { name: "Basic",    monthly: 0,   discount: 0,  cashback: 0,   freeDelivery: false },
  BRONZE:   { name: "Bronze",   monthly: 49,  discount: 2,  cashback: 0.5, freeDelivery: false },
  SILVER:   { name: "Silver",   monthly: 99,  discount: 3,  cashback: 1,   freeDelivery: false },
  GOLD:     { name: "Gold",     monthly: 199, discount: 6,  cashback: 2,   freeDelivery: false },
  PLATINUM: { name: "Platinum", monthly: 349, discount: 10, cashback: 4,   freeDelivery: true  },
};

const DURATION_DISCOUNTS = { 1: 0, 3: 5, 6: 10, 12: 15 };
const EXTRA_MEMBER_MONTHLY = 79;
const ADDON_PRIORITY = 49;
const ADDON_BIRTHDAY = 19;
const ADDON_EXTRA_CASHBACK = 39;

const round2 = (v) => Math.round(v * 100) / 100;

function computeMembershipBreakdown(input) {
  const planCode = String(input.planCode || "BASIC").toUpperCase();
  const plan = PLAN_CONFIG[planCode] || PLAN_CONFIG.BASIC;
  const durationMonths = [1, 3, 6, 12].includes(Number(input.durationMonths)) ? Number(input.durationMonths) : 1;
  const extraFamilyCount = Math.max(0, Math.min(10, Number(input.extraFamilyCount) || 0));
  const priorityDelivery = Boolean(input.priorityDelivery);
  const birthdayBonus = Boolean(input.birthdayBonus);
  const extraCashback = Boolean(input.extraCashback);

  const monthlyAddons =
    (priorityDelivery ? ADDON_PRIORITY : 0) +
    (birthdayBonus ? ADDON_BIRTHDAY : 0) +
    (extraCashback ? ADDON_EXTRA_CASHBACK : 0);

  const planSubtotal = round2(plan.monthly * durationMonths);
  const extraFamilySubtotal = round2(extraFamilyCount * EXTRA_MEMBER_MONTHLY * durationMonths);
  const addonsSubtotal = round2(monthlyAddons * durationMonths);
  const grossTotal = round2(planSubtotal + extraFamilySubtotal + addonsSubtotal);

  const durationDiscountPercent = DURATION_DISCOUNTS[durationMonths] || 0;
  const durationDiscountAmount = round2(grossTotal * (durationDiscountPercent / 100));
  const afterDuration = round2(grossTotal - durationDiscountAmount);
  const yearlyDiscountPercent = durationMonths === 12 ? 5 : 0;
  const yearlyDiscountAmount = round2(afterDuration * (yearlyDiscountPercent / 100));
  const finalPayable = Math.max(0, round2(grossTotal - durationDiscountAmount - yearlyDiscountAmount));

  return {
    planCode,
    planName: plan.name,
    durationMonths,
    extraFamilyCount,
    priorityDelivery,
    birthdayBonus,
    extraCashback,
    discountPercent: plan.discount,
    cashbackPercent: plan.cashback + (extraCashback ? 2 : 0),
    freeDelivery: plan.freeDelivery || priorityDelivery,
    finalPayable,
  };
}

function getRazorpayClient() {
  return new Razorpay({
    key_id: RAZORPAY_KEY_ID.value(),
    key_secret: RAZORPAY_KEY_SECRET.value(),
  });
}

function verifyHmacSignature(orderId, paymentId, signature) {
  const expected = crypto
    .createHmac("sha256", RAZORPAY_KEY_SECRET.value())
    .update(`${orderId}|${paymentId}`)
    .digest("hex");
  return expected === signature;
}

async function dispatchEmail(to, subject, html) {
  if (!to) return;
  try {
    const host = SMTP_HOST.value();
    const user = SMTP_USER.value();
    const pass = SMTP_PASS.value();
    if (!host || !user || !pass) return;
    const transporter = nodemailer.createTransport({
      host,
      port: 587,
      secure: false,
      auth: { user, pass },
    });
    await transporter.sendMail({ from: `FreshMart <${user}>`, to, subject, html });
  } catch (err) {
    console.warn("Email delivery skipped/failed:", err.message);
  }
}

async function notifyUser(uid, title, message, type = "SYSTEM") {
  await db.collection("notifications").add({
    userId: uid,
    title,
    message,
    type,
    read: false,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  const userDoc = await db.collection("users").doc(uid).get();
  const fcmToken = userDoc.exists ? userDoc.data().fcmToken : null;
  if (fcmToken) {
    try {
      await admin.messaging().send({
        token: fcmToken,
        notification: { title, body: message },
        data: { type },
      });
    } catch (err) {
      console.warn("FCM dispatch skipped:", err.message);
    }
  }
}

// ==================== 1. MEMBERSHIP ORDER & VERIFICATION ====================

exports.createMembershipOrder = onCall(
  { region: REGION, secrets: [RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET] },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required.");
    const uid = request.auth.uid;
    const calc = computeMembershipBreakdown(request.data || {});

    if (calc.finalPayable <= 0) {
      const membershipId = `FM-${uid.slice(0, 6).toUpperCase()}-BAS`;
      await db.collection("subscriptions").doc(uid).set({
        userId: uid,
        membershipId,
        planCode: "BASIC",
        planName: "Basic",
        durationMonths: 12,
        extraFamilyCount: 0,
        priorityDelivery: false,
        birthdayBonus: false,
        extraCashback: false,
        discountPercent: 0,
        cashbackPercent: 0,
        freeDelivery: false,
        totalPaid: 0,
        status: "ACTIVE",
        qrPayload: `FRESHMART|${uid}|${membershipId}|BASIC`,
        startDate: FieldValue.serverTimestamp(),
        expiryDate: null,
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { freeActivated: true, membershipId, amountPaise: 0 };
    }

    const amountPaise = Math.round(calc.finalPayable * 100);
    const rzpOrder = await getRazorpayClient().orders.create({
      amount: amountPaise,
      currency: "INR",
      receipt: `mem_${uid.slice(0, 8)}_${Date.now()}`,
      notes: { uid, purpose: "MEMBERSHIP", planCode: calc.planCode },
    });

    await db.collection("pendingOrders").doc(rzpOrder.id).set({
      userId: uid,
      purpose: "MEMBERSHIP",
      razorpayOrderId: rzpOrder.id,
      amountPaise,
      payload: calc,
      status: "CREATED",
      createdAt: FieldValue.serverTimestamp(),
    });

    return {
      freeActivated: false,
      razorpayOrderId: rzpOrder.id,
      amountPaise,
      keyId: RAZORPAY_KEY_ID.value(),
      breakdown: calc,
    };
  }
);

exports.verifyMembershipPayment = onCall(
  { region: REGION, secrets: [RAZORPAY_KEY_SECRET, SMTP_HOST, SMTP_USER, SMTP_PASS] },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required.");
    const uid = request.auth.uid;
    const { razorpayOrderId, razorpayPaymentId, razorpaySignature } = request.data || {};
    if (!razorpayOrderId || !razorpayPaymentId || !razorpaySignature) {
      throw new HttpsError("invalid-argument", "Missing Razorpay verification fields.");
    }
    if (!verifyHmacSignature(razorpayOrderId, razorpayPaymentId, razorpaySignature)) {
      throw new HttpsError("permission-denied", "Invalid Razorpay HMAC signature.");
    }

    const pendingRef = db.collection("pendingOrders").doc(razorpayOrderId);
    const pendingSnap = await pendingRef.get();
    if (!pendingSnap.exists || pendingSnap.data().userId !== uid) {
      throw new HttpsError("not-found", "Pending membership order not found.");
    }
    const pending = pendingSnap.data();
    const calc = pending.payload;

    const now = new Date();
    const expiry = new Date(now);
    expiry.setMonth(expiry.getMonth() + (calc.durationMonths || 1));
    const membershipId = `FM-${uid.slice(0, 6).toUpperCase()}-${calc.planCode.slice(0, 3)}`;

    await db.runTransaction(async (tx) => {
      tx.set(db.collection("subscriptions").doc(uid), {
        userId: uid,
        membershipId,
        planCode: calc.planCode,
        planName: calc.planName,
        durationMonths: calc.durationMonths,
        extraFamilyCount: calc.extraFamilyCount,
        priorityDelivery: calc.priorityDelivery,
        birthdayBonus: calc.birthdayBonus,
        extraCashback: calc.extraCashback,
        discountPercent: calc.discountPercent,
        cashbackPercent: calc.cashbackPercent,
        freeDelivery: calc.freeDelivery,
        totalPaid: calc.finalPayable,
        status: "ACTIVE",
        qrPayload: `FRESHMART|${uid}|${membershipId}|${calc.planCode}`,
        startDate: Timestamp.fromDate(now),
        expiryDate: Timestamp.fromDate(expiry),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(db.collection("payments").doc(), {
        userId: uid,
        purpose: "MEMBERSHIP",
        referenceId: membershipId,
        razorpayOrderId,
        razorpayPaymentId,
        amount: calc.finalPayable,
        currency: "INR",
        status: "VERIFIED",
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(
        db.collection("loyalty").doc(uid),
        {
          userId: uid,
          points: FieldValue.increment(150),
          lifetimePoints: FieldValue.increment(150),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.update(pendingRef, { status: "VERIFIED", verifiedAt: FieldValue.serverTimestamp() });
    });

    await notifyUser(
      uid,
      `Welcome to FreshMart ${calc.planName}!`,
      `Membership ${membershipId} is active with ${calc.discountPercent}% off & ${calc.cashbackPercent}% cashback.`,
      "MEMBERSHIP"
    );
    return { verified: true, membershipId, planCode: calc.planCode };
  }
);

// ==================== 2. SHOP ORDER & VERIFICATION ====================

exports.createShopOrder = onCall(
  { region: REGION, secrets: [RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET] },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required.");
    const uid = request.auth.uid;
    const { items = [], fulfillmentType = "DELIVERY", deliverySlot = "", shippingAddress = "", couponCode = "" } =
      request.data || {};

    if (!Array.isArray(items) || items.length === 0) {
      throw new HttpsError("invalid-argument", "Cart cannot be empty.");
    }

    // Recompute authoritative subtotal strictly from Firestore products collection
    let subtotal = 0;
    const verifiedItems = [];
    for (const rawItem of items) {
      const pSnap = await db.collection("products").doc(String(rawItem.productId)).get();
      if (!pSnap.exists) throw new HttpsError("not-found", `Product ${rawItem.productId} not found.`);
      const p = pSnap.data();
      const qty = Math.max(1, Math.min(50, Number(rawItem.qty) || 1));
      if ((p.stock || 0) < qty) {
        throw new HttpsError("failed-precondition", `${p.name} has only ${p.stock} left in stock.`);
      }
      subtotal += (p.price || 0) * qty;
      verifiedItems.push({
        productId: pSnap.id,
        name: p.name,
        unit: p.unit || "",
        price: p.price,
        qty,
        categoryId: p.categoryId || "",
      });
    }
    subtotal = round2(subtotal);

    const subSnap = await db.collection("subscriptions").doc(uid).get();
    const sub = subSnap.exists ? subSnap.data() : null;
    const activeSub = sub && sub.status === "ACTIVE";
    const membershipDiscount = activeSub ? round2(subtotal * ((sub.discountPercent || 0) / 100)) : 0;

    let couponDiscount = 0;
    const normalizedCoupon = String(couponCode || "").trim().toUpperCase();
    if (normalizedCoupon) {
      const cSnap = await db.collection("coupons").doc(normalizedCoupon).get();
      if (cSnap.exists && cSnap.data().active && subtotal >= (cSnap.data().minOrderAmount || 0)) {
        const c = cSnap.data();
        if (c.discountType === "PERCENT") {
          couponDiscount = round2(subtotal * ((c.discountValue || 0) / 100));
          if (c.maxDiscount > 0) couponDiscount = Math.min(couponDiscount, c.maxDiscount);
        } else {
          couponDiscount = Math.min(subtotal, c.discountValue || 0);
        }
      }
    }

    const taxable = Math.max(0, round2(subtotal - membershipDiscount - couponDiscount));
    const freeDelivery =
      fulfillmentType === "PICKUP" || subtotal >= 499 || (activeSub && (sub.freeDelivery || sub.priorityDelivery));
    const deliveryFee = freeDelivery ? 0 : 29;
    const gstAmount = round2(taxable * 0.05);
    const totalAmount = round2(taxable + deliveryFee + gstAmount);
    const amountPaise = Math.max(100, Math.round(totalAmount * 100));

    const rzpOrder = await getRazorpayClient().orders.create({
      amount: amountPaise,
      currency: "INR",
      receipt: `ord_${uid.slice(0, 8)}_${Date.now()}`,
      notes: { uid, purpose: "SHOP_ORDER" },
    });

    await db.collection("pendingOrders").doc(rzpOrder.id).set({
      userId: uid,
      purpose: "SHOP_ORDER",
      razorpayOrderId: rzpOrder.id,
      amountPaise,
      payload: {
        items: verifiedItems,
        fulfillmentType,
        deliverySlot,
        shippingAddress,
        couponCode: normalizedCoupon,
        subtotal,
        membershipDiscount,
        couponDiscount,
        deliveryFee,
        gstAmount,
        totalAmount,
        cashbackPercent: activeSub ? sub.cashbackPercent || 0 : 0,
      },
      status: "CREATED",
      createdAt: FieldValue.serverTimestamp(),
    });

    return { razorpayOrderId: rzpOrder.id, amountPaise, keyId: RAZORPAY_KEY_ID.value(), totalAmount };
  }
);

exports.verifyShopPayment = onCall(
  { region: REGION, secrets: [RAZORPAY_KEY_SECRET] },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required.");
    const uid = request.auth.uid;
    const { razorpayOrderId, razorpayPaymentId, razorpaySignature } = request.data || {};
    if (!verifyHmacSignature(razorpayOrderId, razorpayPaymentId, razorpaySignature)) {
      throw new HttpsError("permission-denied", "Invalid payment signature.");
    }

    const pendingRef = db.collection("pendingOrders").doc(razorpayOrderId);
    const pendingSnap = await pendingRef.get();
    if (!pendingSnap.exists || pendingSnap.data().userId !== uid) {
      throw new HttpsError("not-found", "Pending shop order not found.");
    }
    const p = pendingSnap.data().payload;
    const orderRef = db.collection("orders").doc();
    const invoiceNumber = `FM-${Date.now().toString().slice(-6)}`;
    const earnedPoints = Math.floor(p.totalAmount / 10);
    const earnedCashback = round2(p.totalAmount * ((p.cashbackPercent || 0) / 100));

    await db.runTransaction(async (tx) => {
      tx.set(orderRef, {
        userId: uid,
        invoiceNumber,
        items: p.items,
        fulfillmentType: p.fulfillmentType,
        deliverySlot: p.deliverySlot,
        shippingAddress: p.shippingAddress,
        couponCode: p.couponCode,
        subtotal: p.subtotal,
        membershipDiscount: p.membershipDiscount,
        couponDiscount: p.couponDiscount,
        deliveryFee: p.deliveryFee,
        gstAmount: p.gstAmount,
        totalAmount: p.totalAmount,
        paymentMethod: "RAZORPAY",
        paymentStatus: "PAID",
        status: "CONFIRMED",
        razorpayOrderId,
        razorpayPaymentId,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      for (const item of p.items) {
        tx.update(db.collection("products").doc(item.productId), {
          stock: FieldValue.increment(-item.qty),
          popularity: FieldValue.increment(item.qty),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }

      tx.set(db.collection("payments").doc(), {
        userId: uid,
        purpose: "SHOP_ORDER",
        referenceId: orderRef.id,
        razorpayOrderId,
        razorpayPaymentId,
        amount: p.totalAmount,
        currency: "INR",
        status: "VERIFIED",
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(
        db.collection("loyalty").doc(uid),
        {
          userId: uid,
          points: FieldValue.increment(earnedPoints),
          lifetimePoints: FieldValue.increment(earnedPoints),
          cashbackBalance: FieldValue.increment(earnedCashback),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.update(pendingRef, { status: "VERIFIED", verifiedAt: FieldValue.serverTimestamp() });
    });

    await notifyUser(
      uid,
      `Order ${invoiceNumber} Confirmed!`,
      `Earned ${earnedPoints} points and ₹${earnedCashback} cashback.`,
      "ORDER"
    );
    return { verified: true, orderId: orderRef.id, invoiceNumber };
  }
);

// ==================== 3. LOYALTY, REFERRALS & EMAIL ====================

exports.awardLoyaltyPoints = onCall({ region: REGION }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required.");
  const uid = request.auth.uid;
  const pointsToRedeem = Number(request.data?.points) || 0;
  if (pointsToRedeem < 100 || pointsToRedeem % 100 !== 0) {
    throw new HttpsError("invalid-argument", "Redeem points in multiples of 100.");
  }
  const cashbackValue = round2((pointsToRedeem / 100) * 25);
  await db.runTransaction(async (tx) => {
    const ref = db.collection("loyalty").doc(uid);
    const snap = await tx.get(ref);
    const current = snap.exists ? snap.data().points || 0 : 0;
    if (current < pointsToRedeem) {
      throw new HttpsError("failed-precondition", "Insufficient loyalty points.");
    }
    tx.update(ref, {
      points: FieldValue.increment(-pointsToRedeem),
      cashbackBalance: FieldValue.increment(cashbackValue),
      updatedAt: FieldValue.serverTimestamp(),
    });
  });
  return { redeemed: pointsToRedeem, cashbackAdded: cashbackValue };
});

exports.applyReferral = onCall({ region: REGION }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required.");
  const uid = request.auth.uid;
  const code = String(request.data?.referralCode || "").trim().toUpperCase();
  if (!code) throw new HttpsError("invalid-argument", "Referral code required.");

  const userRef = db.collection("users").doc(uid);
  const userSnap = await userRef.get();
  if (userSnap.exists && userSnap.data().referredBy) {
    throw new HttpsError("already-exists", "Referral code already applied on this account.");
  }

  const referrerQuery = await db.collection("users").where("referralCode", "==", code).limit(1).get();
  if (referrerQuery.empty) throw new HttpsError("not-found", "Invalid referral code.");
  const referrerDoc = referrerQuery.docs[0];
  if (referrerDoc.id === uid) throw new HttpsError("invalid-argument", "You cannot use your own referral code.");

  await db.runTransaction(async (tx) => {
    tx.update(userRef, { referredBy: referrerDoc.id, updatedAt: FieldValue.serverTimestamp() });
    tx.set(
      db.collection("loyalty").doc(uid),
      { userId: uid, points: FieldValue.increment(200), lifetimePoints: FieldValue.increment(200), updatedAt: FieldValue.serverTimestamp() },
      { merge: true }
    );
    tx.set(
      db.collection("loyalty").doc(referrerDoc.id),
      { userId: referrerDoc.id, points: FieldValue.increment(200), lifetimePoints: FieldValue.increment(200), referralCount: FieldValue.increment(1), updatedAt: FieldValue.serverTimestamp() },
      { merge: true }
    );
  });
  return { applied: true, bonusPoints: 200 };
});

exports.sendEmail = onCall(
  { region: REGION, secrets: [SMTP_HOST, SMTP_USER, SMTP_PASS] },
  async (request) => {
    if (!request.auth || request.auth.token.admin !== true) {
      throw new HttpsError("permission-denied", "Admin privileges required.");
    }
    const { to, subject, html } = request.data || {};
    await dispatchEmail(to, subject, html);
    return { sent: true };
  }
);

// ==================== 4. FIRESTORE TRIGGERS & SCHEDULED JOBS ====================

exports.onUserCreate = onDocumentCreated(
  { region: REGION, database: DB_ID, document: "users/{uid}", secrets: [SMTP_HOST, SMTP_USER, SMTP_PASS] },
  async (event) => {
    const uid = event.params.uid;
    const data = event.data?.data() || {};
    const membershipId = `FM-${uid.slice(0, 6).toUpperCase()}-BAS`;

    await db.collection("loyalty").doc(uid).set(
      {
        userId: uid,
        points: 50,
        lifetimePoints: 50,
        cashbackBalance: 0,
        referralCount: 0,
        birthdayRewardYear: 0,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await db.collection("subscriptions").doc(uid).set(
      {
        userId: uid,
        membershipId,
        planCode: "BASIC",
        planName: "Basic",
        durationMonths: 12,
        extraFamilyCount: 0,
        priorityDelivery: false,
        birthdayBonus: false,
        extraCashback: false,
        discountPercent: 0,
        cashbackPercent: 0,
        freeDelivery: false,
        totalPaid: 0,
        status: "ACTIVE",
        qrPayload: `FRESHMART|${uid}|${membershipId}|BASIC`,
        startDate: FieldValue.serverTimestamp(),
        expiryDate: null,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await notifyUser(uid, "Welcome to FreshMart!", "You earned 50 welcome points and your Basic Digital Card is ready!", "LOYALTY");
    await dispatchEmail(data.email, "Welcome to FreshMart!", `<h2>Namaste ${data.fullName || "Member"}!</h2><p>Welcome to FreshMart — Fresh Choices. Better Rewards.</p>`);
  }
);

exports.onOrderStatusChange = onDocumentUpdated(
  { region: REGION, database: DB_ID, document: "orders/{orderId}", secrets: [SMTP_HOST, SMTP_USER, SMTP_PASS] },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after || before.status === after.status) return;
    await notifyUser(
      after.userId,
      `Order ${after.invoiceNumber} — ${after.status}`,
      `Your FreshMart order status is now ${after.status.replace(/_/g, " ")}.`,
      "ORDER"
    );
  }
);

exports.birthdayRewards = onSchedule(
  { region: REGION, schedule: "0 9 * * *", timeZone: "Asia/Kolkata" },
  async () => {
    const now = new Date();
    const mmdd = `${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")}`;
    const year = now.getFullYear();
    const usersSnap = await db.collection("users").get();
    for (const doc of usersSnap.docs) {
      const bday = String(doc.data().birthday || "");
      if (bday.endsWith(mmdd)) {
        const loyRef = db.collection("loyalty").doc(doc.id);
        const loySnap = await loyRef.get();
        if (loySnap.exists && loySnap.data().birthdayRewardYear === year) continue;
        await loyRef.set(
          { userId: doc.id, points: FieldValue.increment(250), lifetimePoints: FieldValue.increment(250), birthdayRewardYear: year, updatedAt: FieldValue.serverTimestamp() },
          { merge: true }
        );
        await notifyUser(doc.id, "Happy Birthday from FreshMart!", "We credited 250 bonus loyalty points to your rewards wallet!", "LOYALTY");
      }
    }
  }
);

exports.membershipExpiryReminder = onSchedule(
  { region: REGION, schedule: "0 10 * * *", timeZone: "Asia/Kolkata" },
  async () => {
    const now = Date.now();
    const sevenDaysMs = 7 * 24 * 60 * 60 * 1000;
    const subs = await db.collection("subscriptions").where("status", "==", "ACTIVE").get();
    for (const doc of subs.docs) {
      const exp = doc.data().expiryDate?.toDate?.()?.getTime?.();
      if (exp && exp > now && exp - now <= sevenDaysMs) {
        await notifyUser(
          doc.id,
          "Renew Your FreshMart Membership",
          `Your ${doc.data().planName} plan expires soon. Renew now to keep your family perks active!`,
          "MEMBERSHIP"
        );
      }
    }
  }
);
