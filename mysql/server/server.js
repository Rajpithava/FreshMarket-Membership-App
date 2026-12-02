/**
 * FreshMart Production REST API Server — Express + MySQL 8.0 (`mysql2/promise`)
 *
 * Security Safeguards:
 * - Strictly parameterized SQL queries (`?` placeholders) — zero SQL injection.
 * - Verifies Firebase Auth Bearer ID tokens on all protected routes.
 * - Enforces Host/Admin role on catalog, plan, coupon, and order-management endpoints.
 * - Keeps all MySQL credentials strictly in server-side `process.env`.
 */

require("dotenv").config();
const express = require("express");
const cors = require("cors");
const helmet = require("helmet");
const mysql = require("mysql2/promise");
const admin = require("firebase-admin");

if (!admin.apps.length) {
  admin.initializeApp();
}

const PORT = Number(process.env.PORT || 3000);
const HOST_OWNER_EMAIL = String(process.env.HOST_OWNER_EMAIL || "pihavaraj@gmail.com").toLowerCase();

const pool = mysql.createPool({
  host: process.env.MYSQL_HOST || "127.0.0.1",
  port: Number(process.env.MYSQL_PORT || 3306),
  user: process.env.MYSQL_USER || "root",
  password: process.env.MYSQL_PASSWORD || "",
  database: process.env.MYSQL_DATABASE || "freshmart_db",
  waitForConnections: true,
  connectionLimit: 10,
  charset: "utf8mb4",
});

const app = express();
app.use(helmet());
app.use(express.json({ limit: "1mb" }));

const allowedOrigins = (process.env.ALLOWED_ORIGINS || "")
  .split(",")
  .map((o) => o.trim())
  .filter(Boolean);

app.use(
  cors({
    origin: (origin, cb) => {
      // Allow native mobile clients (no Origin header) or explicitly allowlisted web origins
      if (!origin || allowedOrigins.includes(origin)) {
        return cb(null, true);
      }
      return cb(new Error("Origin not allowed by CORS policy."));
    },
  })
);

// ==================== AUTH & HOST RBAC MIDDLEWARE ====================

async function requireAuth(req, res, next) {
  const header = req.headers.authorization || "";
  if (!header.startsWith("Bearer ")) {
    return res.status(401).json({ error: "Missing Bearer Firebase ID token." });
  }
  const token = header.slice(7).trim();
  try {
    const decoded = await admin.auth().verifyIdToken(token);
    req.user = decoded;
    return next();
  } catch (err) {
    return res.status(401).json({ error: "Invalid or expired Firebase ID token." });
  }
}

async function requireHost(req, res, next) {
  const user = req.user;
  if (!user) return res.status(401).json({ error: "Authentication required." });

  const hasClaim = user.admin === true;
  const isOwnerEmail =
    typeof user.email === "string" &&
    user.email.toLowerCase() === HOST_OWNER_EMAIL &&
    user.email_verified === true;

  if (hasClaim || isOwnerEmail) {
    return next();
  }

  try {
    const [rows] = await pool.execute(
      "SELECT active FROM admin_accounts WHERE user_id = ? AND active = 1 LIMIT 1",
      [user.uid]
    );
    if (rows.length > 0) return next();
  } catch (err) {
    return res.status(500).json({ error: "Failed to verify host role." });
  }
  return res.status(403).json({ error: "Host privileges required." });
}

// ==================== HEALTH CHECK ====================

app.get("/api/health", async (_req, res) => {
  const start = Date.now();
  try {
    const [rows] = await pool.execute("SELECT DATABASE() AS db_name, VERSION() AS mysql_version");
    const [tables] = await pool.execute(
      "SELECT COUNT(*) AS table_count FROM information_schema.tables WHERE table_schema = DATABASE()"
    );
    return res.json({
      status: "ok",
      database: rows[0]?.db_name || process.env.MYSQL_DATABASE,
      mysqlVersion: rows[0]?.mysql_version || "8.0",
      tableCount: Number(tables[0]?.table_count || 0),
      latencyMs: Date.now() - start,
    });
  } catch (err) {
    return res.status(503).json({ status: "error", message: "MySQL connection failed." });
  }
});

const asyncHandler = (fn) => (req, res, next) =>
  Promise.resolve(fn(req, res, next)).catch(next);

// ==================== CATALOG (SIGNED-IN READ, HOST WRITE) ====================

app.get("/api/categories", requireAuth, asyncHandler(async (_req, res) => {
  const [rows] = await pool.execute(
    "SELECT * FROM categories WHERE active = 1 ORDER BY display_order ASC"
  );
  res.json({ categories: rows });
}));

app.get("/api/products", requireAuth, asyncHandler(async (req, res) => {
  const categoryId = req.query.categoryId ? String(req.query.categoryId) : null;
  if (categoryId) {
    const [rows] = await pool.execute(
      "SELECT * FROM products WHERE active = 1 AND category_id = ? ORDER BY popularity DESC",
      [categoryId]
    );
    return res.json({ products: rows });
  }
  const [rows] = await pool.execute(
    "SELECT * FROM products WHERE active = 1 ORDER BY popularity DESC"
  );
  return res.json({ products: rows });
}));

app.get("/api/membership-plans", requireAuth, asyncHandler(async (_req, res) => {
  const [plans] = await pool.execute(
    "SELECT * FROM membership_plans WHERE active = 1 ORDER BY display_order ASC"
  );
  const [perks] = await pool.execute(
    "SELECT plan_code, perk_text FROM membership_plan_perks ORDER BY sort_order ASC"
  );
  const perksByPlan = {};
  for (const p of perks) {
    if (!perksByPlan[p.plan_code]) perksByPlan[p.plan_code] = [];
    perksByPlan[p.plan_code].push(p.perk_text);
  }
  res.json({
    plans: plans.map((pl) => ({ ...pl, perks: perksByPlan[pl.code] || [] })),
  });
}));

app.get("/api/coupons", requireAuth, asyncHandler(async (_req, res) => {
  const [rows] = await pool.execute("SELECT * FROM coupons WHERE active = 1");
  res.json({ coupons: rows });
}));

// ==================== CUSTOMER SCOPED ROUTES ====================

app.get("/api/me/orders", requireAuth, asyncHandler(async (req, res) => {
  const [orders] = await pool.execute(
    "SELECT * FROM orders WHERE user_id = ? ORDER BY created_at DESC LIMIT 50",
    [req.user.uid]
  );
  res.json({ orders });
}));

app.post("/api/me/orders", requireAuth, async (req, res) => {
  const uid = req.user.uid;
  const { items, fulfillmentType = "DELIVERY", deliverySlot = "", shippingAddress = "", couponCode = null } =
    req.body || {};

  if (!Array.isArray(items) || items.length === 0 || items.length > 60) {
    return res.status(400).json({ error: "Order must contain between 1 and 60 items." });
  }

  const conn = await pool.getConnection();
  try {
    await conn.beginTransaction();
    let subtotal = 0;
    const verifiedItems = [];

    for (const raw of items) {
      const pid = String(raw.productId || "");
      const qty = Math.max(1, Math.min(50, Number(raw.qty || 1)));
      const [rows] = await conn.execute(
        "SELECT product_id, name, unit, price, stock FROM products WHERE product_id = ? AND active = 1 FOR UPDATE",
        [pid]
      );
      if (rows.length === 0) {
        const err = new Error(`Product not found: ${pid}`);
        err.isClientError = true;
        throw err;
      }
      const p = rows[0];
      if (p.stock < qty) {
        const err = new Error(`Insufficient stock for ${p.name}`);
        err.isClientError = true;
        throw err;
      }
      subtotal += Number(p.price) * qty;
      verifiedItems.push({ ...p, qty });
    }

    const gstAmount = Math.round(subtotal * 0.05 * 100) / 100;
    const deliveryFee = fulfillmentType === "PICKUP" || subtotal >= 499 ? 0 : 29;
    const totalAmount = Math.round((subtotal + gstAmount + deliveryFee) * 100) / 100;
    const orderId = `ord_${Date.now()}`;
    const invoiceNumber = `FM-${String(Date.now()).slice(-6)}`;

    await conn.execute(
      `INSERT INTO orders
        (order_id, user_id, invoice_number, fulfillment_type, delivery_slot, shipping_address,
         coupon_code, subtotal, delivery_fee, gst_amount, total_amount, payment_method, payment_status, status)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COD', 'PENDING', 'PLACED')`,
      [
        orderId,
        uid,
        invoiceNumber,
        fulfillmentType === "PICKUP" ? "PICKUP" : "DELIVERY",
        String(deliverySlot).slice(0, 80),
        String(shippingAddress).slice(0, 400),
        couponCode ? String(couponCode).slice(0, 40) : null,
        subtotal,
        deliveryFee,
        gstAmount,
        totalAmount,
      ]
    );

    for (const item of verifiedItems) {
      await conn.execute(
        `INSERT INTO order_items (order_id, product_id, product_name, unit, unit_price, qty)
         VALUES (?, ?, ?, ?, ?, ?)`,
        [orderId, item.product_id, item.name, item.unit, item.price, item.qty]
      );
      await conn.execute(
        "UPDATE products SET stock = stock - ?, popularity = popularity + ? WHERE product_id = ?",
        [item.qty, item.qty, item.product_id]
      );
    }

    await conn.commit();
    return res.status(201).json({ orderId, invoiceNumber, totalAmount });
  } catch (err) {
    await conn.rollback();
    if (err.isClientError) {
      return res.status(400).json({ error: err.message });
    }
    return res.status(500).json({ error: "Could not create order." });
  } finally {
    conn.release();
  }
});

// ==================== HOST-ONLY MANAGEMENT ROUTES ====================

app.get("/api/host/overview", requireAuth, requireHost, asyncHandler(async (_req, res) => {
  const [[prodStats]] = await pool.execute("SELECT COUNT(*) AS totalProducts FROM products");
  const [[orderStats]] = await pool.execute(
    "SELECT COUNT(*) AS totalOrders, COALESCE(SUM(total_amount), 0) AS totalRevenue FROM orders WHERE status != 'CANCELLED'"
  );
  const [[userStats]] = await pool.execute("SELECT COUNT(*) AS totalUsers FROM users");
  res.json({
    totalProducts: Number(prodStats.totalProducts),
    totalOrders: Number(orderStats.totalOrders),
    totalRevenue: Number(orderStats.totalRevenue),
    totalUsers: Number(userStats.totalUsers),
  });
}));

app.post("/api/host/products", requireAuth, requireHost, asyncHandler(async (req, res) => {
  const p = req.body || {};
  const productId = p.productId ? String(p.productId).trim() : `prod_${Date.now()}`;
  const name = String(p.name || "").trim();
  const categoryId = String(p.categoryId || "").trim();
  if (!name || !categoryId) {
    return res.status(400).json({ error: "Product name and categoryId are required." });
  }

  await pool.execute(
    `INSERT INTO products
      (product_id, name, name_gu, category_id, category_name, unit, description,
       price, mrp, stock, popularity, image_url, featured, best_seller, on_offer, offer_badge, active)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
     ON DUPLICATE KEY UPDATE
       name=VALUES(name), name_gu=VALUES(name_gu), category_id=VALUES(category_id),
       category_name=VALUES(category_name), unit=VALUES(unit), description=VALUES(description),
       price=VALUES(price), mrp=VALUES(mrp), stock=VALUES(stock), image_url=VALUES(image_url),
       featured=VALUES(featured), best_seller=VALUES(best_seller), on_offer=VALUES(on_offer),
       offer_badge=VALUES(offer_badge), active=VALUES(active)`,
    [
      productId,
      name.slice(0, 140),
      p.nameGu ? String(p.nameGu).slice(0, 160) : null,
      categoryId.slice(0, 80),
      p.categoryName ? String(p.categoryName).slice(0, 80) : null,
      p.unit ? String(p.unit).slice(0, 40) : "1 pack",
      p.description ? String(p.description) : null,
      Math.max(0, Number(p.price || 0)),
      Math.max(0, Number(p.mrp || p.price || 0)),
      Math.max(0, Number(p.stock || 0)),
      Math.max(0, Number(p.popularity || 50)),
      p.imageUrl ? String(p.imageUrl).slice(0, 500) : null,
      p.featured ? 1 : 0,
      p.bestSeller ? 1 : 0,
      p.onOffer ? 1 : 0,
      p.offerBadge ? String(p.offerBadge).slice(0, 60) : null,
      p.active === false ? 0 : 1,
    ]
  );

  res.status(200).json({ saved: true, productId });
}));

app.patch("/api/host/orders/:orderId", requireAuth, requireHost, asyncHandler(async (req, res) => {
  const { status, paymentStatus } = req.body || {};
  const validStatuses = new Set(["PLACED", "CONFIRMED", "PACKED", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED"]);
  const validPay = new Set(["PENDING", "PAID", "FAILED"]);
  if (!validStatuses.has(status)) {
    return res.status(400).json({ error: "Invalid order status." });
  }
  const safePay = validPay.has(paymentStatus) ? paymentStatus : null;
  if (safePay) {
    await pool.execute("UPDATE orders SET status = ?, payment_status = ? WHERE order_id = ?", [
      status,
      safePay,
      req.params.orderId,
    ]);
  } else {
    await pool.execute("UPDATE orders SET status = ? WHERE order_id = ?", [status, req.params.orderId]);
  }
  res.json({ updated: true });
}));

app.use((err, _req, res, _next) => {
  console.error("API error:", err.message);
  res.status(500).json({ error: "Internal server error." });
});

app.listen(PORT, () => {
  console.log(`FreshMart MySQL REST API listening on port ${PORT}`);
});
