package com.freshmart.app.data.repository;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.Product;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Repository for Firestore `products` collection and Firebase Storage product photo uploads.
 */
public class ProductRepository {
    private static final String COLLECTION = "products";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final FirebaseStorage storage;

    public ProductRepository(
            @NonNull FirebaseFirestore db,
            @NonNull FirebaseAuth auth,
            @NonNull FirebaseStorage storage
    ) {
        this.db = db;
        this.auth = auth;
        this.storage = storage;
    }

    @Nullable
    public ListenerRegistration observeProducts(@NonNull DataCallback<List<Product>> callback) {
        if (auth.getCurrentUser() == null) return null;
        return db.collection(COLLECTION)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load products."));
                        return;
                    }
                    List<Product> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Product p = doc.toObject(Product.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (p != null) list.add(p);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void getProductById(@NonNull String productId, @NonNull DataCallback<Product> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Sign in required.");
            return;
        }
        String path = COLLECTION + "/" + productId;
        db.collection(COLLECTION).document(productId).get()
                .addOnSuccessListener(doc -> callback.onSuccess(
                        doc.exists() ? doc.toObject(Product.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) : null
                ))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to load product."));
                });
    }

    public void uploadProductImage(@NonNull Uri imageUri, @NonNull DataCallback<String> callback) {
        String fileName = "products/" + UUID.randomUUID() + ".jpg";
        StorageReference ref = storage.getReference().child(fileName);
        ref.putFile(imageUri)
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        throw task.getException();
                    }
                    return ref.getDownloadUrl();
                })
                .addOnSuccessListener(uri -> callback.onSuccess(uri.toString()))
                .addOnFailureListener(e -> callback.onError(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Image upload failed (enable Firebase Storage in Console)."
                ));
    }

    public void saveProduct(@Nullable String existingId, @NonNull Product product, @NonNull DataCallback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Sign in required.");
            return;
        }
        DocumentReference ref = (existingId != null && !existingId.isBlank())
                ? db.collection(COLLECTION).document(existingId)
                : db.collection(COLLECTION).document();
        String path = ref.getPath();

        Map<String, Object> payload = new HashMap<>();
        payload.put("name", product.getName().trim());
        payload.put("nameGu", product.getNameGu().trim());
        payload.put("categoryId", product.getCategoryId());
        payload.put("categoryName", product.getCategoryName());
        payload.put("unit", product.getUnit());
        payload.put("description", product.getDescription());
        payload.put("price", product.getPrice());
        payload.put("mrp", Math.max(product.getMrp(), product.getPrice()));
        payload.put("stock", Math.max(0, product.getStock()));
        payload.put("popularity", Math.max(0, product.getPopularity()));
        payload.put("ratingAvg", product.getRatingAvg());
        payload.put("ratingCount", product.getRatingCount());
        if (!product.getImageUrl().isBlank()) payload.put("imageUrl", product.getImageUrl());
        payload.put("featured", product.isFeatured());
        payload.put("bestSeller", product.isBestSeller());
        payload.put("onOffer", product.isOnOffer());
        if (!product.getOfferBadge().isBlank()) payload.put("offerBadge", product.getOfferBadge());
        payload.put("active", product.isActive());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        if (existingId == null || existingId.isBlank()) {
            payload.put("createdAt", FieldValue.serverTimestamp());
            ref.set(payload)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, path);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to create product."));
                    });
        } else {
            ref.update(payload)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update product."));
                    });
        }
    }

    public void updateStock(@NonNull String productId, int newStock, @NonNull DataCallback<Void> callback) {
        String path = COLLECTION + "/" + productId;
        Map<String, Object> updates = new HashMap<>();
        updates.put("stock", Math.max(0, newStock));
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(productId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update stock."));
                });
    }

    public void deleteProduct(@NonNull String productId, @NonNull DataCallback<Void> callback) {
        String path = COLLECTION + "/" + productId;
        db.collection(COLLECTION).document(productId).delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.DELETE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to delete product."));
                });
    }
}
