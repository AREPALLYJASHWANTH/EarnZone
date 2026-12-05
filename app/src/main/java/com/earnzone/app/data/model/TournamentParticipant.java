package com.earnzone.app.data.model;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class TournamentParticipant {
    @DocumentId
    public String id;
    public String tournamentId;
    public String uid;
    public String name;
    public String userName;
    public long score;
    public long points;

    public TournamentParticipant() {}

    public String getDisplayName() {
        if (name != null && !name.trim().isEmpty()) return name;
        if (userName != null && !userName.trim().isEmpty()) return userName;
        return "Player";
    }

    public long getDisplayScore() {
        return score > 0 ? score : points;
    }
}
