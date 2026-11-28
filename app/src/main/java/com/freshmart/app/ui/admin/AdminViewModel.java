package com.freshmart.app.ui.admin;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.freshmart.app.core.BaseViewModel;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.model.PaymentRecord;
import com.freshmart.app.data.model.Subscription;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.di.AppContainer;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel for the role-gated Admin Control Center (stats, orders, customers, payments, QR verification).
 */
public class AdminViewModel extends BaseViewModel {
    private final AppContainer container;

    private final MutableLiveData<List<Order>> allOrders = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<UserProfile>> allCustomers = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<PaymentRecord>> allPayments = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<VerificationResult> qrVerificationResult = new MutableLiveData<>(null);

    public static final class VerificationResult {
        public final boolean valid;
        public final String title;
        public final String details;

        public VerificationResult(boolean valid, String title, String details) {
            this.valid = valid;
            this.title = title;
            this.details = details;
        }
    }

    public AdminViewModel(@NonNull AppContainer container) {
        this.container = container;
    }

    public void loadAdminData() {
        loading.setValue(true);
        container.getOrderRepository().fetchAllOrdersForAdmin(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<Order> data) {
                allOrders.postValue(data != null ? data : new ArrayList<>());
                loading.postValue(false);
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
                loading.postValue(false);
            }
        });

        container.getUserRepository().fetchAllUsersForAdmin(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<UserProfile> data) {
                allCustomers.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { /* handled */ }
        });

        container.getPaymentRepository().fetchAllPaymentsForAdmin(new DataCallback<>() {
            @Override public void onSuccess(@Nullable List<PaymentRecord> data) {
                allPayments.postValue(data != null ? data : new ArrayList<>());
            }
            @Override public void onError(@NonNull String message) { /* handled */ }
        });
    }

    public void updateOrderStatus(@NonNull String orderId, @NonNull String newStatus) {
        container.getOrderRepository().updateOrderStatusForAdmin(orderId, newStatus, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue("Order updated to " + newStatus);
                loadAdminData();
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    /**
     * Parses a scanned FreshMart QR payload (`FRESHMART|<uid>|<membershipId>|<tier>`)
     * and verifies live subscription validity directly against Firestore.
     */
    public void verifyMembershipQr(@NonNull String rawQrContent) {
        String[] parts = rawQrContent.trim().split("\\|");
        if (parts.length < 3 || !"FRESHMART".equalsIgnoreCase(parts[0])) {
            qrVerificationResult.setValue(new VerificationResult(
                    false,
                    "Invalid QR Format",
                    "Scanned code is not a valid FreshMart membership card."
            ));
            return;
        }
        String uid = parts[1];
        String expectedMemberId = parts[2];
        loading.setValue(true);

        container.getSubscriptionRepository().getSubscriptionByUid(uid, new DataCallback<>() {
            @Override
            public void onSuccess(@Nullable Subscription sub) {
                container.getUserRepository().fetchUserById(uid, new DataCallback<>() {
                    @Override
                    public void onSuccess(@Nullable UserProfile profile) {
                        loading.postValue(false);
                        String memberName = profile != null ? profile.getFullName() : "FreshMart Member";
                        if (sub == null) {
                            qrVerificationResult.postValue(new VerificationResult(
                                    false,
                                    "No Active Subscription",
                                    "Member: " + memberName + "\nNo subscription record found on server."
                            ));
                            return;
                        }
                        boolean idMatches = sub.getMembershipId().equalsIgnoreCase(expectedMemberId);
                        boolean active = sub.isCurrentlyActive();
                        String expiryText = sub.getExpiryDate() != null
                                ? sub.getExpiryDate().toDate().toString()
                                : "Lifetime (Basic)";
                        if (idMatches && active) {
                            qrVerificationResult.postValue(new VerificationResult(
                                    true,
                                    "VERIFIED " + sub.getPlanName().toUpperCase() + " MEMBER",
                                    "Name: " + memberName
                                            + "\nID: " + sub.getMembershipId()
                                            + "\nDiscount: " + (int) sub.getDiscountPercent() + "% | Cashback: " + (int) sub.getCashbackPercent() + "%"
                                            + "\nFamily Slots: " + sub.getTotalAllowedFamilySlots()
                                            + "\nValid Until: " + expiryText
                            ));
                        } else {
                            qrVerificationResult.postValue(new VerificationResult(
                                    false,
                                    "MEMBERSHIP EXPIRED OR MISMATCH",
                                    "Name: " + memberName
                                            + "\nID: " + sub.getMembershipId()
                                            + "\nStatus: " + sub.getStatus()
                            ));
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        loading.postValue(false);
                        qrVerificationResult.postValue(new VerificationResult(false, "Verification Error", message));
                    }
                });
            }

            @Override
            public void onError(@NonNull String message) {
                loading.postValue(false);
                qrVerificationResult.postValue(new VerificationResult(false, "Verification Error", message));
            }
        });
    }

    public LiveData<List<Order>> getAllOrders() { return allOrders; }
    public LiveData<List<UserProfile>> getAllCustomers() { return allCustomers; }
    public LiveData<List<PaymentRecord>> getAllPayments() { return allPayments; }
    public LiveData<VerificationResult> getQrVerificationResult() { return qrVerificationResult; }
}
