package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class NotificationPrefs {
    public boolean rewards = true;
    public boolean wallet = true;
    public boolean tasks = true;
    public boolean referrals = true;
    public boolean announcements = true;

    public NotificationPrefs() {}
}
