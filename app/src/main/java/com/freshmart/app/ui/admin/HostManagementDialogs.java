package com.freshmart.app.ui.admin;

import android.content.Context;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.R;
import com.freshmart.app.data.model.Category;
import com.freshmart.app.data.model.Coupon;
import com.freshmart.app.data.model.MembershipPlan;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.data.model.UserProfile;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable Material 3 dialog editors for the Host Control Center:
 * Products (create/edit/delete), Categories (create/edit/delete), Orders (status + payment),
 * Membership Plans (edit pricing & perks), Coupons (create/edit/delete), and Customer Tiers.
 */
public final class HostManagementDialogs {

    public interface ProductSaveListener {
        void onSave(@Nullable String existingId, @NonNull Product product);
        void onDelete(@NonNull String productId);
    }

    public interface CategorySaveListener {
        void onSave(@Nullable String existingId, @NonNull Category category);
        void onDelete(@NonNull String categoryId);
    }

    public interface OrderUpdateListener {
        void onUpdate(@NonNull String orderId, @NonNull String status, @NonNull String paymentStatus);
    }

    public interface PlanSaveListener {
        void onSave(@NonNull MembershipPlan plan);
    }

    public interface CouponSaveListener {
        void onSave(@NonNull Coupon coupon);
        void onDelete(@NonNull String code);
    }

    public interface TierAssignListener {
        void onAssign(@NonNull String uid, @NonNull String planCode);
    }

    public interface PhotoPickCallback {
        void onPickPhoto(@NonNull TextView statusLabel);
    }

    private HostManagementDialogs() {}

    public static void showProductDialog(
            @NonNull Context ctx,
            @NonNull List<Category> categories,
            @Nullable Product existing,
            @NonNull PhotoPickCallback photoPickCallback,
            @NonNull ProductSaveListener listener
    ) {
        ScrollView scroll = new ScrollView(ctx);
        LinearLayout layout = createFormContainer(ctx);
        scroll.addView(layout);

        EditText etName = addInput(ctx, layout, "Product Name *", existing != null ? existing.getName() : "", InputType.TYPE_CLASS_TEXT);
        EditText etNameGu = addInput(ctx, layout, "Gujarati Name (optional)", existing != null ? existing.getNameGu() : "", InputType.TYPE_CLASS_TEXT);

        TextView lblCat = new TextView(ctx);
        lblCat.setText("Category:");
        lblCat.setPadding(0, 12, 0, 4);
        layout.addView(lblCat);

        Spinner spCategory = new Spinner(ctx);
        List<String> catNames = new ArrayList<>();
        int selectedCatIdx = 0;
        if (categories.isEmpty()) {
            catNames.add("Rice, Atta & Dal");
        } else {
            for (int i = 0; i < categories.size(); i++) {
                Category c = categories.get(i);
                catNames.add(c.getName());
                if (existing != null && c.getId() != null && c.getId().equals(existing.getCategoryId())) {
                    selectedCatIdx = i;
                }
            }
        }
        spCategory.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, catNames));
        spCategory.setSelection(selectedCatIdx);
        layout.addView(spCategory);

        EditText etUnit = addInput(ctx, layout, "Unit (e.g. 1 kg, 500 g)", existing != null ? existing.getUnit() : "1 pack", InputType.TYPE_CLASS_TEXT);
        EditText etPrice = addInput(ctx, layout, "Selling Price ₹ *", existing != null ? String.valueOf(existing.getPrice()) : "", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etMrp = addInput(ctx, layout, "MRP ₹", existing != null ? String.valueOf(existing.getMrp()) : "", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etStock = addInput(ctx, layout, "Stock Quantity *", existing != null ? String.valueOf(existing.getStock()) : "50", InputType.TYPE_CLASS_NUMBER);
        EditText etDesc = addInput(ctx, layout, "Description", existing != null ? existing.getDescription() : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText etOfferBadge = addInput(ctx, layout, "Offer Badge (e.g. 15% OFF)", existing != null ? existing.getOfferBadge() : "", InputType.TYPE_CLASS_TEXT);
        EditText etImageUrl = addInput(ctx, layout, "Image URL (or pick photo below)", existing != null ? existing.getImageUrl() : "", InputType.TYPE_TEXT_VARIATION_URI);

        CheckBox cbActive = addCheckbox(ctx, layout, "Active (Visible in Store)", existing == null || existing.isActive());
        CheckBox cbFeatured = addCheckbox(ctx, layout, "Featured on Home", existing != null && existing.isFeatured());
        CheckBox cbBestSeller = addCheckbox(ctx, layout, "Best Seller", existing != null && existing.isBestSeller());
        CheckBox cbOnOffer = addCheckbox(ctx, layout, "Show in Today's Offers", existing != null && existing.isOnOffer());

        TextView tvPhotoStatus = new TextView(ctx);
        tvPhotoStatus.setText("Optional: upload photo from gallery");
        tvPhotoStatus.setPadding(0, 8, 0, 4);
        MaterialButton btnPick = new MaterialButton(ctx);
        btnPick.setText("Pick Product Photo");
        btnPick.setOnClickListener(v -> photoPickCallback.onPickPhoto(tvPhotoStatus));
        layout.addView(btnPick);
        layout.addView(tvPhotoStatus);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(ctx)
                .setTitle(existing == null ? "Add New Product" : "Edit Product")
                .setView(scroll)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) return;

                    double price = parseDouble(etPrice.getText().toString(), 99.0);
                    double mrp = parseDouble(etMrp.getText().toString(), Math.round(price * 1.15));
                    int stock = parseInt(etStock.getText().toString(), 20);

                    String catId = "cat_rice_dal";
                    String catName = "Rice, Atta & Dal";
                    int idx = spCategory.getSelectedItemPosition();
                    if (!categories.isEmpty() && idx >= 0 && idx < categories.size()) {
                        Category chosen = categories.get(idx);
                        catId = chosen.getId() != null ? chosen.getId() : catId;
                        catName = chosen.getName();
                    }

                    Product p = existing != null ? existing : new Product();
                    p.setName(name);
                    String gu = etNameGu.getText().toString().trim();
                    p.setNameGu(gu.isEmpty() ? name : gu);
                    p.setCategoryId(catId);
                    p.setCategoryName(catName);
                    String unit = etUnit.getText().toString().trim();
                    p.setUnit(unit.isEmpty() ? "1 pack" : unit);
                    String desc = etDesc.getText().toString().trim();
                    p.setDescription(desc.isEmpty() ? "Freshly stocked by FreshMart Host." : desc);
                    p.setPrice(price);
                    p.setMrp(Math.max(price, mrp));
                    p.setStock(Math.max(0, stock));
                    p.setOfferBadge(etOfferBadge.getText().toString().trim());
                    String imgUrl = etImageUrl.getText().toString().trim();
                    if (!imgUrl.isEmpty()) p.setImageUrl(imgUrl);
                    p.setActive(cbActive.isChecked());
                    p.setFeatured(cbFeatured.isChecked());
                    p.setBestSeller(cbBestSeller.isChecked());
                    p.setOnOffer(cbOnOffer.isChecked());
                    if (existing == null) {
                        p.setPopularity(85);
                        p.setRatingAvg(4.8);
                        p.setRatingCount(1);
                    }
                    listener.onSave(existing != null ? existing.getId() : null, p);
                });

        if (existing != null && existing.getId() != null) {
            builder.setNeutralButton(R.string.label_delete, (d, w) -> listener.onDelete(existing.getId()));
        }
        builder.show();
    }

    public static void showCategoryDialog(
            @NonNull Context ctx,
            @Nullable Category existing,
            @NonNull CategorySaveListener listener
    ) {
        ScrollView scroll = new ScrollView(ctx);
        LinearLayout layout = createFormContainer(ctx);
        scroll.addView(layout);

        EditText etName = addInput(ctx, layout, "Category Name *", existing != null ? existing.getName() : "", InputType.TYPE_CLASS_TEXT);
        EditText etNameGu = addInput(ctx, layout, "Gujarati Name", existing != null ? existing.getNameGu() : "", InputType.TYPE_CLASS_TEXT);
        EditText etOrder = addInput(ctx, layout, "Display Order (1, 2, 3...)", existing != null ? String.valueOf(existing.getDisplayOrder()) : "7", InputType.TYPE_CLASS_NUMBER);
        EditText etImageUrl = addInput(ctx, layout, "Image URL (optional)", existing != null ? existing.getImageUrl() : "", InputType.TYPE_TEXT_VARIATION_URI);
        CheckBox cbActive = addCheckbox(ctx, layout, "Active (Show in Store)", existing == null || existing.isActive());

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(ctx)
                .setTitle(existing == null ? "Add Category" : "Edit Category")
                .setView(scroll)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) return;
                    Category c = existing != null ? existing : new Category();
                    c.setName(name);
                    c.setNameGu(etNameGu.getText().toString().trim().isEmpty() ? name : etNameGu.getText().toString().trim());
                    c.setDisplayOrder(parseInt(etOrder.getText().toString(), 7));
                    c.setImageUrl(etImageUrl.getText().toString().trim());
                    c.setIconKey(existing != null && !existing.getIconKey().isBlank() ? existing.getIconKey() : "store");
                    c.setActive(cbActive.isChecked());
                    listener.onSave(existing != null ? existing.getId() : null, c);
                });

        if (existing != null && existing.getId() != null) {
            builder.setNeutralButton(R.string.label_delete, (d, w) -> listener.onDelete(existing.getId()));
        }
        builder.show();
    }

    public static void showOrderDialog(
            @NonNull Context ctx,
            @NonNull Order order,
            @NonNull OrderUpdateListener listener
    ) {
        if (order.getId() == null) return;
        LinearLayout layout = createFormContainer(ctx);

        TextView tvInfo = new TextView(ctx);
        tvInfo.setText("Invoice: " + order.getInvoiceNumber()
                + "\nMethod: " + order.getPaymentMethod() + " • Fulfillment: " + order.getFulfillmentType()
                + "\nAddress: " + order.getShippingAddress());
        tvInfo.setPadding(0, 0, 0, 16);
        layout.addView(tvInfo);

        String[] statuses = {"PLACED", "CONFIRMED", "PACKED", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED"};
        TextView lblStatus = new TextView(ctx);
        lblStatus.setText("Order Fulfillment Status:");
        layout.addView(lblStatus);
        Spinner spStatus = new Spinner(ctx);
        spStatus.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, statuses));
        for (int i = 0; i < statuses.length; i++) {
            if (statuses[i].equalsIgnoreCase(order.getStatus())) spStatus.setSelection(i);
        }
        layout.addView(spStatus);

        String[] payStatuses = {"PENDING", "PAID", "FAILED"};
        TextView lblPay = new TextView(ctx);
        lblPay.setText("Payment Status:");
        lblPay.setPadding(0, 14, 0, 0);
        layout.addView(lblPay);
        Spinner spPay = new Spinner(ctx);
        spPay.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, payStatuses));
        for (int i = 0; i < payStatuses.length; i++) {
            if (payStatuses[i].equalsIgnoreCase(order.getPaymentStatus())) spPay.setSelection(i);
        }
        layout.addView(spPay);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Manage Order " + order.getInvoiceNumber())
                .setView(layout)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton("Update Order", (d, w) -> listener.onUpdate(
                        order.getId(),
                        statuses[spStatus.getSelectedItemPosition()],
                        payStatuses[spPay.getSelectedItemPosition()]
                ))
                .show();
    }

    public static void showPlanDialog(
            @NonNull Context ctx,
            @NonNull MembershipPlan plan,
            @NonNull PlanSaveListener listener
    ) {
        ScrollView scroll = new ScrollView(ctx);
        LinearLayout layout = createFormContainer(ctx);
        scroll.addView(layout);

        EditText etName = addInput(ctx, layout, "Plan Display Name", plan.getName(), InputType.TYPE_CLASS_TEXT);
        EditText etPrice = addInput(ctx, layout, "Monthly Price ₹", String.valueOf(plan.getMonthlyPrice()), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etDiscount = addInput(ctx, layout, "Store Discount %", String.valueOf(plan.getDiscountPercent()), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etCashback = addInput(ctx, layout, "Cashback %", String.valueOf(plan.getCashbackPercent()), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etTagline = addInput(ctx, layout, "Tagline", plan.getTagline(), InputType.TYPE_CLASS_TEXT);
        CheckBox cbFreeDel = addCheckbox(ctx, layout, "Always Free Delivery", plan.isFreeDelivery());
        CheckBox cbActive = addCheckbox(ctx, layout, "Active Plan", plan.isActive());

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Edit " + plan.getCode() + " Membership Plan")
                .setView(scroll)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    plan.setName(etName.getText().toString().trim().isEmpty() ? plan.getName() : etName.getText().toString().trim());
                    plan.setMonthlyPrice(parseDouble(etPrice.getText().toString(), plan.getMonthlyPrice()));
                    plan.setDiscountPercent(parseDouble(etDiscount.getText().toString(), plan.getDiscountPercent()));
                    plan.setCashbackPercent(parseDouble(etCashback.getText().toString(), plan.getCashbackPercent()));
                    plan.setTagline(etTagline.getText().toString().trim());
                    plan.setFreeDelivery(cbFreeDel.isChecked());
                    plan.setActive(cbActive.isChecked());
                    listener.onSave(plan);
                })
                .show();
    }

    public static void showCouponDialog(
            @NonNull Context ctx,
            @Nullable Coupon existing,
            @NonNull CouponSaveListener listener
    ) {
        ScrollView scroll = new ScrollView(ctx);
        LinearLayout layout = createFormContainer(ctx);
        scroll.addView(layout);

        EditText etCode = addInput(ctx, layout, "Coupon Code * (e.g. FESTIVE100)", existing != null ? existing.getCode() : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        if (existing != null) etCode.setEnabled(false);
        EditText etTitle = addInput(ctx, layout, "Title (e.g. Flat ₹100 Off)", existing != null ? existing.getTitle() : "", InputType.TYPE_CLASS_TEXT);
        EditText etDesc = addInput(ctx, layout, "Description", existing != null ? existing.getDescription() : "", InputType.TYPE_CLASS_TEXT);

        String[] types = {"FLAT", "PERCENT"};
        TextView lblType = new TextView(ctx);
        lblType.setText("Discount Type:");
        lblType.setPadding(0, 10, 0, 4);
        layout.addView(lblType);
        Spinner spType = new Spinner(ctx);
        spType.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, types));
        if (existing != null && "PERCENT".equalsIgnoreCase(existing.getDiscountType())) spType.setSelection(1);
        layout.addView(spType);

        EditText etVal = addInput(ctx, layout, "Discount Value (₹ or %)", existing != null ? String.valueOf(existing.getDiscountValue()) : "50", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etMax = addInput(ctx, layout, "Max Discount ₹", existing != null ? String.valueOf(existing.getMaxDiscount()) : "150", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etMin = addInput(ctx, layout, "Min Order Amount ₹", existing != null ? String.valueOf(existing.getMinOrderAmount()) : "299", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        CheckBox cbActive = addCheckbox(ctx, layout, "Active Coupon", existing == null || existing.isActive());

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(ctx)
                .setTitle(existing == null ? "Create Promo Coupon" : "Edit Coupon " + existing.getCode())
                .setView(scroll)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String code = etCode.getText().toString().trim().toUpperCase(Locale.ROOT);
                    if (code.length() < 3) return;
                    double val = Math.max(1.0, parseDouble(etVal.getText().toString(), 50.0));
                    double maxD = parseDouble(etMax.getText().toString(), val);
                    double minO = parseDouble(etMin.getText().toString(), 299.0);
                    String type = types[spType.getSelectedItemPosition()];

                    Coupon c = existing != null ? existing : new Coupon();
                    c.setCode(code);
                    c.setTitle(etTitle.getText().toString().trim().isEmpty()
                            ? ("PERCENT".equals(type) ? (int) val + "% Off" : "Flat ₹" + (int) val + " Off")
                            : etTitle.getText().toString().trim());
                    c.setDescription(etDesc.getText().toString().trim().isEmpty()
                            ? "Managed via FreshMart Host Control Center" : etDesc.getText().toString().trim());
                    c.setDiscountType(type);
                    c.setDiscountValue(val);
                    c.setMaxDiscount(maxD);
                    c.setMinOrderAmount(minO);
                    c.setActive(cbActive.isChecked());
                    listener.onSave(c);
                });

        if (existing != null && !existing.getCode().isBlank()) {
            builder.setNeutralButton(R.string.label_delete, (d, w) -> listener.onDelete(existing.getCode()));
        }
        builder.show();
    }

    public static void showCustomerTierDialog(
            @NonNull Context ctx,
            @NonNull UserProfile user,
            @NonNull TierAssignListener listener
    ) {
        String targetUid = user.getId() != null && !user.getId().isBlank() ? user.getId() : user.getUserId();
        if (targetUid == null || targetUid.isBlank()) return;

        String[] tiers = {"BASIC", "BRONZE", "SILVER", "GOLD", "PLATINUM"};
        String[] labels = {
                "Basic (Free — 0% off)",
                "Bronze (₹49/mo — 2% off, 0.5% cashback)",
                "Silver (₹99/mo — 3% off, 1% cashback)",
                "Gold (₹199/mo — 6% off, 2% cashback)",
                "Platinum (₹349/mo — 10% off, 4% cashback, Free Delivery)"
        };

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Assign Membership for " + user.getFullName())
                .setItems(labels, (d, which) -> listener.onAssign(targetUid, tiers[which]))
                .setNegativeButton(R.string.label_cancel, null)
                .show();
    }

    private static LinearLayout createFormContainer(@NonNull Context ctx) {
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * ctx.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, pad / 2);
        return layout;
    }

    private static EditText addInput(@NonNull Context ctx, @NonNull LinearLayout parent,
                                     @NonNull String hint, @NonNull String initial, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(initial);
        et.setInputType(inputType);
        parent.addView(et);
        return et;
    }

    private static CheckBox addCheckbox(@NonNull Context ctx, @NonNull LinearLayout parent,
                                        @NonNull String label, boolean checked) {
        CheckBox cb = new CheckBox(ctx);
        cb.setText(label);
        cb.setChecked(checked);
        parent.addView(cb);
        return cb;
    }

    private static double parseDouble(String text, double fallback) {
        try {
            return Double.parseDouble(text.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
