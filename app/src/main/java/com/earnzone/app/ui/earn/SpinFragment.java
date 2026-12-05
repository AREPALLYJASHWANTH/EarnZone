package com.earnzone.app.ui.earn;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.ads.AdCallbacks;
import com.earnzone.app.core.BaseFragment;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.SpinConfig;
import com.earnzone.app.databinding.FragmentSpinBinding;
import com.earnzone.app.ui.common.RewardDialogHelper;
import com.google.firebase.firestore.FirebaseFirestore;
import com.unity3d.services.banners.BannerView;

import java.util.List;
import java.util.Map;

/**
 * Spin Wheel screen.
 * Builds wheel from spinConfig/main, requires watching a labeled Rewarded Unity Ad,
 * calls spinWheel Cloud Function, animates to the server-returned segment,
 * shows RewardDialogHelper (with optional double reward), then triggers frequency-capped interstitial.
 */
public class SpinFragment extends BaseFragment {

    private FragmentSpinBinding binding;
    private SpinConfig spinConfig = new SpinConfig();
    private int remainingSpins = 5;
    private boolean isSpinning = false;
    private CountDownTimer cooldownTimer;
    private BannerView bannerView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSpinBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.spinError.btnRetry.setOnClickListener(v -> loadSpinConfig());
        binding.btnWatchAdAndSpin.setOnClickListener(v -> startRewardedSpinFlow());

        loadSpinConfig();
    }

    private void loadSpinConfig() {
        if (binding == null) return;
        binding.spinShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.spinContent.setVisibility(View.GONE);
        binding.spinError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_SPIN_CONFIG)
                .document(FirebasePaths.DOC_MAIN)
                .get()
                .addOnSuccessListener(snap -> {
                    if (binding == null) return;
                    if (snap != null && snap.exists()) {
                        SpinConfig parsed = snap.toObject(SpinConfig.class);
                        if (parsed != null) spinConfig = parsed;
                    }
                    remainingSpins = spinConfig.dailyLimit;
                    binding.spinWheelView.setSegments(spinConfig.getEffectiveSegments());
                    updateStatusUi();

                    binding.spinShimmer.getRoot().setVisibility(View.GONE);
                    binding.spinContent.setVisibility(View.VISIBLE);

                    if (isAdded() && bannerView == null) {
                        bannerView = getAdManager().attachBanner(requireActivity(), binding.spinBannerContainer, false);
                    }
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    binding.spinShimmer.getRoot().setVisibility(View.GONE);
                    binding.spinError.getRoot().setVisibility(View.VISIBLE);
                    binding.spinError.tvErrorMessage.setText(NetworkUtil.friendlyError(requireContext(), e));
                });
    }

    private void updateStatusUi() {
        if (binding == null) return;
        binding.tvRemainingSpins.setText(getString(R.string.spin_remaining_format, Math.max(0, remainingSpins)));
        boolean canSpin = !isSpinning && remainingSpins > 0 && binding.tvSpinCooldown.getVisibility() != View.VISIBLE;
        binding.btnWatchAdAndSpin.setEnabled(canSpin);
    }

    private void startRewardedSpinFlow() {
        if (isSpinning || binding == null) return;
        if (!NetworkUtil.isOnline(requireContext())) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        if (remainingSpins <= 0) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.spin_limit_reached));
            return;
        }

        isSpinning = true;
        binding.btnWatchAdAndSpin.setEnabled(false);
        binding.spinProgress.setVisibility(View.VISIBLE);

        getAdManager().showRewardedAd(requireActivity(), new AdCallbacks.RewardedCallback() {
            @Override
            public void onRewardEarned() {
                callSpinWheelFunction();
            }

            @Override
            public void onAdClosedWithoutReward() {
                if (binding == null) return;
                isSpinning = false;
                binding.spinProgress.setVisibility(View.GONE);
                updateStatusUi();
                UiUtils.showSnack(binding.getRoot(), getString(R.string.ad_watch_full_required));
            }

            @Override
            public void onAdFailed(String friendlyMessage) {
                if (binding == null) return;
                isSpinning = false;
                binding.spinProgress.setVisibility(View.GONE);
                updateStatusUi();
                UiUtils.showSnack(binding.getRoot(), friendlyMessage);
            }
        });
    }

    private void callSpinWheelFunction() {
        getFunctionsClient().spinWheel(new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                if (binding == null || !isAdded()) return;
                binding.spinProgress.setVisibility(View.GONE);

                long coins = CloudFunctionsClient.extractLong(data, "coins", "reward", "amount");
                int segmentIndex = CloudFunctionsClient.extractInt(data, -1, "segmentIndex", "index", "segment");
                int rem = CloudFunctionsClient.extractInt(data, remainingSpins - 1, "remaining", "remainingSpins");
                int cooldownSec = CloudFunctionsClient.extractInt(data, spinConfig.cooldownSeconds, "cooldownSeconds", "cooldown");
                String refId = CloudFunctionsClient.extractString(data, "referenceId", "transactionId");

                if (segmentIndex < 0) {
                    segmentIndex = findSegmentIndexForCoins(coins);
                }
                remainingSpins = Math.max(0, rem);

                binding.spinWheelView.spinToSegment(segmentIndex, () -> {
                    if (binding == null || !isAdded()) return;
                    isSpinning = false;
                    startCooldown(cooldownSec);
                    updateStatusUi();

                    RewardDialogHelper.showRewardDialog(
                            requireActivity(),
                            getString(R.string.spin_reward_title),
                            coins,
                            "spin",
                            refId,
                            () -> {
                                if (isAdded()) {
                                    int everyN = getConfigManager().getAppSettings().interstitialEveryN;
                                    getAdManager().maybeShowInterstitialAfterAction(requireActivity(), everyN, null);
                                }
                            }
                    );
                });
            }

            @Override
            public void onError(@NonNull Exception e) {
                if (binding == null) return;
                isSpinning = false;
                binding.spinProgress.setVisibility(View.GONE);
                updateStatusUi();
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(requireContext(), e));
            }
        });
    }

    private int findSegmentIndexForCoins(long coins) {
        List<SpinConfig.Segment> segs = spinConfig.getEffectiveSegments();
        for (int i = 0; i < segs.size(); i++) {
            if (segs.get(i).coins == coins) return i;
        }
        return 0;
    }

    private void startCooldown(int seconds) {
        if (cooldownTimer != null) cooldownTimer.cancel();
        if (seconds <= 0 || binding == null) return;
        binding.tvSpinCooldown.setVisibility(View.VISIBLE);
        binding.btnWatchAdAndSpin.setEnabled(false);

        cooldownTimer = new CountDownTimer(seconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (binding == null) return;
                long sec = (millisUntilFinished / 1000L) + 1;
                binding.tvSpinCooldown.setText(getString(R.string.cooldown_seconds_format, sec));
            }

            @Override
            public void onFinish() {
                if (binding == null) return;
                binding.tvSpinCooldown.setVisibility(View.GONE);
                updateStatusUi();
            }
        }.start();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (cooldownTimer != null) cooldownTimer.cancel();
        if (bannerView != null) {
            bannerView.destroy();
            bannerView = null;
        }
        binding = null;
    }
}
