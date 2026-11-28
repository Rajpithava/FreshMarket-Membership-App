package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

@Keep
@IgnoreExtraProperties
public class Coupon {
    @DocumentId
    private String id;
    private String code;
    private String title;
    private String description;
    private String discountType;
    private double discountValue;
    private double maxDiscount;
    private double minOrderAmount;
    private String eligibleCategoryId;
    private List<String> eligibleTiers;
    private boolean active;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Coupon() {
        this.discountType = "FLAT";
        this.eligibleTiers = new ArrayList<>();
        this.active = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCode() { return code != null ? code : ""; }
    public void setCode(String code) { this.code = code; }

    public String getTitle() { return title != null ? title : ""; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public String getDiscountType() { return discountType != null ? discountType : "FLAT"; }
    public void setDiscountType(String discountType) { this.discountType = discountType; }

    public double getDiscountValue() { return discountValue; }
    public void setDiscountValue(double discountValue) { this.discountValue = discountValue; }

    public double getMaxDiscount() { return maxDiscount; }
    public void setMaxDiscount(double maxDiscount) { this.maxDiscount = maxDiscount; }

    public double getMinOrderAmount() { return minOrderAmount; }
    public void setMinOrderAmount(double minOrderAmount) { this.minOrderAmount = minOrderAmount; }

    public String getEligibleCategoryId() { return eligibleCategoryId != null ? eligibleCategoryId : ""; }
    public void setEligibleCategoryId(String eligibleCategoryId) { this.eligibleCategoryId = eligibleCategoryId; }

    public List<String> getEligibleTiers() { return eligibleTiers != null ? eligibleTiers : new ArrayList<>(); }
    public void setEligibleTiers(List<String> eligibleTiers) { this.eligibleTiers = eligibleTiers; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
