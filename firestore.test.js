const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const ADMIN_UID = "admin_uid_999";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").get());
  await assertFails(unauthDb.collection("categories").get());
  await assertFails(unauthDb.collection("membershipPlans").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("carts").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("subscriptions").doc(ALICE_UID).get());
});

test("User profile & Cart: owner create/update works; cross-user read & shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Aarav Patel",
      email: "aarav@example.com",
      membershipTier: "BRONZE",
      preferredLanguage: "en",
      darkMode: false,
      addresses: [],
      wishlistIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("carts").doc(ALICE_UID).set({
      userId: ALICE_UID,
      items: [{ productId: "prod_09", name: "Amul Taaza Milk", price: 66, qty: 2 }],
      couponCode: "",
      fulfillmentType: "DELIVERY",
      subtotal: 132,
      grandTotal: 167.6,
      itemCount: 2,
      updatedAt: now,
    })
  );

  // Cross-user read blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("carts").doc(ALICE_UID).get());
  // Shadow field injection blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Server-only collections (pendingOrders, adminAccounts) and forged VERIFIED payments block client writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    aliceDb.collection("payments").doc("pay_forged").set({
      userId: ALICE_UID,
      purpose: "MEMBERSHIP",
      referenceId: "FM-1001",
      amount: 199,
      currency: "INR",
      status: "VERIFIED",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_cod").set({
      userId: ALICE_UID,
      purpose: "SHOP_ORDER",
      referenceId: "ord_101",
      amount: 167.6,
      currency: "INR",
      status: "PENDING",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("pendingOrders").doc("pend_1").set({
      userId: ALICE_UID,
      purpose: "SHOP_ORDER",
      razorpayOrderId: "order_123",
      amountPaise: 10000,
      status: "CREATED",
    })
  );
  await assertFails(
    aliceDb.collection("adminAccounts").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "hacker@example.com",
      role: "SUPER_ADMIN",
      active: true,
    })
  );
});

test("5-Tier Subscriptions & Loyalty: owner create/read works; invalid tier & cross-user read fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("subscriptions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      membershipId: "FM-ALICE-BRZ",
      planCode: "BRONZE",
      planName: "Bronze",
      discountPercent: 2,
      cashbackPercent: 0.5,
      status: "ACTIVE",
      updatedAt: now,
    })
  );

  // Invalid tier rejected
  await assertFails(
    aliceDb.collection("subscriptions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      membershipId: "FM-ALICE-VIP",
      planCode: "DIAMOND_FAKE",
      planName: "Diamond",
      status: "ACTIVE",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("loyalty").doc(ALICE_UID).set({
      userId: ALICE_UID,
      points: 100,
      lifetimePoints: 100,
      cashbackBalance: 15,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("subscriptions").doc(ALICE_UID).get());
  await assertSucceeds(adminDb.collection("subscriptions").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("subscriptions").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("loyalty").doc(ALICE_UID).get());
});

test("Catalog (products, categories, 5 membershipPlans, coupons): signed-in read, admin-only write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: "pihavaraj@gmail.com",
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const productPayload = {
    name: "Amul Taaza Milk 1L",
    categoryId: "cat_dairy_bakery",
    price: 66,
    mrp: 68,
    stock: 120,
    popularity: 95,
    active: true,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(aliceDb.collection("products").doc("prod_milk").set(productPayload));
  await assertFails(spoofedDb.collection("products").doc("prod_milk").set(productPayload));
  await assertSucceeds(adminDb.collection("products").doc("prod_milk").set(productPayload));
  await assertSucceeds(
    adminDb.collection("membershipPlans").doc("BRONZE").set({
      code: "BRONZE",
      name: "Bronze",
      monthlyPrice: 49,
      discountPercent: 2,
      cashbackPercent: 0.5,
      active: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("products").get());
  await assertSucceeds(aliceDb.collection("membershipPlans").get());
});

test("Orders, FamilyMembers, Notifications: owner query alignment & COD vs Razorpay guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_101").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-101",
      items: [{ productId: "prod_milk", name: "Amul Taaza Milk", qty: 2, price: 66 }],
      fulfillmentType: "DELIVERY",
      deliverySlot: "10:00 AM - 12:00 PM",
      shippingAddress: "12 CG Road, Ahmedabad",
      subtotal: 132,
      membershipDiscount: 0,
      couponDiscount: 0,
      deliveryFee: 29,
      gstAmount: 6.6,
      totalAmount: 167.6,
      paymentMethod: "COD",
      paymentStatus: "PENDING",
      status: "PLACED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Client cannot forge a PAID Razorpay order directly
  await assertFails(
    aliceDb.collection("orders").doc("ord_forged").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-999",
      items: [{ productId: "prod_milk", name: "Amul Taaza Milk", qty: 1, price: 66 }],
      fulfillmentType: "PICKUP",
      subtotal: 66,
      gstAmount: 3.3,
      totalAmount: 69.3,
      paymentMethod: "RAZORPAY",
      paymentStatus: "PAID",
      status: "CONFIRMED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("ord_101").get());
  await assertSucceeds(adminDb.collection("orders").get());
});

test("Reviews & Testimonials: host can seed and re-seed testimonials; customers cannot forge testimonials", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const t1 = new Date(Date.now() - 4000);
  const t2 = new Date(Date.now() - 1000);

  // Regular customer cannot create a store testimonial
  await assertFails(
    aliceDb.collection("reviews").doc("test_forged").set({
      productId: "STORE_TESTIMONIAL",
      userId: ALICE_UID,
      authorName: "Alice",
      rating: 5,
      comment: "Forged testimonial",
      testimonial: true,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Admin can seed a testimonial and re-seed (overwrite with fresh timestamps)
  await assertSucceeds(
    adminDb.collection("reviews").doc("test_1").set({
      productId: "STORE_TESTIMONIAL",
      userId: ADMIN_UID,
      authorName: "Meera Patel",
      rating: 5,
      comment: "Great groceries!",
      testimonial: true,
      createdAt: t1,
      updatedAt: t1,
    })
  );
  await assertSucceeds(
    adminDb.collection("reviews").doc("test_1").set({
      productId: "STORE_TESTIMONIAL",
      userId: ADMIN_UID,
      authorName: "Meera Patel",
      rating: 5,
      comment: "Updated store testimonial!",
      testimonial: true,
      createdAt: t2,
      updatedAt: t2,
    })
  );
});

test("Catalog Seed: verified owner email seeds 59 docs without hitting exists() batch limit; adminAccounts chunked batch succeeds", async () => {
  const ownerUid = "owner_uid_pihavaraj";
  const ownerDb = testEnv.authenticatedContext(ownerUid, {
    email: "Pihavaraj@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Full 59-document seed (6 categories + 40 products + 5 plans + 4 coupons + 4 testimonials)
  const batch = ownerDb.batch();
  for (let i = 1; i <= 6; i++) {
    batch.set(ownerDb.collection("categories").doc(`cat_${i}`), {
      name: `Category ${i}`,
      nameGu: `કેટેગરી ${i}`,
      iconKey: "veg",
      displayOrder: i,
      imageUrl: "https://example.com/cat.jpg",
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  }
  for (let i = 1; i <= 40; i++) {
    batch.set(ownerDb.collection("products").doc(`prod_${String(i).padStart(2, "0")}`), {
      name: `Product ${i}`,
      nameGu: `પ્રોડક્ટ ${i}`,
      categoryId: "cat_1",
      categoryName: "Category 1",
      unit: "1 kg",
      description: "Fresh grocery item",
      price: 50 + i,
      mrp: 60 + i,
      stock: 50,
      popularity: 90,
      ratingAvg: 4.8,
      ratingCount: 24,
      imageUrl: "https://example.com/prod.jpg",
      galleryUrls: ["https://example.com/prod.jpg"],
      featured: true,
      bestSeller: true,
      onOffer: false,
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  }
  for (const code of ["BASIC", "BRONZE", "SILVER", "GOLD", "PLATINUM"]) {
    batch.set(ownerDb.collection("membershipPlans").doc(code), {
      code,
      name: code,
      monthlyPrice: 49,
      discountPercent: 2,
      cashbackPercent: 1,
      freeDelivery: false,
      includedFamilyMembers: 4,
      extraMemberMonthlyFee: 79,
      tagline: "FreshMart Plan",
      perks: ["Digital QR Card"],
      displayOrder: 1,
      active: true,
      updatedAt: now,
    });
  }
  for (let i = 1; i <= 4; i++) {
    batch.set(ownerDb.collection("coupons").doc(`COUPON${i}`), {
      code: `COUPON${i}`,
      title: `Coupon ${i}`,
      description: "Save more",
      discountType: "FLAT",
      discountValue: 50,
      maxDiscount: 50,
      minOrderAmount: 299,
      active: true,
      createdAt: now,
      updatedAt: now,
    });
    batch.set(ownerDb.collection("reviews").doc(`test_${i}`), {
      productId: "STORE_TESTIMONIAL",
      userId: ownerUid,
      authorName: `Member ${i}`,
      rating: 5,
      comment: "Great fresh groceries!",
      testimonial: true,
      createdAt: now,
      updatedAt: now,
    });
  }
  await assertSucceeds(batch.commit());

  // Also verify an adminAccounts/{uid} admin can commit a 12-doc chunk safely (under 20 exists() limit)
  const staffAdminUid = "staff_admin_001";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("adminAccounts").doc(staffAdminUid).set({
      userId: staffAdminUid,
      email: "staff@freshmart.in",
      role: "ADMIN",
      active: true,
    });
  });
  const staffDb = testEnv.authenticatedContext(staffAdminUid).firestore();
  const chunkBatch = staffDb.batch();
  for (let i = 1; i <= 12; i++) {
    chunkBatch.set(staffDb.collection("products").doc(`staff_prod_${i}`), {
      name: `Staff Product ${i}`,
      categoryId: "cat_1",
      price: 45,
      mrp: 55,
      stock: 40,
      popularity: 80,
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  }
  await assertSucceeds(chunkBatch.commit());
});

