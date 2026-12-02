package com.freshmart.app.ui.admin;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.freshmart.app.core.BaseViewModel;
import com.freshmart.app.data.model.Category;
import com.freshmart.app.data.model.Coupon;
import com.freshmart.app.data.model.MembershipPlan;
import com.freshmart.app.data.model.Order;
import com.freshmart.app.data.model.PaymentRecord;
import com.freshmart.app.data.model.Subscription;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.di.AppContainer;
import com.freshmart.app.domain.MembershipPricingCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel for the strictly Host-only Control Center (overview analytics, full product & category
 * management, orders & payment statuses, membership plans, coupons, customer tiers, and QR verification).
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
        updateOrder(orderId, newStatus, null);
    }

    public void updateOrder(@NonNull String orderId, @NonNull String newStatus, @Nullable String newPaymentStatus) {
        container.getOrderRepository().updateOrderForAdmin(orderId, newStatus, newPaymentStatus, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                String msg = "Order updated to " + newStatus
                        + (newPaymentStatus != null ? " (" + newPaymentStatus + ")" : "");
                toastMessage.postValue(msg);
                loadAdminData();
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void saveCategory(@Nullable String existingId, @NonNull Category category) {
        container.getCategoryRepository().saveCategoryForAdmin(existingId, category, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue(existingId == null ? "Category added to Firebase." : "Category updated.");
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void deleteCategory(@NonNull String categoryId) {
        container.getCategoryRepository().deleteCategoryForAdmin(categoryId, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue("Category deleted.");
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void savePlan(@NonNull MembershipPlan plan) {
        container.getMembershipPlanRepository().savePlanForAdmin(plan, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue(plan.getName() + " plan updated in Firebase.");
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void saveCoupon(@NonNull Coupon coupon) {
        container.getCouponRepository().saveCouponForAdmin(coupon, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue("Coupon " + coupon.getCode() + " saved.");
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void deleteCoupon(@NonNull String code) {
        container.getCouponRepository().deleteCouponForAdmin(code, new DataCallback<>() {
            @Override public void onSuccess(@Nullable Void data) {
                toastMessage.postValue("Coupon " + code + " deleted.");
            }
            @Override public void onError(@NonNull String message) {
                toastMessage.postValue(message);
            }
        });
    }

    public void assignCustomerTier(@NonNull String targetUid, @NonNull String planCode) {
        MembershipPricingCalculator.Breakdown breakdown = MembershipPricingCalculator.calculate(
                planCode, 1, 0, false, false, false
        );
        container.getSubscriptionRepository().saveSubscriptionForUserByHost(targetUid, breakdown, new DataCallback<>() {
            @Override public void onSuccess(@Nullable String membershipId) {
                container.getUserRepository().updateUserTierForHost(targetUid, breakdown.planCode, new DataCallback<>() {
                    @Override public void onSuccess(@Nullable Void data) {
                        toastMessage.postValue("Member updated to " + breakdown.planName + " (" + membershipId + ").");
                        loadAdminData();
                    }
                    @Override public void onError(@NonNull String message) {
                        toastMessage.postValue("Subscription updated; profile sync note: " + message);
                        loadAdminData();
                    }
                });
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
                                            + "\nDiscount: " + (int) sub.getDiscountPercent() + "% | Cashback: " + sub.getCashbackPercent() + "%"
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
