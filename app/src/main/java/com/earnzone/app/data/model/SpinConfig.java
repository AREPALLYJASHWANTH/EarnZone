package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.List;

@IgnoreExtraProperties
public class SpinConfig {
    public int dailyLimit = 5;
    public int cooldownSeconds = 60;
    public boolean enabled = true;
    public List<Segment> segments = new ArrayList<>();

    public SpinConfig() {}

    @IgnoreExtraProperties
    public static class Segment {
        public String label;
        public long coins;
        public String color;

        public Segment() {}

        public Segment(String label, long coins, String color) {
            this.label = label;
            this.coins = coins;
            this.color = color;
        }
    }

    public List<Segment> getEffectiveSegments() {
        if (segments != null && segments.size() >= 2) {
            return segments;
        }
        List<Segment> defaults = new ArrayList<>();
        defaults.add(new Segment("5", 5, "#0B7A4B"));
        defaults.add(new Segment("10", 10, "#E8A417"));
        defaults.add(new Segment("15", 15, "#0E945B"));
        defaults.add(new Segment("25", 25, "#F5B82E"));
        defaults.add(new Segment("50", 50, "#085B37"));
        defaults.add(new Segment("100", 100, "#C98200"));
        defaults.add(new Segment("20", 20, "#148052"));
        defaults.add(new Segment("75", 75, "#D9940A"));
        return defaults;
    }
}
