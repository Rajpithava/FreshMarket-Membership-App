package com.freshmart.app.core;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.FirebaseFirestoreException;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Mandatory structured JSON error logger for all Firestore read/write/listener operations.
 */
public final class FirestoreErrorHandler {
    private static final String TAG = "FirestoreError";

    public enum OperationType {
        CREATE("create"),
        UPDATE("update"),
        DELETE("delete"),
        LIST("list"),
        GET("get"),
        WRITE("write");

        private final String value;

        OperationType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    private FirestoreErrorHandler() {}

    @NonNull
    public static String handleFirestoreError(
            @NonNull Throwable exception,
            @NonNull OperationType operationType,
            @Nullable String path
    ) {
        Throwable rootError = findRootFirestoreError(exception);
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        JSONObject errorInfoJson = new JSONObject();
        try {
            JSONArray providerInfoArray = new JSONArray();
            if (currentUser != null) {
                for (UserInfo provider : currentUser.getProviderData()) {
                    JSONObject p = new JSONObject();
                    p.put("providerId", provider.getProviderId());
                    p.put("email", provider.getEmail());
                    providerInfoArray.put(p);
                }
            }

            JSONObject authInfoJson = new JSONObject();
            authInfoJson.put("userId", currentUser != null ? currentUser.getUid() : JSONObject.NULL);
            authInfoJson.put("email", currentUser != null ? currentUser.getEmail() : JSONObject.NULL);
            authInfoJson.put("emailVerified", currentUser != null && currentUser.isEmailVerified());
            authInfoJson.put("tenantId", currentUser != null ? currentUser.getTenantId() : JSONObject.NULL);
            authInfoJson.put("providerInfo", providerInfoArray);

            String msg = rootError.getMessage() != null ? rootError.getMessage() : rootError.toString();
            errorInfoJson.put("error", msg);
            errorInfoJson.put("operationType", operationType.getValue());
            errorInfoJson.put("path", path != null ? path : JSONObject.NULL);
            errorInfoJson.put("authInfo", authInfoJson);
        } catch (Exception ignored) {
            // Fallback string handled below
        }

        String jsonString = errorInfoJson.toString();
        Log.e(TAG, "Firestore Error: " + jsonString);
        return jsonString;
    }

    @NonNull
    public static String friendlyMessage(@NonNull Throwable exception, @NonNull String fallback) {
        Throwable root = findRootFirestoreError(exception);
        if (root instanceof FirebaseFirestoreException ffe) {
            FirebaseFirestoreException.Code code = ffe.getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return "You do not have permission for this action. Please verify your sign-in status.";
            } else if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return "Network unavailable. Showing offline cache where available.";
            } else if (code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) {
                return "Firestore daily quota reached. Please try again later.";
            }
        }
        return root.getLocalizedMessage() != null ? root.getLocalizedMessage() : fallback;
    }

    private static Throwable findRootFirestoreError(Throwable error) {
        Throwable cursor = error;
        while (cursor != null) {
            if (cursor instanceof FirebaseFirestoreException) {
                return cursor;
            }
            cursor = cursor.getCause();
        }
        return error;
    }
}
