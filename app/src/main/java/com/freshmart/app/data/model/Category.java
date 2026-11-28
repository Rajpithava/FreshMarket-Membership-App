package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class Category {
    @DocumentId
    private String id;
    private String name;
    private String nameGu;
    private String description;
    private String imageUrl;
    private String iconKey;
    private int displayOrder;
    private boolean active;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Category() {
        this.active = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getNameGu() { return nameGu != null && !nameGu.isEmpty() ? nameGu : getName(); }
    public void setNameGu(String nameGu) { this.nameGu = nameGu; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public String getImageUrl() { return imageUrl != null ? imageUrl : ""; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getIconKey() { return iconKey != null ? iconKey : ""; }
    public void setIconKey(String iconKey) { this.iconKey = iconKey; }

    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }

    public String getLocalizedName(String languageCode) {
        return "gu".equals(languageCode) ? getNameGu() : getName();
    }
}
