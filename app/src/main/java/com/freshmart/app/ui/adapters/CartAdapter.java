package com.freshmart.app.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.freshmart.app.R;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.CartItem;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.databinding.ItemCartBinding;

import java.util.ArrayList;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.VH> {
    public interface CartActions {
        void onIncrement(@NonNull String productId);
        void onDecrement(@NonNull String productId);
        void onRemove(@NonNull String productId);
    }

    private final List<CartItem> items = new ArrayList<>();
    private final CartActions actions;

    public CartAdapter(@NonNull CartActions actions) {
        this.actions = actions;
    }

    public void submitList(@NonNull List<CartItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCartBinding binding = ItemCartBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        CartItem ci = items.get(position);
        Product p = ci.getProduct();
        if (p == null) return;
        ItemCartBinding b = holder.binding;

        b.tvCartName.setText(p.getName());
        b.tvCartUnitPrice.setText(p.getUnit() + " • " + CurrencyUtils.formatInr(p.getPrice()));
        b.tvQty.setText(String.valueOf(ci.getQuantity()));
        b.tvLineTotal.setText(CurrencyUtils.formatInr(ci.getLineTotal()));

        if (!p.getImageUrl().isBlank()) {
            Glide.with(b.ivCartProduct)
                    .load(p.getImageUrl())
                    .placeholder(R.drawable.ic_shop)
                    .centerCrop()
                    .into(b.ivCartProduct);
        } else {
            b.ivCartProduct.setImageResource(R.drawable.ic_shop);
        }

        String pid = p.getId() != null ? p.getId() : "";
        b.btnQtyPlus.setOnClickListener(v -> actions.onIncrement(pid));
        b.btnQtyMinus.setOnClickListener(v -> actions.onDecrement(pid));
        b.btnRemoveItem.setOnClickListener(v -> actions.onRemove(pid));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemCartBinding binding;
        VH(@NonNull ItemCartBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
