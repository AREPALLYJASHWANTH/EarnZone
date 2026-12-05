package com.earnzone.app.ui.common;

import android.app.Activity;

import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.core.UiUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Centralized modal dialogs for Maintenance, Force Update, Banned Account,
 * Frozen Account notice, and Root/Emulator integrity notice.
 */
public final class FullScreenNoticeDialog {

    private FullScreenNoticeDialog() {}

    public static void showMaintenance(Activity activity, @Nullable String customMessage) {
        String msg = (customMessage != null && !customMessage.trim().isEmpty())
                ? customMessage
                : activity.getString(R.string.maintenance_default_msg);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.maintenance_title)
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton(R.string.action_exit, (d, w) -> activity.finishAffinity())
                .show();
    }

    public static void showForceUpdate(Activity activity, @Nullable String customMessage, @Nullable String updateUrl) {
        String msg = (customMessage != null && !customMessage.trim().isEmpty())
                ? customMessage
                : activity.getString(R.string.force_update_default_msg);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.force_update_title)
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton(R.string.action_update_now, (d, w) -> {
                    if (updateUrl != null && !updateUrl.trim().isEmpty()) {
                        UiUtils.openUrl(activity, updateUrl);
                    }
                    activity.finishAffinity();
                })
                .show();
    }

    public static void showBannedUser(Activity activity, @Nullable String reason, Runnable onLogout) {
        String msg = (reason != null && !reason.trim().isEmpty())
                ? activity.getString(R.string.banned_reason_format, reason)
                : activity.getString(R.string.banned_default_msg);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.banned_title)
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton(R.string.action_logout, (d, w) -> {
                    if (onLogout != null) onLogout.run();
                })
                .show();
    }

    public static void showFrozenNotice(Activity activity, @Nullable String reason) {
        String msg = (reason != null && !reason.trim().isEmpty())
                ? activity.getString(R.string.frozen_reason_format, reason)
                : activity.getString(R.string.frozen_default_msg);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.frozen_title)
                .setMessage(msg)
                .setPositiveButton(R.string.action_ok, null)
                .show();
    }

    public static void showDeviceIntegrityNotice(Activity activity, boolean isEmulator, boolean isRooted) {
        String msg = isRooted
                ? activity.getString(R.string.security_rooted_notice)
                : activity.getString(R.string.security_emulator_notice);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.security_notice_title)
                .setMessage(msg)
                .setPositiveButton(R.string.action_understood, null)
                .show();
    }
}
