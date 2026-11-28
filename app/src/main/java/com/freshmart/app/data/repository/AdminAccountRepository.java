package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.AdminAccount;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Read-only client repository for server-managed `adminAccounts/{uid}`.
 */
public class AdminAccountRepository {
    private static final String COLLECTION = "adminAccounts";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public AdminAccountRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    public void isRegisteredAdmin(@NonNull String uid, @NonNull DataCallback<Boolean> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onSuccess(false);
            return;
        }
        String path = COLLECTION + "/" + uid;
        db.collection(COLLECTION).document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onSuccess(false);
                        return;
                    }
                    AdminAccount acct = doc.toObject(AdminAccount.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                    callback.onSuccess(acct != null && acct.isActive());
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
                    callback.onSuccess(false);
                });
    }
}
