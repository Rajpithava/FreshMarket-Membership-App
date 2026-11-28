package com.freshmart.app.ui.membership;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.MainActivity;
import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentMembershipCustomizeBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.domain.MembershipPricingCalculator;
import com.freshmart.app.ui.MainViewModel;
import com.google.firebase.auth.FirebaseUser;

import java.util.Map;

/**
 * Screen 10: Membership customization screen supporting all 5 tiers
 * (Basic, Bronze, Silver, Gold, Platinum) with LIVE price calculator,
 * server-verified Razorpay checkout, and direct Firestore activation.
 */
public class MembershipCustomizeFragment extends BaseFragment<FragmentMembershipCustomizeBinding> {

    private MainViewModel viewModel;
    private String selectedPlan = "GOLD";
    private int selectedMonths = 12;
    private int extraFamilyCount = 0;

    @NonNull
    @Override
    protected FragmentMembershipCustomizeBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentMembershipCustomizeBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        if (getArguments() != null) {
            selectedPlan = getArguments().getString("planCode", "GOLD").toUpperCase();
        }
        preselectTierChip(selectedPlan);

        binding.btnCalcBack.setOnClickListener(v -> navController().navigateUp());
        setupControls();
        recalculateAndRender();
        observeOutcome();
    }

    private void preselectTierChip(@NonNull String code) {
        switch (code) {
            case "BASIC" -> binding.chipBasic.setChecked(true);
            case "BRONZE" -> binding.chipBronze.setChecked(true);
            case "SILVER" -> binding.chipSilver.setChecked(true);
            case "PLATINUM" -> binding.chipPlatinum.setChecked(true);
            default -> binding.chipGold.setChecked(true);
        }
    }

    private void setupControls() {
        binding.chipGroupTier.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.contains(R.id.chipBasic)) selectedPlan = "BASIC";
            else if (ids.contains(R.id.chipBronze)) selectedPlan = "BRONZE";
            else if (ids.contains(R.id.chipSilver)) selectedPlan = "SILVER";
            else if (ids.contains(R.id.chipPlatinum)) selectedPlan = "PLATINUM";
            else selectedPlan = "GOLD";
            recalculateAndRender();
        });

        binding.chipGroupDuration.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.contains(R.id.chipDur1)) selectedMonths = 1;
            else if (ids.contains(R.id.chipDur3)) selectedMonths = 3;
            else if (ids.contains(R.id.chipDur6)) selectedMonths = 6;
            else selectedMonths = 12;
            recalculateAndRender();
        });

        binding.btnExtraMinus.setOnClickListener(v -> {
            if (extraFamilyCount > 0) {
                extraFamilyCount--;
                binding.tvExtraCount.setText(String.valueOf(extraFamilyCount));
                recalculateAndRender();
            }
        });

        binding.btnExtraPlus.setOnClickListener(v -> {
            if (extraFamilyCount < 10) {
                extraFamilyCount++;
                binding.tvExtraCount.setText(String.valueOf(extraFamilyCount));
                recalculateAndRender();
            }
        });

        binding.switchPriority.setOnCheckedChangeListener((b, c) -> recalculateAndRender());
        binding.switchBirthday.setOnCheckedChangeListener((b, c) -> recalculateAndRender());
        binding.switchExtraCashback.setOnCheckedChangeListener((b, c) -> recalculateAndRender());

        binding.btnActivateMembership.setOnClickListener(v -> startServerMembershipCheckout());
        binding.btnSavePlanDirect.setOnClickListener(v -> activateDirectInFirestore());
    }

    private MembershipPricingCalculator.Breakdown currentBreakdown() {
        return MembershipPricingCalculator.calculate(
                selectedPlan,
                selectedMonths,
                extraFamilyCount,
                binding.switchPriority.isChecked(),
                binding.switchBirthday.isChecked(),
                binding.switchExtraCashback.isChecked()
        );
    }

    private void recalculateAndRender() {
        MembershipPricingCalculator.Breakdown b = currentBreakdown();

        String cashbackStr = (b.cashbackPercent == Math.floor(b.cashbackPercent))
                ? ((int) b.cashbackPercent) + "%" : b.cashbackPercent + "%";

        String text = "Plan (" + b.planName + " × " + b.durationMonths + " mo): " + CurrencyUtils.formatInr(b.planSubtotal)
                + "\nExtra Family (" + b.extraFamilyMembers + " × ₹79 × " + b.durationMonths + " mo): " + CurrencyUtils.formatInr(b.extraFamilySubtotal)
                + "\nAdd-ons (" + b.durationMonths + " mo): " + CurrencyUtils.formatInr(b.addonsSubtotal)
                + "\nGross Subtotal: " + CurrencyUtils.formatInr(b.grossTotal)
                + "\nDuration Discount (" + (int) b.durationDiscountPercent + "%): -" + CurrencyUtils.formatInr(b.durationDiscountAmount)
                + "\nYearly Bonus Discount (" + (int) b.yearlyDiscountPercent + "%): -" + CurrencyUtils.formatInr(b.yearlyDiscountAmount)
                + "\n\nUnlocked Perks: " + (int) b.storeDiscountPercent + "% Store Off • "
                + cashbackStr + " Cashback • "
                + (4 + b.extraFamilyMembers) + " Family Slots"
                + (b.freeDelivery ? " • FREE Delivery" : "");

        binding.tvLiveBreakdown.setText(text);
        binding.tvLiveFinalTotal.setText(CurrencyUtils.formatInr(b.finalPayable));
        binding.btnActivateMembership.setText(b.finalPayable <= 0
                ? R.string.calc_activate_basic
                : R.string.calc_pay_now);
    }

    private void activateDirectInFirestore() {
        MembershipPricingCalculator.Breakdown b = currentBreakdown();
        setButtonsEnabled(false);
        appContainer().getSubscriptionRepository().saveSubscriptionTier(b, new DataCallback<>() {
            @Override
            public void onSuccess(@Nullable String membershipId) {
                FirebaseUser user = appContainer().getFirebaseAuth().getCurrentUser();
                if (user != null) {
                    appContainer().getUserRepository().saveMembershipRegistration(
                            user, b.planCode, null, null, new DataCallback<>() {
                                @Override public void onSuccess(@Nullable Void data) {}
                                @Override public void onError(@NonNull String message) {}
                            }
                    );
                }
                if (b.finalPayable > 0 && membershipId != null) {
                    appContainer().getPaymentRepository().recordPaymentReceipt(
                            "MEMBERSHIP", membershipId, b.finalPayable, "RECORDED"
                    );
                }
                if (binding == null) return;
                setButtonsEnabled(true);
                showSnackbar(b.planName + " Membership saved to Firebase (" + membershipId + ")!");
                navController().navigate(R.id.action_customize_to_card);
            }

            @Override
            public void onError(@NonNull String message) {
                if (binding == null) return;
                setButtonsEnabled(true);
                showSnackbar(message);
            }
        });
    }

    private void startServerMembershipCheckout() {
        MembershipPricingCalculator.Breakdown b = currentBreakdown();
        if (b.finalPayable <= 0) {
            activateDirectInFirestore();
            return;
        }

        setButtonsEnabled(false);
        appContainer().getFunctionsRepository().createMembershipOrder(
                selectedPlan,
                selectedMonths,
                extraFamilyCount,
                binding.switchPriority.isChecked(),
                binding.switchBirthday.isChecked(),
                binding.switchExtraCashback.isChecked(),
                new DataCallback<>() {
                    @Override
                    public void onSuccess(@Nullable Map<String, Object> data) {
                        if (binding == null) return;
                        setButtonsEnabled(true);
                        if (data == null) {
                            showSnackbar("Empty response from membership server.");
                            return;
                        }
                        if (Boolean.TRUE.equals(data.get("freeActivated"))) {
                            showSnackbar("Free Basic Membership activated!");
                            navController().navigate(R.id.action_customize_to_card);
                            return;
                        }
                        String rzpOrderId = data.get("razorpayOrderId") != null ? String.valueOf(data.get("razorpayOrderId")) : "";
                        long amountPaise = data.get("amountPaise") instanceof Number n ? n.longValue() : 0L;
                        String keyId = data.get("keyId") != null ? String.valueOf(data.get("keyId")) : null;
                        if (rzpOrderId.isBlank() || amountPaise <= 0) {
                            showSnackbar("Server could not create Razorpay order.");
                            return;
                        }
                        ((MainActivity) requireActivity()).launchRazorpayCheckout(
                                "MEMBERSHIP",
                                rzpOrderId,
                                amountPaise,
                                "FreshMart " + selectedPlan + " (" + selectedMonths + " mo)",
                                keyId
                        );
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (binding == null) return;
                        setButtonsEnabled(true);
                        showSnackbar("Cloud Function offline — tap 'Activate & Save Plan to Firebase' below to save directly.");
                    }
                }
        );
    }

    private void setButtonsEnabled(boolean enabled) {
        if (binding == null) return;
        binding.progressMembershipPay.setVisibility(enabled ? View.GONE : View.VISIBLE);
        binding.btnActivateMembership.setEnabled(enabled);
        binding.btnSavePlanDirect.setEnabled(enabled);
    }

    private void observeOutcome() {
        viewModel.getLoading().observe(getViewLifecycleOwner(), isLoading ->
                setButtonsEnabled(!Boolean.TRUE.equals(isLoading)));

        viewModel.getPaymentOutcome().observe(getViewLifecycleOwner(), outcome -> {
            if (outcome == null || !"MEMBERSHIP".equals(outcome.purpose)) return;
            viewModel.clearPaymentOutcome();
            showSnackbar(outcome.message);
            if (outcome.success) {
                navController().navigate(R.id.action_customize_to_card);
            }
        });
    }
}
