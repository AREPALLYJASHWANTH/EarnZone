package com.earnzone.app.ads;

/**
 * Callback interfaces for Unity Ads operations.
 */
public final class AdCallbacks {

    private AdCallbacks() {}

    public interface RewardedCallback {
        void onRewardEarned();
        void onAdClosedWithoutReward();
        void onAdFailed(String friendlyMessage);
    }

    public interface InterstitialCallback {
        void onFinished();
    }
}
