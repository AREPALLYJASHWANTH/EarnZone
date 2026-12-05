package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

/**
 * Read-only mirror of settings/unity document with required defaults.
 */
@IgnoreExtraProperties
public class UnitySettings {
    public String gameId = "800429061";
    public String bannerPlacementId = "BP_Banner_Android";
    public String sliderPlacementId = "BP_Slider_Android";
    public String interstitialPlacementId = "BP_Interstitial_Android";
    public String rewardedPlacementId = "BP_Rewarded_Android";
    public boolean testMode = true;
    public boolean enabled = true;

    public UnitySettings() {}

    public String safeGameId() {
        return (gameId != null && !gameId.trim().isEmpty()) ? gameId.trim() : "800429061";
    }

    public String safeBannerId() {
        return (bannerPlacementId != null && !bannerPlacementId.trim().isEmpty())
                ? bannerPlacementId.trim() : "BP_Banner_Android";
    }

    public String safeSliderId() {
        return (sliderPlacementId != null && !sliderPlacementId.trim().isEmpty())
                ? sliderPlacementId.trim() : "BP_Slider_Android";
    }

    public String safeInterstitialId() {
        return (interstitialPlacementId != null && !interstitialPlacementId.trim().isEmpty())
                ? interstitialPlacementId.trim() : "BP_Interstitial_Android";
    }

    public String safeRewardedId() {
        return (rewardedPlacementId != null && !rewardedPlacementId.trim().isEmpty())
                ? rewardedPlacementId.trim() : "BP_Rewarded_Android";
    }
}
