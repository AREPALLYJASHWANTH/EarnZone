package com.earnzone.app.data.model;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class FaqItem {
    @DocumentId
    public String id;
    public String question;
    public String answer;
    public String category;
    public int order;
    public boolean expanded;

    public FaqItem() {}
}
