package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class NotificationItem {
    @DocumentId
    public String id;
    public String title;
    public String body;
    public String type; // rewards, wallet, tasks, referrals, announcements, support
    public String imageUrl;
    public String deepLink;
    public boolean read;
    public Timestamp createdAt;

    public NotificationItem() {}
}
