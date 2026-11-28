package com.freshmart.app.ui.shop;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.data.model.Category;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.databinding.FragmentProductListBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.ProductAdapter;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Screen 4: Product catalog with category filtering, price range slider,
 * sorting by popularity or price, live stock badges, and quick Add to Cart.
 */
public class ProductListFragment extends BaseFragment<FragmentProductListBinding> {

    private MainViewModel viewModel;
    private ProductAdapter adapter;
    private List<Product> allProducts = new ArrayList<>();
    private List<String> wishlist = new ArrayList<>();
    private String selectedCategoryId = "";
    private String searchQuery = "";
    private double maxPrice = 1500.0;
    private String sortMode = "POPULAR";

    @NonNull
    @Override
    protected FragmentProductListBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentProductListBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        if (getArguments() != null) {
            selectedCategoryId = getArguments().getString("categoryId", "");
            searchQuery = getArguments().getString("searchQuery", "");
            if (!searchQuery.isBlank()) {
                binding.etFilterSearch.setText(searchQuery);
            }
        }

        adapter = new ProductAdapter(new ProductAdapter.ProductActions() {
            @Override
            public void onProductClick(@NonNull Product product) {
                if (product.getId() == null) return;
                Bundle args = new Bundle();
                args.putString("productId", product.getId());
                navController().navigate(R.id.action_products_to_productDetail, args);
            }

            @Override
            public void onAddToCart(@NonNull Product product) {
                viewModel.addToCart(product);
            }

            @Override
            public void onToggleWishlist(@NonNull Product product) {
                if (product.getId() != null) viewModel.toggleWishlist(product.getId());
            }
        }, true);

        binding.rvProducts.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvProducts.setAdapter(adapter);

        setupControls();
        observeData();
    }

    private void setupControls() {
        binding.etFilterSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim() : "";
                applyFilters();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.sliderMaxPrice.addOnChangeListener((slider, value, fromUser) -> {
            maxPrice = value;
            binding.tvMaxPriceLabel.setText("Max ₹" + (int) value);
            applyFilters();
        });

        binding.chipGroupSort.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipSortLow)) {
                sortMode = "PRICE_LOW";
            } else if (checkedIds.contains(R.id.chipSortHigh)) {
                sortMode = "PRICE_HIGH";
            } else {
                sortMode = "POPULAR";
            }
            applyFilters();
        });
    }

    private void observeData() {
        String lang = appContainer().getPrefs().getLanguage();

        viewModel.getCategories().observe(getViewLifecycleOwner(), categories -> {
            binding.chipGroupCategories.removeAllViews();
            Chip allChip = createFilterChip(getString(R.string.label_all_categories), "");
            binding.chipGroupCategories.addView(allChip);
            if (selectedCategoryId.isBlank()) allChip.setChecked(true);

            if (categories != null) {
                for (Category c : categories) {
                    String cid = c.getId() != null ? c.getId() : "";
                    Chip chip = createFilterChip(c.getLocalizedName(lang), cid);
                    binding.chipGroupCategories.addView(chip);
                    if (cid.equals(selectedCategoryId)) chip.setChecked(true);
                }
            }
        });

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            if (profile != null) {
                wishlist = profile.getWishlistIds();
                applyFilters();
            }
        });

        viewModel.getProducts().observe(getViewLifecycleOwner(), list -> {
            allProducts = list != null ? list : new ArrayList<>();
            applyFilters();
        });

        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isBlank()) {
                showSnackbar(msg);
                viewModel.consumeToast();
            }
        });
    }

    private Chip createFilterChip(@NonNull String label, @NonNull String categoryId) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setOnClickListener(v -> {
            selectedCategoryId = categoryId;
            applyFilters();
        });
        return chip;
    }

    private void applyFilters() {
        String q = searchQuery.toLowerCase(Locale.ROOT);
        List<Product> filtered = new ArrayList<>();
        for (Product p : allProducts) {
            if (!p.isActive()) continue;
            if (!selectedCategoryId.isBlank() && !selectedCategoryId.equals(p.getCategoryId())) continue;
            if (p.getPrice() > maxPrice) continue;
            if (!q.isBlank() && !p.getName().toLowerCase(Locale.ROOT).contains(q)
                    && !p.getCategoryName().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            filtered.add(p);
        }

        if ("PRICE_LOW".equals(sortMode)) {
            filtered.sort(Comparator.comparingDouble(Product::getPrice));
        } else if ("PRICE_HIGH".equals(sortMode)) {
            filtered.sort((a, b) -> Double.compare(b.getPrice(), a.getPrice()));
        } else {
            filtered.sort((a, b) -> Integer.compare(b.getPopularity(), a.getPopularity()));
        }

        adapter.submitList(filtered, wishlist, appContainer().getPrefs().getLanguage());
        binding.tvEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
