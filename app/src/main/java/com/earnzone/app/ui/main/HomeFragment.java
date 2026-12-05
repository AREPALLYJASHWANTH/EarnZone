package com.earnzone.app.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseFragment;
import com.earnzone.app.core.DeepLinkRouter;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.BannerItem;
import com.earnzone.app.data.model.FeatureFlags;
import com.earnzone.app.data.model.TaskItem;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.FragmentHomeBinding;
import com.earnzone.app.databinding.ItemFeaturedTaskBinding;
import com.earnzone.app.ui.compete.LevelsAchievementsActivity;
import com.earnzone.app.ui.compete.LuckyDrawActivity;
import com.earnzone.app.ui.earn.WatchVideoActivity;
import com.earnzone.app.ui.social.ReferralActivity;
import com.earnzone.app.ui.tasks.TaskDetailActivity;
import com.earnzone.app.ui.tasks.TasksActivity;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.unity3d.services.banners.BannerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Home dashboard with auto-sliding banner slider, Unity Banner directly below it,
 * feature-gated earn cards, Daily Streak, Featured Tasks row, Lucky Draw, Level progress, and Referral card.
 */
public class HomeFragment extends BaseFragment {

    private FragmentHomeBinding binding;
    private BannerSliderAdapter bannerAdapter;
    private FeaturedTaskAdapter featuredTaskAdapter;
    private BannerView unityBannerView;

    private final Handler autoSlideHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoSlideRunnable = new Runnable() {
        @Override
        public void run() {
            if (binding != null && bannerAdapter != null && bannerAdapter.getItemCount() > 1) {
                int next = (binding.vpBanners.getCurrentItem() + 1) % bannerAdapter.getItemCount();
                binding.vpBanners.setCurrentItem(next, true);
                autoSlideHandler.postDelayed(this, 4500);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupAdapters();
        setupClicks();
        observeLiveState();

        binding.swipeRefresh.setOnRefreshListener(this::loadHomeData);
        binding.homeError.btnRetry.setOnClickListener(v -> loadHomeData());

        loadHomeData();
    }

    private void setupAdapters() {
        bannerAdapter = new BannerSliderAdapter(item -> {
            if (item.deepLink != null && !item.deepLink.isEmpty()) {
                DeepLinkRouter.open(requireActivity(), item.deepLink);
            } else if (item.linkUrl != null && !item.linkUrl.isEmpty()) {
                UiUtils.openUrl(requireContext(), item.linkUrl);
            } else if (item.actionValue != null && !item.actionValue.isEmpty()) {
                DeepLinkRouter.open(requireActivity(), item.actionValue);
            }
        });
        binding.vpBanners.setAdapter(bannerAdapter);
        new TabLayoutMediator(binding.tabBannerDots, binding.vpBanners, (tab, pos) -> {}).attach();

        featuredTaskAdapter = new FeaturedTaskAdapter();
        binding.rvFeaturedTasks.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvFeaturedTasks.setAdapter(featuredTaskAdapter);
    }

    private void setupClicks() {
        binding.cardWatchVideo.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), WatchVideoActivity.class)));
        binding.cardSpin.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_SPIN);
            }
        });
        binding.cardScratch.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_SCRATCH);
            }
        });
        binding.cardTasks.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TasksActivity.class)));
        binding.tvSeeAllTasks.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TasksActivity.class)));
        binding.cardDailyStreak.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DailyStreakActivity.class)));
        binding.btnOpenStreak.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DailyStreakActivity.class)));
        binding.cardLuckyDraw.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LuckyDrawActivity.class)));
        binding.cardLevelProgress.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LevelsAchievementsActivity.class)));
        binding.cardReferral.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ReferralActivity.class)));
        binding.btnHomeShareReferral.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ReferralActivity.class)));
    }

    private void observeLiveState() {
        getUserRepository().getUserProfileLive().observe(getViewLifecycleOwner(), this::bindUser);
        getConfigManager().getFeatureFlagsLive().observe(getViewLifecycleOwner(), this::applyFeatures);
    }

    private void bindUser(@Nullable UserProfile profile) {
        if (binding == null || profile == null) return;
        binding.tvStreakSummary.setText(getString(R.string.home_streak_summary, profile.streak));

        int level = Math.max(1, profile.level);
        long nextLevelTarget = level * 1000L;
        int pct = (int) Math.min(100, (profile.totalEarned * 100L) / Math.max(1L, nextLevelTarget));
        binding.tvLevelTitle.setText(getString(R.string.home_level_title, level));
        binding.tvLevelCoins.setText(UiUtils.formatCoins(profile.totalEarned) + " / " + UiUtils.formatCoins(nextLevelTarget));
        binding.progressLevel.setProgress(pct);

        String code = profile.referralCode != null ? profile.referralCode : "—";
        binding.tvHomeReferralCode.setText(getString(R.string.home_referral_code_label, code));
    }

    private void applyFeatures(@Nullable FeatureFlags f) {
        if (binding == null || f == null) return;
        binding.cardWatchVideo.setVisibility(f.video ? View.VISIBLE : View.GONE);
        binding.cardSpin.setVisibility(f.spin ? View.VISIBLE : View.GONE);
        binding.cardScratch.setVisibility(f.scratch ? View.VISIBLE : View.GONE);
        binding.cardTasks.setVisibility(f.tasks ? View.VISIBLE : View.GONE);
        binding.cardDailyStreak.setVisibility(f.streak ? View.VISIBLE : View.GONE);
        binding.cardLuckyDraw.setVisibility(f.luckyDraw ? View.VISIBLE : View.GONE);
        binding.cardLevelProgress.setVisibility(f.levels ? View.VISIBLE : View.GONE);
        binding.cardReferral.setVisibility(f.referral ? View.VISIBLE : View.GONE);
        if (!f.tasks) {
            binding.sectionFeaturedTasks.setVisibility(View.GONE);
        }
    }

    private void loadHomeData() {
        if (binding == null) return;
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.homeShimmer.getRoot().setVisibility(View.VISIBLE);
            binding.homeContent.setVisibility(View.GONE);
            binding.homeError.getRoot().setVisibility(View.GONE);
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection(FirebasePaths.COL_BANNERS)
                .whereEqualTo("active", true)
                .orderBy("order", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(snap -> {
                    if (binding == null) return;
                    List<BannerItem> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        BannerItem b = d.toObject(BannerItem.class);
                        if (b != null) list.add(b);
                    }
                    binding.sectionBanners.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
                    bannerAdapter.setItems(list);
                    restartAutoSlide();
                    showContentReady();
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    // Fallback without composite index if orderBy isn't indexed yet
                    db.collection(FirebasePaths.COL_BANNERS).get()
                            .addOnSuccessListener(snap2 -> {
                                if (binding == null) return;
                                List<BannerItem> list = new ArrayList<>();
                                for (DocumentSnapshot d : snap2.getDocuments()) {
                                    BannerItem b = d.toObject(BannerItem.class);
                                    if (b != null && b.active) list.add(b);
                                }
                                binding.sectionBanners.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
                                bannerAdapter.setItems(list);
                                restartAutoSlide();
                                showContentReady();
                            })
                            .addOnFailureListener(err -> {
                                if (binding == null) return;
                                binding.swipeRefresh.setRefreshing(false);
                                binding.homeShimmer.getRoot().setVisibility(View.GONE);
                                binding.homeError.getRoot().setVisibility(View.VISIBLE);
                                binding.homeError.tvErrorMessage.setText(NetworkUtil.friendlyError(requireContext(), err));
                            });
                });

        // Load Featured Tasks
        db.collection(FirebasePaths.COL_TASKS)
                .whereEqualTo("featured", true)
                .limit(10)
                .get()
                .addOnSuccessListener(snap -> {
                    if (binding == null) return;
                    List<TaskItem> featured = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        TaskItem t = d.toObject(TaskItem.class);
                        if (t != null && t.active) {
                            t.id = d.getId();
                            featured.add(t);
                        }
                    }
                    FeatureFlags f = getConfigManager().getFeatureFlags();
                    binding.sectionFeaturedTasks.setVisibility(
                            (f.tasks && !featured.isEmpty()) ? View.VISIBLE : View.GONE);
                    featuredTaskAdapter.setItems(featured);
                });

        // Attach Unity Banner under slider
        if (isAdded() && unityBannerView == null) {
            unityBannerView = getAdManager().attachBanner(requireActivity(), binding.unityBannerContainer, false);
        }
    }

    private void showContentReady() {
        if (binding == null) return;
        binding.swipeRefresh.setRefreshing(false);
        binding.homeShimmer.getRoot().setVisibility(View.GONE);
        binding.homeError.getRoot().setVisibility(View.GONE);
        binding.homeContent.setVisibility(View.VISIBLE);
    }

    private void restartAutoSlide() {
        autoSlideHandler.removeCallbacks(autoSlideRunnable);
        if (bannerAdapter != null && bannerAdapter.getItemCount() > 1) {
            autoSlideHandler.postDelayed(autoSlideRunnable, 4500);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        restartAutoSlide();
    }

    @Override
    public void onPause() {
        super.onPause();
        autoSlideHandler.removeCallbacks(autoSlideRunnable);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        autoSlideHandler.removeCallbacks(autoSlideRunnable);
        if (unityBannerView != null) {
            unityBannerView.destroy();
            unityBannerView = null;
        }
        binding = null;
    }

    private class FeaturedTaskAdapter extends RecyclerView.Adapter<FeaturedTaskAdapter.VH> {
        private final List<TaskItem> items = new ArrayList<>();

        void setItems(List<TaskItem> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemFeaturedTaskBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            TaskItem item = items.get(position);
            holder.b.tvTaskTitle.setText(item.title);
            holder.b.tvTaskCategory.setText(item.category != null ? item.category : getString(R.string.feature_tasks));
            holder.b.tvTaskReward.setText("+" + UiUtils.formatCoinsWithLabel(requireContext(), item.getDisplayReward()));
            holder.b.getRoot().setOnClickListener(v -> {
                Intent i = new Intent(requireContext(), TaskDetailActivity.class);
                i.putExtra(TaskDetailActivity.EXTRA_TASK, item);
                startActivity(i);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemFeaturedTaskBinding b;
            VH(ItemFeaturedTaskBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
