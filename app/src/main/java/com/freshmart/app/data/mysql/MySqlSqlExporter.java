package com.freshmart.app.data.mysql;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.freshmart.app.data.repository.DataCallback;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;

/**
 * Exports all currently accessible live Cloud Firestore records & normalized table definitions
 * into a ready-to-import MySQL 8.0 `.sql` dump file (`freshmart_mysql_dump.sql`) saved inside
 * app cache and exposed via FileProvider for sharing to phpMyAdmin / MySQL Workbench.
 */
public final class MySqlSqlExporter {

    public static final class ExportResult {
        public final Uri fileUri;
        public final int totalRows;
        public final String fileName;

        public ExportResult(@NonNull Uri fileUri, int totalRows, @NonNull String fileName) {
            this.fileUri = fileUri;
            this.totalRows = totalRows;
            this.fileName = fileName;
        }
    }

    private static final Set<String> VALID_TIERS = Set.of("BASIC", "BRONZE", "SILVER", "GOLD", "PLATINUM");

    private MySqlSqlExporter() {}

    public static void exportLiveDatabaseToSql(
            @NonNull Context context,
            @NonNull FirebaseFirestore db,
            @NonNull FirebaseAuth auth,
            @NonNull ExecutorService executor,
            boolean isAdmin,
            @NonNull DataCallback<ExportResult> callback
    ) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError("Please sign in first to export database records.");
            return;
        }
        String uid = user.getUid();

        Task<QuerySnapshot> plansTask = db.collection("membershipPlans").get();
        Task<QuerySnapshot> catsTask = db.collection("categories").get();
        Task<QuerySnapshot> prodsTask = db.collection("products").get();
        Task<QuerySnapshot> couponsTask = db.collection("coupons").get();
        Task<QuerySnapshot> reviewsTask = db.collection("reviews").get();

        Task<?> usersTask = isAdmin
                ? db.collection("users").get()
                : db.collection("users").document(uid).get();
        Task<?> subsTask = isAdmin
                ? db.collection("subscriptions").get()
                : db.collection("subscriptions").document(uid).get();
        Task<?> cartsTask = isAdmin
                ? db.collection("carts").get()
                : db.collection("carts").document(uid).get();
        Task<?> loyaltyTask = isAdmin
                ? db.collection("loyalty").get()
                : db.collection("loyalty").document(uid).get();

        Task<QuerySnapshot> familyTask = isAdmin
                ? db.collection("familyMembers").get()
                : db.collection("familyMembers").whereEqualTo("userId", uid).get();
        Task<QuerySnapshot> ordersTask = isAdmin
                ? db.collection("orders").get()
                : db.collection("orders").whereEqualTo("userId", uid).get();
        Task<QuerySnapshot> paymentsTask = isAdmin
                ? db.collection("payments").get()
                : db.collection("payments").whereEqualTo("userId", uid).get();
        Task<QuerySnapshot> notifsTask = isAdmin
                ? db.collection("notifications").get()
                : db.collection("notifications").whereEqualTo("userId", uid).get();

        Tasks.whenAllComplete(
                plansTask, catsTask, prodsTask, couponsTask, reviewsTask,
                usersTask, subsTask, cartsTask, loyaltyTask,
                familyTask, ordersTask, paymentsTask, notifsTask
        ).addOnSuccessListener(executor, unused -> {
            try {
                SimpleDateFormat mysqlDt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
                mysqlDt.setTimeZone(TimeZone.getTimeZone("UTC"));

                StringBuilder sql = new StringBuilder(32768);
                int rowCount = 0;

                sql.append("-- FreshMart Live MySQL 8.0 Dump (Schema + Live Records)\n");
                sql.append("-- Generated UTC: ").append(mysqlDt.format(new Date())).append("\n");
                sql.append("-- Import via phpMyAdmin, MySQL Workbench, or: mysql -u root -p < freshmart_mysql_dump.sql\n\n");
                sql.append("CREATE DATABASE IF NOT EXISTS freshmart_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;\n");
                sql.append("USE freshmart_db;\n");
                sql.append("SET NAMES utf8mb4;\n");
                sql.append("SET FOREIGN_KEY_CHECKS = 0;\n\n");

                appendCoreDdl(sql);

                // 1. membership_plans + perks
                sql.append("-- 1. Membership Plans\n");
                for (DocumentSnapshot doc : extractDocs(plansTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    String code = normalizeTier(str(d.get("code"), doc.getId()));
                    sql.append("INSERT INTO membership_plans ")
                            .append("(code, name, monthly_price, discount_percent, cashback_percent, free_delivery, ")
                            .append("included_family_members, extra_member_monthly_fee, tagline, display_order, active) VALUES (")
                            .append(q(code)).append(", ")
                            .append(q(str(d.get("name"), code))).append(", ")
                            .append(num(d.get("monthlyPrice"), 0)).append(", ")
                            .append(num(d.get("discountPercent"), 0)).append(", ")
                            .append(num(d.get("cashbackPercent"), 0)).append(", ")
                            .append(bool(d.get("freeDelivery"), false)).append(", ")
                            .append(integer(d.get("includedFamilyMembers"), 4)).append(", ")
                            .append(num(d.get("extraMemberMonthlyFee"), 79)).append(", ")
                            .append(qNull(d.get("tagline"))).append(", ")
                            .append(integer(d.get("displayOrder"), 0)).append(", ")
                            .append(bool(d.get("active"), true))
                            .append(") ON DUPLICATE KEY UPDATE name=VALUES(name), monthly_price=VALUES(monthly_price);\n");
                    rowCount++;

                    if (d.get("perks") instanceof List<?> perks) {
                        int idx = 1;
                        for (Object p : perks) {
                            sql.append("INSERT INTO membership_plan_perks (plan_code, perk_text, sort_order) VALUES (")
                                    .append(q(code)).append(", ").append(q(String.valueOf(p))).append(", ").append(idx++).append(");\n");
                            rowCount++;
                        }
                    }
                }

                // 2. categories
                sql.append("\n-- 2. Categories\n");
                for (DocumentSnapshot doc : extractDocs(catsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO categories ")
                            .append("(category_id, name, name_gu, description, image_url, icon_key, display_order, active) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("name"), "Category"))).append(", ")
                            .append(qNull(d.get("nameGu"))).append(", ")
                            .append(qNull(d.get("description"))).append(", ")
                            .append(qNull(d.get("imageUrl"))).append(", ")
                            .append(qNull(d.get("iconKey"))).append(", ")
                            .append(integer(d.get("displayOrder"), 0)).append(", ")
                            .append(bool(d.get("active"), true))
                            .append(") ON DUPLICATE KEY UPDATE name=VALUES(name), name_gu=VALUES(name_gu);\n");
                    rowCount++;
                }

                // 3. products
                sql.append("\n-- 3. Products\n");
                for (DocumentSnapshot doc : extractDocs(prodsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO products ")
                            .append("(product_id, name, name_gu, category_id, category_name, unit, description, price, mrp, ")
                            .append("stock, popularity, rating_avg, rating_count, image_url, featured, best_seller, on_offer, offer_badge, active) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("name"), "Product"))).append(", ")
                            .append(qNull(d.get("nameGu"))).append(", ")
                            .append(q(str(d.get("categoryId"), "cat_fruits_veg"))).append(", ")
                            .append(qNull(d.get("categoryName"))).append(", ")
                            .append(qNull(d.get("unit"))).append(", ")
                            .append(qNull(d.get("description"))).append(", ")
                            .append(num(d.get("price"), 0)).append(", ")
                            .append(num(d.get("mrp"), numVal(d.get("price"), 0))).append(", ")
                            .append(integer(d.get("stock"), 0)).append(", ")
                            .append(integer(d.get("popularity"), 0)).append(", ")
                            .append(num(d.get("ratingAvg"), 0)).append(", ")
                            .append(integer(d.get("ratingCount"), 0)).append(", ")
                            .append(qNull(d.get("imageUrl"))).append(", ")
                            .append(bool(d.get("featured"), false)).append(", ")
                            .append(bool(d.get("bestSeller"), false)).append(", ")
                            .append(bool(d.get("onOffer"), false)).append(", ")
                            .append(qNull(d.get("offerBadge"))).append(", ")
                            .append(bool(d.get("active"), true))
                            .append(") ON DUPLICATE KEY UPDATE price=VALUES(price), stock=VALUES(stock);\n");
                    rowCount++;
                }

                // 4. users + addresses + wishlist
                sql.append("\n-- 4. Users, Addresses & Wishlist\n");
                for (DocumentSnapshot doc : extractDocs(usersTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    String userId = str(d.get("userId"), doc.getId());
                    sql.append("INSERT INTO users ")
                            .append("(user_id, full_name, email, phone, photo_url, birthday, membership_tier, ")
                            .append("preferred_language, dark_mode, referral_code, referred_by) VALUES (")
                            .append(q(userId)).append(", ")
                            .append(q(str(d.get("fullName"), "FreshMart Member"))).append(", ")
                            .append(qNull(d.get("email"))).append(", ")
                            .append(qNull(d.get("phone"))).append(", ")
                            .append(qNull(d.get("photoUrl"))).append(", ")
                            .append(qNull(d.get("birthday"))).append(", ")
                            .append(q(normalizeTier(str(d.get("membershipTier"), "BASIC")))).append(", ")
                            .append(q("gu".equals(d.get("preferredLanguage")) ? "gu" : "en")).append(", ")
                            .append(bool(d.get("darkMode"), false)).append(", ")
                            .append(qNull(d.get("referralCode"))).append(", ")
                            .append(qNull(d.get("referredBy")))
                            .append(") ON DUPLICATE KEY UPDATE full_name=VALUES(full_name), membership_tier=VALUES(membership_tier);\n");
                    rowCount++;

                    if (d.get("addresses") instanceof List<?> addrs) {
                        int i = 0;
                        for (Object obj : addrs) {
                            if (!(obj instanceof Map<?, ?> a)) continue;
                            sql.append("INSERT INTO user_addresses (user_id, label, line1, city, pincode, is_default) VALUES (")
                                    .append(q(userId)).append(", ")
                                    .append(q(str(a.get("label"), "Home"))).append(", ")
                                    .append(q(str(a.get("line1"), ""))).append(", ")
                                    .append(q(str(a.get("city"), ""))).append(", ")
                                    .append(q(str(a.get("pincode"), ""))).append(", ")
                                    .append(i == 0 ? 1 : 0).append(");\n");
                            i++;
                            rowCount++;
                        }
                    }

                    if (d.get("wishlistIds") instanceof List<?> wish) {
                        for (Object pid : wish) {
                            sql.append("INSERT IGNORE INTO user_wishlist (user_id, product_id) VALUES (")
                                    .append(q(userId)).append(", ").append(q(String.valueOf(pid))).append(");\n");
                            rowCount++;
                        }
                    }
                }

                // 5. subscriptions
                sql.append("\n-- 5. Subscriptions\n");
                for (DocumentSnapshot doc : extractDocs(subsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    String userId = str(d.get("userId"), doc.getId());
                    sql.append("INSERT INTO subscriptions ")
                            .append("(user_id, membership_id, plan_code, plan_name, duration_months, extra_family_count, ")
                            .append("priority_delivery, birthday_bonus, extra_cashback, discount_percent, cashback_percent, ")
                            .append("free_delivery, total_paid, status, qr_payload, start_date, expiry_date) VALUES (")
                            .append(q(userId)).append(", ")
                            .append(q(str(d.get("membershipId"), "FM-" + userId))).append(", ")
                            .append(q(normalizeTier(str(d.get("planCode"), "BASIC")))).append(", ")
                            .append(q(str(d.get("planName"), "Basic"))).append(", ")
                            .append(integer(d.get("durationMonths"), 1)).append(", ")
                            .append(integer(d.get("extraFamilyCount"), 0)).append(", ")
                            .append(bool(d.get("priorityDelivery"), false)).append(", ")
                            .append(bool(d.get("birthdayBonus"), false)).append(", ")
                            .append(bool(d.get("extraCashback"), false)).append(", ")
                            .append(num(d.get("discountPercent"), 0)).append(", ")
                            .append(num(d.get("cashbackPercent"), 0)).append(", ")
                            .append(bool(d.get("freeDelivery"), false)).append(", ")
                            .append(num(d.get("totalPaid"), 0)).append(", ")
                            .append(q(str(d.get("status"), "ACTIVE"))).append(", ")
                            .append(qNull(d.get("qrPayload"))).append(", ")
                            .append(ts(d.get("startDate"), mysqlDt)).append(", ")
                            .append(ts(d.get("expiryDate"), mysqlDt))
                            .append(") ON DUPLICATE KEY UPDATE plan_code=VALUES(plan_code), status=VALUES(status);\n");
                    rowCount++;
                }

                // 6. family_members
                sql.append("\n-- 6. Family Members\n");
                for (DocumentSnapshot doc : extractDocs(familyTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO family_members (member_id, user_id, full_name, relation, phone, email, slot_type) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("userId"), uid))).append(", ")
                            .append(q(str(d.get("fullName"), ""))).append(", ")
                            .append(q(str(d.get("relation"), "Family"))).append(", ")
                            .append(qNull(d.get("phone"))).append(", ")
                            .append(qNull(d.get("email"))).append(", ")
                            .append(q("EXTRA_PAID".equals(d.get("slotType")) ? "EXTRA_PAID" : "INCLUDED"))
                            .append(") ON DUPLICATE KEY UPDATE full_name=VALUES(full_name);\n");
                    rowCount++;
                }

                // 7. carts + cart_items
                sql.append("\n-- 7. Carts & Cart Items\n");
                for (DocumentSnapshot doc : extractDocs(cartsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    String userId = str(d.get("userId"), doc.getId());
                    sql.append("INSERT INTO carts ")
                            .append("(user_id, coupon_code, fulfillment_type, subtotal, membership_discount, coupon_discount, ")
                            .append("delivery_fee, gst_amount, grand_total, item_count) VALUES (")
                            .append(q(userId)).append(", ")
                            .append(qNull(d.get("couponCode"))).append(", ")
                            .append(q("PICKUP".equals(d.get("fulfillmentType")) ? "PICKUP" : "DELIVERY")).append(", ")
                            .append(num(d.get("subtotal"), 0)).append(", ")
                            .append(num(d.get("membershipDiscount"), 0)).append(", ")
                            .append(num(d.get("couponDiscount"), 0)).append(", ")
                            .append(num(d.get("deliveryFee"), 0)).append(", ")
                            .append(num(d.get("gstAmount"), 0)).append(", ")
                            .append(num(d.get("grandTotal"), 0)).append(", ")
                            .append(integer(d.get("itemCount"), 0))
                            .append(") ON DUPLICATE KEY UPDATE grand_total=VALUES(grand_total), item_count=VALUES(item_count);\n");
                    rowCount++;

                    if (d.get("items") instanceof List<?> items) {
                        for (Object obj : items) {
                            if (!(obj instanceof Map<?, ?> item) || item.get("productId") == null) continue;
                            sql.append("INSERT INTO cart_items (user_id, product_id, product_name, unit, unit_price, qty) VALUES (")
                                    .append(q(userId)).append(", ")
                                    .append(q(String.valueOf(item.get("productId")))).append(", ")
                                    .append(q(str(item.get("name"), "Item"))).append(", ")
                                    .append(qNull(item.get("unit"))).append(", ")
                                    .append(num(item.get("price"), 0)).append(", ")
                                    .append(Math.max(1, integer(item.get("qty"), 1)))
                                    .append(") ON DUPLICATE KEY UPDATE qty=VALUES(qty);\n");
                            rowCount++;
                        }
                    }
                }

                // 8. coupons + eligible_tiers
                sql.append("\n-- 8. Coupons\n");
                for (DocumentSnapshot doc : extractDocs(couponsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    String code = str(d.get("code"), doc.getId()).toUpperCase(Locale.ROOT);
                    sql.append("INSERT INTO coupons ")
                            .append("(code, title, description, discount_type, discount_value, max_discount, min_order_amount, eligible_category_id, active) VALUES (")
                            .append(q(code)).append(", ")
                            .append(qNull(d.get("title"))).append(", ")
                            .append(qNull(d.get("description"))).append(", ")
                            .append(q("PERCENT".equals(d.get("discountType")) ? "PERCENT" : "FLAT")).append(", ")
                            .append(num(d.get("discountValue"), 0)).append(", ")
                            .append(num(d.get("maxDiscount"), 0)).append(", ")
                            .append(num(d.get("minOrderAmount"), 0)).append(", ")
                            .append(qNull(d.get("eligibleCategoryId"))).append(", ")
                            .append(bool(d.get("active"), true))
                            .append(") ON DUPLICATE KEY UPDATE discount_value=VALUES(discount_value), active=VALUES(active);\n");
                    rowCount++;

                    if (d.get("eligibleTiers") instanceof List<?> tiers) {
                        for (Object t : tiers) {
                            sql.append("INSERT IGNORE INTO coupon_eligible_tiers (coupon_code, plan_code) VALUES (")
                                    .append(q(code)).append(", ").append(q(normalizeTier(String.valueOf(t)))).append(");\n");
                            rowCount++;
                        }
                    }
                }

                // 9. orders + order_items
                sql.append("\n-- 9. Orders & Order Items\n");
                for (DocumentSnapshot doc : extractDocs(ordersTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO orders ")
                            .append("(order_id, user_id, invoice_number, fulfillment_type, delivery_slot, shipping_address, coupon_code, ")
                            .append("subtotal, membership_discount, coupon_discount, delivery_fee, gst_amount, total_amount, ")
                            .append("payment_method, payment_status, status, razorpay_order_id, razorpay_payment_id, created_at) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("userId"), uid))).append(", ")
                            .append(q(str(d.get("invoiceNumber"), "FM-" + doc.getId()))).append(", ")
                            .append(q("PICKUP".equals(d.get("fulfillmentType")) ? "PICKUP" : "DELIVERY")).append(", ")
                            .append(qNull(d.get("deliverySlot"))).append(", ")
                            .append(qNull(d.get("shippingAddress"))).append(", ")
                            .append(qNull(d.get("couponCode"))).append(", ")
                            .append(num(d.get("subtotal"), 0)).append(", ")
                            .append(num(d.get("membershipDiscount"), 0)).append(", ")
                            .append(num(d.get("couponDiscount"), 0)).append(", ")
                            .append(num(d.get("deliveryFee"), 0)).append(", ")
                            .append(num(d.get("gstAmount"), 0)).append(", ")
                            .append(num(d.get("totalAmount"), 0)).append(", ")
                            .append(q("RAZORPAY".equals(d.get("paymentMethod")) ? "RAZORPAY" : "COD")).append(", ")
                            .append(q(str(d.get("paymentStatus"), "PENDING"))).append(", ")
                            .append(q(str(d.get("status"), "PLACED"))).append(", ")
                            .append(qNull(d.get("razorpayOrderId"))).append(", ")
                            .append(qNull(d.get("razorpayPaymentId"))).append(", ")
                            .append(tsOrNow(d.get("createdAt"), mysqlDt))
                            .append(") ON DUPLICATE KEY UPDATE status=VALUES(status), payment_status=VALUES(payment_status);\n");
                    rowCount++;

                    if (d.get("items") instanceof List<?> items) {
                        for (Object obj : items) {
                            if (!(obj instanceof Map<?, ?> item)) continue;
                            sql.append("INSERT INTO order_items (order_id, product_id, product_name, unit, unit_price, qty) VALUES (")
                                    .append(q(doc.getId())).append(", ")
                                    .append(qNull(item.get("productId"))).append(", ")
                                    .append(q(str(item.get("name"), "Item"))).append(", ")
                                    .append(qNull(item.get("unit"))).append(", ")
                                    .append(num(item.get("price"), 0)).append(", ")
                                    .append(Math.max(1, integer(item.get("qty"), 1))).append(");\n");
                            rowCount++;
                        }
                    }
                }

                // 10. payments, loyalty, reviews, notifications
                sql.append("\n-- 10. Payments, Loyalty, Reviews & Notifications\n");
                for (DocumentSnapshot doc : extractDocs(paymentsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO payments (payment_id, user_id, purpose, reference_id, razorpay_order_id, razorpay_payment_id, amount, currency, status, created_at) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("userId"), uid))).append(", ")
                            .append(q("MEMBERSHIP".equals(d.get("purpose")) ? "MEMBERSHIP" : "SHOP_ORDER")).append(", ")
                            .append(q(str(d.get("referenceId"), ""))).append(", ")
                            .append(qNull(d.get("razorpayOrderId"))).append(", ")
                            .append(qNull(d.get("razorpayPaymentId"))).append(", ")
                            .append(num(d.get("amount"), 0)).append(", 'INR', ")
                            .append(q(str(d.get("status"), "PENDING"))).append(", ")
                            .append(tsOrNow(d.get("createdAt"), mysqlDt))
                            .append(") ON DUPLICATE KEY UPDATE status=VALUES(status);\n");
                    rowCount++;
                }

                for (DocumentSnapshot doc : extractDocs(loyaltyTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    String userId = str(d.get("userId"), doc.getId());
                    sql.append("INSERT INTO loyalty_accounts (user_id, points, lifetime_points, cashback_balance, referral_count, birthday_reward_year) VALUES (")
                            .append(q(userId)).append(", ")
                            .append(integer(d.get("points"), 0)).append(", ")
                            .append(integer(d.get("lifetimePoints"), 0)).append(", ")
                            .append(num(d.get("cashbackBalance"), 0)).append(", ")
                            .append(integer(d.get("referralCount"), 0)).append(", ")
                            .append(integer(d.get("birthdayRewardYear"), 0))
                            .append(") ON DUPLICATE KEY UPDATE points=VALUES(points), cashback_balance=VALUES(cashback_balance);\n");
                    rowCount++;
                }

                for (DocumentSnapshot doc : extractDocs(reviewsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO reviews (review_id, product_id, user_id, author_name, rating, comment, testimonial) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("productId"), "STORE_TESTIMONIAL"))).append(", ")
                            .append(q(str(d.get("userId"), uid))).append(", ")
                            .append(q(str(d.get("authorName"), "Member"))).append(", ")
                            .append(num(d.get("rating"), 5)).append(", ")
                            .append(q(str(d.get("comment"), ""))).append(", ")
                            .append(bool(d.get("testimonial"), false))
                            .append(") ON DUPLICATE KEY UPDATE rating=VALUES(rating), comment=VALUES(comment);\n");
                    rowCount++;
                }

                for (DocumentSnapshot doc : extractDocs(notifsTask)) {
                    Map<String, Object> d = doc.getData();
                    if (d == null) continue;
                    sql.append("INSERT INTO notifications (notification_id, user_id, title, message, type, is_read) VALUES (")
                            .append(q(doc.getId())).append(", ")
                            .append(q(str(d.get("userId"), uid))).append(", ")
                            .append(q(str(d.get("title"), "FreshMart"))).append(", ")
                            .append(q(str(d.get("message"), ""))).append(", ")
                            .append(q(str(d.get("type"), "SYSTEM"))).append(", ")
                            .append(bool(d.get("read"), false))
                            .append(") ON DUPLICATE KEY UPDATE is_read=VALUES(is_read);\n");
                    rowCount++;
                }

                sql.append("\nSET FOREIGN_KEY_CHECKS = 1;\n");

                File exportDir = new File(context.getCacheDir(), "exports");
                if (!exportDir.exists()) exportDir.mkdirs();
                String fileName = "freshmart_mysql_dump.sql";
                File outFile = new File(exportDir, fileName);
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(outFile), StandardCharsets.UTF_8)) {
                    writer.write(sql.toString());
                }

                Uri uri = FileProvider.getUriForFile(
                        context,
                        context.getPackageName() + ".fileprovider",
                        outFile
                );
                callback.onSuccess(new ExportResult(uri, rowCount, fileName));
            } catch (Exception e) {
                callback.onError(e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Failed to generate MySQL dump.");
            }
        });
    }

    private static List<DocumentSnapshot> extractDocs(@NonNull Task<?> task) {
        List<DocumentSnapshot> docs = new ArrayList<>();
        if (!task.isSuccessful() || task.getResult() == null) return docs;
        Object res = task.getResult();
        if (res instanceof QuerySnapshot qs) {
            docs.addAll(qs.getDocuments());
        } else if (res instanceof DocumentSnapshot ds && ds.exists()) {
            docs.add(ds);
        }
        return docs;
    }

    private static String normalizeTier(@NonNull String raw) {
        String up = raw.trim().toUpperCase(Locale.ROOT);
        return VALID_TIERS.contains(up) ? up : "BASIC";
    }

    private static String str(@Nullable Object val, @NonNull String fallback) {
        if (val == null) return fallback;
        String s = String.valueOf(val);
        return s.isBlank() ? fallback : s;
    }

    private static double numVal(@Nullable Object val, double fallback) {
        return val instanceof Number n ? n.doubleValue() : fallback;
    }

    private static String num(@Nullable Object val, double fallback) {
        return String.format(Locale.US, "%.2f", numVal(val, fallback));
    }

    private static int integer(@Nullable Object val, int fallback) {
        return val instanceof Number n ? n.intValue() : fallback;
    }

    private static int bool(@Nullable Object val, boolean fallback) {
        if (val instanceof Boolean b) return b ? 1 : 0;
        return fallback ? 1 : 0;
    }

    private static String ts(@Nullable Object val, @NonNull SimpleDateFormat fmt) {
        if (val instanceof Timestamp t) {
            return q(fmt.format(t.toDate()));
        }
        return "NULL";
    }

    private static String tsOrNow(@Nullable Object val, @NonNull SimpleDateFormat fmt) {
        if (val instanceof Timestamp t) {
            return q(fmt.format(t.toDate()));
        }
        return "NOW()";
    }

    private static String qNull(@Nullable Object val) {
        if (val == null) return "NULL";
        String s = String.valueOf(val);
        return s.isBlank() ? "NULL" : q(s);
    }

    private static String q(@NonNull String raw) {
        String escaped = raw
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\0", "")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
        return "'" + escaped + "'";
    }

    private static void appendCoreDdl(@NonNull StringBuilder sql) {
        sql.append("CREATE TABLE IF NOT EXISTS membership_plans (")
                .append("code ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') PRIMARY KEY, ")
                .append("name VARCHAR(60) NOT NULL, monthly_price DECIMAL(10,2) DEFAULT 0, ")
                .append("discount_percent DECIMAL(5,2) DEFAULT 0, cashback_percent DECIMAL(5,2) DEFAULT 0, ")
                .append("free_delivery TINYINT(1) DEFAULT 0, included_family_members INT DEFAULT 4, ")
                .append("extra_member_monthly_fee DECIMAL(10,2) DEFAULT 79, tagline VARCHAR(160), ")
                .append("display_order INT DEFAULT 0, active TINYINT(1) DEFAULT 1, ")
                .append("updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS membership_plan_perks (")
                .append("perk_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, ")
                .append("plan_code ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL, ")
                .append("perk_text VARCHAR(200) NOT NULL, sort_order INT DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS categories (")
                .append("category_id VARCHAR(80) PRIMARY KEY, name VARCHAR(80) NOT NULL, name_gu VARCHAR(100), ")
                .append("description VARCHAR(300), image_url VARCHAR(500), icon_key VARCHAR(60), ")
                .append("display_order INT DEFAULT 0, active TINYINT(1) DEFAULT 1) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS products (")
                .append("product_id VARCHAR(128) PRIMARY KEY, name VARCHAR(140) NOT NULL, name_gu VARCHAR(160), ")
                .append("category_id VARCHAR(80) NOT NULL, category_name VARCHAR(80), unit VARCHAR(40), description TEXT, ")
                .append("price DECIMAL(12,2) DEFAULT 0, mrp DECIMAL(12,2) DEFAULT 0, stock INT DEFAULT 0, popularity INT DEFAULT 0, ")
                .append("rating_avg DECIMAL(3,2) DEFAULT 0, rating_count INT DEFAULT 0, image_url VARCHAR(500), ")
                .append("featured TINYINT(1) DEFAULT 0, best_seller TINYINT(1) DEFAULT 0, on_offer TINYINT(1) DEFAULT 0, ")
                .append("offer_badge VARCHAR(60), active TINYINT(1) DEFAULT 1) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS users (")
                .append("user_id VARCHAR(128) PRIMARY KEY, full_name VARCHAR(100) NOT NULL, email VARCHAR(160), phone VARCHAR(30), ")
                .append("photo_url VARCHAR(500), birthday VARCHAR(20), membership_tier ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') DEFAULT 'BASIC', ")
                .append("preferred_language ENUM('en','gu') DEFAULT 'en', dark_mode TINYINT(1) DEFAULT 0, ")
                .append("referral_code VARCHAR(32), referred_by VARCHAR(128)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS user_addresses (")
                .append("address_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, user_id VARCHAR(128) NOT NULL, ")
                .append("label VARCHAR(40) DEFAULT 'Home', line1 VARCHAR(255) NOT NULL, city VARCHAR(80) NOT NULL, ")
                .append("pincode VARCHAR(12) NOT NULL, is_default TINYINT(1) DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS user_wishlist (")
                .append("user_id VARCHAR(128) NOT NULL, product_id VARCHAR(128) NOT NULL, PRIMARY KEY (user_id, product_id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS subscriptions (")
                .append("user_id VARCHAR(128) PRIMARY KEY, membership_id VARCHAR(64) NOT NULL, ")
                .append("plan_code ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL, plan_name VARCHAR(60) NOT NULL, ")
                .append("duration_months INT DEFAULT 1, extra_family_count INT DEFAULT 0, priority_delivery TINYINT(1) DEFAULT 0, ")
                .append("birthday_bonus TINYINT(1) DEFAULT 0, extra_cashback TINYINT(1) DEFAULT 0, ")
                .append("discount_percent DECIMAL(5,2) DEFAULT 0, cashback_percent DECIMAL(5,2) DEFAULT 0, ")
                .append("free_delivery TINYINT(1) DEFAULT 0, total_paid DECIMAL(12,2) DEFAULT 0, ")
                .append("status ENUM('ACTIVE','EXPIRED','CANCELLED') DEFAULT 'ACTIVE', qr_payload VARCHAR(240), ")
                .append("start_date TIMESTAMP NULL, expiry_date TIMESTAMP NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS family_members (")
                .append("member_id VARCHAR(128) PRIMARY KEY, user_id VARCHAR(128) NOT NULL, full_name VARCHAR(100) NOT NULL, ")
                .append("relation VARCHAR(40) NOT NULL, phone VARCHAR(30), email VARCHAR(160), ")
                .append("slot_type ENUM('INCLUDED','EXTRA_PAID') DEFAULT 'INCLUDED') ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS carts (")
                .append("user_id VARCHAR(128) PRIMARY KEY, coupon_code VARCHAR(40), fulfillment_type ENUM('DELIVERY','PICKUP') DEFAULT 'DELIVERY', ")
                .append("subtotal DECIMAL(12,2) DEFAULT 0, membership_discount DECIMAL(12,2) DEFAULT 0, coupon_discount DECIMAL(12,2) DEFAULT 0, ")
                .append("delivery_fee DECIMAL(12,2) DEFAULT 0, gst_amount DECIMAL(12,2) DEFAULT 0, grand_total DECIMAL(12,2) DEFAULT 0, ")
                .append("item_count INT DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS cart_items (")
                .append("cart_item_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, user_id VARCHAR(128) NOT NULL, ")
                .append("product_id VARCHAR(128) NOT NULL, product_name VARCHAR(140) NOT NULL, unit VARCHAR(40), ")
                .append("unit_price DECIMAL(12,2) DEFAULT 0, qty INT DEFAULT 1, UNIQUE KEY uq_cart_item (user_id, product_id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS coupons (")
                .append("code VARCHAR(32) PRIMARY KEY, title VARCHAR(80), description VARCHAR(300), ")
                .append("discount_type ENUM('FLAT','PERCENT') NOT NULL, discount_value DECIMAL(10,2) NOT NULL, ")
                .append("max_discount DECIMAL(10,2) DEFAULT 0, min_order_amount DECIMAL(12,2) DEFAULT 0, ")
                .append("eligible_category_id VARCHAR(80), active TINYINT(1) DEFAULT 1) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS coupon_eligible_tiers (")
                .append("coupon_code VARCHAR(32) NOT NULL, plan_code ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL, ")
                .append("PRIMARY KEY (coupon_code, plan_code)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS orders (")
                .append("order_id VARCHAR(128) PRIMARY KEY, user_id VARCHAR(128) NOT NULL, invoice_number VARCHAR(60) NOT NULL, ")
                .append("fulfillment_type ENUM('DELIVERY','PICKUP') DEFAULT 'DELIVERY', delivery_slot VARCHAR(80), shipping_address VARCHAR(400), ")
                .append("coupon_code VARCHAR(40), subtotal DECIMAL(12,2) DEFAULT 0, membership_discount DECIMAL(12,2) DEFAULT 0, ")
                .append("coupon_discount DECIMAL(12,2) DEFAULT 0, delivery_fee DECIMAL(12,2) DEFAULT 0, gst_amount DECIMAL(12,2) DEFAULT 0, ")
                .append("total_amount DECIMAL(12,2) DEFAULT 0, payment_method ENUM('RAZORPAY','COD') NOT NULL, ")
                .append("payment_status ENUM('PENDING','PAID','FAILED') DEFAULT 'PENDING', ")
                .append("status ENUM('PLACED','CONFIRMED','PACKED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED') DEFAULT 'PLACED', ")
                .append("razorpay_order_id VARCHAR(100), razorpay_payment_id VARCHAR(100), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS order_items (")
                .append("order_item_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, order_id VARCHAR(128) NOT NULL, ")
                .append("product_id VARCHAR(128), product_name VARCHAR(140) NOT NULL, unit VARCHAR(40), ")
                .append("unit_price DECIMAL(12,2) NOT NULL, qty INT NOT NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS payments (")
                .append("payment_id VARCHAR(128) PRIMARY KEY, user_id VARCHAR(128) NOT NULL, purpose ENUM('SHOP_ORDER','MEMBERSHIP') NOT NULL, ")
                .append("reference_id VARCHAR(128) NOT NULL, razorpay_order_id VARCHAR(120), razorpay_payment_id VARCHAR(120), ")
                .append("amount DECIMAL(12,2) DEFAULT 0, currency CHAR(3) DEFAULT 'INR', ")
                .append("status ENUM('PENDING','RECORDED','VERIFIED','FAILED','REFUNDED') DEFAULT 'PENDING', ")
                .append("created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS loyalty_accounts (")
                .append("user_id VARCHAR(128) PRIMARY KEY, points BIGINT DEFAULT 0, lifetime_points BIGINT DEFAULT 0, ")
                .append("cashback_balance DECIMAL(12,2) DEFAULT 0, referral_count INT DEFAULT 0, birthday_reward_year INT DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS reviews (")
                .append("review_id VARCHAR(128) PRIMARY KEY, product_id VARCHAR(128) NOT NULL, user_id VARCHAR(128) NOT NULL, ")
                .append("author_name VARCHAR(100) NOT NULL, rating DECIMAL(2,1) NOT NULL, comment TEXT NOT NULL, ")
                .append("testimonial TINYINT(1) DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n");

        sql.append("CREATE TABLE IF NOT EXISTS notifications (")
                .append("notification_id VARCHAR(128) PRIMARY KEY, user_id VARCHAR(128) NOT NULL, title VARCHAR(140) NOT NULL, ")
                .append("message VARCHAR(600) NOT NULL, type ENUM('ORDER','MEMBERSHIP','REWARD','OFFER','SYSTEM','LOYALTY') DEFAULT 'SYSTEM', ")
                .append("is_read TINYINT(1) DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n\n");
    }
}
