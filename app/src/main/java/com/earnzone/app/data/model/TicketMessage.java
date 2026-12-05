package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class TicketMessage {
    @DocumentId
    public String id;
    public String senderUid;
    public String senderRole; // user, admin
    public String message;
    public String text;
    public String imageUrl;
    public Timestamp createdAt;

    public TicketMessage() {}

    public String getBody() {
        if (message != null && !message.trim().isEmpty()) return message;
        return text != null ? text : "";
    }

    public boolean isFromAdmin() {
        return "admin".equalsIgnoreCase(senderRole);
    }
}
