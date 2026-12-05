package com.earnzone.app.data.model;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

import java.io.Serializable;

@IgnoreExtraProperties
public class TaskItem implements Serializable {
    @DocumentId
    public String id;
    public String title;
    public String description;
    public String instructions;
    public String category;
    public String iconUrl;
    public String actionUrl;
    public String url;
    public long rewardCoins;
    public long reward;
    public boolean featured;
    public boolean active = true;
    public int order;

    public TaskItem() {}

    public long getDisplayReward() {
        return rewardCoins > 0 ? rewardCoins : reward;
    }

    public String getTargetUrl() {
        if (actionUrl != null && !actionUrl.trim().isEmpty()) return actionUrl.trim();
        return url != null ? url.trim() : "";
    }
}
