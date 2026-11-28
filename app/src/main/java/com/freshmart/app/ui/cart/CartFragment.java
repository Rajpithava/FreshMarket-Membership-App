package com.freshmart.app.ui.cart;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.databinding.FragmentCartBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.CartAdapter;

/**
 * Screen 6: Shopping basket with +/- quantity updates, item removal,
 * Firestore coupon validation, live membership discount & 5% GST breakdown.
 */
public class CartFragment extends BaseFragment<FragmentCartBinding> {

    private MainViewModel viewModel;
    private CartAdapter adapter;

    @NonNull
    @Override
    protected FragmentCartBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentCartBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        adapter = new CartAdapter(new CartAdapter.CartActions() {
            @Override public void onIncrement(@NonNull String productId) { viewModel.updateCartQuantity(productId, 1); }
            @Override public void onDecrement(@NonNull String productId) { viewModel.updateCartQuantity(productId, -1); }
            @Override public void onRemove(@NonNull String productId) { viewModel.removeFromCart(productId); }
        });

        binding.rvCartItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvCartItems.setAdapter(adapter);

        binding.btnBrowseProducts.setOnClickListener(v ->
                navController().navigate(R.id.action_cart_to_products));

        binding.btnApplyCoupon.setOnClickListener(v -> {
            String code = binding.etCouponCode.getText() != null
                    ? binding.etCouponCode.getText().toString().trim() : "";
            viewModel.applyCouponCode(code);
        });

        binding.tvAppliedCoupon.setOnClickListener(v -> {
            viewModel.removeCoupon();
            showSnackbar("Coupon removed.");
        });

        binding.btnProceedCheckout.setOnClickListener(v ->
                navController().navigate(R.id.action_cart_to_checkout));

        observeData();
    }

    private void observeData() {
        viewModel.getCartItems().observe(getViewLifecycleOwner(), items -> {
            boolean empty = items == null || items.isEmpty();
            binding.layoutEmptyCart.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.scrollCartContent.setVisibility(empty ? View.GONE : View.VISIBLE);
            if (!empty) adapter.submitList(items);
        });

        viewModel.getAppliedCoupon().observe(getViewLifecycleOwner(), coupon -> {
            if (coupon != null) {
                binding.tvAppliedCoupon.setVisibility(View.VISIBLE);
                binding.tvAppliedCoupon.setText("Applied: " + coupon.getCode() + " (" + coupon.getTitle() + ") — Tap to remove");
            } else {
                binding.tvAppliedCoupon.setVisibility(View.GONE);
            }
        });

        viewModel.getCartTotals().observe(getViewLifecycleOwner(), t -> {
            if (t == null) return;
            String breakdown = getString(R.string.label_subtotal) + ": " + CurrencyUtils.formatInr(t.subtotal)
                    + "\n" + getString(R.string.label_membership_discount) + ": -" + CurrencyUtils.formatInr(t.membershipDiscount)
                    + "\n" + getString(R.string.label_coupon_discount) + ": -" + CurrencyUtils.formatInr(t.couponDiscount)
                    + "\n" + getString(R.string.label_delivery_fee) + ": "
                    + (t.deliveryFee <= 0 ? "FREE" : CurrencyUtils.formatInr(t.deliveryFee))
                    + "\n" + getString(R.string.label_gst) + ": " + CurrencyUtils.formatInr(t.gstAmount);
            binding.tvSummaryBreakdown.setText(breakdown);
            binding.tvGrandTotal.setText(CurrencyUtils.formatInr(t.grandTotal));
        });

        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isBlank()) {
                showSnackbar(msg);
                viewModel.consumeToast();
            }
        });
    }
}
