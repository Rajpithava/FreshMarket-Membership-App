package com.freshmart.app.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.databinding.FragmentHomeBinding;
import com.freshmart.app.databinding.ItemBannerBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.CategoryAdapter;
import com.freshmart.app.ui.adapters.ProductAdapter;
import com.freshmart.app.ui.adapters.ReviewAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen 3: FreshMart Home with live search suggestions, hero ViewPager2 slider,
 * categories, featured picks, best sellers, offers, and customer testimonials.
 */
public class HomeFragment extends BaseFragment<FragmentHomeBinding> {

    private MainViewModel viewModel;
    private CategoryAdapter categoryAdapter;
    private ProductAdapter featuredAdapter;
    private ProductAdapter bestSellersAdapter;
    private ProductAdapter offersAdapter;
    private ReviewAdapter testimonialsAdapter;
    private List<Product> allProducts = new ArrayList<>();
    private List<String> wishlist = new ArrayList<>();
    private List<String> lastSuggestionNames = new ArrayList<>();

    @NonNull
    @Override
    protected FragmentHomeBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentHomeBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        setupBanners();
        setupRecyclerViews();
        setupSearch();
        observeData();

        binding.btnNotifications.setOnClickListener(v ->
                navController().navigate(R.id.action_home_to_notifications));
        binding.btnHomeHostConsole.setOnClickListener(v ->
                navController().navigate(R.id.action_home_to_admin));
        binding.tvSeeAllShop.setOnClickListener(v ->
                navController().navigate(R.id.action_home_to_products));
        binding.tvMembershipPill.setOnClickListener(v ->
                navController().navigate(R.id.action_home_to_membership));
        binding.btnSeedCatalogHome.setOnClickListener(v -> {
            if (!appContainer().getAuthRepository().isSignedIn()) {
                showSnackbar("Please sign in with your Google Host account first to load products into Firebase.");
                navController().navigate(R.id.authFragment);
                return;
            }
            binding.btnSeedCatalogHome.setEnabled(false);
            binding.btnSeedCatalogHome.setText("Loading products into Firebase…");
            binding.progressSeedCatalog.setVisibility(View.VISIBLE);
            viewModel.seedCatalogNow(new com.freshmart.app.data.repository.DataCallback<>() {
                @Override
                public void onSuccess(@Nullable String data) {
                    if (!isAdded() || binding == null) return;
                    binding.btnSeedCatalogHome.setEnabled(true);
                    binding.btnSeedCatalogHome.setText(R.string.action_seed_catalog);
                    binding.progressSeedCatalog.setVisibility(View.GONE);
                }

                @Override
                public void onError(@NonNull String message) {
                    if (!isAdded() || binding == null) return;
                    binding.btnSeedCatalogHome.setEnabled(true);
                    binding.btnSeedCatalogHome.setText(R.string.action_seed_catalog);
                    binding.progressSeedCatalog.setVisibility(View.GONE);
                }
            });
        });
    }

    private void setupBanners() {
        List<BannerSlide> slides = List.of(
                new BannerSlide("FRESHMART CLUB", "Save Up to 10% + 4% Cashback",
                        "Customize Silver, Gold & Platinum plans with 4 family members included.",
                        R.drawable.bg_banner_fresh, true),
                new BannerSlide("TODAY'S DEALS", "Use WELCOME50 or FRESH10",
                        "Farm-fresh fruits, dairy, atta & basmati rice delivered in your slot.",
                        R.drawable.bg_banner_offers, false),
                new BannerSlide("FREE DELIVERY", "Platinum & Orders Above ₹499",
                        "Zero delivery fee with express slots and instant GST invoices.",
                        R.drawable.bg_membership_card, true)
        );
        binding.vpBanners.setAdapter(new BannerAdapter(slides, goToClub -> {
            if (goToClub) {
                navController().navigate(R.id.action_home_to_membership);
            } else {
                navController().navigate(R.id.action_home_to_products);
            }
        }));
    }

    private void setupRecyclerViews() {
        ProductAdapter.ProductActions productActions = new ProductAdapter.ProductActions() {
            @Override
            public void onProductClick(@NonNull Product product) {
                if (product.getId() == null) return;
                Bundle args = new Bundle();
                args.putString("productId", product.getId());
                navController().navigate(R.id.action_home_to_productDetail, args);
            }

            @Override
            public void onAddToCart(@NonNull Product product) {
                viewModel.addToCart(product);
            }

            @Override
            public void onToggleWishlist(@NonNull Product product) {
                if (product.getId() != null) {
                    viewModel.toggleWishlist(product.getId());
                }
            }
        };

        categoryAdapter = new CategoryAdapter(category -> {
            Bundle args = new Bundle();
            args.putString("categoryId", category.getId() != null ? category.getId() : "");
            navController().navigate(R.id.action_home_to_products, args);
        });
        binding.rvCategories.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        binding.rvCategories.setHasFixedSize(true);
        binding.rvCategories.setItemAnimator(null);
        binding.rvCategories.setAdapter(categoryAdapter);

        RecyclerView.RecycledViewPool sharedProductPool = new RecyclerView.RecycledViewPool();
        sharedProductPool.setMaxRecycledViews(0, 18);

        featuredAdapter = new ProductAdapter(productActions, false);
        binding.rvFeatured.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        binding.rvFeatured.setRecycledViewPool(sharedProductPool);
        binding.rvFeatured.setHasFixedSize(true);
        binding.rvFeatured.setItemAnimator(null);
        binding.rvFeatured.setAdapter(featuredAdapter);

        bestSellersAdapter = new ProductAdapter(productActions, false);
        binding.rvBestSellers.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        binding.rvBestSellers.setRecycledViewPool(sharedProductPool);
        binding.rvBestSellers.setHasFixedSize(true);
        binding.rvBestSellers.setItemAnimator(null);
        binding.rvBestSellers.setAdapter(bestSellersAdapter);

        offersAdapter = new ProductAdapter(productActions, false);
        binding.rvOffers.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        binding.rvOffers.setRecycledViewPool(sharedProductPool);
        binding.rvOffers.setHasFixedSize(true);
        binding.rvOffers.setItemAnimator(null);
        binding.rvOffers.setAdapter(offersAdapter);

        testimonialsAdapter = new ReviewAdapter();
        binding.rvTestimonials.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvTestimonials.setItemAnimator(null);
        binding.rvTestimonials.setAdapter(testimonialsAdapter);
    }

    private void setupSearch() {
        binding.etSearch.setOnItemClickListener((parent, v, pos, id) -> {
            String selected = (String) parent.getItemAtPosition(pos);
            for (Product p : allProducts) {
                if (p.getName().equalsIgnoreCase(selected) && p.getId() != null) {
                    Bundle args = new Bundle();
                    args.putString("productId", p.getId());
                    navController().navigate(R.id.action_home_to_productDetail, args);
                    binding.etSearch.setText("");
                    return;
                }
            }
        });
        binding.etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                Bundle args = new Bundle();
                args.putString("searchQuery", v.getText().toString().trim());
                navController().navigate(R.id.action_home_to_products, args);
                return true;
            }
            return false;
        });
    }

    private void observeData() {
        String lang = appContainer().getPrefs().getLanguage();

        viewModel.getIsAdmin().observe(getViewLifecycleOwner(), isHost ->
                binding.btnHomeHostConsole.setVisibility(Boolean.TRUE.equals(isHost) ? View.VISIBLE : View.GONE));

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            if (profile != null && !profile.getFullName().isBlank()) {
                String first = profile.getFullName().split("\\s+")[0];
                binding.tvGreeting.setText("Namaste, " + first);
                List<String> nextWishlist = profile.getWishlistIds();
                if (!nextWishlist.equals(wishlist)) {
                    wishlist = new ArrayList<>(nextWishlist);
                    if (!allProducts.isEmpty()) {
                        refreshProductSections(lang);
                    }
                }
            }
        });

        viewModel.getSubscription().observe(getViewLifecycleOwner(), sub -> {
            if (sub != null && sub.isCurrentlyActive()) {
                binding.tvMembershipPill.setText(sub.getPlanName().toUpperCase() + " MEMBER • "
                        + (int) sub.getDiscountPercent() + "% OFF");
            } else {
                binding.tvMembershipPill.setText(R.string.app_tagline);
            }
        });

        viewModel.getCategories().observe(getViewLifecycleOwner(), cats ->
                categoryAdapter.submitList(cats != null ? cats : new ArrayList<>(), lang));

        viewModel.getProducts().observe(getViewLifecycleOwner(), list -> {
            allProducts = list != null ? list : new ArrayList<>();
            binding.cardEmptyCatalog.setVisibility(allProducts.isEmpty() ? View.VISIBLE : View.GONE);
            refreshProductSections(lang);

            List<String> suggestions = new ArrayList<>(allProducts.size());
            for (Product p : allProducts) suggestions.add(p.getName());
            if (!suggestions.equals(lastSuggestionNames)) {
                lastSuggestionNames = suggestions;
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, suggestions);
                binding.etSearch.setAdapter(adapter);
            }
        });

        viewModel.getTestimonials().observe(getViewLifecycleOwner(), list -> {
            List<com.freshmart.app.data.model.Review> items = list != null ? list : new ArrayList<>();
            testimonialsAdapter.submitList(items);
            binding.tvTestimonialsHeader.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        });

        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isBlank()) {
                showSnackbar(msg);
                viewModel.consumeToast();
            }
        });
    }

    private void refreshProductSections(@NonNull String lang) {
        List<Product> featured = new ArrayList<>();
        List<Product> best = new ArrayList<>();
        List<Product> offers = new ArrayList<>();
        for (Product p : allProducts) {
            if (!p.isActive()) continue;
            if (p.isFeatured()) featured.add(p);
            if (p.isBestSeller()) best.add(p);
            if (p.isOnOffer()) offers.add(p);
        }
        if (featured.isEmpty()) featured.addAll(allProducts.subList(0, Math.min(8, allProducts.size())));
        featuredAdapter.submitList(featured, wishlist, lang);
        bestSellersAdapter.submitList(best, wishlist, lang);
        offersAdapter.submitList(offers, wishlist, lang);
    }

    private static final class BannerSlide {
        final String badge, title, subtitle;
        final int bgRes;
        final boolean opensClub;

        BannerSlide(String badge, String title, String subtitle, int bgRes, boolean opensClub) {
            this.badge = badge;
            this.title = title;
            this.subtitle = subtitle;
            this.bgRes = bgRes;
            this.opensClub = opensClub;
        }
    }

    private static final class BannerAdapter extends RecyclerView.Adapter<BannerAdapter.VH> {
        interface OnBannerClick { void onClick(boolean opensClub); }
        private final List<BannerSlide> slides;
        private final OnBannerClick onClick;

        BannerAdapter(List<BannerSlide> slides, OnBannerClick onClick) {
            this.slides = slides;
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemBannerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            BannerSlide s = slides.get(position);
            holder.binding.bannerContainer.setBackgroundResource(s.bgRes);
            holder.binding.tvBannerBadge.setText(s.badge);
            holder.binding.tvBannerTitle.setText(s.title);
            holder.binding.tvBannerSubtitle.setText(s.subtitle);
            holder.itemView.setOnClickListener(v -> onClick.onClick(s.opensClub));
        }

        @Override
        public int getItemCount() { return slides.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemBannerBinding binding;
            VH(ItemBannerBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
