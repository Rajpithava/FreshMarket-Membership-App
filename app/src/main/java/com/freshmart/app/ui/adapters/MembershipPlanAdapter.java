package com.freshmart.app.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.MembershipPlan;
import com.freshmart.app.databinding.ItemMembershipPlanBinding;

import java.util.ArrayList;
import java.util.List;

public class MembershipPlanAdapter extends RecyclerView.Adapter<MembershipPlanAdapter.VH> {
    public interface OnPlanSelectListener {
        void onPlanSelected(@NonNull MembershipPlan plan);
    }

    private final List<MembershipPlan> items = new ArrayList<>();
    private final OnPlanSelectListener listener;

    public MembershipPlanAdapter(@NonNull OnPlanSelectListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<MembershipPlan> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMembershipPlanBinding binding = ItemMembershipPlanBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        MembershipPlan plan = items.get(position);
        ItemMembershipPlanBinding b = holder.binding;
        b.tvPlanName.setText(plan.getName());
        b.tvPlanPrice.setText(plan.getMonthlyPrice() <= 0
                ? "FREE"
                : CurrencyUtils.formatInr(plan.getMonthlyPrice()) + "/mo");
        b.tvPlanTagline.setText(plan.getTagline());

        StringBuilder sb = new StringBuilder();
        if (plan.getDiscountPercent() > 0) {
            sb.append("• ").append((int) plan.getDiscountPercent()).append("% instant discount on groceries\n");
        }
        if (plan.getCashbackPercent() > 0) {
            sb.append("• ").append((int) plan.getCashbackPercent()).append("% cashback on every order\n");
        }
        if (plan.isFreeDelivery()) {
            sb.append("• Always FREE home delivery\n");
        }
        sb.append("• Up to ").append(plan.getIncludedFamilyMembers()).append(" family members included (extras ₹79/mo)");
        for (String perk : plan.getPerks()) {
            sb.append("\n• ").append(perk);
        }
        b.tvPlanPerks.setText(sb.toString());
        b.btnCustomizePlan.setOnClickListener(v -> listener.onPlanSelected(plan));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemMembershipPlanBinding binding;
        VH(@NonNull ItemMembershipPlanBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
