package com.freshmart.app.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.freshmart.app.data.model.FamilyMember;
import com.freshmart.app.databinding.ItemFamilyMemberBinding;

import java.util.ArrayList;
import java.util.List;

public class FamilyMemberAdapter extends RecyclerView.Adapter<FamilyMemberAdapter.VH> {
    public interface OnRemoveMemberListener {
        void onRemove(@NonNull FamilyMember member);
    }

    private final List<FamilyMember> items = new ArrayList<>();
    private final OnRemoveMemberListener listener;

    public FamilyMemberAdapter(@NonNull OnRemoveMemberListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<FamilyMember> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFamilyMemberBinding binding = ItemFamilyMemberBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        FamilyMember m = items.get(position);
        ItemFamilyMemberBinding b = holder.binding;
        b.tvMemberName.setText(m.getFullName());
        String contact = !m.getPhone().isBlank() ? m.getPhone() : m.getEmail();
        b.tvMemberDetails.setText(m.getRelation() + (contact.isBlank() ? "" : " • " + contact));
        b.tvSlotBadge.setText("EXTRA_PAID".equals(m.getSlotType()) ? "EXTRA PAID SLOT" : "INCLUDED SLOT");
        b.btnRemoveMember.setOnClickListener(v -> listener.onRemove(m));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemFamilyMemberBinding binding;
        VH(@NonNull ItemFamilyMemberBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
