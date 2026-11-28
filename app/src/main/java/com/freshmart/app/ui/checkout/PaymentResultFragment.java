package com.freshmart.app.ui.checkout;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.databinding.FragmentPaymentResultBinding;

/**
 * Screen 8a: Order confirmation & payment result screen (success or failure).
 */
public class PaymentResultFragment extends BaseFragment<FragmentPaymentResultBinding> {

    @NonNull
    @Override
    protected FragmentPaymentResultBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentPaymentResultBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        boolean success = getArguments() == null || getArguments().getBoolean("success", true);
        String orderId = getArguments() != null ? getArguments().getString("orderId", "") : "";
        String message = getArguments() != null ? getArguments().getString("message", "") : "";

        binding.tvResultTitle.setText(success ? R.string.payment_success_title : R.string.payment_failed_title);
        binding.tvResultMessage.setText(message);
        binding.ivResultIcon.setColorFilter(ContextCompat.getColor(requireContext(),
                success ? R.color.fm_success : R.color.fm_error));

        if (!orderId.isBlank()) {
            binding.tvOrderRef.setVisibility(View.VISIBLE);
            binding.tvOrderRef.setText("Order Ref: #" + orderId);
        } else {
            binding.tvOrderRef.setVisibility(View.GONE);
        }

        binding.btnTrackOrder.setVisibility(success && !orderId.isBlank() ? View.VISIBLE : View.GONE);
        binding.btnTrackOrder.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("orderId", orderId);
            navController().navigate(R.id.action_paymentResult_to_tracking, args);
        });

        binding.btnBackHome.setOnClickListener(v ->
                navController().navigate(R.id.action_paymentResult_to_home));
    }
}
