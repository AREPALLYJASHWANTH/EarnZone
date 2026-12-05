package com.earnzone.app.data.model;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class LevelItem {
    @DocumentId
    public String id;
    public int level;
    public String name;
    public String title;
    public long minCoins;
    public long requiredCoins;
    public String perks;
    public String description;

    public LevelItem() {}

    public String getDisplayName() {
        if (name != null && !name.trim().isEmpty()) return name;
        if (title != null && !title.trim().isEmpty()) return title;
        return "Level " + level;
    }

    public long getThreshold() {
        return minCoins > 0 ? minCoins : requiredCoins;
    }

    public String getPerksText() {
        if (perks != null && !perks.trim().isEmpty()) return perks;
        return description != null ? description : "";
    }
}
