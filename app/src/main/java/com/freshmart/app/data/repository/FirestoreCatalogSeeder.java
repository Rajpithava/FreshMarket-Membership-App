package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Seeds the live Cloud Firestore database directly from the app (Host/Admin authorized)
 * with 6 grocery categories, 40 realistic Indian grocery products, 5 membership plans
 * (Basic, Bronze, Silver, Gold, Platinum), 4 coupons, and 4 store testimonials.
 *
 * Permanent fixes enforced here:
 * 1. Verifies active Firebase Authentication + refreshes ID token before any write.
 * 2. Verifies Host/Admin authorization up front with clear actionable messages.
 * 3. Checks existing Firestore documents first so duplicate items are NEVER re-uploaded.
 * 4. Commits missing records in chunked WriteBatches (<= 12 docs/batch) so Firestore's
 *    20 exists()/get() rule-call limit per batch is never exceeded.
 */
public class FirestoreCatalogSeeder {
    private static final String HOST_OWNER_EMAIL = "pihavaraj@gmail.com";
    private static final int BATCH_CHUNK_SIZE = 12;

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    private static final class PendingWrite {
        final DocumentReference ref;
        final Map<String, Object> data;

        PendingWrite(@NonNull DocumentReference ref, @NonNull Map<String, Object> data) {
            this.ref = ref;
            this.data = data;
        }
    }

    public FirestoreCatalogSeeder(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    public void seedAllCatalogData(@NonNull DataCallback<String> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError("Please sign in with your Google Host account first before loading products into Firebase.");
            return;
        }

        // Refresh ID token first so email_verified & custom admin claims are guaranteed fresh for Firestore rules.
        user.getIdToken(true)
                .addOnSuccessListener(tokenResult -> {
                    Map<String, Object> claims = tokenResult.getClaims();
                    boolean hasAdminClaim = Boolean.TRUE.equals(claims.get("admin"));
                    boolean isVerifiedOwner = HOST_OWNER_EMAIL.equalsIgnoreCase(user.getEmail())
                            && user.isEmailVerified();

                    if (hasAdminClaim || isVerifiedOwner) {
                        inspectExistingAndSeedMissing(user.getUid(), callback);
                    } else {
                        // Fallback check against server-managed adminAccounts/{uid}
                        db.collection("adminAccounts").document(user.getUid()).get()
                                .addOnSuccessListener(adminDoc -> {
                                    if (adminDoc.exists() && Boolean.TRUE.equals(adminDoc.getBoolean("active"))) {
                                        inspectExistingAndSeedMissing(user.getUid(), callback);
                                    } else {
                                        String signedEmail = user.getEmail() != null ? user.getEmail() : "current account";
                                        callback.onError("Signed in as " + signedEmail
                                                + ". Only the verified Host account (" + HOST_OWNER_EMAIL
                                                + ") or an authorized Admin can load the store catalog into Firebase.");
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    String signedEmail = user.getEmail() != null ? user.getEmail() : "current account";
                                    callback.onError("Signed in as " + signedEmail
                                            + ". Only the verified Host account (" + HOST_OWNER_EMAIL
                                            + ") can upload catalog data to Firebase.");
                                });
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        "Unable to verify your Firebase sign-in session. Please sign in again and retry."
                ));
    }

    private void inspectExistingAndSeedMissing(@NonNull String uid, @NonNull DataCallback<String> callback) {
        Task<QuerySnapshot> catsTask = db.collection("categories").get();
        Task<QuerySnapshot> prodsTask = db.collection("products").get();
        Task<QuerySnapshot> plansTask = db.collection("membershipPlans").get();
        Task<QuerySnapshot> couponsTask = db.collection("coupons").get();
        Task<QuerySnapshot> reviewsTask = db.collection("reviews").whereEqualTo("testimonial", true).get();

        Tasks.whenAllComplete(catsTask, prodsTask, plansTask, couponsTask, reviewsTask)
                .addOnSuccessListener(unused -> {
                    Set<String> existingCatIds = collectIds(catsTask);
                    Set<String> existingProdIds = collectIds(prodsTask);
                    Set<String> existingProdNames = collectNormalizedField(prodsTask, "name");
                    Set<String> existingPlanIds = collectIds(plansTask);
                    Set<String> existingCouponIds = collectIds(couponsTask);
                    Set<String> existingReviewIds = collectIds(reviewsTask);

                    List<PendingWrite> pendingWrites = new ArrayList<>();
                    int addedCats = 0;
                    int addedProds = 0;
                    int addedPlans = 0;
                    int addedCoupons = 0;
                    int addedReviews = 0;
                    int skippedCount = 0;

                    // 1. 6 Grocery Categories (skip duplicates by ID)
                    Object[][] categories = {
                            {"cat_fruits_veg", "Fruits & Vegetables", "ફળો અને શાકભાજી", "veg", 1, "https://images.unsplash.com/photo-1542838132-92c53300491e?w=400"},
                            {"cat_dairy_bakery", "Dairy & Bakery", "ડેરી અને બેકરી", "dairy", 2, "https://images.unsplash.com/photo-1550583724-b2692b85b150?w=400"},
                            {"cat_snacks_bev", "Snacks & Beverages", "નાસ્તો અને પીણાં", "snacks", 3, "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=400"},
                            {"cat_rice_dal", "Rice, Atta & Dal", "ચોખા, લોટ અને દાળ", "staples", 4, "https://images.unsplash.com/photo-1586201375761-83865001e31c?w=400"},
                            {"cat_personal_care", "Personal Care", "પર્સનલ કેર", "care", 5, "https://images.unsplash.com/photo-1556228720-195a672e8a03?w=400"},
                            {"cat_household", "Household Essentials", "ઘરગથ્થુ જરૂરિયાતો", "home", 6, "https://images.unsplash.com/photo-1585421514738-01798e348b17?w=400"}
                    };

                    for (Object[] c : categories) {
                        String id = (String) c[0];
                        if (existingCatIds.contains(id)) {
                            skippedCount++;
                            continue;
                        }
                        Map<String, Object> map = new HashMap<>();
                        map.put("name", c[1]);
                        map.put("nameGu", c[2]);
                        map.put("iconKey", c[3]);
                        map.put("displayOrder", c[4]);
                        map.put("imageUrl", c[5]);
                        map.put("active", true);
                        map.put("createdAt", FieldValue.serverTimestamp());
                        map.put("updatedAt", FieldValue.serverTimestamp());
                        pendingWrites.add(new PendingWrite(db.collection("categories").document(id), map));
                        addedCats++;
                    }

                    // 2. 40 Realistic Indian Grocery Products (skip duplicates by ID or normalized name)
                    Object[][] products = {
                            // Fruits & Vegetables (8)
                            {"prod_01", "Fresh Farm Tomatoes", "તાજા ટામેટા", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 42.0, 55.0, 80, 95, true, true, true, "24% OFF", "https://images.unsplash.com/photo-1546094096-0df4bcaaa337?w=500"},
                            {"prod_02", "Red Nashik Onions", "નાસિક ડુંગળી", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 38.0, 48.0, 120, 98, true, true, false, "", "https://images.unsplash.com/photo-1508747703725-719777637510?w=500"},
                            {"prod_03", "Fresh Agra Potatoes", "તાજા બટાકા", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 32.0, 40.0, 140, 96, false, true, false, "", "https://images.unsplash.com/photo-1518977676601-b53f82aba655?w=500"},
                            {"prod_04", "Shimla Red Apples", "શિમલા સફરજન", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 165.0, 195.0, 50, 88, true, false, true, "FRESH", "https://images.unsplash.com/photo-1560806887-1e4cd0b6cbd6?w=500"},
                            {"prod_05", "Robusta Bananas", "કેળા", "cat_fruits_veg", "Fruits & Vegetables", "1 dozen", 58.0, 70.0, 90, 92, false, true, false, "", "https://images.unsplash.com/photo-1571771894821-ce9b6c11b08e?w=500"},
                            {"prod_06", "Green Coriander Bunch", "તાજી કોથમીર", "cat_fruits_veg", "Fruits & Vegetables", "200 g", 18.0, 25.0, 65, 84, false, false, true, "DEAL", "https://images.unsplash.com/photo-1591857177580-dc82b9ac4e1e?w=500"},
                            {"prod_07", "Organic Baby Spinach", "તાજી પાલક", "cat_fruits_veg", "Fruits & Vegetables", "250 g", 28.0, 35.0, 55, 76, false, false, false, "", "https://images.unsplash.com/photo-1576045057995-568f588f82fb?w=500"},
                            {"prod_08", "Gir Kesar Mangoes", "ગીર કેસર કેરી", "cat_fruits_veg", "Fruits & Vegetables", "1 kg", 210.0, 250.0, 35, 99, true, true, true, "SEASONAL", "https://images.unsplash.com/photo-1553279768-865429fa0078?w=500"},

                            // Dairy & Bakery (7)
                            {"prod_09", "Amul Taaza Toned Milk", "અમૂલ તાઝા દૂધ", "cat_dairy_bakery", "Dairy & Bakery", "1 L", 66.0, 68.0, 150, 100, true, true, false, "", "https://images.unsplash.com/photo-1563636619-e9143da7973b?w=500"},
                            {"prod_10", "Amul Pasteurised Butter", "અમૂલ માખણ", "cat_dairy_bakery", "Dairy & Bakery", "500 g", 275.0, 290.0, 60, 94, true, true, true, "SAVE ₹15", "https://images.unsplash.com/photo-1589985270826-4b7bb135bc9d?w=500"},
                            {"prod_11", "Fresh Malai Paneer", "તાજું મલાઈ પનીર", "cat_dairy_bakery", "Dairy & Bakery", "200 g", 92.0, 105.0, 70, 91, true, false, true, "12% OFF", "https://images.unsplash.com/photo-1631452180519-c014fe946bc7?w=500"},
                            {"prod_12", "Amul Masti Dahi Cup", "અમૂલ મસ્તી દહીં", "cat_dairy_bakery", "Dairy & Bakery", "400 g", 35.0, 38.0, 90, 89, false, true, false, "", "https://images.unsplash.com/photo-1488477181946-6428a0291777?w=500"},
                            {"prod_13", "Whole Wheat Brown Bread", "બ્રાઉન બ્રેડ", "cat_dairy_bakery", "Dairy & Bakery", "400 g", 48.0, 52.0, 65, 85, false, false, false, "", "https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500"},
                            {"prod_14", "Amul Pure Cow Ghee", "અમૂલ શુદ્ધ ગાયનું ઘી", "cat_dairy_bakery", "Dairy & Bakery", "1 L", 645.0, 690.0, 40, 93, true, true, true, "HOT DEAL", "https://images.unsplash.com/photo-1615485290382-441e4d049cb5?w=500"},
                            {"prod_15", "Cheese Slices Pack", "ચીઝ સ્લાઈસ", "cat_dairy_bakery", "Dairy & Bakery", "200 g", 138.0, 150.0, 55, 80, false, false, false, "", "https://images.unsplash.com/photo-1552767059-ce182ead6c1b?w=500"},

                            // Snacks & Beverages (7)
                            {"prod_16", "Wagh Bakri Premium Tea", "વાઘ બકરી ચા", "cat_snacks_bev", "Snacks & Beverages", "500 g", 265.0, 290.0, 75, 97, true, true, true, "POPULAR", "https://images.unsplash.com/photo-1564890369478-c89ca6d9cde9?w=500"},
                            {"prod_17", "Nescafe Classic Coffee", "નેસ્કેફે કોફી", "cat_snacks_bev", "Snacks & Beverages", "100 g", 320.0, 355.0, 45, 86, false, false, true, "10% OFF", "https://images.unsplash.com/photo-1559056199-641a0ac8b55e?w=500"},
                            {"prod_18", "Gujarati Masala Khakhra", "મસાલા ખાખરા", "cat_snacks_bev", "Snacks & Beverages", "200 g", 65.0, 75.0, 85, 92, true, true, false, "", "https://images.unsplash.com/photo-1601050690597-df0568f70950?w=500"},
                            {"prod_19", "Haldiram Aloo Bhujia", "આલુ ભુજીયા", "cat_snacks_bev", "Snacks & Beverages", "400 g", 108.0, 120.0, 80, 90, false, true, false, "", "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=500"},
                            {"prod_20", "Real Mixed Fruit Juice", "મિક્સ ફ્રૂટ જ્યુસ", "cat_snacks_bev", "Snacks & Beverages", "1 L", 112.0, 130.0, 60, 83, false, false, true, "14% OFF", "https://images.unsplash.com/photo-1600271886742-f049cd451bba?w=500"},
                            {"prod_21", "Parle-G Gold Biscuits", "પારલે-જી બિસ્કિટ", "cat_snacks_bev", "Snacks & Beverages", "800 g", 85.0, 95.0, 110, 95, false, true, false, "", "https://images.unsplash.com/photo-1558961363-fa8fdf82db35?w=500"},
                            {"prod_22", "Roasted California Almonds", "શેકેલી બદામ", "cat_snacks_bev", "Snacks & Beverages", "250 g", 245.0, 295.0, 42, 87, true, false, true, "17% OFF", "https://images.unsplash.com/photo-1508061253366-f7da158b6d46?w=500"},

                            // Rice, Atta & Dal (8)
                            {"prod_23", "Aashirvaad Whole Wheat Atta", "ઘઉંનો લોટ", "cat_rice_dal", "Rice, Atta & Dal", "10 kg", 445.0, 495.0, 70, 100, true, true, true, "SAVE ₹50", "https://images.unsplash.com/photo-1574323347407-f5e1ad6d020b?w=500"},
                            {"prod_24", "India Gate Basmati Rice", "બાસમતી ચોખા", "cat_rice_dal", "Rice, Atta & Dal", "5 kg", 625.0, 710.0, 55, 98, true, true, true, "12% OFF", "https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500"},
                            {"prod_25", "Unpolished Toor Dal", "તુવેર દાળ", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 168.0, 190.0, 90, 94, false, true, false, "", "https://images.unsplash.com/photo-1585996746458-8276c8974238?w=500"},
                            {"prod_26", "Yellow Moong Dal", "મગની દાળ", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 136.0, 155.0, 85, 88, false, false, false, "", "https://images.unsplash.com/photo-1615485500704-8e990f9900f7?w=500"},
                            {"prod_27", "Fortune Groundnut Oil", "સીંગતેલ", "cat_rice_dal", "Rice, Atta & Dal", "1 L", 198.0, 225.0, 65, 93, true, true, true, "12% OFF", "https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?w=500"},
                            {"prod_28", "Tata Iodised Salt", "ટાટા મીઠું", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 26.0, 28.0, 160, 96, false, true, false, "", "https://images.unsplash.com/photo-1518110925495-5fe2fda0442c?w=500"},
                            {"prod_29", "Fine Besan Gram Flour", "ચણાનો લોટ (બેસન)", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 112.0, 128.0, 70, 86, false, false, false, "", "https://images.unsplash.com/photo-1607672632458-9eb56696346b?w=500"},
                            {"prod_30", "Organic Thick Poha", "જાડા પૌઆ", "cat_rice_dal", "Rice, Atta & Dal", "1 kg", 72.0, 85.0, 95, 89, false, false, true, "15% OFF", "https://images.unsplash.com/photo-1536304993881-ff6e9eefa2a6?w=500"},

                            // Personal Care (5)
                            {"prod_31", "Himalaya Neem Face Wash", "નીમ ફેસ વોશ", "cat_personal_care", "Personal Care", "150 ml", 175.0, 210.0, 50, 88, true, false, true, "17% OFF", "https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500"},
                            {"prod_32", "Colgate Strong Teeth Paste", "કોલગેટ ટૂથપેસ્ટ", "cat_personal_care", "Personal Care", "200 g", 118.0, 135.0, 80, 91, false, true, false, "", "https://images.unsplash.com/photo-1559591937-e682143a24c7?w=500"},
                            {"prod_33", "Dove Cream Beauty Bar (4 Pack)", "ડવ સાબુ", "cat_personal_care", "Personal Care", "4 × 100 g", 235.0, 270.0, 60, 89, false, false, true, "VALUE PACK", "https://images.unsplash.com/photo-1600857062241-98e5dba7f214?w=500"},
                            {"prod_34", "Parachute Pure Coconut Oil", "નાળિયેર તેલ", "cat_personal_care", "Personal Care", "500 ml", 215.0, 240.0, 55, 87, false, true, false, "", "https://images.unsplash.com/photo-1608571423902-eed4a5ad8108?w=500"},
                            {"prod_35", "Dettol Liquid Handwash Refill", "ડેટોલ હેન્ડવોશ", "cat_personal_care", "Personal Care", "750 ml", 145.0, 170.0, 65, 85, false, false, true, "15% OFF", "https://images.unsplash.com/photo-1584305574647-0cc949a2bb9f?w=500"},

                            // Household Essentials (5)
                            {"prod_36", "Surf Excel Matic Detergent", "સર્ફ એક્સેલ ડિટર્જન્ટ", "cat_household", "Household Essentials", "2 kg", 445.0, 510.0, 48, 92, true, true, true, "SAVE ₹65", "https://images.unsplash.com/photo-1585421514738-01798e348b17?w=500"},
                            {"prod_37", "Vim Lemon Dishwash Gel", "વિમ લિક્વિડ જેલ", "cat_household", "Household Essentials", "750 ml", 162.0, 185.0, 70, 90, false, true, false, "", "https://images.unsplash.com/photo-1563453392212-326f5e854473?w=500"},
                            {"prod_38", "Lizol Floral Floor Cleaner", "લિઝોલ ફ્લોર ક્લીનર", "cat_household", "Household Essentials", "2 L", 355.0, 415.0, 45, 86, false, false, true, "14% OFF", "https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500"},
                            {"prod_39", "Origami Kitchen Towel Rolls", "કિચન ટિશ્યુ રોલ", "cat_household", "Household Essentials", "4 Rolls", 185.0, 220.0, 55, 78, false, false, false, "", "https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500"},
                            {"prod_40", "FreshMart Garbage Bags", "ગાર્બેજ બેગ્સ", "cat_household", "Household Essentials", "30 Bags", 98.0, 120.0, 75, 82, false, false, true, "18% OFF", "https://images.unsplash.com/photo-1610557892470-55d9e80c0bce?w=500"}
                    };

                    for (Object[] p : products) {
                        String id = (String) p[0];
                        String nameKey = ((String) p[1]).trim().toLowerCase(Locale.ROOT);
                        if (existingProdIds.contains(id) || existingProdNames.contains(nameKey)) {
                            skippedCount++;
                            continue;
                        }
                        Map<String, Object> m = new HashMap<>();
                        m.put("name", p[1]);
                        m.put("nameGu", p[2]);
                        m.put("categoryId", p[3]);
                        m.put("categoryName", p[4]);
                        m.put("unit", p[5]);
                        m.put("description", "Farm-selected " + p[1] + " (" + p[5] + ") packed fresh with FreshMart quality guarantee.");
                        m.put("price", p[6]);
                        m.put("mrp", p[7]);
                        m.put("stock", p[8]);
                        m.put("popularity", p[9]);
                        m.put("ratingAvg", 4.8);
                        m.put("ratingCount", 24);
                        m.put("imageUrl", p[14]);
                        m.put("galleryUrls", List.of(p[14]));
                        m.put("featured", p[10]);
                        m.put("bestSeller", p[11]);
                        m.put("onOffer", p[12]);
                        if (!((String) p[13]).isEmpty()) m.put("offerBadge", p[13]);
                        m.put("active", true);
                        m.put("createdAt", FieldValue.serverTimestamp());
                        m.put("updatedAt", FieldValue.serverTimestamp());
                        pendingWrites.add(new PendingWrite(db.collection("products").document(id), m));
                        addedProds++;
                    }

                    // 3. 5 Membership Plans (skip duplicates by code)
                    addedPlans += queuePlanIfMissing(pendingWrites, existingPlanIds, "BASIC", "Basic", 0.0, 0.0, 0.0, false, 1,
                            "Free starter membership with Digital QR Card",
                            List.of("Digital QR Membership Card", "Earn loyalty points on every purchase"));
                    addedPlans += queuePlanIfMissing(pendingWrites, existingPlanIds, "BRONZE", "Bronze", 49.0, 2.0, 0.5, false, 2,
                            "Everyday value tier for smart grocery shoppers",
                            List.of("2% instant store discount", "0.5% cashback wallet reward", "Up to 4 family members included"));
                    addedPlans += queuePlanIfMissing(pendingWrites, existingPlanIds, "SILVER", "Silver", 99.0, 3.0, 1.0, false, 3,
                            "Smart savings for weekly household baskets",
                            List.of("3% instant store discount", "1% cashback wallet reward", "Up to 4 family members included"));
                    addedPlans += queuePlanIfMissing(pendingWrites, existingPlanIds, "GOLD", "Gold", 199.0, 6.0, 2.0, false, 4,
                            "Most popular membership for Indian families",
                            List.of("6% instant store discount", "2% cashback on every order", "Exclusive GOLDONLY coupon access"));
                    addedPlans += queuePlanIfMissing(pendingWrites, existingPlanIds, "PLATINUM", "Platinum", 349.0, 10.0, 4.0, true, 5,
                            "VIP rewards + always FREE home delivery",
                            List.of("10% instant store discount", "4% cashback wallet reward", "Always FREE delivery + priority slots"));

                    // 4. 4 Coupons (skip duplicates by code)
                    addedCoupons += queueCouponIfMissing(pendingWrites, existingCouponIds, "WELCOME50", "Flat ₹50 Off", "Save ₹50 on baskets above ₹299", "FLAT", 50.0, 50.0, 299.0, "", List.of());
                    addedCoupons += queueCouponIfMissing(pendingWrites, existingCouponIds, "FRESH10", "10% Off Fruits & Veg", "Extra 10% off produce (max ₹100)", "PERCENT", 10.0, 100.0, 199.0, "cat_fruits_veg", List.of());
                    addedCoupons += queueCouponIfMissing(pendingWrites, existingCouponIds, "WEEKEND15", "15% Weekend Saver", "15% off baskets above ₹799 (max ₹180)", "PERCENT", 15.0, 180.0, 799.0, "", List.of());
                    addedCoupons += queueCouponIfMissing(pendingWrites, existingCouponIds, "GOLDONLY", "Flat ₹120 Off VIP", "Exclusive for Gold & Platinum members", "FLAT", 120.0, 120.0, 599.0, "", List.of("GOLD", "PLATINUM"));

                    // 5. 4 Store Testimonials (skip duplicates by ID)
                    addedReviews += queueTestimonialIfMissing(pendingWrites, existingReviewIds, "test_1", uid, "Meera Patel, Ahmedabad", 5.0, "FreshMart Gold saves our family over ₹1,200 every month on atta, milk, and fresh vegetables!");
                    addedReviews += queueTestimonialIfMissing(pendingWrites, existingReviewIds, "test_2", uid, "Rohan Desai, Surat", 4.9, "Morning 7AM delivery is always on time and the digital QR card makes checkout effortless.");
                    addedReviews += queueTestimonialIfMissing(pendingWrites, existingReviewIds, "test_3", uid, "Priya Shah, Vadodara", 5.0, "Love the Gujarati language option and transparent GST invoices for every order.");
                    addedReviews += queueTestimonialIfMissing(pendingWrites, existingReviewIds, "test_4", uid, "Karan Joshi, Rajkot", 4.8, "Bronze to Platinum membership flexibility with 4 family slots is unbeatable.");

                    if (pendingWrites.isEmpty()) {
                        callback.onSuccess("All 6 categories, 40 products, 5 membership plans & 4 coupons are already in Firebase (0 duplicates created).");
                        return;
                    }

                    final String successSummary = "Loaded " + addedCats + " categories, "
                            + addedProds + " products, "
                            + addedPlans + " membership plans, "
                            + addedCoupons + " coupons & "
                            + addedReviews + " testimonials into Firebase!"
                            + (skippedCount > 0 ? " (" + skippedCount + " existing item(s) kept without duplication)" : "");

                    commitInChunks(pendingWrites, 0, successSummary, callback);
                });
    }

    private void commitInChunks(
            @NonNull List<PendingWrite> writes,
            int startIndex,
            @NonNull String successSummary,
            @NonNull DataCallback<String> callback
    ) {
        if (startIndex >= writes.size()) {
            callback.onSuccess(successSummary);
            return;
        }
        int endIndex = Math.min(startIndex + BATCH_CHUNK_SIZE, writes.size());
        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            PendingWrite pw = writes.get(i);
            batch.set(pw.ref, pw.data);
        }
        batch.commit()
                .addOnSuccessListener(unused -> commitInChunks(writes, endIndex, successSummary, callback))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, "catalog_seed_chunk_" + startIndex);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to upload catalog into Firebase."));
                });
    }

    private Set<String> collectIds(@NonNull Task<QuerySnapshot> task) {
        Set<String> ids = new HashSet<>();
        if (task.isSuccessful() && task.getResult() != null) {
            for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                ids.add(doc.getId());
            }
        }
        return ids;
    }

    private Set<String> collectNormalizedField(@NonNull Task<QuerySnapshot> task, @NonNull String field) {
        Set<String> values = new HashSet<>();
        if (task.isSuccessful() && task.getResult() != null) {
            for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                String v = doc.getString(field);
                if (v != null && !v.isBlank()) {
                    values.add(v.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return values;
    }

    private int queuePlanIfMissing(
            List<PendingWrite> writes, Set<String> existingIds, String code, String name, double price,
            double discount, double cashback, boolean freeDel, int order, String tagline, List<String> perks
    ) {
        if (existingIds.contains(code)) return 0;
        Map<String, Object> m = new HashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("monthlyPrice", price);
        m.put("discountPercent", discount);
        m.put("cashbackPercent", cashback);
        m.put("freeDelivery", freeDel);
        m.put("includedFamilyMembers", 4);
        m.put("extraMemberMonthlyFee", 79.0);
        m.put("tagline", tagline);
        m.put("perks", perks);
        m.put("displayOrder", order);
        m.put("active", true);
        m.put("updatedAt", FieldValue.serverTimestamp());
        writes.add(new PendingWrite(db.collection("membershipPlans").document(code), m));
        return 1;
    }

    private int queueCouponIfMissing(
            List<PendingWrite> writes, Set<String> existingIds, String code, String title, String desc,
            String type, double value, double maxDisc, double minOrder, String catId, List<String> tiers
    ) {
        if (existingIds.contains(code)) return 0;
        Map<String, Object> m = new HashMap<>();
        m.put("code", code);
        m.put("title", title);
        m.put("description", desc);
        m.put("discountType", type);
        m.put("discountValue", value);
        m.put("maxDiscount", maxDisc);
        m.put("minOrderAmount", minOrder);
        if (!catId.isEmpty()) m.put("eligibleCategoryId", catId);
        if (!tiers.isEmpty()) m.put("eligibleTiers", tiers);
        m.put("active", true);
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("updatedAt", FieldValue.serverTimestamp());
        writes.add(new PendingWrite(db.collection("coupons").document(code), m));
        return 1;
    }

    private int queueTestimonialIfMissing(
            List<PendingWrite> writes, Set<String> existingIds, String id, String uid,
            String author, double rating, String comment
    ) {
        if (existingIds.contains(id)) return 0;
        Map<String, Object> m = new HashMap<>();
        m.put("productId", "STORE_TESTIMONIAL");
        m.put("userId", uid);
        m.put("authorName", author);
        m.put("rating", rating);
        m.put("comment", comment);
        m.put("testimonial", true);
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("updatedAt", FieldValue.serverTimestamp());
        writes.add(new PendingWrite(db.collection("reviews").document(id), m));
        return 1;
    }
}
