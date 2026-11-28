package com.freshmart.app.ui.checkout;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.MainActivity;
import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.Coupon;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentCheckoutBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Screen 7: Checkout with saved addresses, Add Address dialog, Home Delivery / Store Pickup,
 * delivery slots, GST invoice summary, COD (orders <= ₹2,000), and Razorpay Test Mode
 * via server-authoritative `createShopOrder` + `verifyShopPayment`.
 */
public class CheckoutFragment extends BaseFragment<FragmentCheckoutBinding> {

    private MainViewModel viewModel;
    private List<Map<String, Object>> savedAddresses = new ArrayList<>();
    private String selectedAddressText = "";
    private String selectedSlot = "Today 7AM–10AM";
    private MainViewModel.CartTotals latestTotals;

    @NonNull
    @Override
    protected FragmentCheckoutBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentCheckoutBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        binding.btnCheckoutBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnAddAddress.setOnClickListener(v -> showAddAddressDialog());

        binding.rgFulfillment.setOnCheckedChangeListener((g, id) -> {
            boolean delivery = id == R.id.rbDelivery;
            binding.layoutAddressSection.setVisibility(delivery ? View.VISIBLE : View.GONE);
            viewModel.setFulfillmentType(delivery ? "DELIVERY" : "PICKUP");
        });

        binding.chipGroupSlots.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.contains(R.id.chipSlotAfternoon)) selectedSlot = "Today 1PM–4PM";
            else if (ids.contains(R.id.chipSlotEvening)) selectedSlot = "Today 6PM–9PM";
            else selectedSlot = "Today 7AM–10AM";
        });

        binding.btnPlaceOrder.setOnClickListener(v -> handlePlaceOrder());
        observeData();
    }

    private void observeData() {
        viewModel.getUserProfile().observe(getViewLifecycleOwner(), this::bindAddresses);

        viewModel.getCartTotals().observe(getViewLifecycleOwner(), t -> {
            if (t == null) return;
            latestTotals = t;
            binding.rbCod.setEnabled(t.codEligible);
            if (!t.codEligible && binding.rbCod.isChecked()) {
                binding.rbRazorpay.setChecked(true);
            }
            double halfGst = CurrencyUtils.round2(t.gstAmount / 2.0);
            String summary = "Items: " + t.itemCount
                    + "\nSubtotal: " + CurrencyUtils.formatInr(t.subtotal)
                    + "\nMembership Savings: -" + CurrencyUtils.formatInr(t.membershipDiscount)
                    + "\nCoupon Discount: -" + CurrencyUtils.formatInr(t.couponDiscount)
                    + "\nDelivery Fee: " + (t.deliveryFee <= 0 ? "FREE" : CurrencyUtils.formatInr(t.deliveryFee))
                    + "\nCGST (2.5%): " + CurrencyUtils.formatInr(halfGst)
                    + "  |  SGST (2.5%): " + CurrencyUtils.formatInr(halfGst)
                    + "\nGrand Total Payable: " + CurrencyUtils.formatInr(t.grandTotal);
            binding.tvCheckoutSummary.setText(summary);
        });

        viewModel.getLoading().observe(getViewLifecycleOwner(), isLoading -> {
            binding.progressCheckout.setVisibility(Boolean.TRUE.equals(isLoading) ? View.VISIBLE : View.GONE);
            binding.btnPlaceOrder.setEnabled(!Boolean.TRUE.equals(isLoading));
        });

        viewModel.getPaymentOutcome().observe(getViewLifecycleOwner(), outcome -> {
            if (outcome == null || !"SHOP_ORDER".equals(outcome.purpose)) return;
            viewModel.clearPaymentOutcome();
            navigateToResult(outcome.success, outcome.referenceId, outcome.message);
        });
    }

    private void bindAddresses(@Nullable UserProfile profile) {
        savedAddresses = profile != null ? new ArrayList<>(profile.getAddresses()) : new ArrayList<>();
        binding.rgSavedAddresses.removeAllViews();
        binding.tvNoAddressHint.setVisibility(savedAddresses.isEmpty() ? View.VISIBLE : View.GONE);
        selectedAddressText = "";

        for (int i = 0; i < savedAddresses.size(); i++) {
            Map<String, Object> a = savedAddresses.get(i);
            String label = String.valueOf(a.getOrDefault("label", "Home"));
            String line = String.valueOf(a.getOrDefault("line1", ""));
            String city = String.valueOf(a.getOrDefault("city", ""));
            String pin = String.valueOf(a.getOrDefault("pincode", ""));
            String formatted = label + ": " + line + ", " + city + " - " + pin;

            RadioButton rb = new RadioButton(requireContext());
            rb.setId(View.generateViewId());
            rb.setText(formatted);
            rb.setOnClickListener(v -> selectedAddressText = formatted);
            binding.rgSavedAddresses.addView(rb);
            if (i == 0) {
                rb.setChecked(true);
                selectedAddressText = formatted;
            }
        }
    }

    private void showAddAddressDialog() {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etLabel = new EditText(requireContext());
        etLabel.setHint("Label (Home / Office)");
        EditText etLine = new EditText(requireContext());
        etLine.setHint("Flat / Street / Landmark");
        EditText etCity = new EditText(requireContext());
        etCity.setHint("City (e.g. Ahmedabad)");
        EditText etPin = new EditText(requireContext());
        etPin.setHint("6-digit Pincode");

        layout.addView(etLabel);
        layout.addView(etLine);
        layout.addView(etCity);
        layout.addView(etPin);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.action_add_address)
                .setView(layout)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String line = etLine.getText().toString().trim();
                    String city = etCity.getText().toString().trim();
                    String pin = etPin.getText().toString().trim();
                    if (line.isEmpty() || city.isEmpty() || pin.length() != 6) {
                        showSnackbar("Enter street address, city, and valid 6-digit pincode.");
                        return;
                    }
                    Map<String, Object> addr = new HashMap<>();
                    addr.put("label", etLabel.getText().toString().trim().isEmpty() ? "Home" : etLabel.getText().toString().trim());
                    addr.put("line1", line);
                    addr.put("city", city);
                    addr.put("pincode", pin);

                    List<Map<String, Object>> updated = new ArrayList<>(savedAddresses);
                    updated.add(addr);
                    appContainer().getUserRepository().saveAddresses(updated, new DataCallback<>() {
                        @Override public void onSuccess(@Nullable Void data) {
                            if (binding != null) showSnackbar("Address saved.");
                        }
                        @Override public void onError(@NonNull String message) {
                            if (binding != null) showSnackbar(message);
                        }
                    });
                })
                .show();
    }

    private void handlePlaceOrder() {
        if (latestTotals == null || latestTotals.itemCount <= 0) {
            showSnackbar("Your basket is empty.");
            return;
        }
        boolean isDelivery = binding.rbDelivery.isChecked();
        if (isDelivery && selectedAddressText.isBlank()) {
            showSnackbar("Please add and select a delivery address first.");
            return;
        }
        String fulfillment = isDelivery ? "DELIVERY" : "PICKUP";
        String address = isDelivery ? selectedAddressText : "FreshMart Store Pickup — SG Highway, Ahmedabad";
        Coupon coupon = viewModel.getAppliedCoupon().getValue();
        String couponCode = coupon != null ? coupon.getCode() : "";

        if (binding.rbCod.isChecked()) {
            if (!latestTotals.codEligible) {
                showSnackbar("Cash on Delivery is available for orders up to ₹25,000 only.");
                return;
            }
            binding.progressCheckout.setVisibility(View.VISIBLE);
            binding.btnPlaceOrder.setEnabled(false);

            Order codOrder = new Order();
            codOrder.setItems(viewModel.buildCartItemMaps());
            codOrder.setFulfillmentType(fulfillment);
            codOrder.setDeliverySlot(selectedSlot);
            codOrder.setShippingAddress(address);
            codOrder.setCouponCode(couponCode);
            codOrder.setSubtotal(latestTotals.subtotal);
            codOrder.setMembershipDiscount(latestTotals.membershipDiscount);
            codOrder.setCouponDiscount(latestTotals.couponDiscount);
            codOrder.setDeliveryFee(latestTotals.deliveryFee);
            codOrder.setGstAmount(latestTotals.gstAmount);
            codOrder.setTotalAmount(latestTotals.grandTotal);

            appContainer().getOrderRepository().placeCodOrder(codOrder, new DataCallback<>() {
                @Override
                public void onSuccess(@Nullable String orderId) {
                    String safeOrderId = orderId != null ? orderId : "";
                    appContainer().getPaymentRepository().recordPaymentReceipt(
                            "SHOP_ORDER", safeOrderId, latestTotals.grandTotal, "PENDING"
                    );
                    com.freshmart.app.data.model.Subscription activeSub = viewModel.getSubscription().getValue();
                    double cbPct = (activeSub != null && activeSub.isCurrentlyActive()) ? activeSub.getCashbackPercent() : 0.0;
                    long earnedPoints = Math.max(5L, (long) Math.floor(latestTotals.grandTotal / 10.0));
                    double earnedCashback = CurrencyUtils.round2(latestTotals.subtotal * (cbPct / 100.0));
                    appContainer().getLoyaltyRepository().creditWelcomeOrOrderRewards(earnedPoints, earnedCashback);

                    if (binding == null) return;
                    binding.progressCheckout.setVisibility(View.GONE);
                    viewModel.clearCart();
                    navigateToResult(true, safeOrderId,
                            "Order saved to Firebase! Earned +" + earnedPoints + " loyalty pts"
                                    + (earnedCashback > 0 ? " & " + CurrencyUtils.formatInr(earnedCashback) + " cashback." : "."));
                }

                @Override
                public void onError(@NonNull String message) {
                    if (binding == null) return;
                    binding.progressCheckout.setVisibility(View.GONE);
                    binding.btnPlaceOrder.setEnabled(true);
                    showSnackbar(message);
                }
            });
        } else {
            // Razorpay server-authoritative flow: Cloud Function computes totals and creates Razorpay order
            binding.progressCheckout.setVisibility(View.VISIBLE);
            binding.btnPlaceOrder.setEnabled(false);
            appContainer().getFunctionsRepository().createShopOrder(
                    viewModel.buildCartItemMaps(), fulfillment, selectedSlot, address, couponCode,
                    new DataCallback<>() {
                        @Override
                        public void onSuccess(@Nullable Map<String, Object> data) {
                            if (binding == null) return;
                            binding.progressCheckout.setVisibility(View.GONE);
                            binding.btnPlaceOrder.setEnabled(true);
                            if (data == null || data.get("razorpayOrderId") == null) {
                                showSnackbar("Server did not return a Razorpay Order ID.");
                                return;
                            }
                            String rzpOrderId = String.valueOf(data.get("razorpayOrderId"));
                            long amountPaise = data.get("amountPaise") instanceof Number n
                                    ? n.longValue() : Math.round(latestTotals.grandTotal * 100);
                            String keyId = data.get("keyId") != null ? String.valueOf(data.get("keyId")) : null;
                            ((MainActivity) requireActivity()).launchRazorpayCheckout(
                                    "SHOP_ORDER", rzpOrderId, amountPaise, "FreshMart Grocery Order", keyId
                            );
                        }

                        @Override
                        public void onError(@NonNull String message) {
                            if (binding == null) return;
                            binding.progressCheckout.setVisibility(View.GONE);
                            binding.btnPlaceOrder.setEnabled(true);
                            showSnackbar(message);
                        }
                    }
            );
        }
    }

    private void navigateToResult(boolean success, @NonNull String orderId, @NonNull String message) {
        Bundle args = new Bundle();
        args.putBoolean("success", success);
        args.putString("orderId", orderId);
        args.putString("message", message);
        navController().navigate(R.id.action_checkout_to_paymentResult, args);
    }
}
