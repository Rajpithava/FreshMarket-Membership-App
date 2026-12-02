package com.freshmart.app.ui.admin;

import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.Category;
import com.freshmart.app.data.model.Coupon;
import com.freshmart.app.data.model.MembershipPlan;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.model.PaymentRecord;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentAdminDashboardBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.OrderAdapter;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Strictly Host-Only Control Center ("Host Page").
 * Enforces server-backed host verification (`isAdmin == true` via Firebase custom claim,
 * `adminAccounts/{uid}`, or verified owner account) and allows the Host to manage
 * all products, categories, orders, payment statuses, 5 membership plans, promo coupons,
 * registered customers & tiers, QR card verification, catalog seeding, and live Firestore data.
 */
public class AdminDashboardFragment extends BaseFragment<FragmentAdminDashboardBinding> {

    private MainViewModel mainViewModel;
    private AdminViewModel adminViewModel;
    private OrderAdapter adminOrderAdapter;

    private Uri pendingProductImageUri;
    private TextView activeImageStatusLabel;

    private List<Category> latestCategories = new ArrayList<>();
    private List<Product> latestProducts = new ArrayList<>();
    private List<Order> latestOrders = new ArrayList<>();
    private List<MembershipPlan> latestPlans = new ArrayList<>();
    private List<Coupon> latestCoupons = new ArrayList<>();
    private List<UserProfile> latestCustomers = new ArrayList<>();
    private List<PaymentRecord> latestPayments = new ArrayList<>();

    private String productSearchQuery = "";
    private String selectedOrderStatusFilter = "ALL";

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    pendingProductImageUri = uri;
                    if (activeImageStatusLabel != null) {
                        activeImageStatusLabel.setText("Photo selected — ready to upload to Firebase Storage");
                    }
                }
            });

    @NonNull
    @Override
    protected FragmentAdminDashboardBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentAdminDashboardBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        FreshMartViewModelFactory factory = new FreshMartViewModelFactory(appContainer());
        mainViewModel = new ViewModelProvider(requireActivity(), factory).get(MainViewModel.class);
        adminViewModel = new ViewModelProvider(this, factory).get(AdminViewModel.class);

        setupHeaderAndActions();
        setupHostTabs();
        setupOrderFilterAndSearch();

        adminOrderAdapter = new OrderAdapter(this::openOrderDialog);
        binding.rvAdminOrders.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvAdminOrders.setAdapter(adminOrderAdapter);

        mainViewModel.getIsAdmin().observe(getViewLifecycleOwner(), isHost -> {
            boolean allowed = Boolean.TRUE.equals(isHost);
            binding.cardHostAccessDenied.setVisibility(allowed ? View.GONE : View.VISIBLE);
            binding.layoutAdminContent.setVisibility(allowed ? View.VISIBLE : View.GONE);
            binding.btnAdminScanQr.setVisibility(allowed ? View.VISIBLE : View.GONE);
            if (allowed) {
                FirebaseUser user = appContainer().getFirebaseAuth().getCurrentUser();
                String email = user != null && user.getEmail() != null ? user.getEmail() : "Verified Host";
                binding.tvHostIdentity.setText(email + " • Full Store Control");
                adminViewModel.loadAdminData();
            }
        });

        observeAllHostStreams();
    }

    private void setupHeaderAndActions() {
        binding.btnAdminBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnHostReturnStore.setOnClickListener(v -> navController().navigateUp());
        binding.btnAdminScanQr.setOnClickListener(v -> navController().navigate(R.id.action_admin_to_qrVerify));
        binding.btnHostRefresh.setOnClickListener(v -> {
            adminViewModel.loadAdminData();
            showSnackbar("Refreshing all Host data from Firebase…");
        });

        binding.btnAdminAddProduct.setOnClickListener(v -> openProductDialog(null));
        binding.btnHostAddProductTab.setOnClickListener(v -> openProductDialog(null));
        binding.btnAdminAddCategoryQuick.setOnClickListener(v -> openCategoryDialog(null));
        binding.btnHostAddCategory.setOnClickListener(v -> openCategoryDialog(null));
        binding.btnAdminAddCoupon.setOnClickListener(v -> openCouponDialog(null));
        binding.btnAdminViewDatabase.setOnClickListener(v -> navController().navigate(R.id.action_admin_to_databaseViewer));

        binding.btnAdminSeedCatalog.setOnClickListener(v -> {
            binding.btnAdminSeedCatalog.setEnabled(false);
            mainViewModel.seedCatalogNow(new DataCallback<>() {
                @Override
                public void onSuccess(@Nullable String data) {
                    if (binding != null) {
                        binding.btnAdminSeedCatalog.setEnabled(true);
                        showSnackbar(data != null ? data : "40 products, 6 categories & 5 plans seeded!");
                    }
                }

                @Override
                public void onError(@NonNull String message) {
                    if (binding != null) {
                        binding.btnAdminSeedCatalog.setEnabled(true);
                        showSnackbar(message);
                    }
                }
            });
        });
    }

    private void setupHostTabs() {
        binding.chipGroupHostTabs.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            binding.sectionHostOverview.setVisibility(id == R.id.chipHostTabOverview ? View.VISIBLE : View.GONE);
            binding.sectionHostProducts.setVisibility(id == R.id.chipHostTabProducts ? View.VISIBLE : View.GONE);
            binding.sectionHostCategories.setVisibility(id == R.id.chipHostTabCategories ? View.VISIBLE : View.GONE);
            binding.sectionHostOrders.setVisibility(id == R.id.chipHostTabOrders ? View.VISIBLE : View.GONE);
            binding.sectionHostPlans.setVisibility(id == R.id.chipHostTabPlans ? View.VISIBLE : View.GONE);
            binding.sectionHostMembers.setVisibility(id == R.id.chipHostTabMembers ? View.VISIBLE : View.GONE);
        });
    }

    private void setupOrderFilterAndSearch() {
        binding.etHostProductSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                productSearchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                renderProductsList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.chipGroupOrderFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipOrdPlaced)) selectedOrderStatusFilter = "PLACED";
            else if (checkedIds.contains(R.id.chipOrdConfirmed)) selectedOrderStatusFilter = "CONFIRMED";
            else if (checkedIds.contains(R.id.chipOrdDelivered)) selectedOrderStatusFilter = "DELIVERED";
            else if (checkedIds.contains(R.id.chipOrdCancelled)) selectedOrderStatusFilter = "CANCELLED";
            else selectedOrderStatusFilter = "ALL";
            renderFilteredOrders();
        });
    }

    private void observeAllHostStreams() {
        adminViewModel.getAllOrders().observe(getViewLifecycleOwner(), orders -> {
            latestOrders = orders != null ? orders : new ArrayList<>();
            binding.tvStatOrders.setText(String.valueOf(latestOrders.size()));
            double rev = 0;
            for (Order o : latestOrders) {
                if (!"CANCELLED".equalsIgnoreCase(o.getStatus())) rev += o.getTotalAmount();
            }
            binding.tvStatRevenue.setText(CurrencyUtils.formatInr(rev));
            renderOrdersBarChart(latestOrders);
            renderFilteredOrders();
        });

        adminViewModel.getAllCustomers().observe(getViewLifecycleOwner(), users -> {
            latestCustomers = users != null ? users : new ArrayList<>();
            binding.tvStatCustomers.setText(String.valueOf(latestCustomers.size()));
            renderMembersList();
        });

        adminViewModel.getAllPayments().observe(getViewLifecycleOwner(), payments -> {
            latestPayments = payments != null ? payments : new ArrayList<>();
            renderPaymentsLedger();
        });

        mainViewModel.getCategories().observe(getViewLifecycleOwner(), cats -> {
            latestCategories = cats != null ? cats : new ArrayList<>();
            renderCategoriesList();
        });

        mainViewModel.getProducts().observe(getViewLifecycleOwner(), products -> {
            latestProducts = products != null ? products : new ArrayList<>();
            int lowStock = 0;
            for (Product p : latestProducts) {
                if (p.getStock() <= 10) lowStock++;
            }
            binding.tvStatProducts.setText(latestProducts.size() + (lowStock > 0 ? " (" + lowStock + " low)" : ""));
            renderCategoryPieChart(latestProducts);
            renderProductsList();
            renderCategoriesList();
        });

        mainViewModel.getMembershipPlans().observe(getViewLifecycleOwner(), plans -> {
            latestPlans = plans != null ? plans : new ArrayList<>();
            renderPlansList();
        });

        mainViewModel.getCoupons().observe(getViewLifecycleOwner(), coupons -> {
            latestCoupons = coupons != null ? coupons : new ArrayList<>();
            renderCouponsList();
        });

        adminViewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isBlank()) {
                showSnackbar(msg);
                adminViewModel.consumeToast();
            }
        });
    }

    // ==================== RENDER SECTIONS ====================

    private void renderProductsList() {
        if (binding == null) return;
        binding.layoutAdminInventory.removeAllViews();
        List<Product> filtered = new ArrayList<>();
        for (Product p : latestProducts) {
            if (productSearchQuery.isEmpty()
                    || p.getName().toLowerCase(Locale.ROOT).contains(productSearchQuery)
                    || p.getCategoryName().toLowerCase(Locale.ROOT).contains(productSearchQuery)) {
                filtered.add(p);
            }
        }
        binding.tvHostProductsTitle.setText("All Store Products (" + filtered.size() + ")");

        if (filtered.isEmpty()) {
            addEmptyHint(binding.layoutAdminInventory, "No products found. Tap '+ Add Product' or 'Seed 40 Products' on Overview.");
            return;
        }
        for (Product p : filtered) {
            String badge = !p.isActive() ? " [HIDDEN]" : (p.getStock() <= 0 ? " [OUT OF STOCK]" : (p.getStock() <= 10 ? " [LOW STOCK]" : ""));
            String subtitle = p.getCategoryName() + " • " + p.getUnit()
                    + "\nPrice: " + CurrencyUtils.formatInr(p.getPrice())
                    + " (MRP " + CurrencyUtils.formatInr(p.getMrp()) + ") • Stock: " + p.getStock();
            addManagementCard(binding.layoutAdminInventory, p.getName() + badge, subtitle, v -> openProductDialog(p));
        }
    }

    private void renderCategoriesList() {
        if (binding == null) return;
        binding.layoutHostCategories.removeAllViews();
        binding.tvHostCategoriesTitle.setText("Store Categories (" + latestCategories.size() + ")");

        if (latestCategories.isEmpty()) {
            addEmptyHint(binding.layoutHostCategories, "No categories yet. Tap '+ Add Category' or seed store data.");
            return;
        }
        for (Category c : latestCategories) {
            int count = 0;
            for (Product p : latestProducts) {
                if (c.getId() != null && c.getId().equals(p.getCategoryId())) count++;
            }
            String title = c.getName() + (c.getNameGu().isBlank() ? "" : " (" + c.getNameGu() + ")");
            String sub = "Items: " + count + " • Order #" + c.getDisplayOrder() + " • " + (c.isActive() ? "Active" : "Hidden");
            addManagementCard(binding.layoutHostCategories, title, sub, v -> openCategoryDialog(c));
        }
    }

    private void renderFilteredOrders() {
        if (binding == null) return;
        List<Order> filtered = new ArrayList<>();
        for (Order o : latestOrders) {
            if ("ALL".equals(selectedOrderStatusFilter)
                    || selectedOrderStatusFilter.equalsIgnoreCase(o.getStatus())) {
                filtered.add(o);
            }
        }
        binding.tvHostOrdersTitle.setText("Customer Orders (" + filtered.size() + ") — Tap to Manage");
        binding.tvHostEmptyOrders.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        adminOrderAdapter.submitList(filtered);
    }

    private void renderPlansList() {
        if (binding == null) return;
        binding.layoutHostPlans.removeAllViews();
        if (latestPlans.isEmpty()) {
            addEmptyHint(binding.layoutHostPlans, "No plans loaded yet. Tap 'Seed 40 Products' on Overview to initialize all 5 tiers.");
            return;
        }
        for (MembershipPlan plan : latestPlans) {
            String title = plan.getName() + " (" + plan.getCode() + ") — "
                    + (plan.getMonthlyPrice() <= 0 ? "Free" : CurrencyUtils.formatInr(plan.getMonthlyPrice()) + "/mo");
            String sub = plan.getDiscountPercent() + "% Off • " + plan.getCashbackPercent() + "% Cashback"
                    + (plan.isFreeDelivery() ? " • FREE Delivery" : "")
                    + "\n" + plan.getTagline();
            addManagementCard(binding.layoutHostPlans, title, sub, v -> openPlanDialog(plan));
        }
    }

    private void renderCouponsList() {
        if (binding == null) return;
        binding.layoutHostCoupons.removeAllViews();
        if (latestCoupons.isEmpty()) {
            addEmptyHint(binding.layoutHostCoupons, "No coupons yet. Tap '+ Coupon' to create one.");
            return;
        }
        for (Coupon c : latestCoupons) {
            String val = "PERCENT".equalsIgnoreCase(c.getDiscountType())
                    ? ((int) c.getDiscountValue()) + "% Off (max " + CurrencyUtils.formatInr(c.getMaxDiscount()) + ")"
                    : "Flat " + CurrencyUtils.formatInr(c.getDiscountValue()) + " Off";
            String title = c.getCode() + (c.isActive() ? " • ACTIVE" : " • PAUSED");
            String sub = c.getTitle() + " (" + val + " • Min " + CurrencyUtils.formatInr(c.getMinOrderAmount()) + ")";
            addManagementCard(binding.layoutHostCoupons, title, sub, v -> openCouponDialog(c));
        }
    }

    private void renderMembersList() {
        if (binding == null) return;
        binding.layoutHostMembers.removeAllViews();
        binding.tvHostMembersTitle.setText("Registered Members (" + latestCustomers.size() + ") — Tap to Change Tier");
        if (latestCustomers.isEmpty()) {
            addEmptyHint(binding.layoutHostMembers, "No registered customers found yet.");
            return;
        }
        for (UserProfile u : latestCustomers) {
            String title = (u.getFullName().isBlank() ? "FreshMart Member" : u.getFullName())
                    + " • " + u.getMembershipTier().toUpperCase(Locale.ROOT);
            String sub = u.getEmail() + (u.getPhone().isBlank() ? "" : " • " + u.getPhone())
                    + "\nAddresses: " + u.getAddresses().size() + " • Wishlist: " + u.getWishlistIds().size();
            addManagementCard(binding.layoutHostMembers, title, sub, v -> openCustomerTierDialog(u));
        }
    }

    private void renderPaymentsLedger() {
        if (binding == null) return;
        if (latestPayments.isEmpty()) {
            binding.tvAdminLedger.setText("No payment records yet.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        double total = 0;
        for (PaymentRecord pr : latestPayments) {
            total += pr.getAmount();
        }
        sb.append("Total Recorded Volume: ").append(CurrencyUtils.formatInr(total))
                .append(" across ").append(latestPayments.size()).append(" transaction(s)\n\n");
        int max = Math.min(30, latestPayments.size());
        for (int i = 0; i < max; i++) {
            PaymentRecord pr = latestPayments.get(i);
            sb.append("• ").append(pr.getPurpose()).append(" — ")
                    .append(CurrencyUtils.formatInr(pr.getAmount()))
                    .append(" [").append(pr.getStatus()).append("]\n");
        }
        binding.tvAdminLedger.setText(sb.toString().trim());
    }

    // ==================== DIALOG LAUNCHERS ====================

    private void openProductDialog(@Nullable Product existing) {
        pendingProductImageUri = null;
        HostManagementDialogs.showProductDialog(
                requireContext(),
                latestCategories,
                existing,
                statusLabel -> {
                    activeImageStatusLabel = statusLabel;
                    photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                            .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                            .build());
                },
                new HostManagementDialogs.ProductSaveListener() {
                    @Override
                    public void onSave(@Nullable String existingId, @NonNull Product product) {
                        if (pendingProductImageUri != null) {
                            appContainer().getProductRepository().uploadProductImage(pendingProductImageUri, new DataCallback<>() {
                                @Override public void onSuccess(@Nullable String url) {
                                    if (url != null) product.setImageUrl(url);
                                    persistProduct(existingId, product);
                                }
                                @Override public void onError(@NonNull String message) {
                                    persistProduct(existingId, product);
                                }
                            });
                        } else {
                            persistProduct(existingId, product);
                        }
                    }

                    @Override
                    public void onDelete(@NonNull String productId) {
                        appContainer().getProductRepository().deleteProduct(productId, new DataCallback<>() {
                            @Override public void onSuccess(@Nullable Void data) {
                                if (binding != null) showSnackbar("Product deleted from Firebase.");
                            }
                            @Override public void onError(@NonNull String message) {
                                if (binding != null) showSnackbar(message);
                            }
                        });
                    }
                }
        );
    }

    private void persistProduct(@Nullable String existingId, @NonNull Product product) {
        appContainer().getProductRepository().saveProduct(existingId, product, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                if (binding != null) {
                    showSnackbar(existingId == null ? "Product created in Firebase." : "Product updated in Firebase.");
                }
            }
            @Override public void onError(@NonNull String message) {
                if (binding != null) showSnackbar(message);
            }
        });
    }

    private void openCategoryDialog(@Nullable Category existing) {
        HostManagementDialogs.showCategoryDialog(requireContext(), existing, new HostManagementDialogs.CategorySaveListener() {
            @Override public void onSave(@Nullable String existingId, @NonNull Category category) {
                adminViewModel.saveCategory(existingId, category);
            }
            @Override public void onDelete(@NonNull String categoryId) {
                adminViewModel.deleteCategory(categoryId);
            }
        });
    }

    private void openOrderDialog(@NonNull Order order) {
        HostManagementDialogs.showOrderDialog(requireContext(), order, (orderId, status, paymentStatus) ->
                adminViewModel.updateOrder(orderId, status, paymentStatus));
    }

    private void openPlanDialog(@NonNull MembershipPlan plan) {
        HostManagementDialogs.showPlanDialog(requireContext(), plan, adminViewModel::savePlan);
    }

    private void openCouponDialog(@Nullable Coupon existing) {
        HostManagementDialogs.showCouponDialog(requireContext(), existing, new HostManagementDialogs.CouponSaveListener() {
            @Override public void onSave(@NonNull Coupon coupon) { adminViewModel.saveCoupon(coupon); }
            @Override public void onDelete(@NonNull String code) { adminViewModel.deleteCoupon(code); }
        });
    }

    private void openCustomerTierDialog(@NonNull UserProfile user) {
        HostManagementDialogs.showCustomerTierDialog(requireContext(), user, adminViewModel::assignCustomerTier);
    }

    // ==================== CHARTS & CARD HELPERS ====================

    private void addManagementCard(@NonNull LinearLayout container, @NonNull String title,
                                   @NonNull String subtitle, @NonNull View.OnClickListener onClick) {
        MaterialCardView card = new MaterialCardView(requireContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = 16;
        card.setLayoutParams(lp);
        card.setRadius(24f);
        card.setStrokeWidth(2);

        LinearLayout inner = new LinearLayout(requireContext());
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(28, 22, 28, 22);

        TextView tvTitle = new TextView(requireContext());
        tvTitle.setText(title);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextSize(14f);
        tvTitle.setTextColor(requireContext().getColor(R.color.fm_primary));

        TextView tvSub = new TextView(requireContext());
        tvSub.setText(subtitle);
        tvSub.setTextSize(12.5f);
        tvSub.setPadding(0, 6, 0, 0);
        tvSub.setTextColor(requireContext().getColor(R.color.fm_on_surface_variant));

        inner.addView(tvTitle);
        inner.addView(tvSub);
        card.addView(inner);
        card.setOnClickListener(onClick);
        container.addView(card);
    }

    private void addEmptyHint(@NonNull LinearLayout container, @NonNull String text) {
        TextView tv = new TextView(requireContext());
        tv.setText(text);
        tv.setPadding(8, 16, 8, 16);
        tv.setTextColor(requireContext().getColor(R.color.fm_on_surface_variant));
        container.addView(tv);
    }

    private void renderOrdersBarChart(@NonNull List<Order> orders) {
        String[] statuses = {"PLACED", "CONFIRMED", "PACKED", "OUT_FOR_DELIVERY", "DELIVERED"};
        int[] counts = new int[statuses.length];
        for (Order o : orders) {
            for (int i = 0; i < statuses.length; i++) {
                if (statuses[i].equalsIgnoreCase(o.getStatus())) counts[i]++;
            }
        }
        List<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) entries.add(new BarEntry(i, counts[i]));
        BarDataSet dataSet = new BarDataSet(entries, "Orders by Stage (Placed → Delivered)");
        dataSet.setColor(Color.parseColor("#14532D"));
        dataSet.setValueTextColor(Color.parseColor("#111C15"));
        binding.barChartOrders.setData(new BarData(dataSet));
        binding.barChartOrders.getDescription().setEnabled(false);
        binding.barChartOrders.invalidate();
    }

    private void renderCategoryPieChart(@NonNull List<Product> products) {
        Map<String, Integer> counts = new HashMap<>();
        for (Product p : products) {
            String cat = p.getCategoryName().isBlank() ? "Groceries" : p.getCategoryName();
            counts.put(cat, counts.getOrDefault(cat, 0) + 1);
        }
        List<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            entries.add(new PieEntry(e.getValue(), e.getKey()));
        }
        PieDataSet set = new PieDataSet(entries, "");
        set.setColors(
                Color.parseColor("#14532D"),
                Color.parseColor("#C9A227"),
                Color.parseColor("#1E6B43"),
                Color.parseColor("#4ADE80"),
                Color.parseColor("#D97706"),
                Color.parseColor("#0F766E")
        );
        set.setValueTextColor(Color.WHITE);
        binding.pieChartCategories.setData(new PieData(set));
        binding.pieChartCategories.getDescription().setEnabled(false);
        binding.pieChartCategories.setCenterText("Catalog");
        binding.pieChartCategories.invalidate();
    }
}
