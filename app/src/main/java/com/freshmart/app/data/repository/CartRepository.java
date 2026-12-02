package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists and synchronizes the user's shopping cart in Cloud Firestore (`carts/{uid}`).
 */
public class CartRepository {
    private static final String COLLECTION = "carts";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public CartRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeMyCart(@NonNull DataCallback<Map<String, Object>> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return null;
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        return db.collection(COLLECTION).document(uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.GET, path);
                        }
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to sync cart."));
                        return;
                    }
                    if (snapshot != null && snapshot.exists()) {
                        callback.onSuccess(snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE));
                    } else {
                        callback.onSuccess(null);
                    }
                });
    }

    public void saveCart(
            @NonNull List<Map<String, Object>> items,
            @NonNull String couponCode,
            @NonNull String fulfillmentType,
            double subtotal,
            double membershipDiscount,
            double couponDiscount,
            double deliveryFee,
            double gstAmount,
            double grandTotal,
            int itemCount
    ) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return;
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;

        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", uid);
        payload.put("items", items);
        if (!couponCode.isBlank()) payload.put("couponCode", couponCode);
        payload.put("fulfillmentType", "PICKUP".equalsIgnoreCase(fulfillmentType) ? "PICKUP" : "DELIVERY");
        payload.put("subtotal", subtotal);
        payload.put("membershipDiscount", membershipDiscount);
        payload.put("couponDiscount", couponDiscount);
        payload.put("deliveryFee", deliveryFee);
        payload.put("gstAmount", gstAmount);
        payload.put("grandTotal", grandTotal);
        payload.put("itemCount", itemCount);
        payload.put("updatedAt", FieldValue.serverTimestamp());

        db.collection(COLLECTION).document(uid).set(payload)
                .addOnFailureListener(e ->
                        FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path));
    }

    public void clearCartDocument() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return;
        String uid = user.getUid();
        Map<String, Object> empty = new HashMap<>();
        empty.put("userId", uid);
        empty.put("items", List.of());
        empty.put("fulfillmentType", "DELIVERY");
        empty.put("subtotal", 0.0);
        empty.put("membershipDiscount", 0.0);
        empty.put("couponDiscount", 0.0);
        empty.put("deliveryFee", 0.0);
        empty.put("gstAmount", 0.0);
        empty.put("grandTotal", 0.0);
        empty.put("itemCount", 0);
        empty.put("updatedAt", FieldValue.serverTimestamp());
        String path = COLLECTION + "/" + uid;
        db.collection(COLLECTION).document(uid).set(empty)
                .addOnFailureListener(e ->
                        FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path));
    }
}
