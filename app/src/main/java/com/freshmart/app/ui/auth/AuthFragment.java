package com.freshmart.app.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.repository.AuthRepository;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentAuthBinding;
import com.freshmart.app.domain.MembershipPricingCalculator;
import com.google.firebase.auth.FirebaseUser;

/**
 * 5-Membership Login & Registration screen using Jetpack Credential Manager Google Sign-In
 * (`GetSignInWithGoogleOption`). Users can choose Basic, Bronze, Silver, Gold, or Platinum
 * membership when logging in or registering, and all profile + membership + loyalty data
 * is persisted immediately to Cloud Firestore.
 */
public class AuthFragment extends BaseFragment<FragmentAuthBinding> {

    private String selectedTier = "BASIC";
    private boolean isRegisterMode = false;

    @NonNull
    @Override
    protected FragmentAuthBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentAuthBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (appContainer().getAuthRepository().isSignedIn()) {
            navController().navigate(R.id.action_auth_to_home);
            return;
        }

        binding.chipGroupAuthMode.setOnCheckedStateChangeListener((group, ids) -> {
            isRegisterMode = ids.contains(R.id.chipModeRegister);
            binding.layoutRegisterDetails.setVisibility(isRegisterMode ? View.VISIBLE : View.GONE);
            updateActionButtonLabel();
        });

        binding.chipGroupAuthTier.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.contains(R.id.chipAuthBronze)) selectedTier = "BRONZE";
            else if (ids.contains(R.id.chipAuthSilver)) selectedTier = "SILVER";
            else if (ids.contains(R.id.chipAuthGold)) selectedTier = "GOLD";
            else if (ids.contains(R.id.chipAuthPlatinum)) selectedTier = "PLATINUM";
            else selectedTier = "BASIC";
            renderTierPerks();
            updateActionButtonLabel();
        });

        renderTierPerks();
        updateActionButtonLabel();

        binding.btnGoogleSignIn.setOnClickListener(v -> startGoogleSignIn());
    }

    private void renderTierPerks() {
        MembershipPricingCalculator.Breakdown b = MembershipPricingCalculator.calculate(
                selectedTier, 1, 0, false, false, false
        );
        String perks = b.planName + " Membership ("
                + (b.monthlyPlanPrice <= 0 ? "Free" : CurrencyUtils.formatInr(b.monthlyPlanPrice) + "/mo") + ")\n"
                + "• Store Discount: " + formatPercent(b.storeDiscountPercent)
                + "   • Cashback: " + formatPercent(b.cashbackPercent) + "\n"
                + "• Family Slots: 4 included"
                + (b.freeDelivery ? "   • Always FREE Delivery" : "   • Free Delivery ≥ ₹499")
                + "\n• Includes Digital QR Card & 50 Welcome Loyalty Points";
        binding.tvSelectedTierPerks.setText(perks);
    }

    private String formatPercent(double value) {
        if (value == Math.floor(value)) {
            return ((int) value) + "%";
        }
        return value + "%";
    }

    private void updateActionButtonLabel() {
        if (binding == null) return;
        String tierLabel = MembershipPricingCalculator.getPlanDisplayName(selectedTier);
        if (isRegisterMode) {
            binding.btnGoogleSignIn.setText("Register as " + tierLabel + " (Google)");
        } else {
            binding.btnGoogleSignIn.setText("Login as " + tierLabel + " (Google)");
        }
    }

    private void startGoogleSignIn() {
        setLoading(true);
        binding.tvAuthError.setVisibility(View.GONE);

        String customName = binding.etAuthFullName.getText() != null
                ? binding.etAuthFullName.getText().toString().trim() : "";
        String customPhone = binding.etAuthPhone.getText() != null
                ? binding.etAuthPhone.getText().toString().trim() : "";

        appContainer().getAuthRepository().signInWithGoogle(requireActivity(), new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user) {
                persistMembershipSelection(user, customName, customPhone);
            }

            @Override
            public void onCancelled() {
                requireActivity().runOnUiThread(() -> {
                    if (!isAdded() || binding == null) return;
                    setLoading(false);
                });
            }

            @Override
            public void onError(@NonNull String message) {
                requireActivity().runOnUiThread(() -> {
                    if (!isAdded() || binding == null) return;
                    setLoading(false);
                    binding.tvAuthError.setText(message);
                    binding.tvAuthError.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void persistMembershipSelection(
            @NonNull FirebaseUser user,
            @NonNull String customName,
            @NonNull String customPhone
    ) {
        MembershipPricingCalculator.Breakdown breakdown = MembershipPricingCalculator.calculate(
                selectedTier, 1, 0, false, false, false
        );

        appContainer().getUserRepository().saveMembershipRegistration(
                user,
                selectedTier,
                isRegisterMode ? customName : null,
                isRegisterMode ? customPhone : null,
                new DataCallback<>() {
                    @Override
                    public void onSuccess(@Nullable Void data) {
                        appContainer().getSubscriptionRepository().saveSubscriptionTier(breakdown, new DataCallback<>() {
                            @Override
                            public void onSuccess(@Nullable String membershipId) {
                                appContainer().getLoyaltyRepository().creditWelcomeOrOrderRewards(50, 0.0);
                                if (breakdown.finalPayable > 0 && membershipId != null) {
                                    appContainer().getPaymentRepository().recordPaymentReceipt(
                                            "MEMBERSHIP", membershipId, breakdown.finalPayable, "RECORDED"
                                    );
                                }
                                navigateHomeOnUi();
                            }

                            @Override
                            public void onError(@NonNull String message) {
                                navigateHomeOnUi();
                            }
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        navigateHomeOnUi();
                    }
                }
        );
    }

    private void navigateHomeOnUi() {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (!isAdded() || binding == null) return;
            setLoading(false);
            navController().navigate(R.id.action_auth_to_home);
        });
    }

    private void setLoading(boolean loading) {
        if (binding == null) return;
        binding.btnGoogleSignIn.setEnabled(!loading);
        if (loading) {
            binding.btnGoogleSignIn.setText(R.string.auth_signing_in);
        } else {
            updateActionButtonLabel();
        }
        binding.progressAuth.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
