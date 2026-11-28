package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.PendingOrder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

/**
 * Read-only client repository for server-created `pendingOrders`.
 */
public class PendingOrderRepository {
    private static final String COLLECTION = "pendingOrders";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public PendingOrderRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    public void fetchMyPendingOrders(@NonNull DataCallback<List<PendingOrder>> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError("Sign in required.");
            return;
        }
        db.collection(COLLECTION).whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshots -> {
                    List<PendingOrder> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        PendingOrder po = doc.toObject(PendingOrder.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        if (po != null) list.add(po);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to load pending orders."));
                });
    }
}
