package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class PendingOrder {
    @DocumentId
    private String id;
    private String userId;
    private String purpose;
    private String razorpayOrderId;
    private long amountPaise;
    private String status;
    @ServerTimestamp
    private Timestamp createdAt;

    public PendingOrder() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId != null ? userId : ""; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getPurpose() { return purpose != null ? purpose : ""; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getRazorpayOrderId() { return razorpayOrderId != null ? razorpayOrderId : ""; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }

    public long getAmountPaise() { return amountPaise; }
    public void setAmountPaise(long amountPaise) { this.amountPaise = amountPaise; }

    public String getStatus() { return status != null ? status : ""; }
    public void setStatus(String status) { this.status = status; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
