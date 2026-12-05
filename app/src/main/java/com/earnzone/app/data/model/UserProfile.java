package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Read-only mirror of users/{uid} document.
 * Coins, totalEarned, level, and streak are strictly server-controlled.
 */
@IgnoreExtraProperties
public class UserProfile {
    @DocumentId
    public String uid;
    public String name;
    public String email;
    public String photoUrl;
    public long coins;
    public long totalEarned;
    public int level = 1;
    public int streak;
    public List<String> badges = new ArrayList<>();
    public String referralCode;
    public String status = "active"; // active, frozen, banned
    public String freezeReason;
    public String banReason;
    public String language = "en";
    public Timestamp createdAt;
    public Timestamp lastDailyClaimAt;
    public int completedTasksCount;
    public int doubleRewardsUsedToday;
    public int referralCount;
    public long referralEarned;

    public UserProfile() {}

    public boolean isBanned() {
        return "banned".equalsIgnoreCase(status);
    }

    public boolean isFrozen() {
        return "frozen".equalsIgnoreCase(status);
    }

    public String getDisplayName() {
        if (name != null && !name.trim().isEmpty()) {
            return name.trim();
        }
        return email != null ? email : "EarnZone User";
    }
}
