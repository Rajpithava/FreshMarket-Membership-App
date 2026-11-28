package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class PaymentRecord {
    @DocumentId
    private String id;
    private String userId;
    private String purpose;
    private String referenceId;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private double amount;
    private String currency;
    private String status;
    @ServerTimestamp
    private Timestamp createdAt;

    public PaymentRecord() {
        this.currency = "INR";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId != null ? userId : ""; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getPurpose() { return purpose != null ? purpose : ""; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getReferenceId() { return referenceId != null ? referenceId : ""; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }

    public String getRazorpayOrderId() { return razorpayOrderId != null ? razorpayOrderId : ""; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }

    public String getRazorpayPaymentId() { return razorpayPaymentId != null ? razorpayPaymentId : ""; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getCurrency() { return currency != null ? currency : "INR"; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getStatus() { return status != null ? status : ""; }
    public void setStatus(String status) { this.status = status; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
