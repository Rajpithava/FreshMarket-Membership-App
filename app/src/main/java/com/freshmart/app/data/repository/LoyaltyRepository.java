package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.CurrencyUtils;
import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.LoyaltyAccount;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.Map;

/**
 * Repository for Firestore `loyalty/{uid}` storing reward points and cashback balance.
 */
public class LoyaltyRepository {
    private static final String COLLECTION = "loyalty";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public LoyaltyRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeMyLoyalty(@NonNull DataCallback<LoyaltyAccount> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return null;
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        return db.collection(COLLECTION).document(uid)
                .addSnapshotListener((doc, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.GET, path);
                        }
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load loyalty account."));
                        return;
                    }
                    if (doc != null && doc.exists()) {
                        callback.onSuccess(doc.toObject(LoyaltyAccount.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE));
                    } else {
                        callback.onSuccess(null);
                    }
                });
    }

    public void creditWelcomeOrOrderRewards(long addPoints, double addCashback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return;
        String uid = user.getUid();
        DocumentReference ref = db.collection(COLLECTION).document(uid);
        ref.get().addOnSuccessListener(doc -> {
            long currentPts = 0;
            long lifetimePts = 0;
            double currentCb = 0.0;
            int referrals = 0;
            int bdayYear = 0;
            if (doc.exists()) {
                LoyaltyAccount existing = doc.toObject(LoyaltyAccount.class);
                if (existing != null) {
                    currentPts = existing.getPoints();
                    lifetimePts = existing.getLifetimePoints();
                    currentCb = existing.getCashbackBalance();
                    referrals = existing.getReferralCount();
                    bdayYear = existing.getBirthdayRewardYear();
                }
            }
            Map<String, Object> payload = new HashMap<>();
            payload.put("userId", uid);
            payload.put("points", currentPts + Math.max(0, addPoints));
            payload.put("lifetimePoints", lifetimePts + Math.max(0, addPoints));
            payload.put("cashbackBalance", CurrencyUtils.round2(currentCb + Math.max(0.0, addCashback)));
            payload.put("referralCount", referrals);
            payload.put("birthdayRewardYear", bdayYear);
            payload.put("updatedAt", FieldValue.serverTimestamp());
            String path = COLLECTION + "/" + uid;
            ref.set(payload).addOnFailureListener(e ->
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path));
        }).addOnFailureListener(e ->
                FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, COLLECTION + "/" + uid));
    }
}
