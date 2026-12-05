package com.earnzone.app.data.model;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class AchievementItem {
    @DocumentId
    public String id;
    public String title;
    public String description;
    public long target;
    public long rewardCoins;
    public long progress;
    public boolean unlocked;

    public AchievementItem() {}
}
