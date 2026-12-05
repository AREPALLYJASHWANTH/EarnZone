package com.earnzone.app.ui.compete;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AchievementItem;
import com.earnzone.app.data.model.LevelItem;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityLevelsAchievementsBinding;
import com.earnzone.app.databinding.ItemAchievementBinding;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.chip.Chip;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Displays current Level & perks from levels collection, unlocked badges from users/{uid}.badges,
 * and Achievements merging achievements definitions with users/{uid}/achievements progress.
 */
public class LevelsAchievementsActivity extends BaseActivity {

    private ActivityLevelsAchievementsBinding binding;
    private AchievementAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLevelsAchievementsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.levelsRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.levelsError.btnRetry.setOnClickListener(v -> loadData());

        adapter = new AchievementAdapter();
        binding.rvAchievements.setLayoutManager(new LinearLayoutManager(this));
        binding.rvAchievements.setAdapter(adapter);

        getUserRepository().getUserProfileLive().observe(this, this::bindBadges);
        loadData();
    }

    private void bindBadges(@Nullable UserProfile profile) {
        binding.chipGroupBadges.removeAllViews();
        if (profile == null || profile.badges == null || profile.badges.isEmpty()) {
            binding.tvNoBadges.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvNoBadges.setVisibility(View.GONE);
        for (String badge : profile.badges) {
            Chip chip = new Chip(this);
            chip.setText(badge);
            chip.setChipIconResource(R.drawable.ic_star);
            chip.setClickable(false);
            binding.chipGroupBadges.addView(chip);
        }
    }

    private void loadData() {
        binding.levelsShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.levelsContent.setVisibility(View.GONE);
        binding.levelsError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = FirebaseAuth.getInstance().getUid();

        var levelsTask = db.collection(FirebasePaths.COL_LEVELS).get();
        var achTask = db.collection(FirebasePaths.COL_ACHIEVEMENTS).get();
        var userAchTask = uid != null
                ? db.collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_ACHIEVEMENTS).get()
                : Tasks.<QuerySnapshot>forResult(null);

        Tasks.whenAllComplete(levelsTask, achTask, userAchTask)
                .addOnCompleteListener(all -> {
                    binding.levelsShimmer.getRoot().setVisibility(View.GONE);
                    if (!levelsTask.isSuccessful() && !achTask.isSuccessful()) {
                        binding.levelsError.getRoot().setVisibility(View.VISIBLE);
                        binding.levelsError.tvErrorMessage.setText(
                                NetworkUtil.friendlyError(this, levelsTask.getException()));
                        return;
                    }

                    // Levels
                    List<LevelItem> levels = new ArrayList<>();
                    if (levelsTask.isSuccessful() && levelsTask.getResult() != null) {
                        for (DocumentSnapshot d : levelsTask.getResult().getDocuments()) {
                            LevelItem l = d.toObject(LevelItem.class);
                            if (l != null) {
                                l.id = d.getId();
                                levels.add(l);
                            }
                        }
                    }
                    Collections.sort(levels, (a, b) -> Integer.compare(a.level, b.level));
                    bindLevels(levels);

                    // User achievement progress map
                    Map<String, AchievementItem> userProgress = new HashMap<>();
                    if (userAchTask.isSuccessful() && userAchTask.getResult() != null) {
                        for (DocumentSnapshot d : userAchTask.getResult().getDocuments()) {
                            AchievementItem ua = d.toObject(AchievementItem.class);
                            if (ua != null) userProgress.put(d.getId(), ua);
                        }
                    }

                    // Merge global achievements with user progress
                    List<AchievementItem> merged = new ArrayList<>();
                    if (achTask.isSuccessful() && achTask.getResult() != null) {
                        for (DocumentSnapshot d : achTask.getResult().getDocuments()) {
                            AchievementItem a = d.toObject(AchievementItem.class);
                            if (a != null) {
                                a.id = d.getId();
                                AchievementItem up = userProgress.get(d.getId());
                                if (up != null) {
                                    a.progress = up.progress;
                                    a.unlocked = up.unlocked;
                                }
                                merged.add(a);
                            }
                        }
                    }
                    adapter.setItems(merged);
                    binding.levelsContent.setVisibility(View.VISIBLE);
                });
    }

    private void bindLevels(List<LevelItem> levels) {
        UserProfile profile = getUserRepository().getCachedProfile();
        int curLvl = profile != null ? Math.max(1, profile.level) : 1;

        LevelItem matched = null;
        StringBuilder sb = new StringBuilder();
        for (LevelItem l : levels) {
            if (l.level == curLvl) matched = l;
            if (sb.length() > 0) sb.append("\n");
            sb.append("• ").append(l.getDisplayName())
                    .append(" (").append(UiUtils.formatCoinsWithLabel(this, l.getThreshold())).append(")");
            if (!l.getPerksText().isEmpty()) {
                sb.append(" — ").append(l.getPerksText());
            }
        }

        binding.tvCurrentLevelName.setText(matched != null
                ? getString(R.string.level_header_format, matched.level, matched.getDisplayName())
                : getString(R.string.home_level_title, curLvl));
        binding.tvCurrentLevelPerks.setText(matched != null && !matched.getPerksText().isEmpty()
                ? matched.getPerksText()
                : getString(R.string.level_default_perks));
        binding.tvAllLevelsList.setText(sb.length() > 0 ? sb.toString() : getString(R.string.level_default_perks));
    }

    private class AchievementAdapter extends RecyclerView.Adapter<AchievementAdapter.VH> {
        private final List<AchievementItem> items = new ArrayList<>();

        void setItems(List<AchievementItem> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAchievementBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            AchievementItem item = items.get(position);
            holder.b.tvAchTitle.setText(item.title != null ? item.title : "");
            holder.b.tvAchDesc.setText(item.description != null ? item.description : "");

            long target = Math.max(1L, item.target);
            long prog = item.unlocked ? target : Math.min(item.progress, target);
            int pct = (int) ((prog * 100L) / target);
            holder.b.progressAch.setProgress(pct);
            holder.b.tvAchProgressText.setText(prog + " / " + target
                    + (item.rewardCoins > 0 ? "  •  +" + UiUtils.formatCoinsWithLabel(LevelsAchievementsActivity.this, item.rewardCoins) : ""));

            if (item.unlocked) {
                holder.b.tvAchStatus.setText(R.string.status_unlocked);
                holder.b.tvAchStatus.setTextColor(ContextCompat.getColor(LevelsAchievementsActivity.this, R.color.ez_success));
            } else {
                holder.b.tvAchStatus.setText(R.string.status_in_progress);
                holder.b.tvAchStatus.setTextColor(ContextCompat.getColor(LevelsAchievementsActivity.this, R.color.ez_on_surface_variant));
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemAchievementBinding b;
            VH(ItemAchievementBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
