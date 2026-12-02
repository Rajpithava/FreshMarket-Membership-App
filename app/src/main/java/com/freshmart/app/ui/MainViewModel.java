package com.freshmart.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.freshmart.app.core.BaseViewModel;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.AppNotification;
import com.freshmart.app.data.model.CartItem;
import com.freshmart.app.data.model.Category;
import com.freshmart.app.data.model.Coupon;
import com.freshmart.app.data.model.FamilyMember;
import com.freshmart.app.data.model.LoyaltyAccount;
import com.freshmart.app.data.model.MembershipPlan;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.model.PaymentRecord;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.data.model.Review;
import com.freshmart.app.data.model.Subscription;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.di.AppContainer;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Activity-scoped MVVM ViewModel coordinating authenticated Firestore streams,
 * persistent Firestore shopping cart (`carts/{uid}`), live GST totals, coupon validation,
 * auto-seeding empty store catalog for admins, and Razorpay verification callbacks.
 */
public class MainViewModel extends BaseViewModel {

    public static final class CartTotals {
        public final double subtotal;
        public final double membershipDiscount;
        public final double couponDiscount;
        public final double deliveryFee;
        public final double gstAmount;
        public final double grandTotal;
        public final int itemCount;
        public final boolean codEligible;

        public CartTotals(double subtotal, double membershipDiscount, double couponDiscount,
                          double deliveryFee, double gstAmount, double grandTotal, int itemCount) {
            this.subtotal = subtotal;
            this.membershipDiscount = membershipDiscount;
            this.couponDiscount = couponDiscount;
            this.deliveryFee = deliveryFee;
            this.gstAmount = gstAmount;
            this.grandTotal = grandTotal;
            this.itemCount = itemCount;
            this.codEligible = grandTotal > 0 && grandTotal <= 25000.0;
        }
    }

    public static final class PaymentOutcome {
        public final boolean success;
        public final String purpose; // SHOP_ORDER or MEMBERSHIP
        public final String referenceId;
        public final String message;

        public PaymentOutcome(boolean success, String purpose, String referenceId, String message) {
            this.success = success;
            this.purpose = purpose;
            this.referenceId = referenceId;
            this.message = message;
        }
    }

    private final AppContainer container;
    private String activeUid = null;
    private String pendingRazorpayPurpose = null; // SHOP_ORDER or MEMBERSHIP
    private boolean restoringFromFirestore = false;
    private boolean productsLoadedOnce = false;
    private boolean autoSeedAttempted = false;
    private volatile boolean adminVerified = false;

    private final MutableLiveData<UserProfile> userProfile = new MutableLiveData<>();
    private final MutableLiveData<Subscription> subscription = new MutableLiveData<>();
    private final MutableLiveData<LoyaltyAccount> loyalty = new MutableLiveData<>();
    private final MutableLiveData<List<Category>> categories = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Product>> products = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<MembershipPlan>> membershipPlans = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<FamilyMember>> familyMembers = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Order>> orders = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<PaymentRecord>> payments = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Coupon>> coupons = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Review>> testimonials = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<AppNotification>> notifications = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isAdmin = new MutableLiveData<>(false);

    // Cart state (synced with Firestore carts/{uid})
    private final MutableLiveData<List<CartItem>> cartItems = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Coupon> appliedCoupon = new MutableLiveData<>(null);
    private final MutableLiveData<CartTotals> cartTotals = new MutableLiveData<>(
            new CartTotals(0, 0, 0, 0, 0, 0, 0)
    );
    private final MutableLiveData<PaymentOutcome> paymentOutcome = new MutableLiveData<>(null);
    private String fulfillmentType = "DELIVERY";

    public MainViewModel(@NonNull AppContainer container) {
        this.container = container;
    }

    /**
     * Attaches all user-scoped and store-catalog Firestore listeners strictly after Google Sign-In.
     */
    public void startUserSession(@NonNull String uid) {
        if (uid.isBlank() || uid.equals(activeUid)) return;
        stopUserSession();
        activeUid = uid;
        productsLoadedOnce = false;
        autoSeedAttempted = false;
        adminVerified = false;

        trackIfNonNull(container.getUserRepository().observeCurrentUser(new DataCallback<>() {
            @Override public void onSuccess(@Nullable UserProfile data) { userProfile.postValue(data); }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getSubscriptionRepository().observeMySubscription(new DataCallback<>() {
            @Override public void onSuccess(@Nullable Subscription data) {
                subscription.postValue(data);
                recalculateCart(false);
            }
            @Override public void onError(@NonNull String message) { /* Optional before first purchase */ }
        }));

        trackIfNonNull(container.getLoyaltyRepository().observeMyLoyalty(new DataCallback<>() {
            @Override public void onSuccess(@Nullable LoyaltyAccount data) { loyalty.postValue(data); }
            @Override public void onError(@NonNull String message) { /* Optional before first award */ }
        }));

        trackIfNonNull(container.getCartRepository().observeMyCart(new DataCallback<>() {
            @Override public void onSuccess(@Nullable Map<String, Object> data) {
                reconstructCartFromFirestore(data);
            }
            @Override public void onError(@NonNull String message) { /* Optional before first item */ }
        }));

        trackIfNonNull(container.getCategoryRepository().observeCategories(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<Category> data) {
                categories.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getProductRepository().observeProducts(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<Product> data) {
                List<Product> list = data != null ? data : new ArrayList<>();
                productsLoadedOnce = true;
                products.postValue(list);
                maybeAutoSeedCatalog();
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getMembershipPlanRepository().observePlans(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<MembershipPlan> data) {
                membershipPlans.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getFamilyMemberRepository().observeFamilyMembers(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<FamilyMember> data) {
                familyMembers.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getOrderRepository().observeMyOrders(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<Order> data) {
                orders.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getPaymentRepository().observeMyPayments(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<PaymentRecord> data) {
                payments.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        }));

        trackIfNonNull(container.getCouponRepository().observeCoupons(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<Coupon> data) {
                coupons.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { /* ignore */ }
        }));

        trackIfNonNull(container.getReviewRepository().observeTestimonials(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<Review> data) {
                testimonials.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { /* ignore */ }
        }));

        trackIfNonNull(container.getNotificationRepository().observeMyNotifications(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<AppNotification> data) {
                notifications.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { /* ignore */ }
        }));

        container.getAuthRepository().checkAdminAccess(new DataCallback<>() {
            @Override public void onSuccess(@Nullable Boolean data) {
                boolean admin = Boolean.TRUE.equals(data);
                adminVerified = admin;
                isAdmin.postValue(admin);
                if (admin) {
                    maybeAutoSeedCatalog();
                }
            }
            @Override public void onError(@NonNull String message) {
                adminVerified = false;
                isAdmin.postValue(false);
            }
        });
    }

    private void maybeAutoSeedCatalog() {
        if (autoSeedAttempted || !productsLoadedOnce) return;
        if (!adminVerified) return;
        List<Product> current = products.getValue();
        if (current != null && !current.isEmpty()) return;
        autoSeedAttempted = true;
        container.getCatalogSeeder().seedAllCatalogData(new DataCallback<>() {
            @Override public void onSuccess(@Nullable String msg) {
                if (msg != null) toastMessage.postValue(msg);
            }
            @Override public void onError(@NonNull String message) {
                // Silent fallback; user can also tap manual Seed button
            }
        });
    }

    public void seedCatalogNow(@NonNull DataCallback<String> callback) {
        if (!container.getAuthRepository().isSignedIn()) {
            String msg = "Please sign in with your Google Host account first before loading products into Firebase.";
            toastMessage.postValue(msg);
            callback.onError(msg);
            return;
        }
        loading.postValue(true);
        container.getCatalogSeeder().seedAllCatalogData(new DataCallback<>() {
            @Override public void onSuccess(@Nullable String data) {
                loading.postValue(false);
                if (data != null) toastMessage.postValue(data);
                callback.onSuccess(data);
            }
            @Override public void onError(@NonNull String message) {
                loading.postValue(false);
                toastMessage.postValue(message);
                callback.onError(message);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void reconstructCartFromFirestore(@Nullable Map<String, Object> doc) {
        if (doc == null) return;
        restoringFromFirestore = true;
        try {
            Object rawItems = doc.get("items");
            List<CartItem> restored = new ArrayList<>();
            List<Product> catalog = products.getValue() != null ? products.getValue() : new ArrayList<>();
            if (rawItems instanceof List<?> list) {
                for (Object entry : list) {
                    if (!(entry instanceof Map<?, ?> map)) continue;
                    String pid = map.get("productId") != null ? String.valueOf(map.get("productId")) : "";
                    int qty = map.get("qty") instanceof Number n ? n.intValue() : 1;
                    if (pid.isBlank() || qty <= 0) continue;

                    Product matched = null;
                    for (Product p : catalog) {
                        if (pid.equals(p.getId())) {
                            matched = p;
                            break;
                        }
                    }
                    if (matched == null) {
                        matched = new Product();
                        matched.setId(pid);
                        matched.setName(map.get("name") != null ? String.valueOf(map.get("name")) : "FreshMart Item");
                        matched.setUnit(map.get("unit") != null ? String.valueOf(map.get("unit")) : "1 pack");
                        matched.setPrice(map.get("price") instanceof Number n ? n.doubleValue() : 0.0);
                        matched.setStock(map.get("stock") instanceof Number n ? n.intValue() : 50);
                        matched.setCategoryId(map.get("categoryId") != null ? String.valueOf(map.get("categoryId")) : "");
                        matched.setImageUrl(map.get("imageUrl") != null ? String.valueOf(map.get("imageUrl")) : "");
                        matched.setActive(true);
                    }
                    restored.add(new CartItem(matched, qty));
                }
            }
            if (doc.get("fulfillmentType") != null) {
                String ft = String.valueOf(doc.get("fulfillmentType"));
                fulfillmentType = "PICKUP".equalsIgnoreCase(ft) ? "PICKUP" : "DELIVERY";
            }
            cartItems.postValue(restored);
            recalculateCartFromList(restored, false);
        } finally {
            restoringFromFirestore = false;
        }
    }

    /**
     * Detaches all Firestore listeners and resets session state before sign-out.
     */
    public void stopUserSession() {
        clearListeners();
        activeUid = null;
        productsLoadedOnce = false;
        autoSeedAttempted = false;
        adminVerified = false;
        userProfile.setValue(null);
        subscription.setValue(null);
        loyalty.setValue(null);
        isAdmin.setValue(false);
        orders.setValue(new ArrayList<>());
        payments.setValue(new ArrayList<>());
        familyMembers.setValue(new ArrayList<>());
        notifications.setValue(new ArrayList<>());
        cartItems.setValue(new ArrayList<>());
        appliedCoupon.setValue(null);
        cartTotals.setValue(new CartTotals(0, 0, 0, 0, 0, 0, 0));
    }

    private void trackIfNonNull(@Nullable ListenerRegistration reg) {
        if (reg != null) trackListener(reg);
    }

    // ==================== CART & COUPON OPERATIONS ====================

    public void addToCart(@NonNull Product product) {
        if (product.getStock() <= 0) {
            toastMessage.setValue("This item is currently out of stock.");
            return;
        }
        List<CartItem> current = new ArrayList<>(cartItems.getValue() != null ? cartItems.getValue() : new ArrayList<>());
        for (CartItem item : current) {
            if (item.getProduct() != null && product.getId() != null && product.getId().equals(item.getProduct().getId())) {
                if (item.getQuantity() < product.getStock()) {
                    item.setQuantity(item.getQuantity() + 1);
                    cartItems.setValue(current);
                    recalculateCart(true);
                    toastMessage.setValue("Updated quantity in basket (synced to Firebase)");
                } else {
                    toastMessage.setValue("Maximum available stock reached");
                }
                return;
            }
        }
        current.add(new CartItem(product, 1));
        cartItems.setValue(current);
        recalculateCart(true);
        toastMessage.setValue("Added " + product.getName() + " to basket");
    }

    public void updateCartQuantity(@NonNull String productId, int delta) {
        List<CartItem> current = new ArrayList<>(cartItems.getValue() != null ? cartItems.getValue() : new ArrayList<>());
        for (int i = 0; i < current.size(); i++) {
            CartItem item = current.get(i);
            if (item.getProduct() != null && productId.equals(item.getProduct().getId())) {
                int nextQty = item.getQuantity() + delta;
                if (nextQty <= 0) {
                    current.remove(i);
                } else if (nextQty <= item.getProduct().getStock()) {
                    item.setQuantity(nextQty);
                } else {
                    toastMessage.setValue("Only " + item.getProduct().getStock() + " left in stock");
                }
                break;
            }
        }
        cartItems.setValue(current);
        recalculateCart(true);
    }

    public void removeFromCart(@NonNull String productId) {
        List<CartItem> current = new ArrayList<>(cartItems.getValue() != null ? cartItems.getValue() : new ArrayList<>());
        current.removeIf(item -> item.getProduct() != null && productId.equals(item.getProduct().getId()));
        cartItems.setValue(current);
        recalculateCart(true);
    }

    public void clearCart() {
        cartItems.setValue(new ArrayList<>());
        appliedCoupon.setValue(null);
        recalculateCartFromList(new ArrayList<>(), false);
        if (activeUid != null) {
            container.getCartRepository().clearCartDocument();
        }
    }

    public void setFulfillmentType(@NonNull String type) {
        this.fulfillmentType = "PICKUP".equalsIgnoreCase(type) ? "PICKUP" : "DELIVERY";
        recalculateCart(true);
    }

    public void applyCouponCode(@NonNull String code) {
        String trimmed = code.trim().toUpperCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            toastMessage.setValue("Please enter a coupon code.");
            return;
        }
        container.getCouponRepository().getCouponByCode(trimmed, new DataCallback<>() {
            @Override
            public void onSuccess(@Nullable Coupon coupon) {
                if (coupon == null || !coupon.isActive()) {
                    toastMessage.postValue("Invalid or expired coupon code.");
                    return;
                }
                double sub = computeRawSubtotal();
                if (sub < coupon.getMinOrderAmount()) {
                    toastMessage.postValue("Minimum order of " + CurrencyUtils.formatInr(coupon.getMinOrderAmount()) + " required.");
                    return;
                }
                if (!coupon.getEligibleTiers().isEmpty()) {
                    Subscription activeSub = subscription.getValue();
                    String tier = activeSub != null && activeSub.isCurrentlyActive() ? activeSub.getPlanCode() : "BASIC";
                    if (!coupon.getEligibleTiers().contains(tier)) {
                        toastMessage.postValue("Coupon " + coupon.getCode() + " is exclusive to " + coupon.getEligibleTiers() + " members.");
                        return;
                    }
                }
                appliedCoupon.postValue(coupon);
                recalculateCartWithCoupon(coupon, true);
                toastMessage.postValue("Coupon " + coupon.getCode() + " applied!");
            }

            @Override
            public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void removeCoupon() {
        appliedCoupon.setValue(null);
        recalculateCartWithCoupon(null, true);
    }

    private double computeRawSubtotal() {
        double sum = 0.0;
        List<CartItem> items = cartItems.getValue();
        if (items != null) {
            for (CartItem item : items) sum += item.getLineTotal();
        }
        return CurrencyUtils.round2(sum);
    }

    public void recalculateCart() {
        recalculateCart(false);
    }

    private void recalculateCart(boolean persistToFirestore) {
        List<CartItem> items = cartItems.getValue() != null ? cartItems.getValue() : new ArrayList<>();
        recalculateCartFromList(items, persistToFirestore);
    }

    private void recalculateCartWithCoupon(@Nullable Coupon couponOverride, boolean persistToFirestore) {
        List<CartItem> items = cartItems.getValue() != null ? cartItems.getValue() : new ArrayList<>();
        recalculateCartInternal(items, couponOverride, persistToFirestore);
    }

    private void recalculateCartFromList(@NonNull List<CartItem> items, boolean persistToFirestore) {
        recalculateCartInternal(items, appliedCoupon.getValue(), persistToFirestore);
    }

    private void recalculateCartInternal(@NonNull List<CartItem> items, @Nullable Coupon coupon, boolean persistToFirestore) {
        int count = 0;
        double subtotal = 0.0;
        for (CartItem item : items) {
            count += item.getQuantity();
            subtotal += item.getLineTotal();
        }
        subtotal = CurrencyUtils.round2(subtotal);

        Subscription sub = subscription.getValue();
        double membershipPct = (sub != null && sub.isCurrentlyActive()) ? sub.getDiscountPercent() : 0.0;
        double membershipDiscount = CurrencyUtils.round2(subtotal * (membershipPct / 100.0));

        double couponDiscount = 0.0;
        if (coupon != null && subtotal >= coupon.getMinOrderAmount()) {
            double eligibleAmount = subtotal;
            if (!coupon.getEligibleCategoryId().isBlank()) {
                eligibleAmount = 0.0;
                for (CartItem item : items) {
                    if (item.getProduct() != null &&
                            coupon.getEligibleCategoryId().equals(item.getProduct().getCategoryId())) {
                        eligibleAmount += item.getLineTotal();
                    }
                }
            }
            if ("PERCENT".equalsIgnoreCase(coupon.getDiscountType())) {
                couponDiscount = CurrencyUtils.round2(eligibleAmount * (coupon.getDiscountValue() / 100.0));
                if (coupon.getMaxDiscount() > 0) {
                    couponDiscount = Math.min(couponDiscount, coupon.getMaxDiscount());
                }
            } else {
                couponDiscount = Math.min(eligibleAmount, coupon.getDiscountValue());
            }
        }

        double taxable = Math.max(0.0, CurrencyUtils.round2(subtotal - membershipDiscount - couponDiscount));
        boolean freeDel = "PICKUP".equals(fulfillmentType)
                || subtotal == 0.0
                || subtotal >= 499.0
                || (sub != null && sub.isCurrentlyActive() && (sub.isFreeDelivery() || sub.isPriorityDelivery()));
        double deliveryFee = freeDel ? 0.0 : 29.0;
        double gst = CurrencyUtils.calculateGst5Percent(taxable);
        double grandTotal = CurrencyUtils.round2(taxable + deliveryFee + gst);

        CartTotals totals = new CartTotals(subtotal, membershipDiscount, couponDiscount, deliveryFee, gst, grandTotal, count);
        cartTotals.postValue(totals);

        if (persistToFirestore && !restoringFromFirestore && activeUid != null) {
            String couponCode = coupon != null ? coupon.getCode() : "";
            container.getCartRepository().saveCart(
                    buildCartItemMapsFrom(items),
                    couponCode,
                    fulfillmentType,
                    totals.subtotal,
                    totals.membershipDiscount,
                    totals.couponDiscount,
                    totals.deliveryFee,
                    totals.gstAmount,
                    totals.grandTotal,
                    totals.itemCount
            );
        }
    }

    // ==================== WISHLIST ====================

    public void toggleWishlist(@NonNull String productId) {
        UserProfile profile = userProfile.getValue();
        List<String> current = new ArrayList<>(profile != null ? profile.getWishlistIds() : new ArrayList<>());
        if (current.contains(productId)) {
            current.remove(productId);
        } else {
            current.add(productId);
        }
        container.getUserRepository().updateWishlist(current, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue(current.contains(productId) ? "Saved to wishlist" : "Removed from wishlist");
            }
            @Override public void onError(@NonNull String message) { toastMessage.postValue(message); }
        });
    }

    // ==================== RAZORPAY SERVER VERIFICATION BRIDGE ====================

    public void setPendingRazorpayPurpose(@NonNull String purpose) {
        this.pendingRazorpayPurpose = purpose;
    }

    public void onRazorpaySuccess(
            @NonNull String razorpayOrderId,
            @NonNull String razorpayPaymentId,
            @NonNull String razorpaySignature
    ) {
        loading.postValue(true);
        String purpose = pendingRazorpayPurpose != null ? pendingRazorpayPurpose : "SHOP_ORDER";
        DataCallback<Map<String, Object>> verifyCallback = new DataCallback<>() {
            @Override
            public void onSuccess(@Nullable Map<String, Object> data) {
                loading.postValue(false);
                String refId = data != null && data.get("orderId") != null ? String.valueOf(data.get("orderId"))
                        : (data != null && data.get("membershipId") != null ? String.valueOf(data.get("membershipId")) : razorpayPaymentId);
                if ("SHOP_ORDER".equals(purpose)) {
                    clearCart();
                }
                paymentOutcome.postValue(new PaymentOutcome(true, purpose, refId, "Payment verified by server."));
            }

            @Override
            public void onError(@NonNull String message) {
                loading.postValue(false);
                paymentOutcome.postValue(new PaymentOutcome(false, purpose, "", "Server verification failed: " + message));
            }
        };

        if ("MEMBERSHIP".equals(purpose)) {
            container.getFunctionsRepository().verifyMembershipPayment(
                    razorpayOrderId, razorpayPaymentId, razorpaySignature, verifyCallback
            );
        } else {
            container.getFunctionsRepository().verifyShopPayment(
                    razorpayOrderId, razorpayPaymentId, razorpaySignature, verifyCallback
            );
        }
    }

    public void onRazorpayFailure(int code, @NonNull String description) {
        String purpose = pendingRazorpayPurpose != null ? pendingRazorpayPurpose : "SHOP_ORDER";
        paymentOutcome.postValue(new PaymentOutcome(false, purpose, "", "Payment cancelled or failed (" + code + "): " + description));
    }

    public void clearPaymentOutcome() {
        paymentOutcome.setValue(null);
    }

    public List<Map<String, Object>> buildCartItemMaps() {
        List<CartItem> items = cartItems.getValue();
        return buildCartItemMapsFrom(items != null ? items : new ArrayList<>());
    }

    private List<Map<String, Object>> buildCartItemMapsFrom(@NonNull List<CartItem> items) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (CartItem ci : items) {
            if (ci.getProduct() == null) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("productId", ci.getProduct().getId());
            m.put("name", ci.getProduct().getName());
            m.put("unit", ci.getProduct().getUnit());
            m.put("price", ci.getProduct().getPrice());
            m.put("qty", ci.getQuantity());
            m.put("stock", ci.getProduct().getStock());
            m.put("categoryId", ci.getProduct().getCategoryId());
            m.put("imageUrl", ci.getProduct().getImageUrl());
            list.add(m);
        }
        return list;
    }

    // ==================== GETTERS ====================

    public LiveData<UserProfile> getUserProfile() { return userProfile; }
    public LiveData<Subscription> getSubscription() { return subscription; }
    public LiveData<LoyaltyAccount> getLoyalty() { return loyalty; }
    public LiveData<List<Category>> getCategories() { return categories; }
    public LiveData<List<Product>> getProducts() { return products; }
    public LiveData<List<MembershipPlan>> getMembershipPlans() { return membershipPlans; }
    public LiveData<List<FamilyMember>> getFamilyMembers() { return familyMembers; }
    public LiveData<List<Order>> getOrders() { return orders; }
    public LiveData<List<PaymentRecord>> getPayments() { return payments; }
    public LiveData<List<Coupon>> getCoupons() { return coupons; }
    public LiveData<List<Review>> getTestimonials() { return testimonials; }
    public LiveData<List<AppNotification>> getNotifications() { return notifications; }
    public LiveData<Boolean> getIsAdmin() { return isAdmin; }
    public LiveData<List<CartItem>> getCartItems() { return cartItems; }
    public LiveData<Coupon> getAppliedCoupon() { return appliedCoupon; }
    public LiveData<CartTotals> getCartTotals() { return cartTotals; }
    public LiveData<PaymentOutcome> getPaymentOutcome() { return paymentOutcome; }
}
