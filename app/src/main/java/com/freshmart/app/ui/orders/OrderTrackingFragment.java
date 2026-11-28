package com.freshmart.app.ui.orders;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentOrderTrackingBinding;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;
import java.util.Map;

/**
 * Screen 8b: Live real-time Firestore order tracking with 5-stage progress and GST invoice summary.
 */
public class OrderTrackingFragment extends BaseFragment<FragmentOrderTrackingBinding> {

    private static final List<String> STAGES = List.of(
            "PLACED", "CONFIRMED", "PACKED", "OUT_FOR_DELIVERY", "DELIVERED"
    );

    private ListenerRegistration orderListener;
    private String orderId = "";

    @NonNull
    @Override
    protected FragmentOrderTrackingBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentOrderTrackingBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        orderId = getArguments() != null ? getArguments().getString("orderId", "") : "";

        binding.btnTrackBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnCancelOrder.setOnClickListener(v -> appContainer().getOrderRepository()
                .cancelOrder(orderId, new DataCallback<>() {
                    @Override public void onSuccess(@Nullable Void data) {
                        if (binding != null) showSnackbar("Order cancelled.");
                    }
                    @Override public void onError(@NonNull String message) {
                        if (binding != null) showSnackbar(message);
                    }
                }));

        if (!orderId.isBlank()) {
            orderListener = appContainer().getOrderRepository().observeOrderById(orderId, new DataCallback<>() {
                @Override
                public void onSuccess(@Nullable Order order) {
                    if (binding == null || order == null) return;
                    bindOrder(order);
                }

                @Override
                public void onError(@NonNull String message) {
                    if (binding != null) showSnackbar(message);
                }
            });
        }
    }

    private void bindOrder(@NonNull Order o) {
        binding.tvTrackInvoice.setText("Invoice: " + (o.getInvoiceNumber().isBlank() ? o.getId() : o.getInvoiceNumber()));
        binding.tvTrackStatusBadge.setText("STATUS: " + o.getStatus());

        int currentIdx = STAGES.indexOf(o.getStatus());
        StringBuilder steps = new StringBuilder();
        if ("CANCELLED".equalsIgnoreCase(o.getStatus())) {
            steps.append("✕ Order was cancelled.");
        } else {
            for (int i = 0; i < STAGES.size(); i++) {
                String mark = (i <= currentIdx) ? "✔ " : "○ ";
                steps.append(mark).append(STAGES.get(i).replace('_', ' '));
                if (i < STAGES.size() - 1) steps.append("\n");
            }
        }
        binding.tvTrackSteps.setText(steps.toString());

        StringBuilder itemsText = new StringBuilder();
        for (Map<String, Object> item : o.getItems()) {
            itemsText.append("• ").append(item.getOrDefault("name", "Item"))
                    .append(" x").append(item.getOrDefault("qty", 1))
                    .append(" (₹").append(item.getOrDefault("price", 0)).append(")\n");
        }
        String details = "Fulfillment: " + o.getFulfillmentType()
                + "\nSlot: " + o.getDeliverySlot()
                + "\nAddress: " + o.getShippingAddress()
                + "\nPayment: " + o.getPaymentMethod() + " (" + o.getPaymentStatus() + ")"
                + "\n\nItems:\n" + itemsText
                + "\nSubtotal: " + CurrencyUtils.formatInr(o.getSubtotal())
                + "\nMembership Discount: -" + CurrencyUtils.formatInr(o.getMembershipDiscount())
                + "\nCoupon Discount: -" + CurrencyUtils.formatInr(o.getCouponDiscount())
                + "\nDelivery Fee: " + CurrencyUtils.formatInr(o.getDeliveryFee())
                + "\nGST (5%): " + CurrencyUtils.formatInr(o.getGstAmount())
                + "\nGrand Total: " + CurrencyUtils.formatInr(o.getTotalAmount());
        binding.tvTrackDetails.setText(details);

        binding.btnCancelOrder.setVisibility("PLACED".equalsIgnoreCase(o.getStatus()) ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        if (orderListener != null) {
            orderListener.remove();
            orderListener = null;
        }
        super.onDestroyView();
    }
}
