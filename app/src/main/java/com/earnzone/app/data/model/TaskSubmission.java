package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

import java.io.Serializable;

@IgnoreExtraProperties
public class TaskSubmission implements Serializable {
    @DocumentId
    public String id;
    public String taskId;
    public String uid;
    public String userId;
    public String proofUrl;
    public String status; // pending, approved, rejected
    public String rejectionReason;
    public String adminNote;
    public transient Timestamp createdAt;

    public TaskSubmission() {}

    public String getReason() {
        if (rejectionReason != null && !rejectionReason.trim().isEmpty()) return rejectionReason.trim();
        return adminNote != null ? adminNote.trim() : "";
    }
}
