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
public class MembershipPlan {
    @DocumentId
    private String id;
    private String code;
    private String name;
    private double monthlyPrice;
    private double discountPercent;
    private double cashbackPercent;
    private boolean freeDelivery;
    private int includedFamilyMembers;
    private double extraMemberMonthlyFee;
    private String tagline;
    private List<String> perks;
    private int displayOrder;
    private boolean active;
    @ServerTimestamp
    private Timestamp updatedAt;

    public MembershipPlan() {
        this.includedFamilyMembers = 4;
        this.extraMemberMonthlyFee = 79.0;
        this.perks = new ArrayList<>();
        this.active = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCode() { return code != null ? code : "BASIC"; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public double getMonthlyPrice() { return monthlyPrice; }
    public void setMonthlyPrice(double monthlyPrice) { this.monthlyPrice = monthlyPrice; }

    public double getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(double discountPercent) { this.discountPercent = discountPercent; }

    public double getCashbackPercent() { return cashbackPercent; }
    public void setCashbackPercent(double cashbackPercent) { this.cashbackPercent = cashbackPercent; }

    public boolean isFreeDelivery() { return freeDelivery; }
    public void setFreeDelivery(boolean freeDelivery) { this.freeDelivery = freeDelivery; }

    public int getIncludedFamilyMembers() { return includedFamilyMembers; }
    public void setIncludedFamilyMembers(int includedFamilyMembers) { this.includedFamilyMembers = includedFamilyMembers; }

    public double getExtraMemberMonthlyFee() { return extraMemberMonthlyFee; }
    public void setExtraMemberMonthlyFee(double extraMemberMonthlyFee) { this.extraMemberMonthlyFee = extraMemberMonthlyFee; }

    public String getTagline() { return tagline != null ? tagline : ""; }
    public void setTagline(String tagline) { this.tagline = tagline; }

    public List<String> getPerks() { return perks != null ? perks : new ArrayList<>(); }
    public void setPerks(List<String> perks) { this.perks = perks; }

    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
