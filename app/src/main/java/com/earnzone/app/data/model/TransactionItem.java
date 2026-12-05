package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class TransactionItem {
    @DocumentId
    public String id;
    public String uid;
    public String type; // credit, debit, spin, scratch, video, task, referral, withdrawal
    public String title;
    public String description;
    public long amount;
    public long coins;
    public Timestamp createdAt;

    public TransactionItem() {}

    public long getSignedCoins() {
        long val = coins != 0 ? coins : amount;
        if ("debit".equalsIgnoreCase(type) || "withdrawal".equalsIgnoreCase(type)) {
            return val > 0 ? -val : val;
        }
        return val;
    }

    public String getDisplayTitle() {
        if (title != null && !title.trim().isEmpty()) return title;
        if (description != null && !description.trim().isEmpty()) return description;
        return type != null ? type.toUpperCase() : "Transaction";
    }
}
