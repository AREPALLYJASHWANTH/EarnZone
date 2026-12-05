package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

/**
 * Read-only mirror of settings/features document.
 * Controls visibility of Home cards and feature screens dynamically.
 */
@IgnoreExtraProperties
public class FeatureFlags {
    public boolean spin = true;
    public boolean scratch = true;
    public boolean video = true;
    public boolean tasks = true;
    public boolean streak = true;
    public boolean tournaments = true;
    public boolean luckyDraw = true;
    public boolean referral = true;
    public boolean wallet = true;
    public boolean withdrawals = true;
    public boolean levels = true;
    public boolean support = true;
    public boolean doubleReward = true;

    public FeatureFlags() {}
}
