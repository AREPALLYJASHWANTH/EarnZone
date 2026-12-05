package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class VideoConfig {
    public int dailyLimit = 10;
    public int cooldownSeconds = 45;
    public long rewardCoins = 15;
    public boolean enabled = true;

    public VideoConfig() {}
}
