package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class LoyaltyAccount {
    @DocumentId
    private String id;
    private String userId;
    private long points;
    private long lifetimePoints;
    private double cashbackBalance;
    private int referralCount;
    private int birthdayRewardYear;
    @ServerTimestamp
    private Timestamp updatedAt;

    public LoyaltyAccount() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId != null ? userId : ""; }
    public void setUserId(String userId) { this.userId = userId; }

    public long getPoints() { return points; }
    public void setPoints(long points) { this.points = points; }

    public long getLifetimePoints() { return lifetimePoints; }
    public void setLifetimePoints(long lifetimePoints) { this.lifetimePoints = lifetimePoints; }

    public double getCashbackBalance() { return cashbackBalance; }
    public void setCashbackBalance(double cashbackBalance) { this.cashbackBalance = cashbackBalance; }

    public int getReferralCount() { return referralCount; }
    public void setReferralCount(int referralCount) { this.referralCount = referralCount; }

    public int getBirthdayRewardYear() { return birthdayRewardYear; }
    public void setBirthdayRewardYear(int birthdayRewardYear) { this.birthdayRewardYear = birthdayRewardYear; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
