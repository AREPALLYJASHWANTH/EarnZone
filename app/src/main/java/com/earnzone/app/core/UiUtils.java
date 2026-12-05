package com.earnzone.app.core;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.Toast;

import androidx.browser.customtabs.CustomTabsIntent;
import androidx.core.content.ContextCompat;

import com.earnzone.app.R;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.Timestamp;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Shared formatting, clipboard, Custom Tabs, and feedback helpers.
 */
public final class UiUtils {

    private UiUtils() {}

    public static String formatCoins(long coins) {
        return NumberFormat.getNumberInstance(Locale.getDefault()).format(coins);
    }

    public static String formatCoinsWithLabel(Context context, long coins) {
        return formatCoins(coins) + " " + context.getString(R.string.currency_label);
    }

    public static String formatRupees(double rupees) {
        return String.format(Locale.getDefault(), "₹%.2f", rupees);
    }

    public static String formatRelativeTime(Timestamp timestamp) {
        if (timestamp == null) return "";
        long timeMs = timestamp.toDate().getTime();
        return DateUtils.getRelativeTimeSpanString(
                timeMs,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS
        ).toString();
    }

    public static String formatDateTime(Timestamp timestamp) {
        if (timestamp == null) return "";
        Date date = timestamp.toDate();
        return new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date);
    }

    public static String formatCountdown(long remainingMs) {
        if (remainingMs <= 0) return "00:00:00";
        long totalSeconds = remainingMs / 1000;
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (days > 0) {
            return String.format(Locale.US, "%dd %02dh %02dm", days, hours, minutes);
        }
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    public static void copyToClipboard(Context context, String label, String text) {
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show();
        }
    }

    public static void openUrl(Context context, String url) {
        if (url == null || url.trim().isEmpty()) return;
        String cleanUrl = url.trim();
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "https://" + cleanUrl;
        }
        try {
            CustomTabsIntent tabsIntent = new CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .setDefaultColorSchemeParams(
                            new androidx.browser.customtabs.CustomTabColorSchemeParams.Builder()
                                    .setToolbarColor(ContextCompat.getColor(context, R.color.ez_primary))
                                    .build()
                    )
                    .build();
            tabsIntent.launchUrl(context, Uri.parse(cleanUrl));
        } catch (Exception e) {
            try {
                context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)));
            } catch (Exception ignored) {
                Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show();
            }
        }
    }

    public static void showSnack(View anchor, String message) {
        if (anchor != null && message != null) {
            Snackbar.make(anchor, message, Snackbar.LENGTH_LONG).show();
        }
    }
}
