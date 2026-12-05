package com.earnzone.app.ui.main;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.StreakConfig;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityDailyStreakBinding;
import com.earnzone.app.databinding.ItemStreakDayBinding;
import com.earnzone.app.ui.common.RewardDialogHelper;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Daily Streak 7-day calendar reading streakConfig/main and calling claimDailyBonus Cloud Function.
 */
public class DailyStreakActivity extends BaseActivity {

    private ActivityDailyStreakBinding binding;
    private StreakDayAdapter adapter;
    private StreakConfig streakConfig = new StreakConfig();
    private int currentStreak = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDailyStreakBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.streakRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.streakError.btnRetry.setOnClickListener(v -> loadStreakConfig());
        binding.btnClaimStreak.setOnClickListener(v -> claimDailyBonus());

        adapter = new StreakDayAdapter();
        binding.rvStreakDays.setLayoutManager(new GridLayoutManager(this, 3));
        binding.rvStreakDays.setAdapter(adapter);

        getUserRepository().getUserProfileLive().observe(this, this::bindUser);
        loadStreakConfig();
    }

    private void bindUser(@Nullable UserProfile profile) {
        if (profile == null) return;
        currentStreak = profile.streak;
        binding.tvCurrentStreak.setText(getString(R.string.streak_days_format, currentStreak));

        boolean claimedToday = false;
        if (profile.lastDailyClaimAt != null) {
            long diffHours = (System.currentTimeMillis() - profile.lastDailyClaimAt.toDate().getTime()) / (1000L * 60 * 60);
            claimedToday = diffHours < 20;
        }
        binding.cardStreakAtRisk.setVisibility(claimedToday ? View.GONE : View.VISIBLE);
        binding.btnClaimStreak.setEnabled(!claimedToday);
        binding.btnClaimStreak.setText(claimedToday
                ? R.string.streak_claimed_today
                : R.string.action_claim_daily_bonus);
        adapter.update(streakConfig.getSevenDayRewards(), currentStreak, claimedToday);
    }

    private void loadStreakConfig() {
        binding.streakShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.streakContent.setVisibility(View.GONE);
        binding.streakError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_STREAK_CONFIG)
                .document(FirebasePaths.DOC_MAIN)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap != null && snap.exists()) {
                        StreakConfig parsed = snap.toObject(StreakConfig.class);
                        if (parsed != null) streakConfig = parsed;
                    }
                    binding.streakShimmer.getRoot().setVisibility(View.GONE);
                    binding.streakContent.setVisibility(View.VISIBLE);
                    bindUser(getUserRepository().getCachedProfile());
                })
                .addOnFailureListener(e -> {
                    binding.streakShimmer.getRoot().setVisibility(View.GONE);
                    binding.streakError.getRoot().setVisibility(View.VISIBLE);
                    binding.streakError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private void claimDailyBonus() {
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        binding.streakProgress.setVisibility(View.VISIBLE);
        binding.btnClaimStreak.setEnabled(false);

        getFunctionsClient().claimDailyBonus(new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                binding.streakProgress.setVisibility(View.GONE);
                long coins = CloudFunctionsClient.extractLong(data, "coins", "reward", "amount");
                String refId = CloudFunctionsClient.extractString(data, "referenceId", "transactionId");
                RewardDialogHelper.showRewardDialog(
                        DailyStreakActivity.this,
                        getString(R.string.streak_reward_title),
                        coins,
                        "daily_bonus",
                        refId,
                        null
                );
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.streakProgress.setVisibility(View.GONE);
                binding.btnClaimStreak.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(DailyStreakActivity.this, e));
            }
        });
    }

    private class StreakDayAdapter extends RecyclerView.Adapter<StreakDayAdapter.VH> {
        private final List<Long> rewards = new ArrayList<>();
        private int streak = 0;
        private boolean claimedToday = false;

        void update(List<Long> newRewards, int streak, boolean claimedToday) {
            this.rewards.clear();
            this.rewards.addAll(newRewards);
            this.streak = streak;
            this.claimedToday = claimedToday;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemStreakDayBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            int dayNum = position + 1;
            long coins = rewards.get(position);
            int cycleCompleted = streak % 7;
            if (streak > 0 && cycleCompleted == 0 && claimedToday) cycleCompleted = 7;

            holder.b.tvDayLabel.setText(getString(R.string.day_number_format, dayNum));
            holder.b.tvDayCoins.setText("+" + UiUtils.formatCoins(coins));

            if (dayNum <= cycleCompleted) {
                holder.b.cardDay.setCardBackgroundColor(ContextCompat.getColor(DailyStreakActivity.this, R.color.ez_primary_container));
                holder.b.tvDayStatus.setText(R.string.status_claimed);
                holder.b.tvDayStatus.setTextColor(ContextCompat.getColor(DailyStreakActivity.this, R.color.ez_success));
            } else if (dayNum == cycleCompleted + 1 && !claimedToday) {
                holder.b.cardDay.setCardBackgroundColor(ContextCompat.getColor(DailyStreakActivity.this, R.color.ez_gold_container));
                holder.b.tvDayStatus.setText(R.string.status_today);
                holder.b.tvDayStatus.setTextColor(ContextCompat.getColor(DailyStreakActivity.this, R.color.ez_gold_dark));
            } else {
                holder.b.cardDay.setCardBackgroundColor(ContextCompat.getColor(DailyStreakActivity.this, R.color.ez_surface));
                holder.b.tvDayStatus.setText(R.string.status_upcoming);
                holder.b.tvDayStatus.setTextColor(ContextCompat.getColor(DailyStreakActivity.this, R.color.ez_on_surface_variant));
            }
        }

        @Override
        public int getItemCount() {
            return rewards.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemStreakDayBinding b;
            VH(ItemStreakDayBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
