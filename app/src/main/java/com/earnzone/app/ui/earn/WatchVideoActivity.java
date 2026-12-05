package com.earnzone.app.ui.earn;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.ads.AdCallbacks;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.VideoConfig;
import com.earnzone.app.databinding.ActivityWatchVideoBinding;
import com.earnzone.app.ui.common.RewardDialogHelper;
import com.google.firebase.firestore.FirebaseFirestore;
import com.unity3d.services.banners.BannerView;

import java.util.Map;

/**
 * Watch Video screen reading videoConfig/main, showing a clearly labeled Rewarded Unity Ad,
 * then calling claimVideoReward Cloud Function with daily limit and cooldown timer.
 */
public class WatchVideoActivity extends BaseActivity {

    private ActivityWatchVideoBinding binding;
    private VideoConfig videoConfig = new VideoConfig();
    private int remainingVideos = 10;
    private CountDownTimer cooldownTimer;
    private BannerView bannerView;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWatchVideoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.videoRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.videoError.btnRetry.setOnClickListener(v -> loadVideoConfig());
        binding.btnWatchVideoAd.setOnClickListener(v -> startWatchVideoFlow());

        loadVideoConfig();
    }

    private void loadVideoConfig() {
        binding.videoShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.videoContent.setVisibility(View.GONE);
        binding.videoError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_VIDEO_CONFIG)
                .document(FirebasePaths.DOC_MAIN)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap != null && snap.exists()) {
                        VideoConfig parsed = snap.toObject(VideoConfig.class);
                        if (parsed != null) videoConfig = parsed;
                    }
                    remainingVideos = videoConfig.dailyLimit;
                    binding.tvVideoRewardInfo.setText(getString(
                            R.string.video_earn_per_ad_format,
                            UiUtils.formatCoinsWithLabel(this, videoConfig.rewardCoins)
                    ));
                    updateUi();
                    binding.videoShimmer.getRoot().setVisibility(View.GONE);
                    binding.videoContent.setVisibility(View.VISIBLE);

                    if (bannerView == null) {
                        bannerView = getAdManager().attachBanner(this, binding.videoBannerContainer, false);
                    }
                })
                .addOnFailureListener(e -> {
                    binding.videoShimmer.getRoot().setVisibility(View.GONE);
                    binding.videoError.getRoot().setVisibility(View.VISIBLE);
                    binding.videoError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private void updateUi() {
        binding.tvRemainingVideos.setText(getString(R.string.video_remaining_format, Math.max(0, remainingVideos)));
        boolean canWatch = remainingVideos > 0 && binding.tvVideoCooldown.getVisibility() != View.VISIBLE;
        binding.btnWatchVideoAd.setEnabled(canWatch);
    }

    private void startWatchVideoFlow() {
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        if (remainingVideos <= 0) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.video_limit_reached));
            return;
        }
        binding.btnWatchVideoAd.setEnabled(false);
        binding.videoProgress.setVisibility(View.VISIBLE);

        getAdManager().showRewardedAd(this, new AdCallbacks.RewardedCallback() {
            @Override
            public void onRewardEarned() {
                callClaimVideoReward();
            }

            @Override
            public void onAdClosedWithoutReward() {
                binding.videoProgress.setVisibility(View.GONE);
                updateUi();
                UiUtils.showSnack(binding.getRoot(), getString(R.string.ad_watch_full_required));
            }

            @Override
            public void onAdFailed(String friendlyMessage) {
                binding.videoProgress.setVisibility(View.GONE);
                updateUi();
                UiUtils.showSnack(binding.getRoot(), friendlyMessage);
            }
        });
    }

    private void callClaimVideoReward() {
        getFunctionsClient().claimVideoReward(new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                binding.videoProgress.setVisibility(View.GONE);
                long coins = CloudFunctionsClient.extractLong(data, "coins", "reward", "amount");
                if (coins <= 0) coins = videoConfig.rewardCoins;
                int rem = CloudFunctionsClient.extractInt(data, remainingVideos - 1, "remaining", "remainingVideos");
                int cd = CloudFunctionsClient.extractInt(data, videoConfig.cooldownSeconds, "cooldownSeconds", "cooldown");
                String refId = CloudFunctionsClient.extractString(data, "referenceId", "transactionId");

                remainingVideos = Math.max(0, rem);
                startCooldown(cd);
                updateUi();

                RewardDialogHelper.showRewardDialog(
                        WatchVideoActivity.this,
                        getString(R.string.video_reward_title),
                        coins,
                        "video",
                        refId,
                        null
                );
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.videoProgress.setVisibility(View.GONE);
                updateUi();
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(WatchVideoActivity.this, e));
            }
        });
    }

    private void startCooldown(int seconds) {
        if (cooldownTimer != null) cooldownTimer.cancel();
        if (seconds <= 0) return;
        binding.tvVideoCooldown.setVisibility(View.VISIBLE);
        binding.btnWatchVideoAd.setEnabled(false);

        cooldownTimer = new CountDownTimer(seconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                long sec = (millisUntilFinished / 1000L) + 1;
                binding.tvVideoCooldown.setText(getString(R.string.cooldown_seconds_format, sec));
            }

            @Override
            public void onFinish() {
                binding.tvVideoCooldown.setVisibility(View.GONE);
                updateUi();
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cooldownTimer != null) cooldownTimer.cancel();
        if (bannerView != null) {
            bannerView.destroy();
            bannerView = null;
        }
    }
}
