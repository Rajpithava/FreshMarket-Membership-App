package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class Subscription {
    @DocumentId
    private String id;
    private String userId;
    private String membershipId;
    private String planCode;
    private String planName;
    private int durationMonths;
    private int extraFamilyCount;
    private boolean priorityDelivery;
    private boolean birthdayBonus;
    private boolean extraCashback;
    private double discountPercent;
    private double cashbackPercent;
    private boolean freeDelivery;
    private double totalPaid;
    private String status;
    private String qrPayload;
    private Timestamp startDate;
    private Timestamp expiryDate;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Subscription() {
        this.planCode = "BASIC";
        this.planName = "Basic";
        this.status = "ACTIVE";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId != null ? userId : ""; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getMembershipId() { return membershipId != null ? membershipId : ""; }
    public void setMembershipId(String membershipId) { this.membershipId = membershipId; }

    public String getPlanCode() { return planCode != null ? planCode : "BASIC"; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }

    public String getPlanName() { return planName != null ? planName : "Basic"; }
    public void setPlanName(String planName) { this.planName = planName; }

    public int getDurationMonths() { return durationMonths; }
    public void setDurationMonths(int durationMonths) { this.durationMonths = durationMonths; }

    public int getExtraFamilyCount() { return extraFamilyCount; }
    public void setExtraFamilyCount(int extraFamilyCount) { this.extraFamilyCount = extraFamilyCount; }

    public boolean isPriorityDelivery() { return priorityDelivery; }
    public void setPriorityDelivery(boolean priorityDelivery) { this.priorityDelivery = priorityDelivery; }

    public boolean isBirthdayBonus() { return birthdayBonus; }
    public void setBirthdayBonus(boolean birthdayBonus) { this.birthdayBonus = birthdayBonus; }

    public boolean isExtraCashback() { return extraCashback; }
    public void setExtraCashback(boolean extraCashback) { this.extraCashback = extraCashback; }

    public double getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(double discountPercent) { this.discountPercent = discountPercent; }

    public double getCashbackPercent() { return cashbackPercent; }
    public void setCashbackPercent(double cashbackPercent) { this.cashbackPercent = cashbackPercent; }

    public boolean isFreeDelivery() { return freeDelivery; }
    public void setFreeDelivery(boolean freeDelivery) { this.freeDelivery = freeDelivery; }

    public double getTotalPaid() { return totalPaid; }
    public void setTotalPaid(double totalPaid) { this.totalPaid = totalPaid; }

    public String getStatus() { return status != null ? status : "ACTIVE"; }
    public void setStatus(String status) { this.status = status; }

    public String getQrPayload() { return qrPayload != null ? qrPayload : ""; }
    public void setQrPayload(String qrPayload) { this.qrPayload = qrPayload; }

    public Timestamp getStartDate() { return startDate; }
    public void setStartDate(Timestamp startDate) { this.startDate = startDate; }

    public Timestamp getExpiryDate() { return expiryDate; }
    public void setExpiryDate(Timestamp expiryDate) { this.expiryDate = expiryDate; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }

    public int getTotalAllowedFamilySlots() {
        return 4 + Math.max(0, extraFamilyCount);
    }

    public boolean isCurrentlyActive() {
        if (!"ACTIVE".equalsIgnoreCase(getStatus())) return false;
        if (expiryDate == null) return true;
        return expiryDate.toDate().getTime() >= System.currentTimeMillis();
    }
}
