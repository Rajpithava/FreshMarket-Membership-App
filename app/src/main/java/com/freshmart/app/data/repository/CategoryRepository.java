package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.Category;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

/**
 * Repository for Firestore `categories` collection.
 */
public class CategoryRepository {
    private static final String COLLECTION = "categories";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public CategoryRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeCategories(@NonNull DataCallback<List<Category>> callback) {
        if (auth.getCurrentUser() == null) return null;
        return db.collection(COLLECTION)
                .orderBy("displayOrder", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load categories."));
                        return;
                    }
                    List<Category> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Category c = doc.toObject(Category.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (c != null && c.isActive()) list.add(c);
                        }
                    }
                    callback.onSuccess(list);
                });
    }
}
