package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class SupportTicket {
    @DocumentId
    public String id;
    public String uid;
    public String subject;
    public String lastMessage;
    public String status; // open, pending, closed, resolved
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public SupportTicket() {}
}
