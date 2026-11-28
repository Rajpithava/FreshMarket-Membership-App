package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.Review;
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
 * Repository for Firestore `reviews` collection (product reviews and store testimonials).
 */
public class ReviewRepository {
    private static final String COLLECTION = "reviews";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public ReviewRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeReviewsForProduct(@NonNull String productId, @NonNull DataCallback<List<Review>> callback) {
        if (auth.getCurrentUser() == null) return null;
        return db.collection(COLLECTION)
                .whereEqualTo("productId", productId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load reviews."));
                        return;
                    }
                    List<Review> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Review r = doc.toObject(Review.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (r != null) list.add(r);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    @Nullable
    public ListenerRegistration observeTestimonials(@NonNull DataCallback<List<Review>> callback) {
        if (auth.getCurrentUser() == null) return null;
        return db.collection(COLLECTION)
                .whereEqualTo("testimonial", true)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load testimonials."));
                        return;
                    }
                    List<Review> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Review r = doc.toObject(Review.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (r != null) list.add(r);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void submitReview(
            @NonNull String productId,
            double rating,
            @NonNull String comment,
            @NonNull DataCallback<Void> callback
    ) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError("Sign in required.");
            return;
        }
        String authorName = user.getDisplayName() != null && !user.getDisplayName().isBlank()
                ? user.getDisplayName() : "FreshMart Shopper";
        DocumentReference ref = db.collection(COLLECTION).document();
        Map<String, Object> payload = new HashMap<>();
        payload.put("productId", productId);
        payload.put("userId", user.getUid());
        payload.put("authorName", authorName);
        payload.put("rating", Math.max(1.0, Math.min(5.0, rating)));
        payload.put("comment", comment.trim());
        payload.put("testimonial", false);
        payload.put("createdAt", FieldValue.serverTimestamp());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        ref.set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, ref.getPath());
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to submit review."));
                });
    }
}
