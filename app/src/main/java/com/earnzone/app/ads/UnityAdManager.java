package com.earnzone.app.ads;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.core.SessionManager;
import com.earnzone.app.data.model.UnitySettings;
import com.unity3d.ads.IUnityAdsInitializationListener;
import com.unity3d.ads.IUnityAdsLoadListener;
import com.unity3d.ads.IUnityAdsShowListener;
import com.unity3d.ads.UnityAds;
import com.unity3d.ads.UnityAdsShowOptions;
import com.unity3d.services.banners.BannerErrorInfo;
import com.unity3d.services.banners.BannerView;
import com.unity3d.services.banners.UnityBannerSize;

/**
 * Manages Unity Ads lifecycle exclusively (Banner, Slider, Interstitial, Rewarded).
 * Reads gameId, placements, and testMode from settings/unity with safe defaults,
 * preloads ads, retries on failure, and enforces interstitial frequency caps.
 */
public class UnityAdManager {

    private static final String TAG = "UnityAdManager";
    private static final int MAX_RETRIES = 3;

    private final Context appContext;
    private final SessionManager sessionManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private UnitySettings settings = new UnitySettings();
    private boolean initialized = false;
    private boolean initializing = false;
    private boolean rewardedReady = false;
    private boolean interstitialReady = false;
    private int rewardedRetries = 0;
    private int interstitialRetries = 0;

    public UnityAdManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.sessionManager = new SessionManager(appContext);
    }

    public UnitySettings getSettings() {
        return settings;
    }

    public void initialize(@Nullable UnitySettings newSettings) {
        if (newSettings != null) {
            this.settings = newSettings;
        }
        if (!settings.enabled) {
            Log.i(TAG, "Unity Ads disabled in settings/unity");
            return;
        }
        if (initialized || initializing) {
            preloadAll();
            return;
        }
        initializing = true;
        UnityAds.initialize(
                appContext,
                settings.safeGameId(),
                settings.testMode,
                new IUnityAdsInitializationListener() {
                    @Override
                    public void onInitializationComplete() {
                        initialized = true;
                        initializing = false;
                        rewardedRetries = 0;
                        interstitialRetries = 0;
                        preloadAll();
                    }

                    @Override
                    public void onInitializationFailed(UnityAds.UnityAdsInitializationError error, String message) {
                        initializing = false;
                        Log.w(TAG, "Unity Ads init failed: " + error + " - " + message);
                    }
                }
        );
    }

    public void preloadAll() {
        if (!settings.enabled || !initialized) return;
        preloadRewarded();
        preloadInterstitial();
    }

    public void preloadRewarded() {
        if (!settings.enabled || !initialized) return;
        String placement = settings.safeRewardedId();
        UnityAds.load(placement, new IUnityAdsLoadListener() {
            @Override
            public void onUnityAdsAdLoaded(String placementId) {
                rewardedReady = true;
                rewardedRetries = 0;
            }

            @Override
            public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                rewardedReady = false;
                Log.w(TAG, "Rewarded preload failed: " + error + " - " + message);
                if (rewardedRetries < MAX_RETRIES) {
                    rewardedRetries++;
                    long delayMs = rewardedRetries * 4000L;
                    mainHandler.postDelayed(() -> preloadRewarded(), delayMs);
                }
            }
        });
    }

    public void preloadInterstitial() {
        if (!settings.enabled || !initialized) return;
        String placement = settings.safeInterstitialId();
        UnityAds.load(placement, new IUnityAdsLoadListener() {
            @Override
            public void onUnityAdsAdLoaded(String placementId) {
                interstitialReady = true;
                interstitialRetries = 0;
            }

            @Override
            public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                interstitialReady = false;
                Log.w(TAG, "Interstitial preload failed: " + error + " - " + message);
                if (interstitialRetries < MAX_RETRIES) {
                    interstitialRetries++;
                    long delayMs = interstitialRetries * 5000L;
                    mainHandler.postDelayed(() -> preloadInterstitial(), delayMs);
                }
            }
        });
    }

    /**
     * Loads and shows a Unity Rewarded Ad. If not yet preloaded, attempts an on-demand load
     * before returning a friendly retry message.
     */
    public void showRewardedAd(@NonNull Activity activity, @NonNull AdCallbacks.RewardedCallback callback) {
        if (!settings.enabled) {
            callback.onAdFailed(activity.getString(R.string.ad_unavailable_try_again));
            return;
        }
        if (!initialized) {
            initialize(settings);
            callback.onAdFailed(activity.getString(R.string.ad_loading_please_retry));
            return;
        }
        final String placement = settings.safeRewardedId();
        if (rewardedReady) {
            presentRewarded(activity, placement, callback);
        } else {
            UnityAds.load(placement, new IUnityAdsLoadListener() {
                @Override
                public void onUnityAdsAdLoaded(String placementId) {
                    rewardedReady = true;
                    mainHandler.post(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            presentRewarded(activity, placementId, callback);
                        }
                    });
                }

                @Override
                public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                    rewardedReady = false;
                    mainHandler.post(() -> callback.onAdFailed(activity.getString(R.string.ad_unavailable_try_again)));
                    preloadRewarded();
                }
            });
        }
    }

    private void presentRewarded(@NonNull Activity activity, String placement, @NonNull AdCallbacks.RewardedCallback callback) {
        rewardedReady = false;
        UnityAds.show(activity, placement, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
            @Override
            public void onUnityAdsShowFailure(String placementId, UnityAds.UnityAdsShowError error, String message) {
                mainHandler.post(() -> callback.onAdFailed(activity.getString(R.string.ad_unavailable_try_again)));
                preloadRewarded();
            }

            @Override
            public void onUnityAdsShowStart(String placementId) {
                // Ad started playing
            }

            @Override
            public void onUnityAdsShowClick(String placementId) {
                // Never force clicks; tracked passively by SDK
            }

            @Override
            public void onUnityAdsShowComplete(String placementId, UnityAds.UnityAdsShowCompletionState state) {
                preloadRewarded();
                mainHandler.post(() -> {
                    if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                        callback.onRewardEarned();
                    } else {
                        callback.onAdClosedWithoutReward();
                    }
                });
            }
        });
    }

    /**
     * Checks frequency cap (every N actions from settings/app.interstitialEveryN, never twice in a row)
     * and shows a Unity Interstitial if allowed and ready.
     */
    public void maybeShowInterstitialAfterAction(@NonNull Activity activity, int everyN, @Nullable AdCallbacks.InterstitialCallback callback) {
        if (!settings.enabled || !initialized) {
            if (callback != null) callback.onFinished();
            return;
        }
        boolean shouldShow = sessionManager.recordActionAndShouldShowInterstitial(everyN);
        if (!shouldShow || !interstitialReady) {
            if (!interstitialReady) {
                preloadInterstitial();
            }
            if (callback != null) callback.onFinished();
            return;
        }

        interstitialReady = false;
        UnityAds.show(activity, settings.safeInterstitialId(), new UnityAdsShowOptions(), new IUnityAdsShowListener() {
            @Override
            public void onUnityAdsShowFailure(String placementId, UnityAds.UnityAdsShowError error, String message) {
                sessionManager.resetLastInterstitialFlag();
                preloadInterstitial();
                if (callback != null) mainHandler.post(callback::onFinished);
            }

            @Override
            public void onUnityAdsShowStart(String placementId) {}

            @Override
            public void onUnityAdsShowClick(String placementId) {}

            @Override
            public void onUnityAdsShowComplete(String placementId, UnityAds.UnityAdsShowCompletionState state) {
                preloadInterstitial();
                if (callback != null) mainHandler.post(callback::onFinished);
            }
        });
    }

    /**
     * Attaches a standard 320x50 Unity Banner into the provided container using BP_Banner_Android (or BP_Slider_Android).
     */
    @Nullable
    public BannerView attachBanner(@NonNull Activity activity, @NonNull ViewGroup container, boolean useSliderPlacement) {
        container.removeAllViews();
        if (!settings.enabled) return null;
        if (!initialized) {
            initialize(settings);
        }
        String placementId = useSliderPlacement ? settings.safeSliderId() : settings.safeBannerId();
        BannerView bannerView = new BannerView(activity, placementId, new UnityBannerSize(320, 50));
        bannerView.setListener(new BannerView.Listener() {
            @Override
            public void onBannerLoaded(BannerView bannerAdView) {
                Log.d(TAG, "Banner loaded: " + placementId);
            }

            @Override
            public void onBannerFailedToLoad(BannerView bannerAdView, BannerErrorInfo errorInfo) {
                Log.w(TAG, "Banner failed (" + placementId + "): " + (errorInfo != null ? errorInfo.errorMessage : "unknown"));
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        container.addView(bannerView, lp);
        bannerView.load();
        return bannerView;
    }
}
