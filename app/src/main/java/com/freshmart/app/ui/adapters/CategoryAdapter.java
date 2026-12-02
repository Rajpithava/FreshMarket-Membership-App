package com.freshmart.app.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.freshmart.app.R;
import com.freshmart.app.data.model.Category;
import com.freshmart.app.databinding.ItemCategoryBinding;

import java.util.ArrayList;
import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {
    public interface OnCategoryClickListener {
        void onCategoryClick(@NonNull Category category);
    }

    private final List<Category> items = new ArrayList<>();
    private final OnCategoryClickListener listener;
    private String languageCode = "en";

    public CategoryAdapter(@NonNull OnCategoryClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<Category> list, @NonNull String languageCode) {
        this.languageCode = languageCode;
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCategoryBinding binding = ItemCategoryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Category cat = items.get(position);
        holder.binding.tvCategoryName.setText(cat.getLocalizedName(languageCode));
        if (!cat.getImageUrl().isBlank()) {
            Glide.with(holder.binding.ivCategory)
                    .load(cat.getImageUrl())
                    .override(128, 128)
                    .placeholder(R.drawable.ic_shop)
                    .error(R.drawable.ic_shop)
                    .circleCrop()
                    .dontAnimate()
                    .into(holder.binding.ivCategory);
        } else {
            holder.binding.ivCategory.setImageResource(R.drawable.ic_shop);
        }
        holder.itemView.setOnClickListener(v -> listener.onCategoryClick(cat));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemCategoryBinding binding;
        VH(@NonNull ItemCategoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
