package com.freshmart.app.ui.onboarding;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.databinding.FragmentOnboardingBinding;
import com.freshmart.app.databinding.ItemOnboardingSlideBinding;

/**
 * 3-slide ViewPager2 Onboarding showcasing FreshMart groceries, family plans, and QR rewards.
 */
public class OnboardingFragment extends BaseFragment<FragmentOnboardingBinding> {

    private static final class Slide {
        final int titleRes;
        final int descRes;
        final int iconRes;

        Slide(int titleRes, int descRes, int iconRes) {
            this.titleRes = titleRes;
            this.descRes = descRes;
            this.iconRes = iconRes;
        }
    }

    private final Slide[] slides = new Slide[]{
            new Slide(R.string.onboarding_title_1, R.string.onboarding_desc_1, R.drawable.ic_launcher_foreground),
            new Slide(R.string.onboarding_title_2, R.string.onboarding_desc_2, R.drawable.ic_membership),
            new Slide(R.string.onboarding_title_3, R.string.onboarding_desc_3, R.drawable.ic_qr)
    };

    @NonNull
    @Override
    protected FragmentOnboardingBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentOnboardingBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.viewPagerOnboarding.setAdapter(new RecyclerView.Adapter<SlideVH>() {
            @NonNull
            @Override
            public SlideVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                return new SlideVH(ItemOnboardingSlideBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            }

            @Override
            public void onBindViewHolder(@NonNull SlideVH holder, int position) {
                Slide s = slides[position];
                holder.b.tvSlideTitle.setText(s.titleRes);
                holder.b.tvSlideDesc.setText(s.descRes);
                holder.b.ivSlideIcon.setImageResource(s.iconRes);
            }

            @Override
            public int getItemCount() {
                return slides.length;
            }
        });

        binding.viewPagerOnboarding.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (binding == null) return;
                binding.tvPageIndicator.setText((position + 1) + " / " + slides.length);
                binding.btnNext.setText(position == slides.length - 1 ? R.string.action_get_started : R.string.action_next);
            }
        });

        binding.btnSkip.setOnClickListener(v -> finishOnboarding());
        binding.btnNext.setOnClickListener(v -> {
            int cur = binding.viewPagerOnboarding.getCurrentItem();
            if (cur < slides.length - 1) {
                binding.viewPagerOnboarding.setCurrentItem(cur + 1, true);
            } else {
                finishOnboarding();
            }
        });
    }

    private void finishOnboarding() {
        appContainer().getPrefs().setOnboardingDone(true);
        navController().navigate(R.id.action_onboarding_to_auth);
    }

    private static final class SlideVH extends RecyclerView.ViewHolder {
        final ItemOnboardingSlideBinding b;

        SlideVH(@NonNull ItemOnboardingSlideBinding binding) {
            super(binding.getRoot());
            this.b = binding;
        }
    }
}
