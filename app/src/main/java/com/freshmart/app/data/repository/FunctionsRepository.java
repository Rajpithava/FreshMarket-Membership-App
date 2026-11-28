package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;

import com.google.firebase.functions.FirebaseFunctions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calls server-authoritative Cloud Functions deployed in region `asia-south1`.
 * Never trusts client-side prices, payment statuses, or loyalty balances.
 */
public class FunctionsRepository {
    private final FirebaseFunctions functions;

    public FunctionsRepository(@NonNull FirebaseFunctions functions) {
        this.functions = functions;
    }

    @SuppressWarnings("unchecked")
    private void callFunction(
            @NonNull String name,
            @NonNull Map<String, Object> data,
            @NonNull DataCallback<Map<String, Object>> callback
    ) {
        functions.getHttpsCallable(name)
                .call(data)
                .addOnSuccessListener(result -> {
                    Object raw = result.getData();
                    if (raw instanceof Map<?, ?> map) {
                        callback.onSuccess((Map<String, Object>) map);
                    } else {
                        callback.onSuccess(new HashMap<>());
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        e.getLocalizedMessage() != null
                                ? e.getLocalizedMessage()
                                : "Cloud Function '" + name + "' failed. Deploy functions/ to asia-south1."
                ));
    }

    public void createMembershipOrder(
            @NonNull String planCode,
            int durationMonths,
            int extraFamilyCount,
            boolean priorityDelivery,
            boolean birthdayBonus,
            boolean extraCashback,
            @NonNull DataCallback<Map<String, Object>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("planCode", planCode);
        data.put("durationMonths", durationMonths);
        data.put("extraFamilyCount", extraFamilyCount);
        data.put("priorityDelivery", priorityDelivery);
        data.put("birthdayBonus", birthdayBonus);
        data.put("extraCashback", extraCashback);
        callFunction("createMembershipOrder", data, callback);
    }

    public void verifyMembershipPayment(
            @NonNull String razorpayOrderId,
            @NonNull String razorpayPaymentId,
            @NonNull String razorpaySignature,
            @NonNull DataCallback<Map<String, Object>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("razorpayOrderId", razorpayOrderId);
        data.put("razorpayPaymentId", razorpayPaymentId);
        data.put("razorpaySignature", razorpaySignature);
        callFunction("verifyMembershipPayment", data, callback);
    }

    public void createShopOrder(
            @NonNull List<Map<String, Object>> items,
            @NonNull String fulfillmentType,
            @NonNull String deliverySlot,
            @NonNull String shippingAddress,
            @NonNull String couponCode,
            @NonNull DataCallback<Map<String, Object>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("items", items);
        data.put("fulfillmentType", fulfillmentType);
        data.put("deliverySlot", deliverySlot);
        data.put("shippingAddress", shippingAddress);
        data.put("couponCode", couponCode);
        callFunction("createShopOrder", data, callback);
    }

    public void verifyShopPayment(
            @NonNull String razorpayOrderId,
            @NonNull String razorpayPaymentId,
            @NonNull String razorpaySignature,
            @NonNull DataCallback<Map<String, Object>> callback
    ) {
        Map<String, Object> data = new HashMap<>();
        data.put("razorpayOrderId", razorpayOrderId);
        data.put("razorpayPaymentId", razorpayPaymentId);
        data.put("razorpaySignature", razorpaySignature);
        callFunction("verifyShopPayment", data, callback);
    }

    public void applyReferral(@NonNull String referralCode, @NonNull DataCallback<Map<String, Object>> callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("referralCode", referralCode.trim().toUpperCase());
        callFunction("applyReferral", data, callback);
    }

    public void redeemLoyaltyPoints(long pointsToRedeem, @NonNull DataCallback<Map<String, Object>> callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("points", pointsToRedeem);
        callFunction("awardLoyaltyPoints", data, callback);
    }
}
