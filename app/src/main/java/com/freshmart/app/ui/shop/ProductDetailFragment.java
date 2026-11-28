package com.freshmart.app.ui.shop;

import android.graphics.Paint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RatingBar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.data.model.Product;
import com.freshmart.app.data.model.Review;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentProductDetailBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.ReviewAdapter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Screen 5: Product detail view with Glide image, description, stock status,
 * wishlist toggle, Add to Cart CTA, and real-time Firestore ratings & reviews.
 */
public class ProductDetailFragment extends BaseFragment<FragmentProductDetailBinding> {

    private MainViewModel viewModel;
    private ReviewAdapter reviewAdapter;
    private ListenerRegistration reviewsListener;
    private String productId = "";
    private Product currentProduct;

    @NonNull
    @Override
    protected FragmentProductDetailBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentProductDetailBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        productId = getArguments() != null ? getArguments().getString("productId", "") : "";

        reviewAdapter = new ReviewAdapter();
        binding.rvProductReviews.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvProductReviews.setAdapter(reviewAdapter);

        binding.btnBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnDetailGoCart.setOnClickListener(v ->
                navController().navigate(R.id.action_productDetail_to_cart));
        binding.btnWriteReview.setOnClickListener(v -> showWriteReviewDialog());

        binding.btnDetailAddCart.setOnClickListener(v -> {
            if (currentProduct != null) viewModel.addToCart(currentProduct);
        });
        binding.btnWishlistDetail.setOnClickListener(v -> {
            if (!productId.isBlank()) viewModel.toggleWishlist(productId);
        });

        observeData();
        startReviewsStream();
    }

    private void observeData() {
        viewModel.getProducts().observe(getViewLifecycleOwner(), products -> {
            if (products == null) return;
            for (Product p : products) {
                if (productId.equals(p.getId())) {
                    currentProduct = p;
                    bindProduct(p);
                    break;
                }
            }
        });

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            boolean saved = profile != null && profile.getWishlistIds().contains(productId);
            binding.btnWishlistDetail.setImageResource(saved ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        });

        viewModel.getToastMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isBlank()) {
                showSnackbar(msg);
                viewModel.consumeToast();
            }
        });
    }

    private void bindProduct(@NonNull Product p) {
        String lang = appContainer().getPrefs().getLanguage();
        binding.tvDetailCategory.setText(p.getCategoryName());
        binding.tvDetailName.setText(p.getLocalizedName(lang));
        binding.tvDetailUnit.setText(p.getUnit());
        binding.tvDetailPrice.setText(CurrencyUtils.formatInr(p.getPrice()));
        binding.tvDetailDescription.setText(p.getDescription());

        if (p.getMrp() > p.getPrice()) {
            binding.tvDetailMrp.setVisibility(View.VISIBLE);
            binding.tvDetailMrp.setText("MRP " + CurrencyUtils.formatInr(p.getMrp()));
            binding.tvDetailMrp.setPaintFlags(binding.tvDetailMrp.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            binding.tvDetailMrp.setVisibility(View.GONE);
        }

        if (p.getStock() > 0) {
            binding.tvDetailStock.setText(getString(R.string.label_in_stock, p.getStock()));
            binding.btnDetailAddCart.setEnabled(true);
        } else {
            binding.tvDetailStock.setText(R.string.action_out_of_stock);
            binding.btnDetailAddCart.setEnabled(false);
        }

        if (!p.getImageUrl().isBlank()) {
            Glide.with(binding.ivDetailImage)
                    .load(p.getImageUrl())
                    .placeholder(R.drawable.ic_shop)
                    .centerCrop()
                    .into(binding.ivDetailImage);
        }
    }

    private void startReviewsStream() {
        if (productId.isBlank()) return;
        reviewsListener = appContainer().getReviewRepository().observeReviewsForProduct(
                productId, new DataCallback<>() {
                    @Override
                    public void onSuccess(@Nullable List<Review> data) {
                        if (binding == null) return;
                        List<Review> list = data != null ? data : new ArrayList<>();
                        reviewAdapter.submitList(list);
                        double avg = 0;
                        for (Review r : list) avg += r.getRating();
                        if (!list.isEmpty()) avg /= list.size();
                        binding.tvReviewsSummary.setText(String.format(Locale.US,
                                "%s (★ %.1f • %d)", getString(R.string.label_reviews), avg, list.size()));
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (binding != null) showSnackbar(message);
                    }
                });
    }

    private void showWriteReviewDialog() {
        if (productId.isBlank()) return;
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        RatingBar ratingBar = new RatingBar(requireContext(), null, android.R.attr.ratingBarStyle);
        ratingBar.setNumStars(5);
        ratingBar.setStepSize(1.0f);
        ratingBar.setRating(5.0f);
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        container.addView(ratingBar, rbLp);

        EditText etComment = new EditText(requireContext());
        etComment.setHint("Share freshness & quality feedback…");
        etComment.setMinLines(3);
        container.addView(etComment);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.action_write_review)
                .setView(container)
                .setNegativeButton(R.string.label_cancel, null)
                .setPositiveButton(R.string.label_save, (d, w) -> {
                    String comment = etComment.getText().toString().trim();
                    if (comment.isEmpty()) {
                        showSnackbar("Please write a short review comment.");
                        return;
                    }
                    appContainer().getReviewRepository().submitReview(
                            productId, ratingBar.getRating(), comment, new DataCallback<>() {
                                @Override public void onSuccess(@Nullable Void data) {
                                    if (binding != null) showSnackbar("Thank you! Review published.");
                                }
                                @Override public void onError(@NonNull String message) {
                                    if (binding != null) showSnackbar(message);
                                }
                            });
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        if (reviewsListener != null) {
            reviewsListener.remove();
            reviewsListener = null;
        }
        super.onDestroyView();
    }
}
