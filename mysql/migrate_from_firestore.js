/**
 * FreshMart Live Migration Tool: Cloud Firestore -> MySQL 8.0
 *
 * Reads all live records from the named Cloud Firestore database
 * (`ai-studio-android-683530da-40b3-45c5-b560-d531b4f663c6`) and upserts them
 * into the normalized MySQL 8.0 schema (`mysql/schema.sql`) using parameterized
 * queries inside a transaction.
 *
 * Usage:
 *   cd mysql/server && npm install
 *   export GOOGLE_APPLICATION_CREDENTIALS="/path/to/serviceAccountKey.json"
 *   export MYSQL_HOST=127.0.0.1 MYSQL_PORT=3306 MYSQL_USER=root MYSQL_PASSWORD=... MYSQL_DATABASE=freshmart_db
 *   node ../migrate_from_firestore.js
 */

const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const mysql = require("mysql2/promise");

const FIRESTORE_DB_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-683530da-40b3-45c5-b560-d531b4f663c6";

function toMysqlTimestamp(val) {
  if (!val) return null;
  if (typeof val.toDate === "function") return val.toDate();
  if (val instanceof Date) return val;
  const parsed = new Date(val);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

function normalizeTier(val) {
  const allowed = new Set(["BASIC", "BRONZE", "SILVER", "GOLD", "PLATINUM"]);
  const upper = String(val || "BASIC").trim().toUpperCase();
  return allowed.has(upper) ? upper : "BASIC";
}

async function migrate() {
  if (!process.env.MYSQL_HOST || !process.env.MYSQL_USER || !process.env.MYSQL_DATABASE) {
    throw new Error("Missing MYSQL_HOST, MYSQL_USER, or MYSQL_DATABASE environment variables.");
  }

  const firebaseApp = admin.initializeApp();
  const fsDb = getFirestore(firebaseApp, FIRESTORE_DB_ID);

  const conn = await mysql.createConnection({
    host: process.env.MYSQL_HOST,
    port: Number(process.env.MYSQL_PORT || 3306),
    user: process.env.MYSQL_USER,
    password: process.env.MYSQL_PASSWORD || "",
    database: process.env.MYSQL_DATABASE,
    charset: "utf8mb4",
  });

  console.log(`Connected to Firestore (${FIRESTORE_DB_ID}) and MySQL (${process.env.MYSQL_DATABASE}).`);

  try {
    await conn.beginTransaction();

    // 1. Membership Plans + Perks
    const plansSnap = await fsDb.collection("membershipPlans").get();
    for (const doc of plansSnap.docs) {
      const d = doc.data();
      const code = normalizeTier(d.code || doc.id);
      await conn.execute(
        `INSERT INTO membership_plans
          (code, name, monthly_price, discount_percent, cashback_percent, free_delivery,
           included_family_members, extra_member_monthly_fee, tagline, display_order, active, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           name=VALUES(name), monthly_price=VALUES(monthly_price), discount_percent=VALUES(discount_percent),
           cashback_percent=VALUES(cashback_percent), free_delivery=VALUES(free_delivery),
           included_family_members=VALUES(included_family_members),
           extra_member_monthly_fee=VALUES(extra_member_monthly_fee),
           tagline=VALUES(tagline), display_order=VALUES(display_order), active=VALUES(active)`,
        [
          code,
          String(d.name || code).slice(0, 60),
          Number(d.monthlyPrice || 0),
          Number(d.discountPercent || 0),
          Number(d.cashbackPercent || 0),
          d.freeDelivery ? 1 : 0,
          Number(d.includedFamilyMembers || 4),
          Number(d.extraMemberMonthlyFee ?? 79),
          d.tagline ? String(d.tagline).slice(0, 160) : null,
          Number(d.displayOrder || 0),
          d.active === false ? 0 : 1,
          toMysqlTimestamp(d.updatedAt),
        ]
      );
      await conn.execute("DELETE FROM membership_plan_perks WHERE plan_code = ?", [code]);
      const perks = Array.isArray(d.perks) ? d.perks : [];
      for (let i = 0; i < perks.length; i++) {
        await conn.execute(
          "INSERT INTO membership_plan_perks (plan_code, perk_text, sort_order) VALUES (?, ?, ?)",
          [code, String(perks[i]).slice(0, 200), i + 1]
        );
      }
    }
    console.log(`Migrated ${plansSnap.size} membership_plans.`);

    // 2. Categories
    const catsSnap = await fsDb.collection("categories").get();
    for (const doc of catsSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO categories
          (category_id, name, name_gu, description, image_url, icon_key, display_order, active, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           name=VALUES(name), name_gu=VALUES(name_gu), description=VALUES(description),
           image_url=VALUES(image_url), icon_key=VALUES(icon_key),
           display_order=VALUES(display_order), active=VALUES(active)`,
        [
          doc.id,
          String(d.name || "Category").slice(0, 80),
          d.nameGu ? String(d.nameGu).slice(0, 100) : null,
          d.description ? String(d.description).slice(0, 300) : null,
          d.imageUrl ? String(d.imageUrl).slice(0, 500) : null,
          d.iconKey ? String(d.iconKey).slice(0, 60) : null,
          Number(d.displayOrder || 0),
          d.active === false ? 0 : 1,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
    }
    console.log(`Migrated ${catsSnap.size} categories.`);

    // 3. Products + Gallery
    const prodsSnap = await fsDb.collection("products").get();
    for (const doc of prodsSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO products
          (product_id, name, name_gu, category_id, category_name, unit, description, price, mrp,
           stock, popularity, rating_avg, rating_count, image_url, featured, best_seller, on_offer,
           offer_badge, active, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           name=VALUES(name), name_gu=VALUES(name_gu), category_id=VALUES(category_id),
           category_name=VALUES(category_name), unit=VALUES(unit), description=VALUES(description),
           price=VALUES(price), mrp=VALUES(mrp), stock=VALUES(stock), popularity=VALUES(popularity),
           rating_avg=VALUES(rating_avg), rating_count=VALUES(rating_count), image_url=VALUES(image_url),
           featured=VALUES(featured), best_seller=VALUES(best_seller), on_offer=VALUES(on_offer),
           offer_badge=VALUES(offer_badge), active=VALUES(active)`,
        [
          doc.id,
          String(d.name || "Product").slice(0, 140),
          d.nameGu ? String(d.nameGu).slice(0, 160) : null,
          String(d.categoryId || "cat_fruits_veg"),
          d.categoryName ? String(d.categoryName).slice(0, 80) : null,
          d.unit ? String(d.unit).slice(0, 40) : null,
          d.description ? String(d.description) : null,
          Number(d.price || 0),
          Number(d.mrp || d.price || 0),
          Number(d.stock || 0),
          Number(d.popularity || 0),
          Number(d.ratingAvg || 0),
          Number(d.ratingCount || 0),
          d.imageUrl ? String(d.imageUrl).slice(0, 500) : null,
          d.featured ? 1 : 0,
          d.bestSeller ? 1 : 0,
          d.onOffer ? 1 : 0,
          d.offerBadge ? String(d.offerBadge).slice(0, 60) : null,
          d.active === false ? 0 : 1,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
      await conn.execute("DELETE FROM product_gallery WHERE product_id = ?", [doc.id]);
      const gallery = Array.isArray(d.galleryUrls) ? d.galleryUrls : [];
      for (let i = 0; i < gallery.length; i++) {
        await conn.execute(
          "INSERT INTO product_gallery (product_id, image_url, sort_order) VALUES (?, ?, ?)",
          [doc.id, String(gallery[i]).slice(0, 500), i + 1]
        );
      }
    }
    console.log(`Migrated ${prodsSnap.size} products.`);

    // 4. Users + Addresses + Wishlist
    const usersSnap = await fsDb.collection("users").get();
    for (const doc of usersSnap.docs) {
      const d = doc.data();
      const uid = String(d.userId || doc.id);
      await conn.execute(
        `INSERT INTO users
          (user_id, full_name, email, phone, photo_url, birthday, membership_tier,
           preferred_language, dark_mode, referral_code, referred_by, fcm_token, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           full_name=VALUES(full_name), email=VALUES(email), phone=VALUES(phone),
           photo_url=VALUES(photo_url), birthday=VALUES(birthday),
           membership_tier=VALUES(membership_tier), preferred_language=VALUES(preferred_language),
           dark_mode=VALUES(dark_mode), fcm_token=VALUES(fcm_token)`,
        [
          uid,
          String(d.fullName || "FreshMart Member").slice(0, 100),
          d.email ? String(d.email).slice(0, 160) : null,
          d.phone ? String(d.phone).slice(0, 30) : null,
          d.photoUrl ? String(d.photoUrl).slice(0, 500) : null,
          d.birthday ? String(d.birthday).slice(0, 20) : null,
          normalizeTier(d.membershipTier),
          d.preferredLanguage === "gu" ? "gu" : "en",
          d.darkMode ? 1 : 0,
          d.referralCode ? String(d.referralCode).slice(0, 32) : null,
          d.referredBy ? String(d.referredBy).slice(0, 128) : null,
          d.fcmToken ? String(d.fcmToken).slice(0, 512) : null,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );

      await conn.execute("DELETE FROM user_addresses WHERE user_id = ?", [uid]);
      const addrs = Array.isArray(d.addresses) ? d.addresses : [];
      for (let i = 0; i < addrs.length; i++) {
        const a = addrs[i] || {};
        await conn.execute(
          `INSERT INTO user_addresses (user_id, label, line1, city, pincode, is_default)
           VALUES (?, ?, ?, ?, ?, ?)`,
          [
            uid,
            String(a.label || "Home").slice(0, 40),
            String(a.line1 || "").slice(0, 255),
            String(a.city || "").slice(0, 80),
            String(a.pincode || "").slice(0, 12),
            i === 0 ? 1 : 0,
          ]
        );
      }

      await conn.execute("DELETE FROM user_wishlist WHERE user_id = ?", [uid]);
      const wish = Array.isArray(d.wishlistIds) ? d.wishlistIds : [];
      for (const pid of wish) {
        await conn.execute(
          "INSERT IGNORE INTO user_wishlist (user_id, product_id) VALUES (?, ?)",
          [uid, String(pid)]
        );
      }
    }
    console.log(`Migrated ${usersSnap.size} users.`);

    // 5. Subscriptions
    const subsSnap = await fsDb.collection("subscriptions").get();
    for (const doc of subsSnap.docs) {
      const d = doc.data();
      const uid = String(d.userId || doc.id);
      await conn.execute(
        `INSERT INTO subscriptions
          (user_id, membership_id, plan_code, plan_name, duration_months, extra_family_count,
           priority_delivery, birthday_bonus, extra_cashback, discount_percent, cashback_percent,
           free_delivery, total_paid, status, qr_payload, start_date, expiry_date, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           membership_id=VALUES(membership_id), plan_code=VALUES(plan_code), plan_name=VALUES(plan_name),
           duration_months=VALUES(duration_months), extra_family_count=VALUES(extra_family_count),
           discount_percent=VALUES(discount_percent), cashback_percent=VALUES(cashback_percent),
           free_delivery=VALUES(free_delivery), total_paid=VALUES(total_paid), status=VALUES(status),
           qr_payload=VALUES(qr_payload), start_date=VALUES(start_date), expiry_date=VALUES(expiry_date)`,
        [
          uid,
          String(d.membershipId || `FM-${uid.slice(0, 6).toUpperCase()}`),
          normalizeTier(d.planCode),
          String(d.planName || "Basic").slice(0, 60),
          Number(d.durationMonths || 1),
          Number(d.extraFamilyCount || 0),
          d.priorityDelivery ? 1 : 0,
          d.birthdayBonus ? 1 : 0,
          d.extraCashback ? 1 : 0,
          Number(d.discountPercent || 0),
          Number(d.cashbackPercent || 0),
          d.freeDelivery ? 1 : 0,
          Number(d.totalPaid || 0),
          ["ACTIVE", "EXPIRED", "CANCELLED"].includes(d.status) ? d.status : "ACTIVE",
          d.qrPayload ? String(d.qrPayload).slice(0, 240) : null,
          toMysqlTimestamp(d.startDate),
          toMysqlTimestamp(d.expiryDate),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
    }
    console.log(`Migrated ${subsSnap.size} subscriptions.`);

    // 6. Family Members
    const famSnap = await fsDb.collection("familyMembers").get();
    for (const doc of famSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO family_members
          (member_id, user_id, full_name, relation, phone, email, slot_type, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           full_name=VALUES(full_name), relation=VALUES(relation), phone=VALUES(phone),
           email=VALUES(email), slot_type=VALUES(slot_type)`,
        [
          doc.id,
          String(d.userId),
          String(d.fullName || "").slice(0, 100),
          String(d.relation || "Family").slice(0, 40),
          d.phone ? String(d.phone).slice(0, 30) : null,
          d.email ? String(d.email).slice(0, 160) : null,
          d.slotType === "EXTRA_PAID" ? "EXTRA_PAID" : "INCLUDED",
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
    }
    console.log(`Migrated ${famSnap.size} family_members.`);

    // 7. Carts + Cart Items
    const cartsSnap = await fsDb.collection("carts").get();
    for (const doc of cartsSnap.docs) {
      const d = doc.data();
      const uid = String(d.userId || doc.id);
      await conn.execute(
        `INSERT INTO carts
          (user_id, coupon_code, fulfillment_type, subtotal, membership_discount, coupon_discount,
           delivery_fee, gst_amount, grand_total, item_count, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           coupon_code=VALUES(coupon_code), fulfillment_type=VALUES(fulfillment_type),
           subtotal=VALUES(subtotal), membership_discount=VALUES(membership_discount),
           coupon_discount=VALUES(coupon_discount), delivery_fee=VALUES(delivery_fee),
           gst_amount=VALUES(gst_amount), grand_total=VALUES(grand_total), item_count=VALUES(item_count)`,
        [
          uid,
          d.couponCode ? String(d.couponCode).slice(0, 40) : null,
          d.fulfillmentType === "PICKUP" ? "PICKUP" : "DELIVERY",
          Number(d.subtotal || 0),
          Number(d.membershipDiscount || 0),
          Number(d.couponDiscount || 0),
          Number(d.deliveryFee || 0),
          Number(d.gstAmount || 0),
          Number(d.grandTotal || 0),
          Number(d.itemCount || 0),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
      await conn.execute("DELETE FROM cart_items WHERE user_id = ?", [uid]);
      const items = Array.isArray(d.items) ? d.items : [];
      for (const item of items) {
        if (!item || !item.productId) continue;
        await conn.execute(
          `INSERT INTO cart_items (user_id, product_id, product_name, unit, unit_price, qty)
           VALUES (?, ?, ?, ?, ?, ?)
           ON DUPLICATE KEY UPDATE qty=VALUES(qty), unit_price=VALUES(unit_price)`,
          [
            uid,
            String(item.productId),
            String(item.name || "Item").slice(0, 140),
            item.unit ? String(item.unit).slice(0, 40) : null,
            Number(item.price || 0),
            Math.max(1, Number(item.qty || 1)),
          ]
        );
      }
    }
    console.log(`Migrated ${cartsSnap.size} carts.`);

    // 8. Coupons + Eligible Tiers
    const couponsSnap = await fsDb.collection("coupons").get();
    for (const doc of couponsSnap.docs) {
      const d = doc.data();
      const code = String(d.code || doc.id).trim().toUpperCase();
      await conn.execute(
        `INSERT INTO coupons
          (code, title, description, discount_type, discount_value, max_discount,
           min_order_amount, eligible_category_id, active, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           title=VALUES(title), description=VALUES(description), discount_type=VALUES(discount_type),
           discount_value=VALUES(discount_value), max_discount=VALUES(max_discount),
           min_order_amount=VALUES(min_order_amount), eligible_category_id=VALUES(eligible_category_id),
           active=VALUES(active)`,
        [
          code,
          d.title ? String(d.title).slice(0, 80) : null,
          d.description ? String(d.description).slice(0, 300) : null,
          d.discountType === "PERCENT" ? "PERCENT" : "FLAT",
          Number(d.discountValue || 0),
          Number(d.maxDiscount || 0),
          Number(d.minOrderAmount || 0),
          d.eligibleCategoryId ? String(d.eligibleCategoryId) : null,
          d.active === false ? 0 : 1,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
      await conn.execute("DELETE FROM coupon_eligible_tiers WHERE coupon_code = ?", [code]);
      const tiers = Array.isArray(d.eligibleTiers) ? d.eligibleTiers : [];
      for (const tier of tiers) {
        await conn.execute(
          "INSERT IGNORE INTO coupon_eligible_tiers (coupon_code, plan_code) VALUES (?, ?)",
          [code, normalizeTier(tier)]
        );
      }
    }
    console.log(`Migrated ${couponsSnap.size} coupons.`);

    // 9. Orders + Order Items
    const ordersSnap = await fsDb.collection("orders").get();
    for (const doc of ordersSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO orders
          (order_id, user_id, invoice_number, fulfillment_type, delivery_slot, shipping_address,
           coupon_code, subtotal, membership_discount, coupon_discount, delivery_fee, gst_amount,
           total_amount, payment_method, payment_status, status, razorpay_order_id,
           razorpay_payment_id, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           payment_status=VALUES(payment_status), status=VALUES(status), updated_at=VALUES(updated_at)`,
        [
          doc.id,
          String(d.userId),
          String(d.invoiceNumber || `FM-${doc.id.slice(0, 8)}`),
          d.fulfillmentType === "PICKUP" ? "PICKUP" : "DELIVERY",
          d.deliverySlot ? String(d.deliverySlot).slice(0, 80) : null,
          d.shippingAddress ? String(d.shippingAddress).slice(0, 400) : null,
          d.couponCode ? String(d.couponCode).slice(0, 40) : null,
          Number(d.subtotal || 0),
          Number(d.membershipDiscount || 0),
          Number(d.couponDiscount || 0),
          Number(d.deliveryFee || 0),
          Number(d.gstAmount || 0),
          Number(d.totalAmount || 0),
          d.paymentMethod === "RAZORPAY" ? "RAZORPAY" : "COD",
          ["PENDING", "PAID", "FAILED"].includes(d.paymentStatus) ? d.paymentStatus : "PENDING",
          ["PLACED", "CONFIRMED", "PACKED", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED"].includes(d.status)
            ? d.status
            : "PLACED",
          d.razorpayOrderId ? String(d.razorpayOrderId).slice(0, 100) : null,
          d.razorpayPaymentId ? String(d.razorpayPaymentId).slice(0, 100) : null,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
      await conn.execute("DELETE FROM order_items WHERE order_id = ?", [doc.id]);
      const items = Array.isArray(d.items) ? d.items : [];
      for (const item of items) {
        if (!item) continue;
        await conn.execute(
          `INSERT INTO order_items (order_id, product_id, product_name, unit, unit_price, qty)
           VALUES (?, ?, ?, ?, ?, ?)`,
          [
            doc.id,
            item.productId ? String(item.productId) : null,
            String(item.name || "Item").slice(0, 140),
            item.unit ? String(item.unit).slice(0, 40) : null,
            Number(item.price || 0),
            Math.max(1, Number(item.qty || 1)),
          ]
        );
      }
    }
    console.log(`Migrated ${ordersSnap.size} orders.`);

    // 10. Payments, Loyalty, Reviews, Notifications, AdminAccounts
    const paysSnap = await fsDb.collection("payments").get();
    for (const doc of paysSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO payments
          (payment_id, user_id, purpose, reference_id, razorpay_order_id, razorpay_payment_id,
           amount, currency, status, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE status=VALUES(status)`,
        [
          doc.id,
          String(d.userId),
          d.purpose === "MEMBERSHIP" ? "MEMBERSHIP" : "SHOP_ORDER",
          String(d.referenceId || ""),
          d.razorpayOrderId ? String(d.razorpayOrderId).slice(0, 120) : null,
          d.razorpayPaymentId ? String(d.razorpayPaymentId).slice(0, 120) : null,
          Number(d.amount || 0),
          "INR",
          ["PENDING", "RECORDED", "VERIFIED", "FAILED", "REFUNDED"].includes(d.status) ? d.status : "PENDING",
          toMysqlTimestamp(d.createdAt),
        ]
      );
    }

    const loySnap = await fsDb.collection("loyalty").get();
    for (const doc of loySnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO loyalty_accounts
          (user_id, points, lifetime_points, cashback_balance, referral_count, birthday_reward_year, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE
           points=VALUES(points), lifetime_points=VALUES(lifetime_points),
           cashback_balance=VALUES(cashback_balance), referral_count=VALUES(referral_count),
           birthday_reward_year=VALUES(birthday_reward_year)`,
        [
          String(d.userId || doc.id),
          Number(d.points || 0),
          Number(d.lifetimePoints || 0),
          Number(d.cashbackBalance || 0),
          Number(d.referralCount || 0),
          Number(d.birthdayRewardYear || 0),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
    }

    const revSnap = await fsDb.collection("reviews").get();
    for (const doc of revSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO reviews
          (review_id, product_id, user_id, author_name, rating, comment, testimonial, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE rating=VALUES(rating), comment=VALUES(comment)`,
        [
          doc.id,
          String(d.productId || "STORE_TESTIMONIAL"),
          String(d.userId || "seed_demo_user"),
          String(d.authorName || "FreshMart Member").slice(0, 100),
          Number(d.rating || 5),
          String(d.comment || ""),
          d.testimonial ? 1 : 0,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
    }

    const notifSnap = await fsDb.collection("notifications").get();
    for (const doc of notifSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO notifications
          (notification_id, user_id, title, message, type, is_read, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))
         ON DUPLICATE KEY UPDATE is_read=VALUES(is_read)`,
        [
          doc.id,
          String(d.userId),
          String(d.title || "FreshMart").slice(0, 140),
          String(d.message || "").slice(0, 600),
          ["ORDER", "MEMBERSHIP", "REWARD", "OFFER", "SYSTEM", "LOYALTY"].includes(d.type) ? d.type : "SYSTEM",
          d.read ? 1 : 0,
          toMysqlTimestamp(d.createdAt),
          toMysqlTimestamp(d.updatedAt),
        ]
      );
    }

    const adminSnap = await fsDb.collection("adminAccounts").get();
    for (const doc of adminSnap.docs) {
      const d = doc.data();
      await conn.execute(
        `INSERT INTO admin_accounts (user_id, email, role, active)
         VALUES (?, ?, ?, ?)
         ON DUPLICATE KEY UPDATE role=VALUES(role), active=VALUES(active)`,
        [doc.id, String(d.email || ""), String(d.role || "SUPER_ADMIN"), d.active === false ? 0 : 1]
      );
    }

    await conn.commit();
    console.log("Migration completed successfully! All Firestore records are now synced into MySQL.");
  } catch (err) {
    await conn.rollback();
    console.error("Migration rolled back due to error:", err);
    process.exitCode = 1;
  } finally {
    await conn.end();
  }
}

migrate().catch((err) => {
  console.error(err);
  process.exit(1);
});
