package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

import java.io.Serializable;

@IgnoreExtraProperties
public class TournamentItem implements Serializable {
    @DocumentId
    public String id;
    public String title;
    public String description;
    public String rules;
    public long prizePool;
    public long entryFee;
    public int participantsCount;
    public int maxParticipants;
    public String status; // upcoming, active, ended
    public transient Timestamp startAt;
    public transient Timestamp endAt;
    public long endTimeMillis;

    public TournamentItem() {}
}
