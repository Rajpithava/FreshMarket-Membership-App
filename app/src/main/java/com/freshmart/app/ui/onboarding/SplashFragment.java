package com.freshmart.app.ui.onboarding;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.data.repository.AuthRepository;
import com.freshmart.app.databinding.FragmentSplashBinding;
import com.google.firebase.auth.FirebaseUser;

/**
 * Branded Splash screen checking onboarding status and attempting silent Credential Manager auto sign-in.
 */
public class SplashFragment extends BaseFragment<FragmentSplashBinding> {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean navigated = false;

    @NonNull
    @Override
    protected FragmentSplashBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentSplashBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        handler.postDelayed(this::routeNext, 900L);
    }

    private void routeNext() {
        if (!isAdded() || navigated) return;
        if (!appContainer().getPrefs().isOnboardingDone()) {
            navigated = true;
            navController().navigate(R.id.action_splash_to_onboarding);
            return;
        }
        appContainer().getAuthRepository().attemptAutoSignIn(requireContext(), new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user) {
                handler.post(() -> {
                    if (isAdded() && !navigated) {
                        navigated = true;
                        navController().navigate(R.id.action_splash_to_home);
                    }
                });
            }

            @Override
            public void onCancelled() {
                handler.post(() -> {
                    if (isAdded() && !navigated) {
                        navigated = true;
                        navController().navigate(R.id.action_splash_to_auth);
                    }
                });
            }

            @Override
            public void onError(@NonNull String message) {
                onCancelled();
            }
        });
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroyView();
    }
}
