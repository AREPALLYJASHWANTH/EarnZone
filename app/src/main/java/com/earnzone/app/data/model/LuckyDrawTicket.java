package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class LuckyDrawTicket {
    @DocumentId
    public String id;
    public String drawId;
    public String uid;
    public String ticketNumber;
    public Timestamp createdAt;

    public LuckyDrawTicket() {}
}
