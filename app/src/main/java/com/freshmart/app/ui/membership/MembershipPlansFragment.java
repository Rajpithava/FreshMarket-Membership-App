package com.freshmart.app.ui.membership;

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
import com.freshmart.app.databinding.FragmentMembershipPlansBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.MembershipPlanAdapter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Screen 9: Membership plans showcase (Basic, Silver, Gold, Platinum)
 * with current membership status, digital QR card shortcut, and Family Members shortcut.
 */
public class MembershipPlansFragment extends BaseFragment<FragmentMembershipPlansBinding> {

    private MainViewModel viewModel;
    private MembershipPlanAdapter adapter;
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);

    @NonNull
    @Override
    protected FragmentMembershipPlansBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentMembershipPlansBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        adapter = new MembershipPlanAdapter(plan -> {
            Bundle args = new Bundle();
            args.putString("planCode", plan.getCode());
            navController().navigate(R.id.action_plans_to_customize, args);
        });
        binding.rvPlans.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPlans.setAdapter(adapter);

        binding.btnOpenDigitalCard.setOnClickListener(v ->
                navController().navigate(R.id.action_plans_to_card));
        binding.btnOpenFamily.setOnClickListener(v ->
                navController().navigate(R.id.action_plans_to_family));
        binding.btnOpenCalculator.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("planCode", "GOLD");
            navController().navigate(R.id.action_plans_to_customize, args);
        });

        observeData();
    }

    private void observeData() {
        viewModel.getSubscription().observe(getViewLifecycleOwner(), sub -> {
            if (sub != null && sub.isCurrentlyActive()) {
                binding.tvActivePlanBadge.setText(sub.getStatus() + " • ID: " + sub.getMembershipId());
                binding.tvActivePlanTitle.setText(sub.getPlanName() + " Membership");
                String expiry = sub.getExpiryDate() != null ? sdf.format(sub.getExpiryDate().toDate()) : "Lifetime";
                binding.tvActivePlanDetails.setText(
                        (int) sub.getDiscountPercent() + "% Off • " + (int) sub.getCashbackPercent()
                                + "% Cashback • " + sub.getTotalAllowedFamilySlots()
                                + " Family Slots • Valid till " + expiry
                );
            } else {
                binding.tvActivePlanBadge.setText("FREE TIER");
                binding.tvActivePlanTitle.setText("Upgrade to FreshMart Club");
                binding.tvActivePlanDetails.setText(R.string.membership_subtitle);
            }
        });

        viewModel.getMembershipPlans().observe(getViewLifecycleOwner(), plans -> {
            boolean empty = plans == null || plans.isEmpty();
            binding.tvEmptyPlans.setVisibility(empty ? View.VISIBLE : View.GONE);
            adapter.submitList(empty ? new ArrayList<>() : plans);
        });
    }
}
