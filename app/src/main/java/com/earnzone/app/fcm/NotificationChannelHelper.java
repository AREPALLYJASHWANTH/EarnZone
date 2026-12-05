package com.earnzone.app.fcm;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import com.earnzone.app.R;

/**
 * Creates Android 8+ notification channels: Rewards, Wallet, Tasks, Announcements, Support.
 */
public final class NotificationChannelHelper {

    public static final String CHANNEL_REWARDS = "earnzone_rewards";
    public static final String CHANNEL_WALLET = "earnzone_wallet";
    public static final String CHANNEL_TASKS = "earnzone_tasks";
    public static final String CHANNEL_ANNOUNCEMENTS = "earnzone_announcements";
    public static final String CHANNEL_SUPPORT = "earnzone_support";

    private NotificationChannelHelper() {}

    public static void createAllChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        createChannel(nm, CHANNEL_REWARDS,
                context.getString(R.string.channel_rewards_name),
                context.getString(R.string.channel_rewards_desc),
                NotificationManager.IMPORTANCE_HIGH);

        createChannel(nm, CHANNEL_WALLET,
                context.getString(R.string.channel_wallet_name),
                context.getString(R.string.channel_wallet_desc),
                NotificationManager.IMPORTANCE_HIGH);

        createChannel(nm, CHANNEL_TASKS,
                context.getString(R.string.channel_tasks_name),
                context.getString(R.string.channel_tasks_desc),
                NotificationManager.IMPORTANCE_DEFAULT);

        createChannel(nm, CHANNEL_ANNOUNCEMENTS,
                context.getString(R.string.channel_announcements_name),
                context.getString(R.string.channel_announcements_desc),
                NotificationManager.IMPORTANCE_DEFAULT);

        createChannel(nm, CHANNEL_SUPPORT,
                context.getString(R.string.channel_support_name),
                context.getString(R.string.channel_support_desc),
                NotificationManager.IMPORTANCE_HIGH);
    }

    private static void createChannel(NotificationManager nm, String id, String name, String desc, int importance) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(id, name, importance);
            channel.setDescription(desc);
            nm.createNotificationChannel(channel);
        }
    }

    public static String channelForType(String type) {
        if (type == null) return CHANNEL_ANNOUNCEMENTS;
        switch (type.toLowerCase()) {
            case "reward":
            case "rewards":
            case "referral":
            case "streak":
            case "spin":
            case "scratch":
                return CHANNEL_REWARDS;
            case "wallet":
            case "withdrawal":
                return CHANNEL_WALLET;
            case "task":
            case "tasks":
                return CHANNEL_TASKS;
            case "support":
            case "ticket":
                return CHANNEL_SUPPORT;
            default:
                return CHANNEL_ANNOUNCEMENTS;
        }
    }
}
