package com.freshmart.app.ui.admin;

import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.freshmart.app.data.model.Coupon;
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
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Screen 16a: Role-Gated Admin Control Center with KPI stats, MPAndroidChart charts,
 * Product CRUD + zero-permission Android Photo Picker upload, Inventory quick-stock update,
 * Order status updates, Coupon creation, Customers & Payments ledger, and QR Verifier launch.
 */
public class AdminDashboardFragment extends BaseFragment<FragmentAdminDashboardBinding> {

    private MainViewModel mainViewModel;
    private AdminViewModel adminViewModel;
    private OrderAdapter adminOrderAdapter;
    private Uri pendingProductImageUri;
    private TextView activeImageStatusLabel;

    private List<Coupon> latestCoupons = new ArrayList<>();
    private List<UserProfile> latestCustomers = new ArrayList<>();
    private List<PaymentRecord> latestPayments = new ArrayList<>();

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    pendingProductImageUri = uri;
                    if (activeImageStatusLabel != null) {
                        activeImageStatusLabel.setText("Selected photo ready for Firebase Storage upload");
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

        binding.btnAdminBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnAdminScanQr.setOnClickListener(v -> navController().navigate(R.id.action_admin_to_qrVerify));
        binding.btnAdminAddProduct.setOnClickListener(v -> showAddProductDialog());
        binding.btnAdminAddCoupon.setOnClickListener(v -> showAddCouponDialog());
        binding.btnAdminViewDatabase.setOnClickListener(v -> navController().navigate(R.id.action_admin_to_databaseViewer));
        binding.btnAdminSeedCatalog.setOnClickListener(v -> {
            binding.btnAdminSeedCatalog.setEnabled(false);
            mainViewModel.seedCatalogNow(new DataCallback<>() {
                @Override
                public void onSuccess(@Nullable String data) {
                    if (binding != null) {
                        binding.btnAdminSeedCatalog.setEnabled(true);
                        showSnackbar(data != null ? data : "Store catalog loaded into Firebase!");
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

        adminOrderAdapter = new OrderAdapter(this::showOrderStatusDialog);
        binding.rvAdminOrders.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvAdminOrders.setAdapter(adminOrderAdapter);

        mainViewModel.getIsAdmin().observe(getViewLifecycleOwner(), isAdmin -> {
            boolean allowed = Boolean.TRUE.equals(isAdmin);
            binding.tvAdminAccessDenied.setVisibility(allowed ? View.GONE : View.VISIBLE);
            binding.layoutAdminContent.setVisibility(allowed ? View.VISIBLE : View.GONE);
            binding.btnAdminScanQr.setEnabled(allowed);
            if (allowed) {
                adminViewModel.loadAdminData();
            }
        });

        observeAdminData();
    }

    private void observeAdminData() {
        adminViewModel.getAllOrders().observe(getViewLifecycleOwner(), orders -> {
            List<Order> list = orders != null ? orders : new ArrayList<>();
            adminOrderAdapter.submitList(list);
            binding.tvStatOrders.setText(String.valueOf(list.size()));
            double rev = 0;
            for (Order o : list) {
                if (!"CANCELLED".equalsIgnoreCase(o.getStatus())) rev += o.getTotalAmount();
            }
            binding.tvStatRevenue.setText(CurrencyUtils.formatInr(rev));
            renderOrdersBarChart(list);
        });

        adminViewModel.getAllCustomers().observe(getViewLifecycleOwner(), users -> {
            latestCustomers = users != null ? users : new ArrayList<>();
            binding.tvStatCustomers.setText(String.valueOf(latestCustomers.size()));
            renderAdminLedger();
        });

        adminViewModel.getAllPayments().observe(getViewLifecycleOwner(), payments -> {
            latestPayments = payments != null ? payments : new ArrayList<>();
            renderAdminLedger();
        });

        mainViewModel.getCoupons().observe(getViewLifecycleOwner(), coupons -> {
            latestCoupons = coupons != null ? coupons : new ArrayList<>();
            renderAdminLedger();
        });

        mainViewModel.getProducts().observe(getViewLifecycleOwner(), products -> {
            List<Product> list = products != null ? products : new ArrayList<>();
            renderCategoryPieChart(list);
            renderInventoryList(list);
        });

        adminViewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isBlank()) {
                showSnackbar(msg);
                adminViewModel.consumeToast();
            }
        });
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
        for (int i = 0; i < counts.length; i++) {
            entries.add(new BarEntry(i, counts[i]));
        }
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

    private void renderInventoryList(@NonNull List<Product> products) {
        binding.layoutAdminInventory.removeAllViews();
        int max = Math.min(20, products.size());
        for (int i = 0; i < max; i++) {
            Product p = products.get(i);
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = 16;
            card.setLayoutParams(lp);
            card.setRadius(28f);

            TextView tv = new TextView(requireContext());
            tv.setPadding(28, 22, 28, 22);
            tv.setText(p.getName() + " (" + p.getUnit() + ")\n"
                    + CurrencyUtils.formatInr(p.getPrice()) + " • Stock: " + p.getStock());
            card.addView(tv);
            card.setOnClickListener(v -> showEditStockDialog(p));
            binding.layoutAdminInventory.addView(card);
        }
    }

    private void renderAdminLedger() {
        StringBuilder sb = new StringBuilder();
        sb.append("Active Coupons (").append(latestCoupons.size()).append("):\n");
        for (Coupon c : latestCoupons) {
            sb.append("• ").append(c.getCode()).append(" — ").append(c.getTitle()).append("\n");
        }
        sb.append("\nCustomers (").append(latestCustomers.size()).append("):\n");
        int maxC = Math.min(8, latestCustomers.size());
        for (int i = 0; i < maxC; i++) {
            UserProfile u = latestCustomers.get(i);
            sb.append("• ").append(u.getFullName()).append(" (").append(u.getEmail()).append(")\n");
        }
        sb.append("\nPayment Transactions (").append(latestPayments.size()).append("):\n");
        int maxP = Math.min(8, latestPayments.size());
        for (int i = 0; i < maxP; i++) {
            PaymentRecord pr = latestPayments.get(i);
            sb.append("• ").append(pr.getPurpose()).append(" ")
                    .append(CurrencyUtils.formatInr(pr.getAmount()))
                    .append(" [").append(pr.getStatus()).append("]\n");
        }
        binding.tvAdminLedger.setText(sb.toString().trim());
    }

    private void showOrderStatusDialog(@NonNull Order order) {
        if (order.getId() == null) return;
        String[] statuses = {"PLACED", "CONFIRMED", "PACKED", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Update Order " + order.getInvoiceNumber())
                .setItems(statuses, (d, which) -> adminViewModel.updateOrderStatus(order.getId(), statuses[which]))
                .show();
    }

    private void showEditStockDialog(@NonNull Product product) {
        if (product.getId() == null) return;
        EditText etStock = new EditText(requireContext());
        etStock.setInputType(InputType.TYPE_CLASS_NUMBER);
        etStock.setText(String.valueOf(product.getStock()));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(product.getName())
                .setMessage("Update available stock count:")
                .setView(etStock)
                .setNeutralButton(R.string.label_delete, (d, w) ->
                        appContainer().getProductRepository().deleteProduct(product.getId(), new DataCallback<>() {
                            @Override public void onSuccess(@Nullable Void data) {
                                if (binding != null) showSnackbar("Product deleted.");
                            }
                            @Override public void onError(@NonNull String message) {
                                if (binding != null) showSnackbar(message);
                            }
                        }))
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    int stock = 0;
                    try { stock = Integer.parseInt(etStock.getText().toString().trim()); } catch (Exception ignored) {}
                    appContainer().getProductRepository().updateStock(product.getId(), stock, new DataCallback<>() {
                        @Override public void onSuccess(@Nullable Void data) {
                            if (binding != null) showSnackbar("Inventory updated.");
                        }
                        @Override public void onError(@NonNull String message) {
                            if (binding != null) showSnackbar(message);
                        }
                    });
                })
                .show();
    }

    private void showAddProductDialog() {
        pendingProductImageUri = null;
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etName = new EditText(requireContext());
        etName.setHint("Product Name (e.g. Organic Toor Dal)");
        EditText etUnit = new EditText(requireContext());
        etUnit.setHint("Unit (e.g. 1 kg)");
        EditText etPrice = new EditText(requireContext());
        etPrice.setHint("Price ₹");
        etPrice.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etStock = new EditText(requireContext());
        etStock.setHint("Stock Qty");
        etStock.setInputType(InputType.TYPE_CLASS_NUMBER);

        activeImageStatusLabel = new TextView(requireContext());
        activeImageStatusLabel.setText("No product photo selected (optional)");
        MaterialButton btnPick = new MaterialButton(requireContext());
        btnPick.setText("Pick Photo (Android Photo Picker)");
        btnPick.setOnClickListener(v -> photoPickerLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        ));

        layout.addView(etName);
        layout.addView(etUnit);
        layout.addView(etPrice);
        layout.addView(etStock);
        layout.addView(btnPick);
        layout.addView(activeImageStatusLabel);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.action_add_product)
                .setView(layout)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        showSnackbar("Product name is required.");
                        return;
                    }
                    double price = 99.0;
                    int stock = 20;
                    try { price = Double.parseDouble(etPrice.getText().toString().trim()); } catch (Exception ignored) {}
                    try { stock = Integer.parseInt(etStock.getText().toString().trim()); } catch (Exception ignored) {}

                    Product p = new Product();
                    p.setName(name);
                    p.setNameGu(name);
                    p.setCategoryId("cat_rice_dal");
                    p.setCategoryName("Rice, Atta & Dal");
                    p.setUnit(etUnit.getText().toString().trim().isEmpty() ? "1 pack" : etUnit.getText().toString().trim());
                    p.setDescription("Freshly added by FreshMart store manager.");
                    p.setPrice(price);
                    p.setMrp(Math.round(price * 1.15));
                    p.setStock(stock);
                    p.setFeatured(true);
                    p.setActive(true);

                    if (pendingProductImageUri != null) {
                        appContainer().getProductRepository().uploadProductImage(pendingProductImageUri, new DataCallback<>() {
                            @Override public void onSuccess(@Nullable String url) {
                                if (url != null) p.setImageUrl(url);
                                saveProductToFirestore(p);
                            }
                            @Override public void onError(@NonNull String message) {
                                saveProductToFirestore(p);
                            }
                        });
                    } else {
                        saveProductToFirestore(p);
                    }
                })
                .show();
    }

    private void saveProductToFirestore(@NonNull Product p) {
        appContainer().getProductRepository().saveProduct(null, p, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                if (binding != null) showSnackbar("Product created in Firestore.");
            }
            @Override public void onError(@NonNull String message) {
                if (binding != null) showSnackbar(message);
            }
        });
    }

    private void showAddCouponDialog() {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etCode = new EditText(requireContext());
        etCode.setHint("Code (e.g. FESTIVE100)");
        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Title (e.g. Flat ₹100 Off)");
        EditText etVal = new EditText(requireContext());
        etVal.setHint("Flat Discount ₹");
        etVal.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText etMin = new EditText(requireContext());
        etMin.setHint("Min Order ₹");
        etMin.setInputType(InputType.TYPE_CLASS_NUMBER);

        layout.addView(etCode);
        layout.addView(etTitle);
        layout.addView(etVal);
        layout.addView(etMin);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.action_add_coupon)
                .setView(layout)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String code = etCode.getText().toString().trim().toUpperCase();
                    if (code.isEmpty()) {
                        showSnackbar("Coupon code is required.");
                        return;
                    }
                    double val = 50, min = 300;
                    try { val = Double.parseDouble(etVal.getText().toString().trim()); } catch (Exception ignored) {}
                    try { min = Double.parseDouble(etMin.getText().toString().trim()); } catch (Exception ignored) {}

                    Coupon c = new Coupon();
                    c.setCode(code);
                    c.setTitle(etTitle.getText().toString().trim().isEmpty() ? ("Flat ₹" + (int) val + " Off") : etTitle.getText().toString().trim());
                    c.setDescription("Created via Admin Console");
                    c.setDiscountType("FLAT");
                    c.setDiscountValue(val);
                    c.setMinOrderAmount(min);
                    c.setActive(true);

                    appContainer().getCouponRepository().saveCouponForAdmin(c, new DataCallback<>() {
                        @Override public void onSuccess(@Nullable Void data) {
                            if (binding != null) showSnackbar("Coupon " + code + " saved.");
                        }
                        @Override public void onError(@NonNull String message) {
                            if (binding != null) showSnackbar(message);
                        }
                    });
                })
                .show();
    }
}
