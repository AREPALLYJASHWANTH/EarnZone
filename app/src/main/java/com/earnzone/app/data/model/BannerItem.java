package com.earnzone.app.data.model;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class BannerItem {
    @DocumentId
    public String id;
    public String title;
    public String subtitle;
    public String imageUrl;
    public String actionType; // url, deepLink
    public String actionValue;
    public String deepLink;
    public String linkUrl;
    public int order;
    public boolean active = true;

    public BannerItem() {}
}
