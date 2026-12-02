package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.core.FirestoreErrorHandler;
import com.freshmart.app.data.model.Subscription;
import com.freshmart.app.domain.MembershipPricingCalculator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Repository for Firestore `subscriptions/{uid}` supporting all 5 membership tiers
 * (Basic, Bronze, Silver, Gold, Platinum).
 */
public class SubscriptionRepository {
    private static final String COLLECTION = "subscriptions";
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public SubscriptionRepository(@NonNull FirebaseFirestore db, @NonNull FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Nullable
    public ListenerRegistration observeMySubscription(@NonNull DataCallback<Subscription> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) return null;
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        return db.collection(COLLECTION).document(uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, FirestoreErrorHandler.OperationType.GET, path);
                        }
                        callback.onError(FirestoreErrorHandler.friendlyMessage(error, "Failed to load subscription."));
                        return;
                    }
                    if (snapshot != null && snapshot.exists()) {
                        callback.onSuccess(snapshot.toObject(Subscription.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE));
                    } else {
                        callback.onSuccess(null);
                    }
                });
    }

    public void getSubscriptionByUid(@NonNull String uid, @NonNull DataCallback<Subscription> callback) {
        String path = COLLECTION + "/" + uid;
        db.collection(COLLECTION).document(uid).get()
                .addOnSuccessListener(doc -> callback.onSuccess(
                        doc.exists() ? doc.toObject(Subscription.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) : null
                ))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.GET, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Could not verify subscription."));
                });
    }

    /**
     * Activates and saves the selected membership tier into Firestore `subscriptions/{uid}`.
     */
    public void saveSubscriptionTier(
            @NonNull MembershipPricingCalculator.Breakdown breakdown,
            @NonNull DataCallback<String> callback
    ) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().isBlank()) {
            callback.onError("Sign in required.");
            return;
        }
        String uid = user.getUid();
        String path = COLLECTION + "/" + uid;
        String shortUid = uid.substring(0, Math.min(6, uid.length())).toUpperCase(Locale.ROOT);
        String tierTag = breakdown.planCode.substring(0, Math.min(3, breakdown.planCode.length()));
        String membershipId = "FM-" + shortUid + "-" + tierTag;

        Calendar cal = Calendar.getInstance();
        Timestamp startTs = new Timestamp(cal.getTime());
        cal.add(Calendar.MONTH, Math.max(1, breakdown.durationMonths));
        Timestamp expiryTs = "BASIC".equals(breakdown.planCode) ? null : new Timestamp(cal.getTime());

        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", uid);
        payload.put("membershipId", membershipId);
        payload.put("planCode", breakdown.planCode);
        payload.put("planName", breakdown.planName);
        payload.put("durationMonths", breakdown.durationMonths);
        payload.put("extraFamilyCount", breakdown.extraFamilyMembers);
        payload.put("priorityDelivery", breakdown.priorityDelivery);
        payload.put("birthdayBonus", breakdown.birthdayBonus);
        payload.put("extraCashback", breakdown.extraCashback);
        payload.put("discountPercent", breakdown.storeDiscountPercent);
        payload.put("cashbackPercent", breakdown.cashbackPercent);
        payload.put("freeDelivery", breakdown.freeDelivery);
        payload.put("totalPaid", breakdown.finalPayable);
        payload.put("status", "ACTIVE");
        payload.put("qrPayload", "FRESHMART|" + uid + "|" + membershipId + "|" + breakdown.planCode);
        payload.put("startDate", startTs);
        payload.put("expiryDate", expiryTs);
        payload.put("updatedAt", FieldValue.serverTimestamp());

        db.collection(COLLECTION).document(uid).set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(membershipId))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to save membership."));
                });
    }

    /**
     * Host-only operation to assign or change any customer's membership tier in Firestore.
     */
    public void saveSubscriptionForUserByHost(
            @NonNull String targetUid,
            @NonNull MembershipPricingCalculator.Breakdown breakdown,
            @NonNull DataCallback<String> callback
    ) {
        if (auth.getCurrentUser() == null) {
            callback.onError("Host sign-in required.");
            return;
        }
        String path = COLLECTION + "/" + targetUid;
        String shortUid = targetUid.substring(0, Math.min(6, targetUid.length())).toUpperCase(Locale.ROOT);
        String tierTag = breakdown.planCode.substring(0, Math.min(3, breakdown.planCode.length()));
        String membershipId = "FM-" + shortUid + "-" + tierTag;

        Calendar cal = Calendar.getInstance();
        Timestamp startTs = new Timestamp(cal.getTime());
        cal.add(Calendar.MONTH, Math.max(1, breakdown.durationMonths));
        Timestamp expiryTs = "BASIC".equals(breakdown.planCode) ? null : new Timestamp(cal.getTime());

        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", targetUid);
        payload.put("membershipId", membershipId);
        payload.put("planCode", breakdown.planCode);
        payload.put("planName", breakdown.planName);
        payload.put("durationMonths", breakdown.durationMonths);
        payload.put("extraFamilyCount", breakdown.extraFamilyMembers);
        payload.put("priorityDelivery", breakdown.priorityDelivery);
        payload.put("birthdayBonus", breakdown.birthdayBonus);
        payload.put("extraCashback", breakdown.extraCashback);
        payload.put("discountPercent", breakdown.storeDiscountPercent);
        payload.put("cashbackPercent", breakdown.cashbackPercent);
        payload.put("freeDelivery", breakdown.freeDelivery);
        payload.put("totalPaid", breakdown.finalPayable);
        payload.put("status", "ACTIVE");
        payload.put("qrPayload", "FRESHMART|" + targetUid + "|" + membershipId + "|" + breakdown.planCode);
        payload.put("startDate", startTs);
        payload.put("expiryDate", expiryTs);
        payload.put("updatedAt", FieldValue.serverTimestamp());

        db.collection(COLLECTION).document(targetUid).set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(membershipId))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, FirestoreErrorHandler.OperationType.WRITE, path);
                    callback.onError(FirestoreErrorHandler.friendlyMessage(e, "Failed to update customer membership."));
                });
    }
}
