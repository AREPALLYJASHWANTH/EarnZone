package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class ReferralItem {
    @DocumentId
    public String id;
    public String referrerUid;
    public String referredUid;
    public String referredName;
    public String friendName;
    public String status; // pending, rewarded
    public long rewardCoins;
    public Timestamp createdAt;

    public ReferralItem() {}

    public String getDisplayFriendName() {
        if (referredName != null && !referredName.trim().isEmpty()) return referredName;
        if (friendName != null && !friendName.trim().isEmpty()) return friendName;
        return "Friend";
    }
}
