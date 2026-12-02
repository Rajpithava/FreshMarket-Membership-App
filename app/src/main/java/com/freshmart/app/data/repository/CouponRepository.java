package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.Coupon;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Repository for Firestore `coupons` collection.
 */
public class CouponRepository {
    private static final String COLLECTION = "coupons";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public CouponRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeCoupons(@NonNull DataCallback<List<Coupon>> callback) {
        if (auth.getCurrentUser() == null) return null;
        return db.collection(COLLECTION)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load coupons."));
                        return;
                    }
                    List<Coupon> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Coupon c = doc.toObject(Coupon.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (c != null) list.add(c);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void getCouponByCode(@NonNull String code, @NonNull DataCallback<Coupon> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Sign in required.");
            return;
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        String path = COLLECTION + "/" + normalized;
        db.collection(COLLECTION).document(normalized).get()
                .addOnSuccessListener(doc -> callback.onSuccess(
                        doc.exists() ? doc.toObject(Coupon.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) : null
                ))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to validate coupon."));
                });
    }

    public void saveCouponForAdmin(@NonNull Coupon coupon, @NonNull DataCallback<Void> callback) {
        String code = coupon.getCode().trim().toUpperCase(Locale.ROOT);
        String path = COLLECTION + "/" + code;
        Map<String, Object> payload = new HashMap<>();
        payload.put("code", code);
        payload.put("title", coupon.getTitle());
        payload.put("description", coupon.getDescription());
        payload.put("discountType", coupon.getDiscountType());
        payload.put("discountValue", coupon.getDiscountValue());
        payload.put("maxDiscount", coupon.getMaxDiscount());
        payload.put("minOrderAmount", coupon.getMinOrderAmount());
        if (!coupon.getEligibleCategoryId().isBlank()) payload.put("eligibleCategoryId", coupon.getEligibleCategoryId());
        if (!coupon.getEligibleTiers().isEmpty()) payload.put("eligibleTiers", coupon.getEligibleTiers());
        payload.put("active", coupon.isActive());
        payload.put("createdAt", FieldValue.serverTimestamp());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        db.collection(COLLECTION).document(code).set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to save coupon."));
                });
    }

    public void deleteCouponForAdmin(@NonNull String code, @NonNull DataCallback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Host sign-in required.");
            return;
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        String path = COLLECTION + "/" + normalized;
        db.collection(COLLECTION).document(normalized).delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.DELETE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to delete coupon."));
                });
    }
}
