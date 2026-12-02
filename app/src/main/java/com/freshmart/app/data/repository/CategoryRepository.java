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

    public void saveCategoryForAdmin(
            @Nullable String existingId,
            @NonNull Category category,
            @NonNull DataCallback<Void> callback
    ) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Host sign-in required.");
            return;
        }
        String docId = (existingId != null && !existingId.isBlank())
                ? existingId.trim()
                : "cat_" + System.currentTimeMillis();
        String path = COLLECTION + "/" + docId;

        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("name", category.getName().trim());
        payload.put("nameGu", category.getNameGu().isBlank() ? category.getName().trim() : category.getNameGu().trim());
        if (!category.getDescription().isBlank()) payload.put("description", category.getDescription().trim());
        if (!category.getImageUrl().isBlank()) payload.put("imageUrl", category.getImageUrl().trim());
        payload.put("iconKey", category.getIconKey().isBlank() ? "store" : category.getIconKey().trim());
        payload.put("displayOrder", Math.max(0, category.getDisplayOrder()));
        payload.put("active", category.isActive());
        payload.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        if (existingId == null || existingId.isBlank()) {
            payload.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        }

        db.collection(COLLECTION).document(docId).set(payload, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to save category."));
                });
    }

    public void deleteCategoryForAdmin(@NonNull String categoryId, @NonNull DataCallback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Host sign-in required.");
            return;
        }
        String path = COLLECTION + "/" + categoryId;
        db.collection(COLLECTION).document(categoryId).delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.DELETE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to delete category."));
                });
    }
}
