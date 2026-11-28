package com.freshmart.app.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.databinding.ItemOrderBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.VH> {
    public interface OnOrderClickListener {
        void onOrderClick(@NonNull Order order);
    }

    private final List<Order> items = new ArrayList<>();
    private final OnOrderClickListener listener;
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);

    public OrderAdapter(@NonNull OnOrderClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<Order> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOrderBinding binding = ItemOrderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Order o = items.get(position);
        ItemOrderBinding b = holder.binding;
        b.tvInvoiceNo.setText(o.getInvoiceNumber().isBlank() ? ("Order #" + o.getId()) : o.getInvoiceNumber());
        b.tvOrderStatus.setText(o.getStatus());
        String dateText = o.getCreatedAt() != null ? sdf.format(o.getCreatedAt().toDate()) : "Just now";
        b.tvOrderMeta.setText(o.getItems().size() + " items • " + o.getPaymentMethod() + " (" + o.getPaymentStatus() + ") • " + dateText);
        b.tvOrderTotal.setText(CurrencyUtils.formatInr(o.getTotalAmount()));
        holder.itemView.setOnClickListener(v -> listener.onOrderClick(o));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemOrderBinding binding;
        VH(@NonNull ItemOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
