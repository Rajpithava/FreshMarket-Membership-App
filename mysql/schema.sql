-- =============================================================================
-- FreshMart Supermarket & Membership — Normalized MySQL 8.0 Schema
-- Converted from Cloud Firestore (15 collections -> 20 normalized InnoDB tables)
-- Charset: utf8mb4_unicode_ci (full support for English, Gujarati & ₹ INR)
-- =============================================================================

CREATE DATABASE IF NOT EXISTS freshmart_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE freshmart_db;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- -----------------------------------------------------------------------------
-- 1. Membership Plans (5 Tiers: BASIC, BRONZE, SILVER, GOLD, PLATINUM)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS membership_plans (
  code                     ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL,
  name                     VARCHAR(60)    NOT NULL,
  monthly_price            DECIMAL(10,2)  NOT NULL DEFAULT 0.00,
  discount_percent         DECIMAL(5,2)   NOT NULL DEFAULT 0.00,
  cashback_percent         DECIMAL(5,2)   NOT NULL DEFAULT 0.00,
  free_delivery            TINYINT(1)     NOT NULL DEFAULT 0,
  included_family_members  INT            NOT NULL DEFAULT 4,
  extra_member_monthly_fee DECIMAL(10,2)  NOT NULL DEFAULT 79.00,
  tagline                  VARCHAR(160)   DEFAULT NULL,
  display_order            INT            NOT NULL DEFAULT 0,
  active                   TINYINT(1)     NOT NULL DEFAULT 1,
  updated_at               TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (code),
  INDEX idx_membership_plans_order (active, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS membership_plan_perks (
  perk_id        BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  plan_code      ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL,
  perk_text      VARCHAR(200) NOT NULL,
  sort_order     INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (perk_id),
  INDEX idx_plan_perks_plan (plan_code, sort_order),
  CONSTRAINT fk_plan_perks_plan
    FOREIGN KEY (plan_code) REFERENCES membership_plans(code)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 2. Users, Saved Addresses & Wishlist (Normalized from /users/{userId})
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  user_id            VARCHAR(128) NOT NULL,
  full_name          VARCHAR(100) NOT NULL,
  email              VARCHAR(160) DEFAULT NULL,
  phone              VARCHAR(30)  DEFAULT NULL,
  photo_url          VARCHAR(500) DEFAULT NULL,
  birthday           VARCHAR(20)  DEFAULT NULL,
  membership_tier    ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL DEFAULT 'BASIC',
  preferred_language ENUM('en','gu') NOT NULL DEFAULT 'en',
  dark_mode          TINYINT(1)   NOT NULL DEFAULT 0,
  referral_code      VARCHAR(32)  DEFAULT NULL,
  referred_by        VARCHAR(128) DEFAULT NULL,
  fcm_token          VARCHAR(512) DEFAULT NULL,
  created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_users_email (email),
  UNIQUE KEY uq_users_referral_code (referral_code),
  INDEX idx_users_tier (membership_tier),
  CONSTRAINT fk_users_plan
    FOREIGN KEY (membership_tier) REFERENCES membership_plans(code)
    ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_addresses (
  address_id  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id     VARCHAR(128) NOT NULL,
  label       VARCHAR(40)  NOT NULL DEFAULT 'Home',
  line1       VARCHAR(255) NOT NULL,
  city        VARCHAR(80)  NOT NULL,
  pincode     VARCHAR(12)  NOT NULL,
  is_default  TINYINT(1)   NOT NULL DEFAULT 0,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (address_id),
  INDEX idx_user_addresses_user (user_id),
  CONSTRAINT fk_user_addresses_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 3. Categories & Products (with Product Gallery & User Wishlist)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categories (
  category_id   VARCHAR(80)  NOT NULL,
  name          VARCHAR(80)  NOT NULL,
  name_gu       VARCHAR(100) DEFAULT NULL,
  description   VARCHAR(300) DEFAULT NULL,
  image_url     VARCHAR(500) DEFAULT NULL,
  icon_key      VARCHAR(60)  DEFAULT NULL,
  display_order INT          NOT NULL DEFAULT 0,
  active        TINYINT(1)   NOT NULL DEFAULT 1,
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (category_id),
  INDEX idx_categories_order (active, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS products (
  product_id    VARCHAR(128)  NOT NULL,
  name          VARCHAR(140)  NOT NULL,
  name_gu       VARCHAR(160)  DEFAULT NULL,
  category_id   VARCHAR(80)   NOT NULL,
  category_name VARCHAR(80)   DEFAULT NULL,
  unit          VARCHAR(40)   DEFAULT NULL,
  description   TEXT          DEFAULT NULL,
  price         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  mrp           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  stock         INT           NOT NULL DEFAULT 0,
  popularity    INT           NOT NULL DEFAULT 0,
  rating_avg    DECIMAL(3,2)  NOT NULL DEFAULT 0.00,
  rating_count  INT           NOT NULL DEFAULT 0,
  image_url     VARCHAR(500)  DEFAULT NULL,
  featured      TINYINT(1)    NOT NULL DEFAULT 0,
  best_seller   TINYINT(1)    NOT NULL DEFAULT 0,
  on_offer      TINYINT(1)    NOT NULL DEFAULT 0,
  offer_badge   VARCHAR(60)   DEFAULT NULL,
  active        TINYINT(1)    NOT NULL DEFAULT 1,
  created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (product_id),
  INDEX idx_products_category (category_id, active),
  INDEX idx_products_flags (active, featured, best_seller, on_offer),
  INDEX idx_products_price (price),
  INDEX idx_products_popularity (popularity DESC),
  CONSTRAINT fk_products_category
    FOREIGN KEY (category_id) REFERENCES categories(category_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_gallery (
  gallery_id  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id  VARCHAR(128) NOT NULL,
  image_url   VARCHAR(500) NOT NULL,
  sort_order  INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (gallery_id),
  INDEX idx_product_gallery_prod (product_id, sort_order),
  CONSTRAINT fk_product_gallery_prod
    FOREIGN KEY (product_id) REFERENCES products(product_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_wishlist (
  user_id     VARCHAR(128) NOT NULL,
  product_id  VARCHAR(128) NOT NULL,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, product_id),
  CONSTRAINT fk_wishlist_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_wishlist_product
    FOREIGN KEY (product_id) REFERENCES products(product_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 4. Subscriptions & Family Members
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS subscriptions (
  user_id            VARCHAR(128) NOT NULL,
  membership_id      VARCHAR(64)  NOT NULL,
  plan_code          ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL,
  plan_name          VARCHAR(60)  NOT NULL,
  duration_months    INT          NOT NULL DEFAULT 1,
  extra_family_count INT          NOT NULL DEFAULT 0,
  priority_delivery  TINYINT(1)   NOT NULL DEFAULT 0,
  birthday_bonus     TINYINT(1)   NOT NULL DEFAULT 0,
  extra_cashback     TINYINT(1)   NOT NULL DEFAULT 0,
  discount_percent   DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  cashback_percent   DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  free_delivery      TINYINT(1)   NOT NULL DEFAULT 0,
  total_paid         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  status             ENUM('ACTIVE','EXPIRED','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
  qr_payload         VARCHAR(240) DEFAULT NULL,
  start_date         TIMESTAMP    NULL DEFAULT CURRENT_TIMESTAMP,
  expiry_date        TIMESTAMP    NULL DEFAULT NULL,
  updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_subscriptions_membership_id (membership_id),
  INDEX idx_subscriptions_status_expiry (status, expiry_date),
  CONSTRAINT fk_subscriptions_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_subscriptions_plan
    FOREIGN KEY (plan_code) REFERENCES membership_plans(code)
    ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS family_members (
  member_id   VARCHAR(128) NOT NULL,
  user_id     VARCHAR(128) NOT NULL,
  full_name   VARCHAR(100) NOT NULL,
  relation    VARCHAR(40)  NOT NULL,
  phone       VARCHAR(30)  DEFAULT NULL,
  email       VARCHAR(160) DEFAULT NULL,
  slot_type   ENUM('INCLUDED','EXTRA_PAID') NOT NULL DEFAULT 'INCLUDED',
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (member_id),
  INDEX idx_family_members_user (user_id),
  CONSTRAINT fk_family_members_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 5. Shopping Carts & Cart Items
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS carts (
  user_id             VARCHAR(128)  NOT NULL,
  coupon_code         VARCHAR(40)   DEFAULT NULL,
  fulfillment_type    ENUM('DELIVERY','PICKUP') NOT NULL DEFAULT 'DELIVERY',
  subtotal            DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  membership_discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  coupon_discount     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  delivery_fee        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  gst_amount          DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  grand_total         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  item_count          INT           NOT NULL DEFAULT 0,
  updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_carts_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS cart_items (
  cart_item_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id      VARCHAR(128)  NOT NULL,
  product_id   VARCHAR(128)  NOT NULL,
  product_name VARCHAR(140)  NOT NULL,
  unit         VARCHAR(40)   DEFAULT NULL,
  unit_price   DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  qty          INT           NOT NULL DEFAULT 1,
  PRIMARY KEY (cart_item_id),
  UNIQUE KEY uq_cart_user_product (user_id, product_id),
  CONSTRAINT fk_cart_items_cart
    FOREIGN KEY (user_id) REFERENCES carts(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_cart_items_product
    FOREIGN KEY (product_id) REFERENCES products(product_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 6. Coupons & Eligible Tiers
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS coupons (
  code                 VARCHAR(32)   NOT NULL,
  title                VARCHAR(80)   DEFAULT NULL,
  description          VARCHAR(300)  DEFAULT NULL,
  discount_type        ENUM('FLAT','PERCENT') NOT NULL,
  discount_value       DECIMAL(10,2) NOT NULL,
  max_discount         DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  min_order_amount     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  eligible_category_id VARCHAR(80)   DEFAULT NULL,
  active               TINYINT(1)    NOT NULL DEFAULT 1,
  created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (code),
  INDEX idx_coupons_active (active),
  CONSTRAINT fk_coupons_category
    FOREIGN KEY (eligible_category_id) REFERENCES categories(category_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coupon_eligible_tiers (
  coupon_code VARCHAR(32) NOT NULL,
  plan_code   ENUM('BASIC','BRONZE','SILVER','GOLD','PLATINUM') NOT NULL,
  PRIMARY KEY (coupon_code, plan_code),
  CONSTRAINT fk_coupon_tiers_coupon
    FOREIGN KEY (coupon_code) REFERENCES coupons(code)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_coupon_tiers_plan
    FOREIGN KEY (plan_code) REFERENCES membership_plans(code)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 7. Orders, Order Items, Payments & Pending Orders
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
  order_id            VARCHAR(128)  NOT NULL,
  user_id             VARCHAR(128)  NOT NULL,
  invoice_number      VARCHAR(60)   NOT NULL,
  fulfillment_type    ENUM('DELIVERY','PICKUP') NOT NULL DEFAULT 'DELIVERY',
  delivery_slot       VARCHAR(80)   DEFAULT NULL,
  shipping_address    VARCHAR(400)  DEFAULT NULL,
  coupon_code         VARCHAR(40)   DEFAULT NULL,
  subtotal            DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  membership_discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  coupon_discount     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  delivery_fee        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  gst_amount          DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total_amount        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  payment_method      ENUM('RAZORPAY','COD') NOT NULL,
  payment_status      ENUM('PENDING','PAID','FAILED') NOT NULL DEFAULT 'PENDING',
  status              ENUM('PLACED','CONFIRMED','PACKED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED') NOT NULL DEFAULT 'PLACED',
  razorpay_order_id   VARCHAR(100)  DEFAULT NULL,
  razorpay_payment_id VARCHAR(100)  DEFAULT NULL,
  created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (order_id),
  UNIQUE KEY uq_orders_invoice (invoice_number),
  INDEX idx_orders_user_created (user_id, created_at DESC),
  INDEX idx_orders_status (status, created_at DESC),
  CONSTRAINT fk_orders_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS order_items (
  order_item_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id      VARCHAR(128)  NOT NULL,
  product_id    VARCHAR(128)  DEFAULT NULL,
  product_name  VARCHAR(140)  NOT NULL,
  unit          VARCHAR(40)   DEFAULT NULL,
  unit_price    DECIMAL(12,2) NOT NULL,
  qty           INT           NOT NULL,
  line_total    DECIMAL(12,2) GENERATED ALWAYS AS (unit_price * qty) STORED,
  PRIMARY KEY (order_item_id),
  INDEX idx_order_items_order (order_id),
  CONSTRAINT fk_order_items_order
    FOREIGN KEY (order_id) REFERENCES orders(order_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_order_items_product
    FOREIGN KEY (product_id) REFERENCES products(product_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS payments (
  payment_id          VARCHAR(128)  NOT NULL,
  user_id             VARCHAR(128)  NOT NULL,
  purpose             ENUM('SHOP_ORDER','MEMBERSHIP') NOT NULL,
  reference_id        VARCHAR(128)  NOT NULL,
  razorpay_order_id   VARCHAR(120)  DEFAULT NULL,
  razorpay_payment_id VARCHAR(120)  DEFAULT NULL,
  amount              DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  currency            CHAR(3)       NOT NULL DEFAULT 'INR',
  status              ENUM('PENDING','RECORDED','VERIFIED','FAILED','REFUNDED') NOT NULL DEFAULT 'PENDING',
  created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (payment_id),
  INDEX idx_payments_user_created (user_id, created_at DESC),
  INDEX idx_payments_reference (reference_id),
  CONSTRAINT fk_payments_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS pending_orders (
  razorpay_order_id VARCHAR(128) NOT NULL,
  user_id           VARCHAR(128) NOT NULL,
  purpose           ENUM('SHOP_ORDER','MEMBERSHIP') NOT NULL,
  amount_paise      BIGINT       NOT NULL,
  payload_json      JSON         NOT NULL,
  status            ENUM('CREATED','VERIFIED','EXPIRED') NOT NULL DEFAULT 'CREATED',
  created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  verified_at       TIMESTAMP    NULL DEFAULT NULL,
  PRIMARY KEY (razorpay_order_id),
  INDEX idx_pending_orders_user (user_id),
  CONSTRAINT fk_pending_orders_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------------------------------
-- 8. Loyalty Accounts, Reviews/Testimonials, Notifications & Admin Accounts
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS loyalty_accounts (
  user_id              VARCHAR(128)  NOT NULL,
  points               BIGINT        NOT NULL DEFAULT 0,
  lifetime_points      BIGINT        NOT NULL DEFAULT 0,
  cashback_balance     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  referral_count       INT           NOT NULL DEFAULT 0,
  birthday_reward_year INT           NOT NULL DEFAULT 0,
  updated_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_loyalty_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reviews (
  review_id    VARCHAR(128) NOT NULL,
  product_id   VARCHAR(128) NOT NULL COMMENT 'Product ID or STORE_TESTIMONIAL',
  user_id      VARCHAR(128) NOT NULL,
  author_name  VARCHAR(100) NOT NULL,
  rating       DECIMAL(2,1) NOT NULL,
  comment      TEXT         NOT NULL,
  testimonial  TINYINT(1)   NOT NULL DEFAULT 0,
  created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (review_id),
  INDEX idx_reviews_product (product_id, created_at DESC),
  INDEX idx_reviews_testimonial (testimonial, created_at DESC),
  INDEX idx_reviews_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notifications (
  notification_id VARCHAR(128) NOT NULL,
  user_id         VARCHAR(128) NOT NULL,
  title           VARCHAR(140) NOT NULL,
  message         VARCHAR(600) NOT NULL,
  type            ENUM('ORDER','MEMBERSHIP','REWARD','OFFER','SYSTEM','LOYALTY') NOT NULL DEFAULT 'SYSTEM',
  is_read         TINYINT(1)   NOT NULL DEFAULT 0,
  created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (notification_id),
  INDEX idx_notifications_user (user_id, is_read, created_at DESC),
  CONSTRAINT fk_notifications_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS admin_accounts (
  user_id    VARCHAR(128) NOT NULL,
  email      VARCHAR(160) NOT NULL,
  role       VARCHAR(40)  NOT NULL DEFAULT 'SUPER_ADMIN',
  active     TINYINT(1)   NOT NULL DEFAULT 1,
  granted_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_admin_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
