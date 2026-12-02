package com.freshmart.app.di;

import android.content.Context;

import androidx.annotation.NonNull;

import com.freshmart.app.R;
import com.freshmart.app.core.FreshMartPrefs;
import com.freshmart.app.data.repository.AdminAccountRepository;
import com.freshmart.app.data.repository.AuthRepository;
import com.freshmart.app.data.repository.CartRepository;
import com.freshmart.app.data.repository.CategoryRepository;
import com.freshmart.app.data.repository.CouponRepository;
import com.freshmart.app.data.repository.FamilyMemberRepository;
import com.freshmart.app.data.repository.FirestoreCatalogSeeder;
import com.freshmart.app.data.repository.FunctionsRepository;
import com.freshmart.app.data.repository.LoyaltyRepository;
import com.freshmart.app.data.repository.MembershipPlanRepository;
import com.freshmart.app.data.repository.NotificationRepository;
import com.freshmart.app.data.repository.OrderRepository;
import com.freshmart.app.data.repository.PaymentRepository;
import com.freshmart.app.data.repository.PendingOrderRepository;
import com.freshmart.app.data.repository.ProductRepository;
import com.freshmart.app.data.repository.ReviewRepository;
import com.freshmart.app.data.repository.SubscriptionRepository;
import com.freshmart.app.data.repository.UserRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.PersistentCacheSettings;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.storage.FirebaseStorage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manual Dependency Injection container providing singleton Firebase SDK instances
 * (bound strictly to R.string.firestore_database_id and asia-south1 Cloud Functions)
 * and all Firestore repositories.
 */
public class AppContainer {
    private final Context appContext;
    private final ExecutorService executorService;
    private final FreshMartPrefs prefs;

    private final FirebaseFirestore firestore;
    private final FirebaseAuth firebaseAuth;
    private volatile FirebaseFunctions firebaseFunctions;
    private final FirebaseStorage firebaseStorage;

    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final MembershipPlanRepository membershipPlanRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PendingOrderRepository pendingOrderRepository;
    private final LoyaltyRepository loyaltyRepository;
    private final CouponRepository couponRepository;
    private final ReviewRepository reviewRepository;
    private final NotificationRepository notificationRepository;
    private final AdminAccountRepository adminAccountRepository;
    private final AuthRepository authRepository;
    private volatile FunctionsRepository functionsRepository;
    private final FirestoreCatalogSeeder catalogSeeder;

    public AppContainer(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.executorService = Executors.newFixedThreadPool(4);
        this.prefs = new FreshMartPrefs(appContext);

        // CRITICAL: Always bind Firestore to the named database ID from firebase_applet_config.xml
        String databaseId = appContext.getString(R.string.firestore_database_id);
        this.firestore = FirebaseFirestore.getInstance(databaseId);
        FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build();
        this.firestore.setFirestoreSettings(settings);

        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firebaseStorage = FirebaseStorage.getInstance();

        this.userRepository = new UserRepository(firestore, firebaseAuth);
        this.cartRepository = new CartRepository(firestore, firebaseAuth);
        this.categoryRepository = new CategoryRepository(firestore, firebaseAuth);
        this.productRepository = new ProductRepository(firestore, firebaseAuth, firebaseStorage);
        this.membershipPlanRepository = new MembershipPlanRepository(firestore, firebaseAuth);
        this.subscriptionRepository = new SubscriptionRepository(firestore, firebaseAuth);
        this.familyMemberRepository = new FamilyMemberRepository(firestore, firebaseAuth);
        this.orderRepository = new OrderRepository(firestore, firebaseAuth);
        this.paymentRepository = new PaymentRepository(firestore, firebaseAuth);
        this.pendingOrderRepository = new PendingOrderRepository(firestore, firebaseAuth);
        this.loyaltyRepository = new LoyaltyRepository(firestore, firebaseAuth);
        this.couponRepository = new CouponRepository(firestore, firebaseAuth);
        this.reviewRepository = new ReviewRepository(firestore, firebaseAuth);
        this.notificationRepository = new NotificationRepository(firestore, firebaseAuth);
        this.adminAccountRepository = new AdminAccountRepository(firestore, firebaseAuth);
        this.authRepository = new AuthRepository(firebaseAuth, userRepository, adminAccountRepository, executorService);
        this.catalogSeeder = new FirestoreCatalogSeeder(firestore, firebaseAuth);
    }

    @NonNull public ExecutorService getExecutorService() { return executorService; }
    @NonNull public FreshMartPrefs getPrefs() { return prefs; }
    @NonNull public FirebaseFirestore getFirestore() { return firestore; }
    @NonNull public FirebaseAuth getFirebaseAuth() { return firebaseAuth; }
    @NonNull public synchronized FirebaseFunctions getFirebaseFunctions() {
        if (firebaseFunctions == null) {
            firebaseFunctions = FirebaseFunctions.getInstance("asia-south1");
        }
        return firebaseFunctions;
    }

    @NonNull public UserRepository getUserRepository() { return userRepository; }
    @NonNull public CartRepository getCartRepository() { return cartRepository; }
    @NonNull public CategoryRepository getCategoryRepository() { return categoryRepository; }
    @NonNull public ProductRepository getProductRepository() { return productRepository; }
    @NonNull public MembershipPlanRepository getMembershipPlanRepository() { return membershipPlanRepository; }
    @NonNull public SubscriptionRepository getSubscriptionRepository() { return subscriptionRepository; }
    @NonNull public FamilyMemberRepository getFamilyMemberRepository() { return familyMemberRepository; }
    @NonNull public OrderRepository getOrderRepository() { return orderRepository; }
    @NonNull public PaymentRepository getPaymentRepository() { return paymentRepository; }
    @NonNull public PendingOrderRepository getPendingOrderRepository() { return pendingOrderRepository; }
    @NonNull public LoyaltyRepository getLoyaltyRepository() { return loyaltyRepository; }
    @NonNull public CouponRepository getCouponRepository() { return couponRepository; }
    @NonNull public ReviewRepository getReviewRepository() { return reviewRepository; }
    @NonNull public NotificationRepository getNotificationRepository() { return notificationRepository; }
    @NonNull public AdminAccountRepository getAdminAccountRepository() { return adminAccountRepository; }
    @NonNull public AuthRepository getAuthRepository() { return authRepository; }
    @NonNull public synchronized FunctionsRepository getFunctionsRepository() {
        if (functionsRepository == null) {
            functionsRepository = new FunctionsRepository(getFirebaseFunctions());
        }
        return functionsRepository;
    }
    @NonNull public FirestoreCatalogSeeder getCatalogSeeder() { return catalogSeeder; }
}
