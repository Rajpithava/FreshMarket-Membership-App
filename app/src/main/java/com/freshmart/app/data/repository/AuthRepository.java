package com.freshmart.app.data.repository;

import android.app.Activity;
import android.content.Context;
import android.os.CancellationSignal;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.freshmart.app.R;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.concurrent.Executor;

/**
 * Handles Google Sign-In exclusively via Jetpack Credential Manager
 * (GetSignInWithGoogleOption for interactive sign-in, GetGoogleIdOption for silent auto sign-in).
 * One credential option per GetCredentialRequest for Android API 36 responsiveness.
 */
public class AuthRepository {
    private static final String TAG = "Auth";

    private final FirebaseAuth firebaseAuth;
    private final UserRepository userRepository;
    private final AdminAccountRepository adminAccountRepository;
    private final Executor executor;

    public interface AuthCallback {
        void onSuccess(@NonNull FirebaseUser user);
        void onCancelled();
        void onError(@NonNull String message);
    }

    public AuthRepository(
            @NonNull FirebaseAuth firebaseAuth,
            @NonNull UserRepository userRepository,
            @NonNull AdminAccountRepository adminAccountRepository,
            @NonNull Executor executor
    ) {
        this.firebaseAuth = firebaseAuth;
        this.userRepository = userRepository;
        this.adminAccountRepository = adminAccountRepository;
        this.executor = executor;
    }

    @Nullable
    public FirebaseUser getCurrentUser() {
        return firebaseAuth.getCurrentUser();
    }

    public boolean isSignedIn() {
        return firebaseAuth.getCurrentUser() != null;
    }

    public void addAuthStateListener(@NonNull FirebaseAuth.AuthStateListener listener) {
        firebaseAuth.addAuthStateListener(listener);
    }

    public void removeAuthStateListener(@NonNull FirebaseAuth.AuthStateListener listener) {
        firebaseAuth.removeAuthStateListener(listener);
    }

    /**
     * Attempts silent auto sign-in on startup using GetGoogleIdOption only.
     */
    public void attemptAutoSignIn(@NonNull Context context, @NonNull AuthCallback callback) {
        FirebaseUser existing = firebaseAuth.getCurrentUser();
        if (existing != null) {
            userRepository.ensureUserDocument(existing, new DataCallback<>() {
                @Override
                public void onSuccess(@Nullable Void data) {
                    callback.onSuccess(existing);
                }

                @Override
                public void onError(@NonNull String message) {
                    callback.onSuccess(existing);
                }
            });
            return;
        }

        String clientId;
        try {
            clientId = context.getString(R.string.default_web_client_id);
        } catch (Exception e) {
            callback.onCancelled();
            return;
        }

        CredentialManager credentialManager = CredentialManager.create(context);
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        credentialManager.getCredentialAsync(
                context,
                request,
                new CancellationSignal(),
                executor,
                new CredentialManagerCallback<>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleCredential(result.getCredential(), callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        callback.onCancelled();
                    }
                }
        );
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption exclusively.
     */
    public void signInWithGoogle(@NonNull Activity activity, @NonNull AuthCallback callback) {
        String clientId;
        try {
            clientId = activity.getString(R.string.default_web_client_id);
        } catch (Exception e) {
            callback.onError("Google Sign-In configuration missing: default_web_client_id not found.");
            return;
        }

        CredentialManager credentialManager = CredentialManager.create(activity);
        GetSignInWithGoogleOption signInOption = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build();

        credentialManager.getCredentialAsync(
                activity,
                request,
                new CancellationSignal(),
                executor,
                new CredentialManagerCallback<>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleCredential(result.getCredential(), callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: " + e.getMessage(), e);
                            callback.onCancelled();
                        } else {
                            Log.e(TAG, "Google Sign-In failed", e);
                            callback.onError(e.getLocalizedMessage() != null
                                    ? e.getLocalizedMessage()
                                    : "Google Sign-In failed. Please try again.");
                        }
                    }
                }
        );
    }

    private void handleCredential(@NonNull Credential credential, @NonNull AuthCallback callback) {
        if (credential instanceof CustomCredential custom &&
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(custom.getType())) {
            try {
                GoogleIdTokenCredential googleCred = GoogleIdTokenCredential.createFrom(custom.getData());
                AuthCredential firebaseCred = GoogleAuthProvider.getCredential(googleCred.getIdToken(), null);
                firebaseAuth.signInWithCredential(firebaseCred)
                        .addOnSuccessListener(authResult -> {
                            FirebaseUser user = authResult.getUser();
                            if (user == null) {
                                callback.onError("Unable to retrieve signed-in user.");
                                return;
                            }
                            userRepository.ensureUserDocument(user, new DataCallback<>() {
                                @Override
                                public void onSuccess(@Nullable Void data) {
                                    callback.onSuccess(user);
                                }

                                @Override
                                public void onError(@NonNull String message) {
                                    callback.onSuccess(user);
                                }
                            });
                        })
                        .addOnFailureListener(err -> {
                            Log.e(TAG, "Firebase signInWithCredential failed", err);
                            callback.onError(err.getLocalizedMessage() != null
                                    ? err.getLocalizedMessage()
                                    : "Authentication failed.");
                        });
            } catch (Exception e) {
                Log.e(TAG, "Failed to parse Google ID token", e);
                callback.onError("Invalid Google credential received.");
            }
        } else {
            callback.onError("Unexpected credential type returned.");
        }
    }

    /**
     * Checks server-verified admin claim (`admin == true`), adminAccounts collection,
     * or verified owner email bootstrap. Never trusts a client-modifiable flag.
     */
    public void checkAdminAccess(@NonNull DataCallback<Boolean> callback) {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            callback.onSuccess(false);
            return;
        }
        user.getIdToken(true)
                .addOnSuccessListener(result -> evaluateAdminToken(user, result.getClaims(), callback))
                .addOnFailureListener(err -> user.getIdToken(false)
                        .addOnSuccessListener(cached -> evaluateAdminToken(user, cached.getClaims(), callback))
                        .addOnFailureListener(inner -> {
                            boolean isVerifiedOwner = "pihavaraj@gmail.com".equalsIgnoreCase(user.getEmail())
                                    && user.isEmailVerified();
                            if (isVerifiedOwner) {
                                callback.onSuccess(true);
                            } else {
                                adminAccountRepository.isRegisteredAdmin(user.getUid(), callback);
                            }
                        }));
    }

    private void evaluateAdminToken(
            @NonNull FirebaseUser user,
            @NonNull java.util.Map<String, Object> claims,
            @NonNull DataCallback<Boolean> callback
    ) {
        Object adminClaim = claims.get("admin");
        boolean hasClaim = Boolean.TRUE.equals(adminClaim);
        boolean isVerifiedOwner = "pihavaraj@gmail.com".equalsIgnoreCase(user.getEmail())
                && user.isEmailVerified();
        if (hasClaim || isVerifiedOwner) {
            callback.onSuccess(true);
            return;
        }
        adminAccountRepository.isRegisteredAdmin(user.getUid(), callback);
    }

    /**
     * Clears Credential Manager state BEFORE signing out of FirebaseAuth so listeners detach cleanly.
     */
    public void signOut(@NonNull Context context, @NonNull Runnable onComplete) {
        CredentialManager credentialManager = CredentialManager.create(context);
        credentialManager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                new CancellationSignal(),
                executor,
                new CredentialManagerCallback<>() {
                    @Override
                    public void onResult(Void result) {
                        firebaseAuth.signOut();
                        onComplete.run();
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(TAG, "Failed to clear credential state: " + e.getMessage());
                        firebaseAuth.signOut();
                        onComplete.run();
                    }
                }
        );
    }
}
