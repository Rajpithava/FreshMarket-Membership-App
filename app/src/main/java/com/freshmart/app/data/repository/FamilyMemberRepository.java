package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.FamilyMember;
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
 * Repository for Firestore `familyMembers` collection (owner-scoped query aligned with rules).
 */
public class FamilyMemberRepository {
    private static final String COLLECTION = "familyMembers";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public FamilyMemberRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeFamilyMembers(@NonNull DataCallback<List<FamilyMember>> callback) {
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
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load family members."));
                        return;
                    }
                    List<FamilyMember> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            FamilyMember fm = doc.toObject(FamilyMember.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (fm != null) list.add(fm);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void addFamilyMember(
            @NonNull String fullName,
            @NonNull String relation,
            @NonNull String phone,
            @NonNull String email,
            boolean isExtraSlot,
            @NonNull DataCallback<Void> callback
    ) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError("Sign in required.");
            return;
        }
        DocumentReference ref = db.collection(COLLECTION).document();
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getUid());
        payload.put("fullName", fullName.trim());
        payload.put("relation", relation.trim());
        if (!phone.isBlank()) payload.put("phone", phone.trim());
        if (!email.isBlank()) payload.put("email", email.trim());
        payload.put("slotType", isExtraSlot ? "EXTRA_PAID" : "INCLUDED");
        payload.put("createdAt", FieldValue.serverTimestamp());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        ref.set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.CREATE, ref.getPath());
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Could not add family member."));
                });
    }

    public void removeFamilyMember(@NonNull String memberId, @NonNull DataCallback<Void> callback) {
        String path = COLLECTION + "/" + memberId;
        db.collection(COLLECTION).document(memberId).delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.DELETE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Could not remove family member."));
                });
    }
}
