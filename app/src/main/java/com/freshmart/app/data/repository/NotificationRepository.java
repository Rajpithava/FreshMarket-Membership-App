package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.AppNotification;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for Firestore `notifications` collection.
 */
public class NotificationRepository {
    private static final String COLLECTION = "notifications";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public NotificationRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeMyNotifications(@NonNull DataCallback<List<AppNotification>> callback) {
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
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load notifications."));
                        return;
                    }
                    List<AppNotification> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            AppNotification n = doc.toObject(AppNotification.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (n != null) list.add(n);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void markAsRead(@NonNull String notificationId, @NonNull DataCallback<Void> callback) {
        String path = COLLECTION + "/" + notificationId;
        Map<String, Object> updates = new HashMap<>();
        updates.put("read", true);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(notificationId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to mark read."));
                });
    }
}
