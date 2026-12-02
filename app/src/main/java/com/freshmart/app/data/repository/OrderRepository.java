package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.Order;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for Firestore `orders` collection.
 * Online Razorpay orders are created/verified via Cloud Functions; COD orders are validated by Firestore rules.
 */
public class OrderRepository {
    private static final String COLLECTION = "orders";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public OrderRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeMyOrders(@NonNull DataCallback<List<Order>> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return null;
        String uid = user.getUid();
        return db.collection(COLLECTION)
                .whereEqualTo("userId", uid)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        }
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load orders."));
                        return;
                    }
                    List<Order> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Order o = doc.toObject(Order.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (o != null) list.add(o);
                        }
                    }
                    list.sort((a, b) -> {
                        long ta = a.getCreatedAt() != null ? a.getCreatedAt().getSeconds() : 0L;
                        long tb = b.getCreatedAt() != null ? b.getCreatedAt().getSeconds() : 0L;
                        return Long.compare(tb, ta);
                    });
                    callback.onSuccess(list);
                });
    }

    @Nullable
    public ListenerRegistration observeOrderById(@NonNull String orderId, @NonNull DataCallback<Order> callback) {
        if (auth.getCurrentUser() == null) return null;
        String path = COLLECTION + "/" + orderId;
        return db.collection(COLLECTION).document(orderId)
                .addSnapshotListener((doc, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.GET, path);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to observe order."));
                        return;
                    }
                    if (doc != null && doc.exists()) {
                        callback.onSuccess(doc.toObject(Order.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE));
                    } else {
                        callback.onSuccess(null);
                    }
                });
    }

    public void placeCodOrder(@NonNull Order order, @NonNull DataCallback<String> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError("Sign in required.");
            return;
        }
        DocumentReference ref = db.collection(COLLECTION).document();
        String invoiceNo = "FM-" + (System.currentTimeMillis() % 1000000L);
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getUid());
        payload.put("invoiceNumber", invoiceNo);
        payload.put("items", order.getItems());
        payload.put("fulfillmentType", order.getFulfillmentType());
        if (!order.getDeliverySlot().isBlank()) payload.put("deliverySlot", order.getDeliverySlot());
        if (!order.getShippingAddress().isBlank()) payload.put("shippingAddress", order.getShippingAddress());
        if (!order.getCouponCode().isBlank()) payload.put("couponCode", order.getCouponCode());
        payload.put("subtotal", order.getSubtotal());
        payload.put("membershipDiscount", order.getMembershipDiscount());
        payload.put("couponDiscount", order.getCouponDiscount());
        payload.put("deliveryFee", order.getDeliveryFee());
        payload.put("gstAmount", order.getGstAmount());
        payload.put("totalAmount", order.getTotalAmount());
        payload.put("paymentMethod", "COD");
        payload.put("paymentStatus", "PENDING");
        payload.put("status", "PLACED");
        payload.put("createdAt", FieldValue.serverTimestamp());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        ref.set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(ref.getId()))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, ref.getPath());
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to place COD order."));
                });
    }

    public void cancelOrder(@NonNull String orderId, @NonNull DataCallback<Void> callback) {
        String path = COLLECTION + "/" + orderId;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "CANCELLED");
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(orderId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Could not cancel order."));
                });
    }

    public void fetchAllOrdersForAdmin(@NonNull DataCallback<List<Order>> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Sign in required.");
            return;
        }
        db.collection(COLLECTION).get()
                .addOnSuccessListener(snapshots -> {
                    List<Order> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        Order o = doc.toObject(Order.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        if (o != null) list.add(o);
                    }
                    list.sort((a, b) -> {
                        long ta = a.getCreatedAt() != null ? a.getCreatedAt().getSeconds() : 0L;
                        long tb = b.getCreatedAt() != null ? b.getCreatedAt().getSeconds() : 0L;
                        return Long.compare(tb, ta);
                    });
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to load admin orders."));
                });
    }

    public void updateOrderStatusForAdmin(@NonNull String orderId, @NonNull String newStatus, @NonNull DataCallback<Void> callback) {
        updateOrderForAdmin(orderId, newStatus, null, callback);
    }

    public void updateOrderForAdmin(
            @NonNull String orderId,
            @NonNull String newStatus,
            @Nullable String newPaymentStatus,
            @NonNull DataCallback<Void> callback
    ) {
        String path = COLLECTION + "/" + orderId;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", newStatus);
        if (newPaymentStatus != null && !newPaymentStatus.isBlank()) {
            updates.put("paymentStatus", newPaymentStatus);
        }
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(orderId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update order."));
                });
    }
}
