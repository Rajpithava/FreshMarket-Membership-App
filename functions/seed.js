/**
 * FreshMart Firestore Database Seeder (Node.js 20)
 * Seeds 6 categories, 40 realistic Indian grocery items (English + Gujarati),
 * 4 membership plans, 4 coupons, 4 testimonials, and 3 sample orders.
 *
 * Usage:
 *   export GOOGLE_APPLICATION_CREDENTIALS="/path/to/serviceAccountKey.json"
 *   node seed.js
 */
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

const DB_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-683530da-40b3-45c5-b560-d531b4f663c6";
const app = admin.initializeApp();
const db = getFirestore(app, DB_ID);

const CATEGORIES = [
  { id: "cat_fruits_veg", name: "Fruits & Vegetables", nameGu: "ફળો અને શાકભાજી", iconKey: "veg", displayOrder: 1, imageUrl: "https://images.unsplash.com/photo-1542838132-92c53300491e?w=400" },
  { id: "cat_dairy_bakery", name: "Dairy & Bakery", nameGu: "ડેરી અને બેકરી", iconKey: "dairy", displayOrder: 2, imageUrl: "https://images.unsplash.com/photo-1550583724-b2692b85b150?w=400" },
  { id: "cat_snacks_bev", name: "Snacks & Beverages", nameGu: "નાસ્તો અને પીણાં", iconKey: "snacks", displayOrder: 3, imageUrl: "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=400" },
  { id: "cat_rice_dal", name: "Rice, Atta & Dal", nameGu: "ચોખા, લોટ અને દાળ", iconKey: "staples", displayOrder: 4, imageUrl: "https://images.unsplash.com/photo-1586201375761-83865001e31c?w=400" },
  { id: "cat_personal_care", name: "Personal Care", nameGu: "પર્સનલ કેર", iconKey: "care", displayOrder: 5, imageUrl: "https://images.unsplash.com/photo-1556228720-195a672e8a03?w=400" },
  { id: "cat_household", name: "Household Essentials", nameGu: "ઘરગથ્થુ જરૂરિયાતો", iconKey: "home", displayOrder: 6, imageUrl: "https://images.unsplash.com/photo-1585421514738-01798e348b17?w=400" },
];

const PRODUCTS = [
  // Fruits & Vegetables (8)
  ["prod_01", "Fresh Farm Tomatoes", "તાજા ટામેટા", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 42, 55, 80, 95, true, true, true, "24% OFF", "https://images.unsplash.com/photo-1546094096-0df4bcaaa337?w=500"],
  ["prod_02", "Red Nashik Onions", "નાસિક ડુંગળી", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 38, 48, 120, 98, true, true, false, "", "https://images.unsplash.com/photo-1508747703725-719777637510?w=500"],
  ["prod_03", "Fresh Agra Potatoes", "તાજા બટાકા", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 32, 40, 140, 96, false, true, false, "", "https://images.unsplash.com/photo-1518977676601-b53f82aba655?w=500"],
  ["prod_04", "Shimla Red Apples", "શિમલા સફરજન", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 165, 195, 50, 88, true, false, true, "FRESH", "https://images.unsplash.com/photo-1560806887-1e4cd0b6cbd6?w=500"],
  ["prod_05", "Robusta Bananas", "કેળા", "cat_fruits_veg", "Fruits & Vegetables", "1 dozen", 58, 70, 90, 92, false, true, false, "", "https://images.unsplash.com/photo-1571771894821-ce9b6c11b08e?w=500"],
  ["prod_06", "Green Coriander Bunch", "તાજી કોથમીર", "cat_fruits_veg", "Fruits & Vegetables", "200 g", 18, 25, 65, 84, false, false, true, "DEAL", "https://images.unsplash.com/photo-1591857177580-dc82b9ac4e1e?w=500"],
  ["prod_07", "Organic Baby Spinach", "તાજી પાલક", "cat_fruits_veg", "Fruits & Vegetables", "250 g", 28, 35, 55, 76, false, false, false, "", "https://images.unsplash.com/photo-1576045057995-568f588f82fb?w=500"],
  ["prod_08", "Gir Kesar Mangoes", "ગીર કેસર કેરી", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 210, 250, 35, 99, true, true, true, "SEASONAL", "https://images.unsplash.com/photo-1553279768-865429fa0078?w=500"],

  // Dairy & Bakery (7)
  ["prod_09", "Amul Taaza Toned Milk", "અમૂલ તાઝા દૂધ", "cat_dairy_bakery", "Dairy & Bakery", "1 L", 66, 68, 150, 100, true, true, false, "", "https://images.unsplash.com/photo-1563636619-e9143da7973b?w=500"],
  ["prod_10", "Amul Pasteurised Butter", "અમૂલ માખણ", "cat_dairy_bakery", "Dairy & Bakery", "500 g", 275, 290, 60, 94, true, true, true, "SAVE ₹15", "https://images.unsplash.com/photo-1589985270826-4b7bb135bc9d?w=500"],
  ["prod_11", "Fresh Malai Paneer", "તાજું મલાઈ પનીર", "cat_dairy_bakery", "Dairy & Bakery", "200 g", 92, 105, 70, 91, true, false, true, "12% OFF", "https://images.unsplash.com/photo-1631452180519-c014fe946bc7?w=500"],
  ["prod_12", "Amul Masti Dahi Cup", "અમૂલ મસ્તી દહીં", "cat_dairy_bakery", "Dairy & Bakery", "400 g", 35, 38, 90, 89, false, true, false, "", "https://images.unsplash.com/photo-1488477181946-6428a0291777?w=500"],
  ["prod_13", "Whole Wheat Brown Bread", "બ્રાઉન બ્રેડ", "cat_dairy_bakery", "Dairy & Bakery", "400 g", 48, 52, 65, 85, false, false, false, "", "https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500"],
  ["prod_14", "Amul Pure Cow Ghee", "અમૂલ શુદ્ધ ગાયનું ઘી", "cat_dairy_bakery", "Dairy & Bakery", "1 L", 645, 690, 40, 93, true, true, true, "HOT DEAL", "https://images.unsplash.com/photo-1615485290382-441e4d049cb5?w=500"],
  ["prod_15", "Cheese Slices Pack", "ચીઝ સ્લાઈસ", "cat_dairy_bakery", "Dairy & Bakery", "200 g", 138, 150, 55, 80, false, false, false, "", "https://images.unsplash.com/photo-1552767059-ce182ead6c1b?w=500"],

  // Snacks & Beverages (7)
  ["prod_16", "Wagh Bakri Premium Tea", "વાઘ બકરી ચા", "cat_snacks_bev", "Snacks & Beverages", "500 g", 265, 290, 75, 97, true, true, true, "POPULAR", "https://images.unsplash.com/photo-1564890369478-c89ca6d9cde9?w=500"],
  ["prod_17", "Nescafe Classic Coffee", "નેસ્કેફે કોફી", "cat_snacks_bev", "Snacks & Beverages", "100 g", 320, 355, 45, 86, false, false, true, "10% OFF", "https://images.unsplash.com/photo-1559056199-641a0ac8b55e?w=500"],
  ["prod_18", "Gujarati Masala Khakhra", "મસાલા ખાખરા", "cat_snacks_bev", "Snacks & Beverages", "200 g", 65, 75, 85, 92, true, true, false, "", "https://images.unsplash.com/photo-1601050690597-df0568f70950?w=500"],
  ["prod_19", "Haldiram Aloo Bhujia", "આલુ ભુજીયા", "cat_snacks_bev", "Snacks & Beverages", "400 g", 108, 120, 80, 90, false, true, false, "", "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=500"],
  ["prod_20", "Real Mixed Fruit Juice", "મિક્સ ફ્રૂટ જ્યુસ", "cat_snacks_bev", "Snacks & Beverages", "1 L", 112, 130, 60, 83, false, false, true, "14% OFF", "https://images.unsplash.com/photo-1600271886742-f049cd451bba?w=500"],
  ["prod_21", "Parle-G Gold Biscuits", "પારલે-જી બિસ્કિટ", "cat_snacks_bev", "Snacks & Beverages", "800 g", 85, 95, 110, 95, false, true, false, "", "https://images.unsplash.com/photo-1558961363-fa8fdf82db35?w=500"],
  ["prod_22", "Roasted California Almonds", "શેકેલી બદામ", "cat_snacks_bev", "Snacks & Beverages", "250 g", 245, 295, 42, 87, true, false, true, "17% OFF", "https://images.unsplash.com/photo-1508061253366-f7da158b6d46?w=500"],

  // Rice, Atta & Dal (8)
  ["prod_23", "Aashirvaad Whole Wheat Atta", "ઘઉંનો લોટ", "cat_rice_dal", "Rice, Atta & Dal", "10 kg", 445, 495, 70, 100, true, true, true, "SAVE ₹50", "https://images.unsplash.com/photo-1574323347407-f5e1ad6d020b?w=500"],
  ["prod_24", "India Gate Basmati Rice", "બાસમતી ચોખા", "cat_rice_dal", "Rice, Atta & Dal", "5 kg", 625, 710, 55, 98, true, true, true, "12% OFF", "https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500"],
  ["prod_25", "Unpolished Toor Dal", "તુવેર દાળ", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 168, 190, 90, 94, false, true, false, "", "https://images.unsplash.com/photo-1585996746458-8276c8974238?w=500"],
  ["prod_26", "Yellow Moong Dal", "મગની દાળ", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 136, 155, 85, 88, false, false, false, "", "https://images.unsplash.com/photo-1615485500704-8e990f9900f7?w=500"],
  ["prod_27", "Fortune Groundnut Oil", "સીંગતેલ", "cat_rice_dal", "Rice, Atta & Dal", "1 L", 198, 225, 65, 93, true, true, true, "12% OFF", "https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?w=500"],
  ["prod_28", "Tata Iodised Salt", "ટાટા મીઠું", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 26, 28, 160, 96, false, true, false, "", "https://images.unsplash.com/photo-1518110925495-5fe2fda0442c?w=500"],
  ["prod_29", "Fine Besan Gram Flour", "ચણાનો લોટ (બેસન)", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 112, 128, 70, 86, false, false, false, "", "https://images.unsplash.com/photo-1607672632458-9eb56696346b?w=500"],
  ["prod_30", "Organic Thick Poha", "જાડા પૌઆ", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 72, 85, 95, 89, false, false, true, "15% OFF", "https://images.unsplash.com/photo-1536304993881-ff6e9eefa2a6?w=500"],

  // Personal Care (5)
  ["prod_31", "Himalaya Neem Face Wash", "નીમ ફેસ વોશ", "cat_personal_care", "Personal Care", "150 ml", 175, 210, 50, 88, true, false, true, "17% OFF", "https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500"],
  ["prod_32", "Colgate Strong Teeth Paste", "કોલગેટ ટૂથપેસ્ટ", "cat_personal_care", "Personal Care", "200 g", 118, 135, 80, 91, false, true, false, "", "https://images.unsplash.com/photo-1559591937-e682143a24c7?w=500"],
  ["prod_33", "Dove Cream Beauty Bar (Pack of 4)", "ડવ સાબુ", "cat_personal_care", "Personal Care", "4 × 100 g", 235, 270, 60, 89, false, false, true, "VALUE PACK", "https://images.unsplash.com/photo-1600857062241-98e5dba7f214?w=500"],
  ["prod_34", "Parachute Pure Coconut Oil", "નાળિયેર તેલ", "cat_personal_care", "Personal Care", "500 ml", 215, 240, 55, 87, false, true, false, "", "https://images.unsplash.com/photo-1608571423902-eed4a5ad8108?w=500"],
  ["prod_35", "Dettol Liquid Handwash Refill", "ડેટોલ હેન્ડવોશ", "cat_personal_care", "Personal Care", "750 ml", 145, 170, 65, 85, false, false, true, "15% OFF", "https://images.unsplash.com/photo-1584305574647-0cc949a2bb9f?w=500"],

  // Household Essentials (5)
  ["prod_36", "Surf Excel Matic Detergent", "સર્ફ એક્સેલ ડિટર્જન્ટ", "cat_household", "Household Essentials", "2 kg", 445, 510, 48, 92, true, true, true, "SAVE ₹65", "https://images.unsplash.com/photo-1585421514738-01798e348b17?w=500"],
  ["prod_37", "Vim Lemon Dishwash Gel", "વિમ લિક્વિડ જેલ", "cat_household", "Household Essentials", "750 ml", 162, 185, 70, 90, false, true, false, "", "https://images.unsplash.com/photo-1563453392212-326f5e854473?w=500"],
  ["prod_38", "Lizol Floral Floor Cleaner", "લિઝોલ ફ્લોર ક્લીનર", "cat_household", "Household Essentials", "2 L", 355, 415, 45, 86, false, false, true, "14% OFF", "https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500"],
  ["prod_39", "Origami Kitchen Towel Rolls", "કિચન ટિશ્યુ રોલ", "cat_household", "Household Essentials", "4 Rolls", 185, 220, 55, 78, false, false, false, "", "https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500"],
  ["prod_40", "FreshMart Heavy-Duty Garbage Bags", "ગાર્બેજ બેગ્સ", "cat_household", "Household Essentials", "30 Bags", 98, 120, 75, 82, false, false, true, "18% OFF", "https://images.unsplash.com/photo-1610557892470-55d9e80c0bce?w=500"],
];

const PLANS = [
  { id: "BASIC", code: "BASIC", name: "Basic", monthlyPrice: 0, discountPercent: 0, cashbackPercent: 0, freeDelivery: false, includedFamilyMembers: 4, extraMemberMonthlyFee: 79, tagline: "Free starter club membership with digital QR card", perks: ["Digital QR Membership Card", "Earn loyalty points on orders"], displayOrder: 1 },
  { id: "BRONZE", code: "BRONZE", name: "Bronze", monthlyPrice: 49, discountPercent: 2, cashbackPercent: 0.5, freeDelivery: false, includedFamilyMembers: 4, extraMemberMonthlyFee: 79, tagline: "Everyday value tier for smart grocery shoppers", perks: ["2% instant store discount", "0.5% cashback wallet reward", "Up to 4 family members included"], displayOrder: 2 },
  { id: "SILVER", code: "SILVER", name: "Silver", monthlyPrice: 99, discountPercent: 3, cashbackPercent: 1, freeDelivery: false, includedFamilyMembers: 4, extraMemberMonthlyFee: 79, tagline: "Smart savings for weekly grocery runs", perks: ["3% instant store discount", "1% cashback wallet reward", "Up to 4 family members included"], displayOrder: 3 },
  { id: "GOLD", code: "GOLD", name: "Gold", monthlyPrice: 199, discountPercent: 6, cashbackPercent: 2, freeDelivery: false, includedFamilyMembers: 4, extraMemberMonthlyFee: 79, tagline: "Most popular plan for Indian families", perks: ["6% instant store discount", "2% cashback on every basket", "Exclusive GOLDONLY coupon access"], displayOrder: 4 },
  { id: "PLATINUM", code: "PLATINUM", name: "Platinum", monthlyPrice: 349, discountPercent: 10, cashbackPercent: 4, freeDelivery: true, includedFamilyMembers: 4, extraMemberMonthlyFee: 79, tagline: "Maximum savings + always-free doorstep delivery", perks: ["10% instant store discount", "4% cashback on every order", "Always FREE home delivery with priority slots"], displayOrder: 5 },
];

const COUPONS = [
  { code: "WELCOME50", title: "Flat ₹50 Off First Order", description: "Save ₹50 on baskets above ₹299", discountType: "FLAT", discountValue: 50, maxDiscount: 50, minOrderAmount: 299, eligibleCategoryId: "", eligibleTiers: [], active: true },
  { code: "FRESH10", title: "10% Off Fruits & Vegetables", description: "Extra 10% off fresh produce (up to ₹100)", discountType: "PERCENT", discountValue: 10, maxDiscount: 100, minOrderAmount: 199, eligibleCategoryId: "cat_fruits_veg", eligibleTiers: [], active: true },
  { code: "WEEKEND15", title: "15% Weekend Supermarket Saver", description: "15% off baskets above ₹799 (max ₹180)", discountType: "PERCENT", discountValue: 15, maxDiscount: 180, minOrderAmount: 799, eligibleCategoryId: "", eligibleTiers: [], active: true },
  { code: "GOLDONLY", title: "Flat ₹120 Off for Gold & Platinum", description: "Exclusive reward for Gold & Platinum members", discountType: "FLAT", discountValue: 120, maxDiscount: 120, minOrderAmount: 599, eligibleCategoryId: "", eligibleTiers: ["GOLD", "PLATINUM"], active: true },
];

const TESTIMONIALS = [
  { id: "test_1", productId: "STORE_TESTIMONIAL", userId: "seed", authorName: "Meera Patel, Ahmedabad", rating: 5.0, comment: "FreshMart Gold saves our family over ₹1,200 every month on atta, milk, and fresh vegetables!", testimonial: true },
  { id: "test_2", productId: "STORE_TESTIMONIAL", userId: "seed", authorName: "Rohan Desai, Surat", rating: 4.9, comment: "Morning 7AM delivery is always on time and the digital QR card makes store checkout effortless.", testimonial: true },
  { id: "test_3", productId: "STORE_TESTIMONIAL", userId: "seed", authorName: "Priya Shah, Vadodara", rating: 5.0, comment: "Love the Gujarati language option and transparent GST invoices for every order.", testimonial: true },
  { id: "test_4", productId: "STORE_TESTIMONIAL", userId: "seed", authorName: "Karan Joshi, Rajkot", rating: 4.8, comment: "Adding all 4 family members under one Platinum plan with always-free delivery is unbeatable.", testimonial: true },
];

const SAMPLE_ORDERS = [
  { id: "sample_order_1", userId: "seed_demo_user", invoiceNumber: "FM-100201", items: [{ productId: "prod_09", name: "Amul Taaza Toned Milk", unit: "1 L", price: 66, qty: 2 }, { productId: "prod_23", name: "Aashirvaad Whole Wheat Atta", unit: "10 kg", price: 445, qty: 1 }], fulfillmentType: "DELIVERY", deliverySlot: "Today 7AM–10AM", shippingAddress: "Home: 402 Shivalik Enclave, Ahmedabad - 380015", couponCode: "WELCOME50", subtotal: 577, membershipDiscount: 34.62, couponDiscount: 50, deliveryFee: 0, gstAmount: 24.62, totalAmount: 517, paymentMethod: "RAZORPAY", paymentStatus: "PAID", status: "DELIVERED" },
  { id: "sample_order_2", userId: "seed_demo_user", invoiceNumber: "FM-100202", items: [{ productId: "prod_24", name: "India Gate Basmati Rice", unit: "5 kg", price: 625, qty: 1 }, { productId: "prod_16", name: "Wagh Bakri Premium Tea", unit: "500 g", price: 265, qty: 1 }], fulfillmentType: "DELIVERY", deliverySlot: "Today 6PM–9PM", shippingAddress: "Home: 12 Gulmohar Park, Surat - 395007", couponCode: "", subtotal: 890, membershipDiscount: 89, couponDiscount: 0, deliveryFee: 0, gstAmount: 40.05, totalAmount: 841.05, paymentMethod: "RAZORPAY", paymentStatus: "PAID", status: "OUT_FOR_DELIVERY" },
  { id: "sample_order_3", userId: "seed_demo_user", invoiceNumber: "FM-100203", items: [{ productId: "prod_01", name: "Fresh Farm Tomatoes", unit: "1 kg", price: 42, qty: 2 }, { productId: "prod_08", name: "Gir Kesar Mangoes", unit: "1 kg", price: 210, qty: 2 }], fulfillmentType: "PICKUP", deliverySlot: "Today 1PM–4PM", shippingAddress: "FreshMart Store Pickup — SG Highway, Ahmedabad", couponCode: "FRESH10", subtotal: 504, membershipDiscount: 0, couponDiscount: 50.4, deliveryFee: 0, gstAmount: 22.68, totalAmount: 476.28, paymentMethod: "COD", paymentStatus: "PENDING", status: "PLACED" },
];

async function runSeed() {
  console.log(`Seeding FreshMart Firestore database: ${DB_ID}`);
  const batch = db.batch();

  for (const c of CATEGORIES) {
    batch.set(db.collection("categories").doc(c.id), { ...c, active: true, createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() });
  }

  for (const p of PRODUCTS) {
    const [id, name, nameGu, categoryId, categoryName, unit, price, mrp, stock, popularity, featured, bestSeller, onOffer, offerBadge, imageUrl] = p;
    batch.set(db.collection("products").doc(id), {
      name, nameGu, categoryId, categoryName, unit,
      description: `Farm-selected ${name} (${unit}) packed fresh for FreshMart households with quality guarantee.`,
      price, mrp, stock, popularity, ratingAvg: 4.8, ratingCount: 24,
      imageUrl, galleryUrls: [imageUrl], featured, bestSeller, onOffer, offerBadge, active: true,
      createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
    });
  }

  for (const plan of PLANS) {
    batch.set(db.collection("membershipPlans").doc(plan.id), { ...plan, active: true, updatedAt: FieldValue.serverTimestamp() });
  }

  for (const coupon of COUPONS) {
    batch.set(db.collection("coupons").doc(coupon.code), { ...coupon, createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() });
  }

  for (const t of TESTIMONIALS) {
    batch.set(db.collection("reviews").doc(t.id), { ...t, createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() });
  }

  for (const o of SAMPLE_ORDERS) {
    batch.set(db.collection("orders").doc(o.id), { ...o, createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() });
  }

  await batch.commit();
  console.log("Successfully seeded 6 categories, 40 Indian grocery items, 4 plans, 4 coupons, 4 testimonials, and 3 sample orders!");
}

runSeed().catch((err) => {
  console.error("Seed failed:", err);
  process.exit(1);
});
