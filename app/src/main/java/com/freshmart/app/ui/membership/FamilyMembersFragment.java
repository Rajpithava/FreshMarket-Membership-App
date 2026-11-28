package com.freshmart.app.ui.membership;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.data.model.FamilyMember;
import com.freshmart.app.data.model.Subscription;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentFamilyMembersBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.FamilyMemberAdapter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen 11: Manage household family members (4 included, extra paid slots via plan customization).
 */
public class FamilyMembersFragment extends BaseFragment<FragmentFamilyMembersBinding> {

    private MainViewModel viewModel;
    private FamilyMemberAdapter adapter;
    private int allowedSlots = 4;
    private int usedSlots = 0;

    @NonNull
    @Override
    protected FragmentFamilyMembersBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentFamilyMembersBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        binding.btnFamilyBack.setOnClickListener(v -> navController().navigateUp());
        adapter = new FamilyMemberAdapter(member -> {
            if (member.getId() == null) return;
            appContainer().getFamilyMemberRepository().removeFamilyMember(member.getId(), new DataCallback<>() {
                @Override public void onSuccess(@Nullable Void data) {
                    if (binding != null) showSnackbar("Removed " + member.getFullName());
                }
                @Override public void onError(@NonNull String message) {
                    if (binding != null) showSnackbar(message);
                }
            });
        });

        binding.rvFamilyMembers.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFamilyMembers.setAdapter(adapter);
        binding.btnAddFamilyMember.setOnClickListener(v -> showAddMemberDialog());

        observeData();
    }

    private void observeData() {
        viewModel.getSubscription().observe(getViewLifecycleOwner(), sub -> {
            allowedSlots = sub != null ? sub.getTotalAllowedFamilySlots() : 4;
            updateCounter();
        });

        viewModel.getFamilyMembers().observe(getViewLifecycleOwner(), members -> {
            List<FamilyMember> list = members != null ? members : new ArrayList<>();
            usedSlots = list.size();
            adapter.submitList(list);
            binding.tvEmptyFamily.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            updateCounter();
        });
    }

    private void updateCounter() {
        binding.tvFamilySlotCounter.setText(usedSlots + " / " + allowedSlots + " Family Slots Used");
    }

    private void showAddMemberDialog() {
        if (usedSlots >= allowedSlots) {
            showSnackbar("All " + allowedSlots + " family slots are full. Add extra slots in Membership Customize.");
            return;
        }
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etName = new EditText(requireContext());
        etName.setHint("Full Name *");
        EditText etRelation = new EditText(requireContext());
        etRelation.setHint("Relation (Spouse / Parent / Child) *");
        EditText etPhone = new EditText(requireContext());
        etPhone.setHint("Phone Number");
        EditText etEmail = new EditText(requireContext());
        etEmail.setHint("Email (optional)");

        layout.addView(etName);
        layout.addView(etRelation);
        layout.addView(etPhone);
        layout.addView(etEmail);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.action_add_family)
                .setView(layout)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    String relation = etRelation.getText().toString().trim();
                    if (name.isEmpty() || relation.isEmpty()) {
                        showSnackbar("Name and relation are required.");
                        return;
                    }
                    boolean isExtraSlot = usedSlots >= 4;
                    appContainer().getFamilyMemberRepository().addFamilyMember(
                            name, relation, etPhone.getText().toString(), etEmail.getText().toString(),
                            isExtraSlot, new DataCallback<>() {
                                @Override public void onSuccess(@Nullable Void data) {
                                    if (binding != null) showSnackbar("Added " + name + " to family plan.");
                                }
                                @Override public void onError(@NonNull String message) {
                                    if (binding != null) showSnackbar(message);
                                }
                            });
                })
                .show();
    }
}
