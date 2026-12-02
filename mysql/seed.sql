-- =============================================================================
-- FreshMart MySQL 8.0 Seed Data
-- Converted from FreshMart Firestore Catalog & Demo Records
-- Includes: 5 Membership Plans (+14 Perks), 6 Categories, 40 Indian Grocery
-- Products (English + Gujarati), 4 Coupons (+Eligible Tiers), 4 Testimonials,
-- Demo Customer + Host Bootstrap, and 3 Sample Orders (+Order Items).
-- =============================================================================

USE freshmart_db;
SET NAMES utf8mb4;

-- -----------------------------------------------------------------------------
-- 1. Membership Plans (5 Tiers: Basic, Bronze, Silver, Gold, Platinum)
-- -----------------------------------------------------------------------------
INSERT INTO membership_plans
  (code, name, monthly_price, discount_percent, cashback_percent, free_delivery, included_family_members, extra_member_monthly_fee, tagline, display_order, active)
VALUES
  ('BASIC',    'Basic',      0.00,  0.00, 0.00, 0, 4, 79.00, 'Free starter club membership with digital QR card', 1, 1),
  ('BRONZE',   'Bronze',    49.00,  2.00, 0.50, 0, 4, 79.00, 'Everyday value tier for smart grocery shoppers', 2, 1),
  ('SILVER',   'Silver',    99.00,  3.00, 1.00, 0, 4, 79.00, 'Smart savings for weekly grocery runs', 3, 1),
  ('GOLD',     'Gold',     199.00,  6.00, 2.00, 0, 4, 79.00, 'Most popular plan for Indian families', 4, 1),
  ('PLATINUM', 'Platinum', 349.00, 10.00, 4.00, 1, 4, 79.00, 'Maximum savings + always-free doorstep delivery', 5, 1)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  monthly_price = VALUES(monthly_price),
  discount_percent = VALUES(discount_percent),
  cashback_percent = VALUES(cashback_percent),
  free_delivery = VALUES(free_delivery),
  tagline = VALUES(tagline),
  display_order = VALUES(display_order),
  active = VALUES(active);

DELETE FROM membership_plan_perks;
INSERT INTO membership_plan_perks (plan_code, perk_text, sort_order) VALUES
  ('BASIC',    'Digital QR Membership Card', 1),
  ('BASIC',    'Earn loyalty points on orders', 2),
  ('BRONZE',   '2% instant store discount', 1),
  ('BRONZE',   '0.5% cashback wallet reward', 2),
  ('BRONZE',   'Up to 4 family members included', 3),
  ('SILVER',   '3% instant store discount', 1),
  ('SILVER',   '1% cashback wallet reward', 2),
  ('SILVER',   'Up to 4 family members included', 3),
  ('GOLD',     '6% instant store discount', 1),
  ('GOLD',     '2% cashback on every basket', 2),
  ('GOLD',     'Exclusive GOLDONLY coupon access', 3),
  ('PLATINUM', '10% instant store discount', 1),
  ('PLATINUM', '4% cashback on every order', 2),
  ('PLATINUM', 'Always FREE home delivery with priority slots', 3);

-- -----------------------------------------------------------------------------
-- 2. Categories (6 Grocery Departments — English & Gujarati)
-- -----------------------------------------------------------------------------
INSERT INTO categories
  (category_id, name, name_gu, icon_key, display_order, image_url, active)
VALUES
  ('cat_fruits_veg',    'Fruits & Vegetables',  'ફળો અને શાકભાજી',   'veg',     1, 'https://images.unsplash.com/photo-1542838132-92c53300491e?w=400', 1),
  ('cat_dairy_bakery',  'Dairy & Bakery',       'ડેરી અને બેકરી',     'dairy',   2, 'https://images.unsplash.com/photo-1550583724-b2692b85b150?w=400', 1),
  ('cat_snacks_bev',    'Snacks & Beverages',   'નાસ્તો અને પીણાં',    'snacks',  3, 'https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=400', 1),
  ('cat_rice_dal',      'Rice, Atta & Dal',     'ચોખા, લોટ અને દાળ',  'staples', 4, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=400', 1),
  ('cat_personal_care', 'Personal Care',        'પર્સનલ કેર',         'care',    5, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=400', 1),
  ('cat_household',     'Household Essentials', 'ઘરગથ્થુ જરૂરિયાતો',   'home',    6, 'https://images.unsplash.com/photo-1585421514738-01798e348b17?w=400', 1)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  name_gu = VALUES(name_gu),
  icon_key = VALUES(icon_key),
  display_order = VALUES(display_order),
  image_url = VALUES(image_url),
  active = VALUES(active);

-- -----------------------------------------------------------------------------
-- 3. Products (40 Realistic Indian Grocery Items — English & Gujarati)
-- -----------------------------------------------------------------------------
INSERT INTO products
  (product_id, name, name_gu, category_id, category_name, unit, description, price, mrp, stock, popularity, rating_avg, rating_count, image_url, featured, best_seller, on_offer, offer_badge, active)
VALUES
  -- Fruits & Vegetables (8)
  ('prod_01', 'Fresh Farm Tomatoes',         'તાજા ટામેટા',         'cat_fruits_veg', 'Fruits & Vegetables', '1 kg',    'Farm-selected Fresh Farm Tomatoes (1 kg) packed fresh with FreshMart quality guarantee.',         42.00,  55.00,  80,  95, 4.80, 24, 'https://images.unsplash.com/photo-1546094096-0df4bcaaa337?w=500', 1, 1, 1, '24% OFF',   1),
  ('prod_02', 'Red Nashik Onions',           'નાસિક ડુંગળી',        'cat_fruits_veg', 'Fruits & Vegetables', '1 kg',    'Farm-selected Red Nashik Onions (1 kg) packed fresh with FreshMart quality guarantee.',           38.00,  48.00, 120,  98, 4.80, 24, 'https://images.unsplash.com/photo-1508747703725-719777637510?w=500', 1, 1, 0, NULL,        1),
  ('prod_03', 'Fresh Agra Potatoes',         'તાજા બટાકા',          'cat_fruits_veg', 'Fruits & Vegetables', '1 kg',    'Farm-selected Fresh Agra Potatoes (1 kg) packed fresh with FreshMart quality guarantee.',         32.00,  40.00, 140,  96, 4.80, 24, 'https://images.unsplash.com/photo-1518977676601-b53f82aba655?w=500', 0, 1, 0, NULL,        1),
  ('prod_04', 'Shimla Red Apples',           'શિમલા સફરજન',         'cat_fruits_veg', 'Fruits & Vegetables', '1 kg',    'Farm-selected Shimla Red Apples (1 kg) packed fresh with FreshMart quality guarantee.',          165.00, 195.00,  50,  88, 4.80, 24, 'https://images.unsplash.com/photo-1560806887-1e4cd0b6cbd6?w=500', 1, 0, 1, 'FRESH',     1),
  ('prod_05', 'Robusta Bananas',             'કેળા',                'cat_fruits_veg', 'Fruits & Vegetables', '1 dozen', 'Farm-selected Robusta Bananas (1 dozen) packed fresh with FreshMart quality guarantee.',          58.00,  70.00,  90,  92, 4.80, 24, 'https://images.unsplash.com/photo-1571771894821-ce9b6c11b08e?w=500', 0, 1, 0, NULL,        1),
  ('prod_06', 'Green Coriander Bunch',       'તાજી કોથમીર',         'cat_fruits_veg', 'Fruits & Vegetables', '200 g',   'Farm-selected Green Coriander Bunch (200 g) packed fresh with FreshMart quality guarantee.',      18.00,  25.00,  65,  84, 4.80, 24, 'https://images.unsplash.com/photo-1591857177580-dc82b9ac4e1e?w=500', 0, 0, 1, 'DEAL',      1),
  ('prod_07', 'Organic Baby Spinach',        'તાજી પાલક',           'cat_fruits_veg', 'Fruits & Vegetables', '250 g',   'Farm-selected Organic Baby Spinach (250 g) packed fresh with FreshMart quality guarantee.',       28.00,  35.00,  55,  76, 4.80, 24, 'https://images.unsplash.com/photo-1576045057995-568f588f82fb?w=500', 0, 0, 0, NULL,        1),
  ('prod_08', 'Gir Kesar Mangoes',           'ગીર કેસર કેરી',       'cat_fruits_veg', 'Fruits & Vegetables', '1 kg',    'Farm-selected Gir Kesar Mangoes (1 kg) packed fresh with FreshMart quality guarantee.',          210.00, 250.00,  35,  99, 4.80, 24, 'https://images.unsplash.com/photo-1553279768-865429fa0078?w=500', 1, 1, 1, 'SEASONAL',  1),

  -- Dairy & Bakery (7)
  ('prod_09', 'Amul Taaza Toned Milk',       'અમૂલ તાઝા દૂધ',       'cat_dairy_bakery', 'Dairy & Bakery', '1 L',   'Farm-selected Amul Taaza Toned Milk (1 L) packed fresh with FreshMart quality guarantee.',        66.00,  68.00, 150, 100, 4.80, 24, 'https://images.unsplash.com/photo-1563636619-e9143da7973b?w=500', 1, 1, 0, NULL,        1),
  ('prod_10', 'Amul Pasteurised Butter',     'અમૂલ માખણ',           'cat_dairy_bakery', 'Dairy & Bakery', '500 g', 'Farm-selected Amul Pasteurised Butter (500 g) packed fresh with FreshMart quality guarantee.',   275.00, 290.00,  60,  94, 4.80, 24, 'https://images.unsplash.com/photo-1589985270826-4b7bb135bc9d?w=500', 1, 1, 1, 'SAVE ₹15',  1),
  ('prod_11', 'Fresh Malai Paneer',          'તાજું મલાઈ પનીર',     'cat_dairy_bakery', 'Dairy & Bakery', '200 g', 'Farm-selected Fresh Malai Paneer (200 g) packed fresh with FreshMart quality guarantee.',         92.00, 105.00,  70,  91, 4.80, 24, 'https://images.unsplash.com/photo-1631452180519-c014fe946bc7?w=500', 1, 0, 1, '12% OFF',   1),
  ('prod_12', 'Amul Masti Dahi Cup',         'અમૂલ મસ્તી દહીં',     'cat_dairy_bakery', 'Dairy & Bakery', '400 g', 'Farm-selected Amul Masti Dahi Cup (400 g) packed fresh with FreshMart quality guarantee.',        35.00,  38.00,  90,  89, 4.80, 24, 'https://images.unsplash.com/photo-1488477181946-6428a0291777?w=500', 0, 1, 0, NULL,        1),
  ('prod_13', 'Whole Wheat Brown Bread',     'બ્રાઉન બ્રેડ',        'cat_dairy_bakery', 'Dairy & Bakery', '400 g', 'Farm-selected Whole Wheat Brown Bread (400 g) packed fresh with FreshMart quality guarantee.',    48.00,  52.00,  65,  85, 4.80, 24, 'https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500', 0, 0, 0, NULL,        1),
  ('prod_14', 'Amul Pure Cow Ghee',          'અમૂલ શુદ્ધ ગાયનું ઘી','cat_dairy_bakery', 'Dairy & Bakery', '1 L',   'Farm-selected Amul Pure Cow Ghee (1 L) packed fresh with FreshMart quality guarantee.',          645.00, 690.00,  40,  93, 4.80, 24, 'https://images.unsplash.com/photo-1615485290382-441e4d049cb5?w=500', 1, 1, 1, 'HOT DEAL',  1),
  ('prod_15', 'Cheese Slices Pack',          'ચીઝ સ્લાઈસ',          'cat_dairy_bakery', 'Dairy & Bakery', '200 g', 'Farm-selected Cheese Slices Pack (200 g) packed fresh with FreshMart quality guarantee.',        138.00, 150.00,  55,  80, 4.80, 24, 'https://images.unsplash.com/photo-1552767059-ce182ead6c1b?w=500', 0, 0, 0, NULL,        1),

  -- Snacks & Beverages (7)
  ('prod_16', 'Wagh Bakri Premium Tea',      'વાઘ બકરી ચા',         'cat_snacks_bev', 'Snacks & Beverages', '500 g', 'Farm-selected Wagh Bakri Premium Tea (500 g) packed fresh with FreshMart quality guarantee.',    265.00, 290.00,  75,  97, 4.80, 24, 'https://images.unsplash.com/photo-1564890369478-c89ca6d9cde9?w=500', 1, 1, 1, 'POPULAR',   1),
  ('prod_17', 'Nescafe Classic Coffee',      'નેસ્કેફે કોફી',       'cat_snacks_bev', 'Snacks & Beverages', '100 g', 'Farm-selected Nescafe Classic Coffee (100 g) packed fresh with FreshMart quality guarantee.',    320.00, 355.00,  45,  86, 4.80, 24, 'https://images.unsplash.com/photo-1559056199-641a0ac8b55e?w=500', 0, 0, 1, '10% OFF',   1),
  ('prod_18', 'Gujarati Masala Khakhra',     'મસાલા ખાખરા',         'cat_snacks_bev', 'Snacks & Beverages', '200 g', 'Farm-selected Gujarati Masala Khakhra (200 g) packed fresh with FreshMart quality guarantee.',    65.00,  75.00,  85,  92, 4.80, 24, 'https://images.unsplash.com/photo-1601050690597-df0568f70950?w=500', 1, 1, 0, NULL,        1),
  ('prod_19', 'Haldiram Aloo Bhujia',        'આલુ ભુજીયા',          'cat_snacks_bev', 'Snacks & Beverages', '400 g', 'Farm-selected Haldiram Aloo Bhujia (400 g) packed fresh with FreshMart quality guarantee.',      108.00, 120.00,  80,  90, 4.80, 24, 'https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=500', 0, 1, 0, NULL,        1),
  ('prod_20', 'Real Mixed Fruit Juice',      'મિક્સ ફ્રૂટ જ્યુસ',   'cat_snacks_bev', 'Snacks & Beverages', '1 L',   'Farm-selected Real Mixed Fruit Juice (1 L) packed fresh with FreshMart quality guarantee.',      112.00, 130.00,  60,  83, 4.80, 24, 'https://images.unsplash.com/photo-1600271886742-f049cd451bba?w=500', 0, 0, 1, '14% OFF',   1),
  ('prod_21', 'Parle-G Gold Biscuits',       'પારલે-જી બિસ્કિટ',    'cat_snacks_bev', 'Snacks & Beverages', '800 g', 'Farm-selected Parle-G Gold Biscuits (800 g) packed fresh with FreshMart quality guarantee.',      85.00,  95.00, 110,  95, 4.80, 24, 'https://images.unsplash.com/photo-1558961363-fa8fdf82db35?w=500', 0, 1, 0, NULL,        1),
  ('prod_22', 'Roasted California Almonds',  'શેકેલી બદામ',         'cat_snacks_bev', 'Snacks & Beverages', '250 g', 'Farm-selected Roasted California Almonds (250 g) packed fresh with FreshMart quality guarantee.',245.00, 295.00,  42,  87, 4.80, 24, 'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?w=500', 1, 0, 1, '17% OFF',   1),

  -- Rice, Atta & Dal (8)
  ('prod_23', 'Aashirvaad Whole Wheat Atta', 'ઘઉંનો લોટ',           'cat_rice_dal', 'Rice, Atta & Dal', '10 kg', 'Farm-selected Aashirvaad Whole Wheat Atta (10 kg) packed fresh with FreshMart quality guarantee.', 445.00, 495.00,  70, 100, 4.80, 24, 'https://images.unsplash.com/photo-1574323347407-f5e1ad6d020b?w=500', 1, 1, 1, 'SAVE ₹50', 1),
  ('prod_24', 'India Gate Basmati Rice',     'બાસમતી ચોખા',         'cat_rice_dal', 'Rice, Atta & Dal', '5 kg',  'Farm-selected India Gate Basmati Rice (5 kg) packed fresh with FreshMart quality guarantee.',      625.00, 710.00,  55,  98, 4.80, 24, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500', 1, 1, 1, '12% OFF',  1),
  ('prod_25', 'Unpolished Toor Dal',         'તુવેર દાળ',           'cat_rice_dal', 'Rice, Atta & Dal', '1 kg',  'Farm-selected Unpolished Toor Dal (1 kg) packed fresh with FreshMart quality guarantee.',          168.00, 190.00,  90,  94, 4.80, 24, 'https://images.unsplash.com/photo-1585996746458-8276c8974238?w=500', 0, 1, 0, NULL,       1),
  ('prod_26', 'Yellow Moong Dal',            'મગની દાળ',            'cat_rice_dal', 'Rice, Atta & Dal', '1 kg',  'Farm-selected Yellow Moong Dal (1 kg) packed fresh with FreshMart quality guarantee.',             136.00, 155.00,  85,  88, 4.80, 24, 'https://images.unsplash.com/photo-1615485500704-8e990f9900f7?w=500', 0, 0, 0, NULL,       1),
  ('prod_27', 'Fortune Groundnut Oil',       'સીંગતેલ',             'cat_rice_dal', 'Rice, Atta & Dal', '1 L',   'Farm-selected Fortune Groundnut Oil (1 L) packed fresh with FreshMart quality guarantee.',         198.00, 225.00,  65,  93, 4.80, 24, 'https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?w=500', 1, 1, 1, '12% OFF',  1),
  ('prod_28', 'Tata Iodised Salt',           'ટાટા મીઠું',          'cat_rice_dal', 'Rice, Atta & Dal', '1 kg',  'Farm-selected Tata Iodised Salt (1 kg) packed fresh with FreshMart quality guarantee.',             26.00,  28.00, 160,  96, 4.80, 24, 'https://images.unsplash.com/photo-1518110925495-5fe2fda0442c?w=500', 0, 1, 0, NULL,       1),
  ('prod_29', 'Fine Besan Gram Flour',       'ચણાનો લોટ (બેસન)',    'cat_rice_dal', 'Rice, Atta & Dal', '1 kg',  'Farm-selected Fine Besan Gram Flour (1 kg) packed fresh with FreshMart quality guarantee.',        112.00, 128.00,  70,  86, 4.80, 24, 'https://images.unsplash.com/photo-1607672632458-9eb56696346b?w=500', 0, 0, 0, NULL,       1),
  ('prod_30', 'Organic Thick Poha',          'જાડા પૌઆ',            'cat_rice_dal', 'Rice, Atta & Dal', '1 kg',  'Farm-selected Organic Thick Poha (1 kg) packed fresh with FreshMart quality guarantee.',            72.00,  85.00,  95,  89, 4.80, 24, 'https://images.unsplash.com/photo-1536304993881-ff6e9eefa2a6?w=500', 0, 0, 1, '15% OFF',  1),

  -- Personal Care (5)
  ('prod_31', 'Himalaya Neem Face Wash',      'નીમ ફેસ વોશ',         'cat_personal_care', 'Personal Care', '150 ml',    'Farm-selected Himalaya Neem Face Wash (150 ml) packed fresh with FreshMart quality guarantee.',      175.00, 210.00,  50,  88, 4.80, 24, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', 1, 0, 1, '17% OFF',    1),
  ('prod_32', 'Colgate Strong Teeth Paste',   'કોલગેટ ટૂથપેસ્ટ',     'cat_personal_care', 'Personal Care', '200 g',     'Farm-selected Colgate Strong Teeth Paste (200 g) packed fresh with FreshMart quality guarantee.',    118.00, 135.00,  80,  91, 4.80, 24, 'https://images.unsplash.com/photo-1559591937-e682143a24c7?w=500', 0, 1, 0, NULL,         1),
  ('prod_33', 'Dove Cream Beauty Bar (4 Pack)','ડવ સાબુ',            'cat_personal_care', 'Personal Care', '4 × 100 g', 'Farm-selected Dove Cream Beauty Bar (4 Pack) packed fresh with FreshMart quality guarantee.',        235.00, 270.00,  60,  89, 4.80, 24, 'https://images.unsplash.com/photo-1600857062241-98e5dba7f214?w=500', 0, 0, 1, 'VALUE PACK', 1),
  ('prod_34', 'Parachute Pure Coconut Oil',   'નાળિયેર તેલ',         'cat_personal_care', 'Personal Care', '500 ml',    'Farm-selected Parachute Pure Coconut Oil (500 ml) packed fresh with FreshMart quality guarantee.',   215.00, 240.00,  55,  87, 4.80, 24, 'https://images.unsplash.com/photo-1608571423902-eed4a5ad8108?w=500', 0, 1, 0, NULL,         1),
  ('prod_35', 'Dettol Liquid Handwash Refill','ડેટોલ હેન્ડવોશ',      'cat_personal_care', 'Personal Care', '750 ml',    'Farm-selected Dettol Liquid Handwash Refill (750 ml) packed fresh with FreshMart quality guarantee.',145.00, 170.00,  65,  85, 4.80, 24, 'https://images.unsplash.com/photo-1584305574647-0cc949a2bb9f?w=500', 0, 0, 1, '15% OFF',    1),

  -- Household Essentials (5)
  ('prod_36', 'Surf Excel Matic Detergent',   'સર્ફ એક્સેલ ડિટર્જન્ટ', 'cat_household', 'Household Essentials', '2 kg',    'Farm-selected Surf Excel Matic Detergent (2 kg) packed fresh with FreshMart quality guarantee.',     445.00, 510.00,  48,  92, 4.80, 24, 'https://images.unsplash.com/photo-1585421514738-01798e348b17?w=500', 1, 1, 1, 'SAVE ₹65',  1),
  ('prod_37', 'Vim Lemon Dishwash Gel',       'વિમ લિક્વિડ જેલ',       'cat_household', 'Household Essentials', '750 ml',  'Farm-selected Vim Lemon Dishwash Gel (750 ml) packed fresh with FreshMart quality guarantee.',       162.00, 185.00,  70,  90, 4.80, 24, 'https://images.unsplash.com/photo-1563453392212-326f5e854473?w=500', 0, 1, 0, NULL,        1),
  ('prod_38', 'Lizol Floral Floor Cleaner',   'લિઝોલ ફ્લોર ક્લીનર',   'cat_household', 'Household Essentials', '2 L',     'Farm-selected Lizol Floral Floor Cleaner (2 L) packed fresh with FreshMart quality guarantee.',      355.00, 415.00,  45,  86, 4.80, 24, 'https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500', 0, 0, 1, '14% OFF',   1),
  ('prod_39', 'Origami Kitchen Towel Rolls',  'કિચન ટિશ્યુ રોલ',       'cat_household', 'Household Essentials', '4 Rolls', 'Farm-selected Origami Kitchen Towel Rolls (4 Rolls) packed fresh with FreshMart quality guarantee.', 185.00, 220.00,  55,  78, 4.80, 24, 'https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500', 0, 0, 0, NULL,        1),
  ('prod_40', 'FreshMart Garbage Bags',       'ગાર્બેજ બેગ્સ',         'cat_household', 'Household Essentials', '30 Bags', 'Farm-selected FreshMart Garbage Bags (30 Bags) packed fresh with FreshMart quality guarantee.',       98.00, 120.00,  75,  82, 4.80, 24, 'https://images.unsplash.com/photo-1610557892470-55d9e80c0bce?w=500', 0, 0, 1, '18% OFF',   1)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  name_gu = VALUES(name_gu),
  price = VALUES(price),
  mrp = VALUES(mrp),
  stock = VALUES(stock),
  active = VALUES(active);

-- -----------------------------------------------------------------------------
-- 4. Coupons & Eligible Tiers
-- -----------------------------------------------------------------------------
INSERT INTO coupons
  (code, title, description, discount_type, discount_value, max_discount, min_order_amount, eligible_category_id, active)
VALUES
  ('WELCOME50', 'Flat ₹50 Off First Order',          'Save ₹50 on baskets above ₹299',                 'FLAT',     50.00,  50.00, 299.00, NULL,             1),
  ('FRESH10',   '10% Off Fruits & Vegetables',       'Extra 10% off fresh produce (up to ₹100)',       'PERCENT',  10.00, 100.00, 199.00, 'cat_fruits_veg', 1),
  ('WEEKEND15', '15% Weekend Supermarket Saver',     '15% off baskets above ₹799 (max ₹180)',          'PERCENT',  15.00, 180.00, 799.00, NULL,             1),
  ('GOLDONLY',  'Flat ₹120 Off for Gold & Platinum', 'Exclusive reward for Gold & Platinum members',   'FLAT',    120.00, 120.00, 599.00, NULL,             1)
ON DUPLICATE KEY UPDATE
  title = VALUES(title),
  discount_value = VALUES(discount_value),
  active = VALUES(active);

INSERT IGNORE INTO coupon_eligible_tiers (coupon_code, plan_code) VALUES
  ('GOLDONLY', 'GOLD'),
  ('GOLDONLY', 'PLATINUM');

-- -----------------------------------------------------------------------------
-- 5. Demo Member, Host Admin Bootstrap, Testimonials & Sample Orders
-- -----------------------------------------------------------------------------
INSERT INTO users
  (user_id, full_name, email, phone, membership_tier, preferred_language, dark_mode, referral_code)
VALUES
  ('seed_demo_user', 'FreshMart Demo Shopper', 'demo@freshmart.in', '+91 9876543210', 'GOLD', 'en', 0, 'FMDEMO01')
ON DUPLICATE KEY UPDATE
  full_name = VALUES(full_name);

INSERT INTO admin_accounts (user_id, email, role, active)
VALUES ('host_owner_bootstrap', 'pihavaraj@gmail.com', 'SUPER_ADMIN', 1)
ON DUPLICATE KEY UPDATE active = 1;

INSERT INTO reviews
  (review_id, product_id, user_id, author_name, rating, comment, testimonial)
VALUES
  ('test_1', 'STORE_TESTIMONIAL', 'seed_demo_user', 'Meera Patel, Ahmedabad', 5.0, 'FreshMart Gold saves our family over ₹1,200 every month on atta, milk, and fresh vegetables!', 1),
  ('test_2', 'STORE_TESTIMONIAL', 'seed_demo_user', 'Rohan Desai, Surat',     4.9, 'Morning 7AM delivery is always on time and the digital QR card makes store checkout effortless.', 1),
  ('test_3', 'STORE_TESTIMONIAL', 'seed_demo_user', 'Priya Shah, Vadodara',   5.0, 'Love the Gujarati language option and transparent GST invoices for every order.', 1),
  ('test_4', 'STORE_TESTIMONIAL', 'seed_demo_user', 'Karan Joshi, Rajkot',    4.8, 'Adding all 4 family members under one Platinum plan with always-free delivery is unbeatable.', 1)
ON DUPLICATE KEY UPDATE comment = VALUES(comment), rating = VALUES(rating);

INSERT INTO orders
  (order_id, user_id, invoice_number, fulfillment_type, delivery_slot, shipping_address, coupon_code, subtotal, membership_discount, coupon_discount, delivery_fee, gst_amount, total_amount, payment_method, payment_status, status)
VALUES
  ('sample_order_1', 'seed_demo_user', 'FM-100201', 'DELIVERY', 'Today 7AM–10AM', 'Home: 402 Shivalik Enclave, Ahmedabad - 380015', 'WELCOME50', 577.00, 34.62, 50.00, 0.00, 24.62, 517.00, 'RAZORPAY', 'PAID',    'DELIVERED'),
  ('sample_order_2', 'seed_demo_user', 'FM-100202', 'DELIVERY', 'Today 6PM–9PM',  'Home: 12 Gulmohar Park, Surat - 395007',         NULL,        890.00, 89.00,  0.00, 0.00, 40.05, 841.05, 'RAZORPAY', 'PAID',    'OUT_FOR_DELIVERY'),
  ('sample_order_3', 'seed_demo_user', 'FM-100203', 'PICKUP',   'Today 1PM–4PM',  'FreshMart Store Pickup — SG Highway, Ahmedabad', 'FRESH10',   504.00,  0.00, 50.40, 0.00, 22.68, 476.28, 'COD',      'PENDING', 'PLACED')
ON DUPLICATE KEY UPDATE status = VALUES(status);

DELETE FROM order_items WHERE order_id IN ('sample_order_1', 'sample_order_2', 'sample_order_3');
INSERT INTO order_items (order_id, product_id, product_name, unit, unit_price, qty) VALUES
  ('sample_order_1', 'prod_09', 'Amul Taaza Toned Milk',       '1 L',   66.00, 2),
  ('sample_order_1', 'prod_23', 'Aashirvaad Whole Wheat Atta', '10 kg', 445.00, 1),
  ('sample_order_2', 'prod_24', 'India Gate Basmati Rice',     '5 kg',  625.00, 1),
  ('sample_order_2', 'prod_16', 'Wagh Bakri Premium Tea',      '500 g', 265.00, 1),
  ('sample_order_3', 'prod_01', 'Fresh Farm Tomatoes',         '1 kg',  42.00, 2),
  ('sample_order_3', 'prod_08', 'Gir Kesar Mangoes',           '1 kg',  210.00, 2);
