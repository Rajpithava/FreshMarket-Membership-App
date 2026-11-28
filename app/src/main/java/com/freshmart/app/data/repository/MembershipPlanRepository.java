package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.MembershipPlan;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

/**
 * Repository for Firestore `membershipPlans` collection.
 */
public class MembershipPlanRepository {
    private static final String COLLECTION = "membershipPlans";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public MembershipPlanRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observePlans(@NonNull DataCallback<List<MembershipPlan>> callback) {
        if (auth.getCurrentUser() == null) return null;
        return db.collection(COLLECTION)
                .orderBy("displayOrder", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.LIST, COLLECTION);
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load membership plans."));
                        return;
                    }
                    List<MembershipPlan> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            MembershipPlan plan = doc.toObject(MembershipPlan.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                            if (plan != null && plan.isActive()) list.add(plan);
                        }
                    }
                    callback.onSuccess(list);
                });
    }
}
