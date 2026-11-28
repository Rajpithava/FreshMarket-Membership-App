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
public class Order {
    @DocumentId
    private String id;
    private String userId;
    private String invoiceNumber;
    private List<Map<String, Object>> items;
    private String fulfillmentType;
    private String deliverySlot;
    private String shippingAddress;
    private String couponCode;
    private double subtotal;
    private double membershipDiscount;
    private double couponDiscount;
    private double deliveryFee;
    private double gstAmount;
    private double totalAmount;
    private String paymentMethod;
    private String paymentStatus;
    private String status;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Order() {
        this.items = new ArrayList<>();
        this.fulfillmentType = "DELIVERY";
        this.paymentMethod = "COD";
        this.paymentStatus = "PENDING";
        this.status = "PLACED";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId != null ? userId : ""; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getInvoiceNumber() { return invoiceNumber != null ? invoiceNumber : ""; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }

    public List<Map<String, Object>> getItems() { return items != null ? items : new ArrayList<>(); }
    public void setItems(List<Map<String, Object>> items) { this.items = items; }

    public String getFulfillmentType() { return fulfillmentType != null ? fulfillmentType : "DELIVERY"; }
    public void setFulfillmentType(String fulfillmentType) { this.fulfillmentType = fulfillmentType; }

    public String getDeliverySlot() { return deliverySlot != null ? deliverySlot : ""; }
    public void setDeliverySlot(String deliverySlot) { this.deliverySlot = deliverySlot; }

    public String getShippingAddress() { return shippingAddress != null ? shippingAddress : ""; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public String getCouponCode() { return couponCode != null ? couponCode : ""; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; }

    public double getSubtotal() { return subtotal; }
    public void setSubtotal(double subtotal) { this.subtotal = subtotal; }

    public double getMembershipDiscount() { return membershipDiscount; }
    public void setMembershipDiscount(double membershipDiscount) { this.membershipDiscount = membershipDiscount; }

    public double getCouponDiscount() { return couponDiscount; }
    public void setCouponDiscount(double couponDiscount) { this.couponDiscount = couponDiscount; }

    public double getDeliveryFee() { return deliveryFee; }
    public void setDeliveryFee(double deliveryFee) { this.deliveryFee = deliveryFee; }

    public double getGstAmount() { return gstAmount; }
    public void setGstAmount(double gstAmount) { this.gstAmount = gstAmount; }

    public double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }

    public String getPaymentMethod() { return paymentMethod != null ? paymentMethod : "COD"; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentStatus() { return paymentStatus != null ? paymentStatus : "PENDING"; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getStatus() { return status != null ? status : "PLACED"; }
    public void setStatus(String status) { this.status = status; }

    public String getRazorpayOrderId() { return razorpayOrderId != null ? razorpayOrderId : ""; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }

    public String getRazorpayPaymentId() { return razorpayPaymentId != null ? razorpayPaymentId : ""; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
