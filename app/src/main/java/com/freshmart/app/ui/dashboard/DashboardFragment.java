package com.freshmart.app.ui.dashboard;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.PaymentRecord;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.databinding.FragmentDashboardBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.OrderAdapter;
import com.freshmart.app.ui.adapters.ProductAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Screen 13: Customer Dashboard — profile, active membership & renew/upgrade,
 * loyalty points, cashback wallet, orders & GST invoices, wishlist, payments, addresses,
 * and role-gated Admin Control Center shortcut.
 */
public class DashboardFragment extends BaseFragment<FragmentDashboardBinding> {

    private MainViewModel viewModel;
    private OrderAdapter orderAdapter;
    private ProductAdapter wishlistAdapter;
    private List<Product> allProducts = new ArrayList<>();
    private UserProfile latestProfile;
    private List<PaymentRecord> latestPayments = new ArrayList<>();

    @NonNull
    @Override
    protected FragmentDashboardBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentDashboardBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        orderAdapter = new OrderAdapter(order -> {
            if (order.getId() == null) return;
            Bundle args = new Bundle();
            args.putString("orderId", order.getId());
            navController().navigate(R.id.action_dashboard_to_tracking, args);
        });
        binding.rvDashOrders.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvDashOrders.setAdapter(orderAdapter);

        wishlistAdapter = new ProductAdapter(new ProductAdapter.ProductActions() {
            @Override
            public void onProductClick(@NonNull Product product) {
                if (product.getId() == null) return;
                Bundle args = new Bundle();
                args.putString("productId", product.getId());
                navController().navigate(R.id.action_dashboard_to_productDetail, args);
            }
            @Override public void onAddToCart(@NonNull Product product) { viewModel.addToCart(product); }
            @Override public void onToggleWishlist(@NonNull Product product) {
                if (product.getId() != null) viewModel.toggleWishlist(product.getId());
            }
        }, false);
        binding.rvDashWishlist.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        binding.rvDashWishlist.setAdapter(wishlistAdapter);

        binding.btnDashNotif.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_notifications));
        binding.btnDashSettings.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_settings));
        binding.cardLoyaltyShortcut.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_loyalty));
        binding.cardCashbackShortcut.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_loyalty));
        binding.btnDashQrCard.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_card));
        binding.btnDashFamily.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_family));
        binding.btnDashUpgrade.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_plans));
        binding.btnOpenAdminConsole.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_admin));
        binding.btnOpenDatabaseViewer.setOnClickListener(v -> navController().navigate(R.id.action_dashboard_to_databaseViewer));

        observeData();
    }

    private void observeData() {
        viewModel.getIsAdmin().observe(getViewLifecycleOwner(), admin ->
                binding.btnOpenAdminConsole.setVisibility(Boolean.TRUE.equals(admin) ? View.VISIBLE : View.GONE));

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            latestProfile = profile;
            if (profile != null) {
                binding.tvDashName.setText(profile.getFullName().isBlank() ? getString(R.string.dashboard_title) : profile.getFullName());
                binding.tvDashEmail.setText(profile.getEmail());
            }
            refreshWishlist();
            refreshPaymentsAndAddresses();
        });

        viewModel.getSubscription().observe(getViewLifecycleOwner(), sub -> {
            if (sub != null && sub.isCurrentlyActive()) {
                binding.tvDashPlanSummary.setText(sub.getPlanName() + " Member • ID: " + sub.getMembershipId());
            } else {
                binding.tvDashPlanSummary.setText("Basic Plan — Upgrade for up to 10% Off + 4% Cashback");
            }
        });

        viewModel.getLoyalty().observe(getViewLifecycleOwner(), loy -> {
            if (loy != null) {
                binding.tvDashPoints.setText(loy.getPoints() + " pts");
                binding.tvDashCashback.setText(CurrencyUtils.formatInr(loy.getCashbackBalance()));
            }
        });

        viewModel.getOrders().observe(getViewLifecycleOwner(), orders -> {
            List<com.freshmart.app.data.model.Order> list = orders != null ? orders : new ArrayList<>();
            orderAdapter.submitList(list);
            binding.tvEmptyOrders.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getProducts().observe(getViewLifecycleOwner(), products -> {
            allProducts = products != null ? products : new ArrayList<>();
            refreshWishlist();
        });

        viewModel.getPayments().observe(getViewLifecycleOwner(), payments -> {
            latestPayments = payments != null ? payments : new ArrayList<>();
            refreshPaymentsAndAddresses();
        });
    }

    private void refreshWishlist() {
        List<String> ids = latestProfile != null ? latestProfile.getWishlistIds() : new ArrayList<>();
        List<Product> wishProducts = new ArrayList<>();
        for (Product p : allProducts) {
            if (p.getId() != null && ids.contains(p.getId())) wishProducts.add(p);
        }
        wishlistAdapter.submitList(wishProducts, ids, appContainer().getPrefs().getLanguage());
        binding.tvEmptyWishlist.setVisibility(wishProducts.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshPaymentsAndAddresses() {
        StringBuilder sb = new StringBuilder();
        sb.append("Payments (").append(latestPayments.size()).append("):\n");
        if (latestPayments.isEmpty()) {
            sb.append("• No online transactions yet.\n");
        } else {
            int max = Math.min(5, latestPayments.size());
            for (int i = 0; i < max; i++) {
                PaymentRecord pr = latestPayments.get(i);
                sb.append("• ").append(pr.getPurpose()).append(" — ")
                        .append(CurrencyUtils.formatInr(pr.getAmount()))
                        .append(" [").append(pr.getStatus()).append("]\n");
            }
        }
        List<Map<String, Object>> addrs = latestProfile != null ? latestProfile.getAddresses() : new ArrayList<>();
        sb.append("\nSaved Addresses (").append(addrs.size()).append("):\n");
        if (addrs.isEmpty()) {
            sb.append("• No saved addresses yet. Add one during Checkout.");
        } else {
            for (Map<String, Object> a : addrs) {
                sb.append("• ").append(a.getOrDefault("label", "Home")).append(": ")
                        .append(a.getOrDefault("line1", "")).append(", ")
                        .append(a.getOrDefault("city", "")).append(" - ")
                        .append(a.getOrDefault("pincode", "")).append("\n");
            }
        }
        binding.tvPaymentsAndAddresses.setText(sb.toString().trim());
    }
}
