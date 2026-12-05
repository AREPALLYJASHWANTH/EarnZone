package com.earnzone.app.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@IgnoreExtraProperties
public class LuckyDrawItem {
    @DocumentId
    public String id;
    public String title;
    public String description;
    public long prizeCoins;
    public long ticketPrice;
    public int totalTickets;
    public int maxTicketsPerUser = 10;
    public String status; // active, drawn, ended
    public Timestamp drawAt;
    public Timestamp endsAt;
    public List<Map<String, Object>> winners = new ArrayList<>();

    public LuckyDrawItem() {}

    public Timestamp getEffectiveEnd() {
        return drawAt != null ? drawAt : endsAt;
    }
}
