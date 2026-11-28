package com.freshmart.app.ui.loyalty;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentLoyaltyBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;

import java.util.Map;

/**
 * Screen 14: Loyalty & Rewards — points balance, server-side redemption,
 * referral code sharing & applying, and scheduled birthday reward status.
 */
public class LoyaltyFragment extends BaseFragment<FragmentLoyaltyBinding> {

    private MainViewModel viewModel;
    private String myReferralCode = "";
    private long currentPoints = 0;

    @NonNull
    @Override
    protected FragmentLoyaltyBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentLoyaltyBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        binding.btnLoyaltyBack.setOnClickListener(v -> navController().navigateUp());

        binding.btnShareReferral.setOnClickListener(v -> {
            if (myReferralCode.isBlank()) return;
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT,
                    "Shop farm-fresh groceries on FreshMart! Use my referral code "
                            + myReferralCode + " to earn bonus loyalty points.");
            startActivity(Intent.createChooser(share, "Share FreshMart Referral"));
        });

        binding.btnApplyReferral.setOnClickListener(v -> {
            String code = binding.etFriendReferral.getText() != null
                    ? binding.etFriendReferral.getText().toString().trim() : "";
            if (code.isBlank()) {
                showSnackbar("Enter a friend's referral code.");
                return;
            }
            appContainer().getFunctionsRepository().applyReferral(code, new DataCallback<>() {
                @Override public void onSuccess(@Nullable Map<String, Object> data) {
                    if (binding != null) showSnackbar("Referral applied! Bonus points credited.");
                }
                @Override public void onError(@NonNull String message) {
                    if (binding != null) showSnackbar(message);
                }
            });
        });

        binding.btnRedeemPoints.setOnClickListener(v -> {
            if (currentPoints < 100) {
                showSnackbar("You need at least 100 points to redeem ₹25 cashback.");
                return;
            }
            appContainer().getFunctionsRepository().redeemLoyaltyPoints(100, new DataCallback<>() {
                @Override public void onSuccess(@Nullable Map<String, Object> data) {
                    if (binding != null) showSnackbar("Redeemed 100 points for ₹25 cashback!");
                }
                @Override public void onError(@NonNull String message) {
                    if (binding != null) showSnackbar(message);
                }
            });
        });

        observeData();
    }

    private void observeData() {
        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            if (profile == null) return;
            myReferralCode = profile.getReferralCode();
            binding.tvMyReferralCode.setText(myReferralCode.isBlank() ? "FM-MEMBER" : myReferralCode);
            if (!profile.getBirthday().isBlank()) {
                binding.tvBirthdayStatus.setText("Saved Birthday: " + profile.getBirthday()
                        + "\nAutomated birthday bonus points & gift coupon are credited on your birthday every year.");
            } else {
                binding.tvBirthdayStatus.setText("Add your birthday in Settings (YYYY-MM-DD) to unlock your annual FreshMart birthday reward!");
            }
        });

        viewModel.getLoyalty().observe(getViewLifecycleOwner(), loy -> {
            if (loy == null) {
                currentPoints = 0;
                binding.tvLoyaltyPoints.setText("0 pts");
                binding.tvLoyaltyMeta.setText("Cashback Wallet: ₹0.00 • Referrals: 0");
                return;
            }
            currentPoints = loy.getPoints();
            binding.tvLoyaltyPoints.setText(loy.getPoints() + " pts");
            binding.tvLoyaltyMeta.setText("Cashback Wallet: " + CurrencyUtils.formatInr(loy.getCashbackBalance())
                    + " • Lifetime: " + loy.getLifetimePoints() + " pts • Referrals: " + loy.getReferralCount());
        });
    }
}
