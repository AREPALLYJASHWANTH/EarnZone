package com.earnzone.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Persists client-only UI preferences (theme, language, onboarding, interstitial cap counter, daily double cap).
 */
public class SessionManager {
    private static final String PREF_NAME = "earnzone_prefs";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_INTERSTITIAL_COUNTER = "interstitial_counter";
    private static final String KEY_LAST_ACTION_WAS_INTERSTITIAL = "last_action_interstitial";
    private static final String KEY_DOUBLE_REWARD_DATE = "double_reward_date";
    private static final String KEY_DOUBLE_REWARD_COUNT = "double_reward_count";
    private static final String KEY_FCM_TOKEN = "fcm_token";
    private static final String KEY_ROOT_NOTICE_SHOWN = "root_notice_shown";
    private static final String KEY_NOTIF_PROMPTED = "notif_prompted";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getLanguage() {
        return prefs.getString(KEY_LANGUAGE, "en");
    }

    public void setLanguage(String lang) {
        prefs.edit().putString(KEY_LANGUAGE, lang).apply();
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }

    public void setDarkMode(boolean darkMode) {
        prefs.edit().putBoolean(KEY_DARK_MODE, darkMode).apply();
    }

    public boolean isOnboardingDone() {
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingDone(boolean done) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply();
    }

    /**
     * Records a completed action (spin, scratch, task submit) and determines whether
     * a frequency-capped interstitial should be displayed (every N actions, never twice in a row).
     */
    public boolean recordActionAndShouldShowInterstitial(int everyN) {
        if (everyN <= 0) {
            return false;
        }
        boolean lastWasAd = prefs.getBoolean(KEY_LAST_ACTION_WAS_INTERSTITIAL, false);
        int count = prefs.getInt(KEY_INTERSTITIAL_COUNTER, 0) + 1;

        if (!lastWasAd && count >= everyN) {
            prefs.edit()
                    .putInt(KEY_INTERSTITIAL_COUNTER, 0)
                    .putBoolean(KEY_LAST_ACTION_WAS_INTERSTITIAL, true)
                    .apply();
            return true;
        } else {
            prefs.edit()
                    .putInt(KEY_INTERSTITIAL_COUNTER, count)
                    .putBoolean(KEY_LAST_ACTION_WAS_INTERSTITIAL, false)
                    .apply();
            return false;
        }
    }

    public void resetLastInterstitialFlag() {
        prefs.edit().putBoolean(KEY_LAST_ACTION_WAS_INTERSTITIAL, false).apply();
    }

    public int getDoubleRewardsUsedToday() {
        String today = todayKey();
        if (!today.equals(prefs.getString(KEY_DOUBLE_REWARD_DATE, ""))) {
            return 0;
        }
        return prefs.getInt(KEY_DOUBLE_REWARD_COUNT, 0);
    }

    public void incrementDoubleRewardsUsedToday() {
        String today = todayKey();
        int current = getDoubleRewardsUsedToday();
        prefs.edit()
                .putString(KEY_DOUBLE_REWARD_DATE, today)
                .putInt(KEY_DOUBLE_REWARD_COUNT, current + 1)
                .apply();
    }

    public boolean canUseDoubleReward(int dailyCap) {
        return dailyCap > 0 && getDoubleRewardsUsedToday() < dailyCap;
    }

    public String getSavedFcmToken() {
        return prefs.getString(KEY_FCM_TOKEN, null);
    }

    public void saveFcmToken(String token) {
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply();
    }

    public boolean isRootNoticeShown() {
        return prefs.getBoolean(KEY_ROOT_NOTICE_SHOWN, false);
    }

    public void setRootNoticeShown(boolean shown) {
        prefs.edit().putBoolean(KEY_ROOT_NOTICE_SHOWN, shown).apply();
    }

    public boolean isNotificationPermissionPrompted() {
        return prefs.getBoolean(KEY_NOTIF_PROMPTED, false);
    }

    public void setNotificationPermissionPrompted(boolean prompted) {
        prefs.edit().putBoolean(KEY_NOTIF_PROMPTED, prompted).apply();
    }

    private String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }
}
