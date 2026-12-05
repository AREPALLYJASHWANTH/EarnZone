package com.earnzone.app.ui.earn;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.anupkumarpanwar.scratchview.ScratchView;
import com.earnzone.app.R;
import com.earnzone.app.ads.AdCallbacks;
import com.earnzone.app.core.BaseFragment;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.ScratchConfig;
import com.earnzone.app.databinding.FragmentScratchBinding;
import com.earnzone.app.ui.common.RewardDialogHelper;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

/**
 * Scratch Card screen.
 * Watches a Rewarded Unity Ad -> calls scratchCard Cloud Function -> populates the server reward
 * underneath ScratchView so the user scratches to reveal -> RewardDialogHelper + interstitial frequency cap.
 */
public class ScratchFragment extends BaseFragment {

    private FragmentScratchBinding binding;
    private ScratchConfig scratchConfig = new ScratchConfig();
    private int remainingCards = 5;
    private boolean cardActive = false;
    private boolean revealedTriggered = false;
    private long pendingCoins = 0;
    private String pendingRefId = "";
    private CountDownTimer cooldownTimer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentScratchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.scratchError.btnRetry.setOnClickListener(v -> loadScratchConfig());
        binding.btnUnlockScratchCard.setOnClickListener(v -> startRewardedScratchFlow());

        binding.scratchView.setRevealListener(new ScratchView.IRevealListener() {
            @Override
            public void onRevealed(ScratchView scratchView) {
                onCardFullyRevealed();
            }

            @Override
            public void onRevealPercentChangedListener(ScratchView scratchView, float percent) {
                if (percent >= 0.45f && !revealedTriggered) {
                    scratchView.reveal();
                    onCardFullyRevealed();
                }
            }
        });

        loadScratchConfig();
    }

    private void loadScratchConfig() {
        if (binding == null) return;
        binding.scratchShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.scratchContent.setVisibility(View.GONE);
        binding.scratchError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_SCRATCH_CONFIG)
                .document(FirebasePaths.DOC_MAIN)
                .get()
                .addOnSuccessListener(snap -> {
                    if (binding == null) return;
                    if (snap != null && snap.exists()) {
                        ScratchConfig parsed = snap.toObject(ScratchConfig.class);
                        if (parsed != null) scratchConfig = parsed;
                    }
                    remainingCards = scratchConfig.dailyLimit;
                    updateUi();
                    binding.scratchShimmer.getRoot().setVisibility(View.GONE);
                    binding.scratchContent.setVisibility(View.VISIBLE);
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    binding.scratchShimmer.getRoot().setVisibility(View.GONE);
                    binding.scratchError.getRoot().setVisibility(View.VISIBLE);
                    binding.scratchError.tvErrorMessage.setText(NetworkUtil.friendlyError(requireContext(), e));
                });
    }

    private void updateUi() {
        if (binding == null) return;
        binding.tvRemainingCards.setText(getString(R.string.scratch_remaining_format, Math.max(0, remainingCards)));
        boolean canUnlock = !cardActive && remainingCards > 0 && binding.tvScratchCooldown.getVisibility() != View.VISIBLE;
        binding.btnUnlockScratchCard.setEnabled(canUnlock);
    }

    private void startRewardedScratchFlow() {
        if (cardActive || binding == null) return;
        if (!NetworkUtil.isOnline(requireContext())) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        if (remainingCards <= 0) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.scratch_limit_reached));
            return;
        }

        binding.btnUnlockScratchCard.setEnabled(false);
        binding.scratchProgress.setVisibility(View.VISIBLE);

        getAdManager().showRewardedAd(requireActivity(), new AdCallbacks.RewardedCallback() {
            @Override
            public void onRewardEarned() {
                callScratchCardFunction();
            }

            @Override
            public void onAdClosedWithoutReward() {
                if (binding == null) return;
                binding.scratchProgress.setVisibility(View.GONE);
                updateUi();
                UiUtils.showSnack(binding.getRoot(), getString(R.string.ad_watch_full_required));
            }

            @Override
            public void onAdFailed(String friendlyMessage) {
                if (binding == null) return;
                binding.scratchProgress.setVisibility(View.GONE);
                updateUi();
                UiUtils.showSnack(binding.getRoot(), friendlyMessage);
            }
        });
    }

    private void callScratchCardFunction() {
        getFunctionsClient().scratchCard(new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                if (binding == null || !isAdded()) return;
                binding.scratchProgress.setVisibility(View.GONE);

                pendingCoins = CloudFunctionsClient.extractLong(data, "coins", "reward", "amount");
                pendingRefId = CloudFunctionsClient.extractString(data, "referenceId", "transactionId");
                int rem = CloudFunctionsClient.extractInt(data, remainingCards - 1, "remaining", "remainingCards");
                remainingCards = Math.max(0, rem);

                cardActive = true;
                revealedTriggered = false;
                binding.tvScratchRewardValue.setText("+" + UiUtils.formatCoinsWithLabel(requireContext(), pendingCoins));
                binding.scratchLockedOverlay.setVisibility(View.GONE);
                binding.scratchView.setVisibility(View.VISIBLE);
                binding.scratchView.mask();
                binding.tvScratchInstruction.setVisibility(View.VISIBLE);
                updateUi();
            }

            @Override
            public void onError(@NonNull Exception e) {
                if (binding == null) return;
                binding.scratchProgress.setVisibility(View.GONE);
                updateUi();
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(requireContext(), e));
            }
        });
    }

    private void onCardFullyRevealed() {
        if (revealedTriggered || !cardActive || binding == null || !isAdded()) return;
        revealedTriggered = true;
        cardActive = false;
        binding.tvScratchInstruction.setVisibility(View.GONE);

        RewardDialogHelper.showRewardDialog(
                requireActivity(),
                getString(R.string.scratch_reward_title),
                pendingCoins,
                "scratch",
                pendingRefId,
                () -> {
                    if (binding == null || !isAdded()) return;
                    binding.scratchView.setVisibility(View.GONE);
                    binding.scratchLockedOverlay.setVisibility(View.VISIBLE);
                    startCooldown(scratchConfig.cooldownSeconds);
                    updateUi();
                    int everyN = getConfigManager().getAppSettings().interstitialEveryN;
                    getAdManager().maybeShowInterstitialAfterAction(requireActivity(), everyN, null);
                }
        );
    }

    private void startCooldown(int seconds) {
        if (cooldownTimer != null) cooldownTimer.cancel();
        if (seconds <= 0 || binding == null) return;
        binding.tvScratchCooldown.setVisibility(View.VISIBLE);
        binding.btnUnlockScratchCard.setEnabled(false);

        cooldownTimer = new CountDownTimer(seconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (binding == null) return;
                long sec = (millisUntilFinished / 1000L) + 1;
                binding.tvScratchCooldown.setText(getString(R.string.cooldown_seconds_format, sec));
            }

            @Override
            public void onFinish() {
                if (binding == null) return;
                binding.tvScratchCooldown.setVisibility(View.GONE);
                updateUi();
            }
        }.start();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (cooldownTimer != null) cooldownTimer.cancel();
        binding = null;
    }
}
