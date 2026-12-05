package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class WithdrawalItem {
    @DocumentId
    public String id;
    public String uid;
    public String method;
    public String account;
    public String accountDetails;
    public long amount;
    public long coins;
    public double rupees;
    public String status; // pending, approved, paid, completed, rejected
    public String rejectionReason;
    public Timestamp createdAt;

    public WithdrawalItem() {}

    public long getDisplayCoins() {
        return coins > 0 ? coins : amount;
    }

    public String getDisplayAccount() {
        if (account != null && !account.trim().isEmpty()) return account;
        return accountDetails != null ? accountDetails : "";
    }
}
