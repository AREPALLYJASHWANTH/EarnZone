package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class ScratchConfig {
    public int dailyLimit = 5;
    public int cooldownSeconds = 60;
    public long minCoins = 5;
    public long maxCoins = 50;
    public boolean enabled = true;

    public ScratchConfig() {}
}
