package com.freshmart.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.FreshMartPrefs;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentSettingsBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;

/**
 * Screen 15: Profile editing, English/Gujarati locale switch, Light/Dark theme switch,
 * and safe Sign Out that detaches Firestore listeners before clearing auth state.
 */
public class SettingsFragment extends BaseFragment<FragmentSettingsBinding> {

    private MainViewModel viewModel;
    private boolean initializingPrefs = true;

    @NonNull
    @Override
    protected FragmentSettingsBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentSettingsBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        FreshMartPrefs prefs = appContainer().getPrefs();
        binding.btnSettingsBack.setOnClickListener(v -> navController().navigateUp());

        initializingPrefs = true;
        if ("gu".equals(prefs.getLanguage())) {
            binding.rbGujarati.setChecked(true);
        } else {
            binding.rbEnglish.setChecked(true);
        }
        binding.switchDarkTheme.setChecked(prefs.isDarkMode());
        initializingPrefs = false;

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            if (profile == null) return;
            binding.etFullName.setText(profile.getFullName());
            binding.etPhone.setText(profile.getPhone());
            binding.etBirthday.setText(profile.getBirthday());
        });

        binding.btnSaveProfile.setOnClickListener(v -> {
            String name = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
            String phone = binding.etPhone.getText() != null ? binding.etPhone.getText().toString().trim() : "";
            String bday = binding.etBirthday.getText() != null ? binding.etBirthday.getText().toString().trim() : "";
            if (name.isEmpty()) {
                showSnackbar("Name cannot be empty.");
                return;
            }
            appContainer().getUserRepository().updateProfile(name, phone, bday, new DataCallback<>() {
                @Override public void onSuccess(@Nullable Void data) {
                    if (binding != null) showSnackbar("Profile saved.");
                }
                @Override public void onError(@NonNull String message) {
                    if (binding != null) showSnackbar(message);
                }
            });
        });

        binding.rgLanguage.setOnCheckedChangeListener((g, id) -> {
            if (initializingPrefs) return;
            String lang = (id == R.id.rbGujarati) ? "gu" : "en";
            prefs.setLanguage(lang);
            appContainer().getUserRepository().updatePreferences(lang, prefs.isDarkMode(), new DataCallback<>() {
                @Override public void onSuccess(@Nullable Void data) {}
                @Override public void onError(@NonNull String message) {}
            });
        });

        binding.switchDarkTheme.setOnCheckedChangeListener((b, isChecked) -> {
            if (initializingPrefs) return;
            prefs.setDarkMode(isChecked);
            appContainer().getUserRepository().updatePreferences(prefs.getLanguage(), isChecked, new DataCallback<>() {
                @Override public void onSuccess(@Nullable Void data) {}
                @Override public void onError(@NonNull String message) {}
            });
        });

        binding.btnLogout.setOnClickListener(v -> {
            // Detach all Firestore listeners FIRST so no PERMISSION_DENIED errors occur during sign-out
            viewModel.stopUserSession();
            appContainer().getAuthRepository().signOut(requireContext(), () -> {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> {
                        if (isAdded()) {
                            navController().navigate(R.id.action_settings_to_auth);
                        }
                    });
                }
            });
        });
    }
}
