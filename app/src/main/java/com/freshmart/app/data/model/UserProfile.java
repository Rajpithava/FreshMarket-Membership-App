package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Keep
@IgnoreExtraProperties
public class UserProfile {
    @DocumentId
    private String id;
    private String userId;
    private String fullName;
    private String email;
    private String phone;
    private String photoUrl;
    private String membershipTier;
    private String birthday;
    private String preferredLanguage;
    private boolean darkMode;
    private String referralCode;
    private String referredBy;
    private String fcmToken;
    private List<Map<String, Object>> addresses;
    private List<String> wishlistIds;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public UserProfile() {
        this.membershipTier = "BASIC";
        this.preferredLanguage = "en";
        this.addresses = new ArrayList<>();
        this.wishlistIds = new ArrayList<>();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getFullName() { return fullName != null ? fullName : ""; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email != null ? email : ""; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone != null ? phone : ""; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getPhotoUrl() { return photoUrl != null ? photoUrl : ""; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public String getMembershipTier() { return membershipTier != null ? membershipTier : "BASIC"; }
    public void setMembershipTier(String membershipTier) { this.membershipTier = membershipTier; }

    public String getBirthday() { return birthday != null ? birthday : ""; }
    public void setBirthday(String birthday) { this.birthday = birthday; }

    public String getPreferredLanguage() { return preferredLanguage != null ? preferredLanguage : "en"; }
    public void setPreferredLanguage(String preferredLanguage) { this.preferredLanguage = preferredLanguage; }

    public boolean isDarkMode() { return darkMode; }
    public void setDarkMode(boolean darkMode) { this.darkMode = darkMode; }

    public String getReferralCode() { return referralCode != null ? referralCode : ""; }
    public void setReferralCode(String referralCode) { this.referralCode = referralCode; }

    public String getReferredBy() { return referredBy != null ? referredBy : ""; }
    public void setReferredBy(String referredBy) { this.referredBy = referredBy; }

    public String getFcmToken() { return fcmToken != null ? fcmToken : ""; }
    public void setFcmToken(String fcmToken) { this.fcmToken = fcmToken; }

    public List<Map<String, Object>> getAddresses() {
        return addresses != null ? addresses : new ArrayList<>();
    }
    public void setAddresses(List<Map<String, Object>> addresses) { this.addresses = addresses; }

    public List<String> getWishlistIds() {
        return wishlistIds != null ? wishlistIds : new ArrayList<>();
    }
    public void setWishlistIds(List<String> wishlistIds) { this.wishlistIds = wishlistIds; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
