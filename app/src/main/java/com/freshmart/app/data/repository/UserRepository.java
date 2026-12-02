package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.UserProfile;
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
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Repository for Firestore `users/{uid}` collection.
 */
public class UserRepository {
    private static final String COLLECTION = "users";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public UserRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @NonNull
    private String requireUserId() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) {
            throw new IllegalStateException("User must be signed in with Google before accessing Firestore.");
        }
        return user.getUid();
    }

    public void ensureUserDocument(@NonNull FirebaseUser user, @NonNull DataCallback<Void> callback) {
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        DocumentReference ref = db.collection(COLLECTION).document(uid);
        ref.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                callback.onSuccess(null);
                return;
            }
            String displayName = user.getDisplayName() != null && !user.getDisplayName().isBlank()
                    ? user.getDisplayName() : "FreshMart Member";
            String refCode = "FM" + uid.substring(0, Math.min(6, uid.length())).toUpperCase(Locale.ROOT);
            Map<String, Object> payload = new HashMap<>();
            payload.put("userId", uid);
            payload.put("fullName", displayName);
            if (user.getEmail() != null) payload.put("email", user.getEmail());
            if (user.getPhotoUrl() != null) payload.put("photoUrl", user.getPhotoUrl().toString());
            payload.put("membershipTier", "BASIC");
            payload.put("preferredLanguage", "en");
            payload.put("darkMode", false);
            payload.put("referralCode", refCode);
            payload.put("addresses", new ArrayList<>());
            payload.put("wishlistIds", new ArrayList<>());
            payload.put("createdAt", FieldValue.serverTimestamp());
            payload.put("updatedAt", FieldValue.serverTimestamp());

            ref.set(payload)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, path);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to create profile."));
                    });
        }).addOnFailureListener(e -> {
            FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
            callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to load profile."));
        });
    }

    public void saveMembershipRegistration(
            @NonNull FirebaseUser user,
            @NonNull String membershipTier,
            @Nullable String customFullName,
            @Nullable String customPhone,
            @NonNull DataCallback<Void> callback
    ) {
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        String tier = membershipTier.trim().toUpperCase(Locale.ROOT);
        DocumentReference ref = db.collection(COLLECTION).document(uid);
        ref.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                Map<String, Object> updates = new HashMap<>();
                updates.put("membershipTier", tier);
                if (customFullName != null && !customFullName.isBlank()) updates.put("fullName", customFullName.trim());
                if (customPhone != null && !customPhone.isBlank()) updates.put("phone", customPhone.trim());
                updates.put("updatedAt", FieldValue.serverTimestamp());
                ref.update(updates)
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(e -> {
                            FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                            callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update membership tier."));
                        });
            } else {
                String displayName = (customFullName != null && !customFullName.isBlank())
                        ? customFullName.trim()
                        : (user.getDisplayName() != null && !user.getDisplayName().isBlank()
                            ? user.getDisplayName() : "FreshMart Member");
                String refCode = "FM" + uid.substring(0, Math.min(6, uid.length())).toUpperCase(Locale.ROOT);
                Map<String, Object> payload = new HashMap<>();
                payload.put("userId", uid);
                payload.put("fullName", displayName);
                if (user.getEmail() != null) payload.put("email", user.getEmail());
                if (customPhone != null && !customPhone.isBlank()) payload.put("phone", customPhone.trim());
                if (user.getPhotoUrl() != null) payload.put("photoUrl", user.getPhotoUrl().toString());
                payload.put("membershipTier", tier);
                payload.put("preferredLanguage", "en");
                payload.put("darkMode", false);
                payload.put("referralCode", refCode);
                payload.put("addresses", new ArrayList<>());
                payload.put("wishlistIds", new ArrayList<>());
                payload.put("createdAt", FieldValue.serverTimestamp());
                payload.put("updatedAt", FieldValue.serverTimestamp());
                ref.set(payload)
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(e -> {
                            FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, path);
                            callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to register user profile."));
                        });
            }
        }).addOnFailureListener(e -> {
            FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
            callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to access user profile."));
        });
    }

    @Nullable
    public ListenerRegistration observeCurrentUser(@NonNull DataCallback<UserProfile> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) {
            return null;
        }
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        return db.collection(COLLECTION).document(uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.GET, path);
                        }
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Could not observe profile."));
                        return;
                    }
                    if (snapshot != null && snapshot.exists()) {
                        UserProfile profile = snapshot.toObject(UserProfile.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        callback.onSuccess(profile);
                    } else {
                        callback.onSuccess(null);
                    }
                });
    }

    public void updateProfile(
            @NonNull String fullName,
            @NonNull String phone,
            @NonNull String birthday,
            @NonNull DataCallback<Void> callback
    ) {
        String uid;
        try {
            uid = requireUserId();
        } catch (IllegalStateException e) {
            callback.onError(e.getMessage());
            return;
        }
        String path = COLLECTION + "/" + uid;
        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", fullName.trim());
        updates.put("phone", phone.trim());
        updates.put("birthday", birthday.trim());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update profile."));
                });
    }

    public void saveAddresses(@NonNull List<Map<String, Object>> addresses, @NonNull DataCallback<Void> callback) {
        String uid;
        try {
            uid = requireUserId();
        } catch (IllegalStateException e) {
            callback.onError(e.getMessage());
            return;
        }
        String path = COLLECTION + "/" + uid;
        Map<String, Object> updates = new HashMap<>();
        updates.put("addresses", addresses);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to save address."));
                });
    }

    public void updateWishlist(@NonNull List<String> wishlistIds, @NonNull DataCallback<Void> callback) {
        String uid;
        try {
            uid = requireUserId();
        } catch (IllegalStateException e) {
            callback.onError(e.getMessage());
            return;
        }
        String path = COLLECTION + "/" + uid;
        Map<String, Object> updates = new HashMap<>();
        updates.put("wishlistIds", wishlistIds);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update wishlist."));
                });
    }

    public void updatePreferences(@NonNull String language, boolean darkMode, @NonNull DataCallback<Void> callback) {
        String uid;
        try {
            uid = requireUserId();
        } catch (IllegalStateException e) {
            callback.onError(e.getMessage());
            return;
        }
        String path = COLLECTION + "/" + uid;
        Map<String, Object> updates = new HashMap<>();
        updates.put("preferredLanguage", "gu".equals(language) ? "gu" : "en");
        updates.put("darkMode", darkMode);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to save preferences."));
                });
    }

    public void updateFcmToken(@NonNull String token, @NonNull Consumer<Boolean> onResult) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            onResult.accept(false);
            return;
        }
        String path = COLLECTION + "/" + user.getUid();
        Map<String, Object> updates = new HashMap<>();
        updates.put("fcmToken", token);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(user.getUid()).update(updates)
                .addOnSuccessListener(unused -> onResult.accept(true))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    onResult.accept(false);
                });
    }

    public void fetchAllUsersForAdmin(@NonNull DataCallback<List<UserProfile>> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Sign in required.");
            return;
        }
        db.collection(COLLECTION).get()
                .addOnSuccessListener(snapshots -> {
                    List<UserProfile> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        UserProfile u = doc.toObject(UserProfile.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        if (u != null) list.add(u);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to load customers."));
                });
    }

    public void fetchUserById(@NonNull String uid, @NonNull DataCallback<UserProfile> callback) {
        String path = COLLECTION + "/" + uid;
        db.collection(COLLECTION).document(uid).get()
                .addOnSuccessListener(doc -> callback.onSuccess(
                        doc.exists() ? doc.toObject(UserProfile.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) : null
                ))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to fetch member profile."));
                });
    }

    public void updateUserTierForHost(@NonNull String targetUid, @NonNull String membershipTier, @NonNull DataCallback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Host sign-in required.");
            return;
        }
        String path = COLLECTION + "/" + targetUid;
        Map<String, Object> updates = new HashMap<>();
        updates.put("membershipTier", membershipTier.trim().toUpperCase(Locale.ROOT));
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection(COLLECTION).document(targetUid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.UPDATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update user tier."));
                });
    }
}
