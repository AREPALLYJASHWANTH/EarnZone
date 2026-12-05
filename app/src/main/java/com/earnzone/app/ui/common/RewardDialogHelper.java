package com.earnzone.app.ui.common;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.earnzone.app.EarnZoneApp;
import com.earnzone.app.R;
import com.earnzone.app.ads.AdCallbacks;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.SessionManager;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.FeatureFlags;
import com.earnzone.app.databinding.DialogRewardBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Map;

/**
 * Displays server-confirmed coin rewards and offers the optional
 * "Watch 1 ad to double your reward" button while the daily cap allows.
 */
public final class RewardDialogHelper {

    private RewardDialogHelper() {}

    public static void showRewardDialog(
            @NonNull Activity activity,
            @NonNull String title,
            long coinsWon,
            @NonNull String source,
            @Nullable String referenceId,
            @Nullable Runnable onDismissed
    ) {
        if (activity.isFinishing() || activity.isDestroyed()) return;

        EarnZoneApp app = EarnZoneApp.getInstance();
        SessionManager session = app.getSessionManager();
        AppSettings appSettings = app.getConfigManager().getAppSettings();
        FeatureFlags features = app.getConfigManager().getFeatureFlags();

        DialogRewardBinding b = DialogRewardBinding.inflate(LayoutInflater.from(activity));
        b.tvDialogTitle.setText(title);
        b.tvDialogCoins.setText("+" + UiUtils.formatCoinsWithLabel(activity, coinsWon));

        boolean showDouble = coinsWon > 0
                && features.doubleReward
                && session.canUseDoubleReward(appSettings.dailyDoubleRewardCap);
        b.btnDoubleReward.setVisibility(showDouble ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(b.getRoot())
                .setCancelable(false)
                .create();

        b.btnCloseDialog.setOnClickListener(v -> {
            dialog.dismiss();
            if (onDismissed != null) onDismissed.run();
        });

        b.btnDoubleReward.setOnClickListener(v -> {
            b.btnDoubleReward.setEnabled(false);
            b.btnCloseDialog.setEnabled(false);
            b.dialogProgress.setVisibility(View.VISIBLE);

            app.getUnityAdManager().showRewardedAd(activity, new AdCallbacks.RewardedCallback() {
                @Override
                public void onRewardEarned() {
                    app.getFunctionsClient().claimDoubleReward(source, referenceId, coinsWon, new CloudFunctionsClient.Callback() {
                        @Override
                        public void onSuccess(@NonNull Map<String, Object> data) {
                            session.incrementDoubleRewardsUsedToday();
                            b.dialogProgress.setVisibility(View.GONE);
                            b.btnDoubleReward.setVisibility(View.GONE);
                            b.btnCloseDialog.setEnabled(true);
                            long extra = CloudFunctionsClient.extractLong(data, "coins", "bonusCoins", "reward", "amount");
                            if (extra <= 0) extra = coinsWon;
                            b.tvDialogTitle.setText(R.string.double_reward_success_title);
                            b.tvDialogCoins.setText("+" + UiUtils.formatCoinsWithLabel(activity, coinsWon + extra));
                            b.tvDialogSubtitle.setText(R.string.double_reward_success_sub);
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                            b.dialogProgress.setVisibility(View.GONE);
                            b.btnDoubleReward.setEnabled(true);
                            b.btnCloseDialog.setEnabled(true);
                            Toast.makeText(activity, NetworkUtil.friendlyError(activity, e), Toast.LENGTH_LONG).show();
                        }
                    });
                }

                @Override
                public void onAdClosedWithoutReward() {
                    b.dialogProgress.setVisibility(View.GONE);
                    b.btnDoubleReward.setEnabled(true);
                    b.btnCloseDialog.setEnabled(true);
                    Toast.makeText(activity, R.string.ad_watch_full_required, Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onAdFailed(String friendlyMessage) {
                    b.dialogProgress.setVisibility(View.GONE);
                    b.btnDoubleReward.setEnabled(true);
                    b.btnCloseDialog.setEnabled(true);
                    Toast.makeText(activity, friendlyMessage, Toast.LENGTH_LONG).show();
                }
            });
        });

        dialog.show();
    }
}
