package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@IgnoreExtraProperties
public class StreakConfig {
    public List<Long> rewards = new ArrayList<>(Arrays.asList(10L, 20L, 30L, 40L, 50L, 75L, 150L));
    public List<Long> dailyRewards = new ArrayList<>();
    public boolean enabled = true;

    public StreakConfig() {}

    public List<Long> getSevenDayRewards() {
        List<Long> src = (dailyRewards != null && !dailyRewards.isEmpty()) ? dailyRewards : rewards;
        if (src == null || src.isEmpty()) {
            return Arrays.asList(10L, 20L, 30L, 40L, 50L, 75L, 150L);
        }
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            out.add(i < src.size() ? src.get(i) : src.get(src.size() - 1));
        }
        return out;
    }
}
