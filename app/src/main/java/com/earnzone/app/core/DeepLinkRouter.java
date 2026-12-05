package com.earnzone.app.core;

import android.app.Activity;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.earnzone.app.ui.account.NotificationsActivity;
import com.earnzone.app.ui.account.ProfileSettingsActivity;
import com.earnzone.app.ui.compete.LevelsAchievementsActivity;
import com.earnzone.app.ui.compete.LuckyDrawActivity;
import com.earnzone.app.ui.earn.WatchVideoActivity;
import com.earnzone.app.ui.main.DailyStreakActivity;
import com.earnzone.app.ui.main.MainActivity;
import com.earnzone.app.ui.social.FaqActivity;
import com.earnzone.app.ui.social.ReferralActivity;
import com.earnzone.app.ui.social.SupportActivity;
import com.earnzone.app.ui.social.TicketChatActivity;
import com.earnzone.app.ui.tasks.TasksActivity;

/**
 * Routes deepLink strings from FCM notifications, notification history, and banners
 * to the appropriate EarnZone screen or MainActivity tab.
 */
public final class DeepLinkRouter {

    private DeepLinkRouter() {}

    public static void open(Activity activity, @Nullable String deepLink) {
        if (activity == null || deepLink == null || deepLink.trim().isEmpty()) return;
        String clean = deepLink.trim();
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            UiUtils.openUrl(activity, clean);
            return;
        }
        String normalized = clean.replace("earnzone://", "").toLowerCase();
        if (normalized.startsWith("/")) normalized = normalized.substring(1);

        if (normalized.startsWith("spin")) {
            openMainTab(activity, MainActivity.TAB_SPIN);
        } else if (normalized.startsWith("scratch")) {
            openMainTab(activity, MainActivity.TAB_SCRATCH);
        } else if (normalized.startsWith("tournament")) {
            openMainTab(activity, MainActivity.TAB_TOURNAMENTS);
        } else if (normalized.startsWith("wallet") || normalized.startsWith("withdraw")) {
            openMainTab(activity, MainActivity.TAB_WALLET);
        } else if (normalized.startsWith("video") || normalized.startsWith("watch")) {
            activity.startActivity(new Intent(activity, WatchVideoActivity.class));
        } else if (normalized.startsWith("task")) {
            activity.startActivity(new Intent(activity, TasksActivity.class));
        } else if (normalized.startsWith("streak") || normalized.startsWith("daily")) {
            activity.startActivity(new Intent(activity, DailyStreakActivity.class));
        } else if (normalized.startsWith("lucky")) {
            activity.startActivity(new Intent(activity, LuckyDrawActivity.class));
        } else if (normalized.startsWith("level") || normalized.startsWith("achieve") || normalized.startsWith("badge")) {
            activity.startActivity(new Intent(activity, LevelsAchievementsActivity.class));
        } else if (normalized.startsWith("refer")) {
            activity.startActivity(new Intent(activity, ReferralActivity.class));
        } else if (normalized.startsWith("support/") && normalized.length() > 8) {
            String ticketId = clean.substring(clean.lastIndexOf('/') + 1);
            Intent i = new Intent(activity, TicketChatActivity.class);
            i.putExtra(TicketChatActivity.EXTRA_TICKET_ID, ticketId);
            activity.startActivity(i);
        } else if (normalized.startsWith("support") || normalized.startsWith("ticket")) {
            activity.startActivity(new Intent(activity, SupportActivity.class));
        } else if (normalized.startsWith("faq")) {
            activity.startActivity(new Intent(activity, FaqActivity.class));
        } else if (normalized.startsWith("notif")) {
            activity.startActivity(new Intent(activity, NotificationsActivity.class));
        } else if (normalized.startsWith("profile") || normalized.startsWith("settings")) {
            activity.startActivity(new Intent(activity, ProfileSettingsActivity.class));
        } else {
            openMainTab(activity, MainActivity.TAB_HOME);
        }
    }

    private static void openMainTab(Activity activity, int tabIndex) {
        if (activity instanceof MainActivity) {
            ((MainActivity) activity).selectTab(tabIndex);
        } else {
            Intent intent = new Intent(activity, MainActivity.class);
            intent.putExtra(MainActivity.EXTRA_INITIAL_TAB, tabIndex);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        }
    }
}
