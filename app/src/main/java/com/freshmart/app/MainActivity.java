package com.freshmart.app;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.freshmart.app.databinding.ActivityMainBinding;
import com.freshmart.app.di.AppContainer;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.google.android.material.badge.BadgeDrawable;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;

import org.json.JSONObject;

import java.util.Set;

/**
 * Single-Activity host managing Edge-to-Edge WindowInsets, Jetpack Navigation,
 * BottomNavigationView with live cart badge, offline connectivity detection,
 * FirebaseAuth state gating, and Razorpay Test Mode Checkout callbacks.
 */
public class MainActivity extends AppCompatActivity implements PaymentResultWithDataListener {

    private static final Set<Integer> TOP_LEVEL_DESTINATIONS = Set.of(
            R.id.homeFragment,
            R.id.productListFragment,
            R.id.cartFragment,
            R.id.membershipPlansFragment,
            R.id.dashboardFragment
    );

    private ActivityMainBinding binding;
    private MainViewModel mainViewModel;
    private NavController navController;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private final FirebaseAuth.AuthStateListener authStateListener = firebaseAuth -> {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user != null) {
            String uid = user.getUid();
            if (binding != null) {
                binding.getRoot().post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        mainViewModel.startUserSession(uid);
                    }
                });
            } else {
                mainViewModel.startUserSession(uid);
            }
        } else {
            mainViewModel.stopUserSession();
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        AppContainer container = ((FreshMartApplication) getApplication()).getAppContainer();
        mainViewModel = new ViewModelProvider(this, new FreshMartViewModelFactory(container))
                .get(MainViewModel.class);

        applyEdgeToEdgeInsets();
        setupNavigation();
        setupCartBadge();
        setupOfflineObserver();
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppContainer container = ((FreshMartApplication) getApplication()).getAppContainer();
        container.getAuthRepository().addAuthStateListener(authStateListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppContainer container = ((FreshMartApplication) getApplication()).getAppContainer();
        container.getAuthRepository().removeAuthStateListener(authStateListener);
    }

    @Override
    protected void onDestroy() {
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }

    private void applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootCoordinator, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            android.view.ViewGroup.LayoutParams spacerParams = binding.statusBarSpacer.getLayoutParams();
            if (spacerParams != null && spacerParams.height != bars.top) {
                spacerParams.height = bars.top;
                binding.statusBarSpacer.setLayoutParams(spacerParams);
            }
            boolean bottomNavVisible = binding.bottomNavigation.getVisibility() == View.VISIBLE;
            int bottomNavPad = bottomNavVisible ? bars.bottom : 0;
            if (binding.bottomNavigation.getPaddingBottom() != bottomNavPad) {
                binding.bottomNavigation.setPadding(0, 0, 0, bottomNavPad);
            }
            int rootBottomPad = ime.bottom > 0 ? ime.bottom : (bottomNavVisible ? 0 : bars.bottom);
            if (v.getPaddingBottom() != rootBottomPad) {
                v.setPadding(0, 0, 0, rootBottomPad);
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private void setupNavigation() {
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) return;
        navController = navHostFragment.getNavController();
        NavigationUI.setupWithNavController(binding.bottomNavigation, navController);

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int nextVis = TOP_LEVEL_DESTINATIONS.contains(destination.getId()) ? View.VISIBLE : View.GONE;
            if (binding.bottomNavigation.getVisibility() != nextVis) {
                binding.bottomNavigation.setVisibility(nextVis);
                ViewCompat.requestApplyInsets(binding.rootCoordinator);
            }
        });
    }

    private void setupCartBadge() {
        mainViewModel.getCartTotals().observe(this, totals -> {
            BadgeDrawable badge = binding.bottomNavigation.getOrCreateBadge(R.id.cartFragment);
            if (totals != null && totals.itemCount > 0) {
                badge.setVisible(true);
                badge.setNumber(totals.itemCount);
            } else {
                badge.setVisible(false);
            }
        });
    }

    private void setupOfflineObserver() {
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager == null) return;
        updateOfflineBanner(!isCurrentlyOnline());
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(@NonNull Network network) {
                runOnUiThread(() -> updateOfflineBanner(false));
            }
            @Override public void onLost(@NonNull Network network) {
                runOnUiThread(() -> updateOfflineBanner(true));
            }
        };
        try {
            connectivityManager.registerNetworkCallback(new NetworkRequest.Builder().build(), networkCallback);
        } catch (Exception ignored) {
        }
    }

    private boolean isCurrentlyOnline() {
        if (connectivityManager == null) return true;
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) return false;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void updateOfflineBanner(boolean offline) {
        if (binding != null) {
            int nextVis = offline ? View.VISIBLE : View.GONE;
            if (binding.tvOfflineBanner.getVisibility() != nextVis) {
                binding.tvOfflineBanner.setVisibility(nextVis);
            }
        }
    }

    /**
     * Launches Razorpay Android Checkout in TEST mode using the server-returned Razorpay Order ID.
     * The Razorpay secret key NEVER exists in the Android app.
     */
    public void launchRazorpayCheckout(
            @NonNull String purpose,
            @NonNull String razorpayOrderId,
            long amountPaise,
            @NonNull String description,
            @Nullable String serverKeyId
    ) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String keyId = (serverKeyId != null && !serverKeyId.isBlank())
                ? serverKeyId.trim()
                : BuildConfig.RAZORPAY_KEY_ID;
        if (keyId == null || keyId.isBlank()) {
            mainViewModel.onRazorpayFailure(-1, "Razorpay Key ID is not configured.");
            return;
        }
        mainViewModel.setPendingRazorpayPurpose(purpose);
        Checkout checkout = new Checkout();
        checkout.setKeyID(keyId);
        checkout.setImage(R.mipmap.ic_launcher);

        try {
            JSONObject options = new JSONObject();
            options.put("name", getString(R.string.app_name));
            options.put("description", description);
            options.put("order_id", razorpayOrderId);
            options.put("currency", "INR");
            options.put("amount", amountPaise);
            options.put("theme.color", "#14532D");

            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null) {
                JSONObject prefill = new JSONObject();
                if (user.getEmail() != null) prefill.put("email", user.getEmail());
                if (user.getPhoneNumber() != null) prefill.put("contact", user.getPhoneNumber());
                options.put("prefill", prefill);
            }
            checkout.open(this, options);
        } catch (Exception e) {
            mainViewModel.onRazorpayFailure(-1, e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Unable to open Razorpay Checkout.");
        }
    }

    @Override
    public void onPaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        String orderId = paymentData != null && paymentData.getOrderId() != null ? paymentData.getOrderId() : "";
        String signature = paymentData != null && paymentData.getSignature() != null ? paymentData.getSignature() : "";
        String payId = razorpayPaymentId != null ? razorpayPaymentId
                : (paymentData != null && paymentData.getPaymentId() != null ? paymentData.getPaymentId() : "");
        mainViewModel.onRazorpaySuccess(orderId, payId, signature);
    }

    @Override
    public void onPaymentError(int code, String response, PaymentData paymentData) {
        mainViewModel.onRazorpayFailure(code, response != null ? response : "Payment cancelled");
    }
}
