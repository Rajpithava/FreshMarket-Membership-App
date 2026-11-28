package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.PaymentRecord;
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
 * Repository for Firestore `payments` records.
 */
public class PaymentRepository {
    private static final String COLLECTION = "payments";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public PaymentRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeMyPayments(@NonNull DataCallback<List<PaymentRecord>> callback) {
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
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load payments."));
                        return;
                    }
                    List<PaymentRecord> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            PaymentRecord pr = doc.toObject(PaymentRecord.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (pr != null) list.add(pr);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void recordPaymentReceipt(
            @NonNull String purpose,
            @NonNull String referenceId,
            double amount,
            @NonNull String status
    ) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return;
        DocumentReference ref = db.collection(COLLECTION).document();
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getUid());
        payload.put("purpose", "MEMBERSHIP".equals(purpose) ? "MEMBERSHIP" : "SHOP_ORDER");
        payload.put("referenceId", referenceId);
        payload.put("amount", Math.max(0.0, amount));
        payload.put("currency", "INR");
        payload.put("status", "RECORDED".equals(status) ? "RECORDED" : "PENDING");
        payload.put("createdAt", FieldValue.serverTimestamp());
        ref.set(payload).addOnFailureListener(e ->
                FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, ref.getPath()));
    }

    public void fetchAllPaymentsForAdmin(@NonNull DataCallback<List<PaymentRecord>> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Sign in required.");
            return;
        }
        db.collection(COLLECTION).get()
                .addOnSuccessListener(snapshots -> {
                    List<PaymentRecord> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        PaymentRecord pr = doc.toObject(PaymentRecord.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        if (pr != null) list.add(pr);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to load transactions."));
                });
    }
}
