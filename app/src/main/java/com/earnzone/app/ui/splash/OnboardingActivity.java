package com.earnzone.app.ui.splash;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.databinding.ActivityOnboardingBinding;
import com.earnzone.app.databinding.ItemOnboardingSlideBinding;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * 4-slide first-time tutorial introducing EarnZone Coins, daily rewards, tasks/tournaments, and withdrawals.
 */
public class OnboardingActivity extends BaseActivity {

    private ActivityOnboardingBinding binding;

    private final int[] icons = {
            R.drawable.ic_coin,
            R.drawable.ic_spin,
            R.drawable.ic_tasks,
            R.drawable.ic_wallet
    };

    private final int[] titles = {
            R.string.onboarding_title_1,
            R.string.onboarding_title_2,
            R.string.onboarding_title_3,
            R.string.onboarding_title_4
    };

    private final int[] descriptions = {
            R.string.onboarding_desc_1,
            R.string.onboarding_desc_2,
            R.string.onboarding_desc_3,
            R.string.onboarding_desc_4
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.onboardingRoot);

        binding.vpOnboarding.setAdapter(new SlideAdapter());
        new TabLayoutMediator(binding.tabDots, binding.vpOnboarding, (tab, pos) -> {}).attach();

        binding.vpOnboarding.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                binding.btnNext.setText(position == titles.length - 1
                        ? R.string.action_get_started
                        : R.string.action_next);
            }
        });

        binding.btnSkip.setOnClickListener(v -> finishOnboarding());
        binding.btnNext.setOnClickListener(v -> {
            int cur = binding.vpOnboarding.getCurrentItem();
            if (cur < titles.length - 1) {
                binding.vpOnboarding.setCurrentItem(cur + 1, true);
            } else {
                finishOnboarding();
            }
        });
    }

    private void finishOnboarding() {
        getSessionManager().setOnboardingDone(true);
        startActivity(new Intent(this, SplashActivity.class));
        finish();
    }

    private class SlideAdapter extends RecyclerView.Adapter<SlideAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemOnboardingSlideBinding b = ItemOnboardingSlideBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false);
            return new VH(b);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            holder.b.ivSlideIcon.setImageResource(icons[position]);
            holder.b.tvSlideTitle.setText(titles[position]);
            holder.b.tvSlideDesc.setText(descriptions[position]);
        }

        @Override
        public int getItemCount() {
            return titles.length;
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemOnboardingSlideBinding b;
            VH(ItemOnboardingSlideBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
