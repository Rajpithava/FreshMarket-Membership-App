package com.freshmart.app.ui.admin;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.databinding.FragmentAdminQrVerifyBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

/**
 * Screen 16b: Admin Membership QR Scanner & Live Firestore Subscription Verifier.
 * Requests runtime CAMERA permission cleanly before opening ZXing ScanContract.
 */
public class AdminQrVerifyFragment extends BaseFragment<FragmentAdminQrVerifyBinding> {

    private AdminViewModel adminViewModel;

    private final ActivityResultLauncher<ScanOptions> qrScanLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result != null && result.getContents() != null) {
                    binding.etManualQrPayload.setText(result.getContents());
                    adminViewModel.verifyMembershipQr(result.getContents());
                } else if (binding != null) {
                    showSnackbar("QR scan cancelled.");
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    openZxingScanner();
                } else if (binding != null) {
                    showSnackbar("Camera permission denied. You can still verify using the manual QR field below.");
                }
            });

    @NonNull
    @Override
    protected FragmentAdminQrVerifyBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentAdminQrVerifyBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adminViewModel = new ViewModelProvider(this, new FreshMartViewModelFactory(appContainer()))
                .get(AdminViewModel.class);

        binding.btnQrBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnLaunchScanner.setOnClickListener(v -> checkCameraAndScan());
        binding.btnVerifyManual.setOnClickListener(v -> {
            String raw = binding.etManualQrPayload.getText() != null
                    ? binding.etManualQrPayload.getText().toString().trim() : "";
            if (raw.isBlank()) {
                showSnackbar("Scan or enter a FreshMart QR code string.");
                return;
            }
            adminViewModel.verifyMembershipQr(raw);
        });

        adminViewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                binding.progressQrVerify.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));

        adminViewModel.getQrVerificationResult().observe(getViewLifecycleOwner(), res -> {
            if (res == null) return;
            binding.cardVerifyResult.setVisibility(View.VISIBLE);
            int accentColor = ContextCompat.getColor(requireContext(),
                    res.valid ? R.color.fm_success : R.color.fm_error);
            binding.cardVerifyResult.setStrokeColor(accentColor);
            binding.tvVerifyTitle.setTextColor(accentColor);
            binding.tvVerifyTitle.setText(res.title);
            binding.tvVerifyDetails.setText(res.details);
        });
    }

    private void checkCameraAndScan() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openZxingScanner();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void openZxingScanner() {
        ScanOptions options = new ScanOptions();
        options.setPrompt("Align FreshMart Digital Membership QR inside the frame");
        options.setBeepEnabled(true);
        options.setOrientationLocked(true);
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        qrScanLauncher.launch(options);
    }
}
