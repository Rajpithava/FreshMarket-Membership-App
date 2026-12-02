package com.freshmart.app.ui.adapters;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.freshmart.app.R;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.databinding.ItemProductBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.VH> {
    public interface ProductActions {
        void onProductClick(@NonNull Product product);
        void onAddToCart(@NonNull Product product);
        void onToggleWishlist(@NonNull Product product);
    }

    private final List<Product> items = new ArrayList<>();
    private final Set<String> wishlistIds = new HashSet<>();
    private final ProductActions actions;
    private final boolean fullWidthGrid;
    private String languageCode = "en";

    public ProductAdapter(@NonNull ProductActions actions, boolean fullWidthGrid) {
        this.actions = actions;
        this.fullWidthGrid = fullWidthGrid;
    }

    public void submitList(@NonNull List<Product> list, @NonNull List<String> wishlist, @NonNull String lang) {
        this.languageCode = lang;
        items.clear();
        items.addAll(list);
        wishlistIds.clear();
        wishlistIds.addAll(wishlist);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemProductBinding binding = ItemProductBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        if (fullWidthGrid) {
            ViewGroup.LayoutParams lp = binding.getRoot().getLayoutParams();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            binding.getRoot().setLayoutParams(lp);
        }
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Product p = items.get(position);
        ItemProductBinding b = holder.binding;

        b.tvProductName.setText(p.getLocalizedName(languageCode));
        b.tvProductUnit.setText(p.getUnit());
        b.tvPrice.setText(CurrencyUtils.formatInr(p.getPrice()));

        if (p.getMrp() > p.getPrice()) {
            b.tvMrp.setVisibility(View.VISIBLE);
            b.tvMrp.setText(CurrencyUtils.formatInr(p.getMrp()));
            b.tvMrp.setPaintFlags(b.tvMrp.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            b.tvMrp.setVisibility(View.GONE);
        }

        if (p.isOnOffer() && !p.getOfferBadge().isBlank()) {
            b.tvOfferBadge.setVisibility(View.VISIBLE);
            b.tvOfferBadge.setText(p.getOfferBadge());
        } else {
            b.tvOfferBadge.setVisibility(View.GONE);
        }

        if (p.getStock() > 0) {
            b.tvStockStatus.setText(b.getRoot().getContext().getString(R.string.label_in_stock, p.getStock()));
            b.tvStockStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.fm_success));
            b.btnAddToCart.setEnabled(true);
            b.btnAddToCart.setText(R.string.action_add_to_cart);
        } else {
            b.tvStockStatus.setText(R.string.action_out_of_stock);
            b.tvStockStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.fm_error));
            b.btnAddToCart.setEnabled(false);
            b.btnAddToCart.setText(R.string.action_out_of_stock);
        }

        boolean wishlisted = p.getId() != null && wishlistIds.contains(p.getId());
        b.btnWishlist.setImageResource(wishlisted ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);

        if (!p.getImageUrl().isBlank()) {
            Glide.with(b.ivProduct)
                    .load(p.getImageUrl())
                    .override(320, 224)
                    .placeholder(R.drawable.ic_shop)
                    .error(R.drawable.ic_shop)
                    .centerCrop()
                    .dontAnimate()
                    .into(b.ivProduct);
        } else {
            b.ivProduct.setImageResource(R.drawable.ic_shop);
        }

        holder.itemView.setOnClickListener(v -> actions.onProductClick(p));
        b.btnAddToCart.setOnClickListener(v -> actions.onAddToCart(p));
        b.btnWishlist.setOnClickListener(v -> actions.onToggleWishlist(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemProductBinding binding;
        VH(@NonNull ItemProductBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
