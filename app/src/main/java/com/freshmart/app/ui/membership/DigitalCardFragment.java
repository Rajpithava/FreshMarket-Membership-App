package com.freshmart.app.ui.membership;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.core.QrCodeHelper;
import com.freshmart.app.data.model.Subscription;
import com.freshmart.app.data.model.UserProfile;
import com.freshmart.app.databinding.FragmentDigitalCardBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.google.firebase.auth.FirebaseUser;

import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * Screen 12: Digital Membership Card displaying logo, member name, membership ID,
 * tier, start/expiry dates, active status, ZXing QR code, and zero-permission PNG/PDF export.
 */
public class DigitalCardFragment extends BaseFragment<FragmentDigitalCardBinding> {

    private MainViewModel viewModel;
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
    private String currentMemberId = "FM-BASIC";
    private String lastQrPayload = null;

    @NonNull
    @Override
    protected FragmentDigitalCardBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentDigitalCardBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        binding.btnCardBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnSavePng.setOnClickListener(v -> exportCard(false));
        binding.btnSavePdf.setOnClickListener(v -> exportCard(true));

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> renderCard(profile, viewModel.getSubscription().getValue()));
        viewModel.getSubscription().observe(getViewLifecycleOwner(), sub -> renderCard(viewModel.getUserProfile().getValue(), sub));
    }

    private void renderCard(@Nullable UserProfile profile, @Nullable Subscription sub) {
        FirebaseUser user = appContainer().getAuthRepository().getCurrentUser();
        String uid = user != null ? user.getUid() : "GUEST";
        String name = (profile != null && !profile.getFullName().isBlank())
                ? profile.getFullName()
                : (user != null && user.getDisplayName() != null ? user.getDisplayName() : "FreshMart Member");

        String planName = sub != null ? sub.getPlanName() : "Basic";
        String planCode = sub != null ? sub.getPlanCode() : "BASIC";
        currentMemberId = (sub != null && !sub.getMembershipId().isBlank())
                ? sub.getMembershipId()
                : "FM-" + uid.substring(0, Math.min(8, uid.length())).toUpperCase(Locale.ROOT);
        String status = (sub != null && sub.isCurrentlyActive()) ? "ACTIVE" : (sub != null ? sub.getStatus() : "BASIC");

        String startStr = (sub != null && sub.getStartDate() != null) ? sdf.format(sub.getStartDate().toDate()) : "Today";
        String expStr = (sub != null && sub.getExpiryDate() != null) ? sdf.format(sub.getExpiryDate().toDate()) : "Lifetime";

        binding.tvCardMemberName.setText(name);
        binding.tvCardStatus.setText(status);
        binding.tvCardPlanAndId.setText(planName.toUpperCase(Locale.ROOT) + " PLAN • " + currentMemberId);
        binding.tvCardDates.setText("Valid: " + startStr + " → " + expStr);

        String qrPayload = (sub != null && !sub.getQrPayload().isBlank())
                ? sub.getQrPayload()
                : "FRESHMART|" + uid + "|" + currentMemberId + "|" + planCode;

        if (!qrPayload.equals(lastQrPayload)) {
            lastQrPayload = qrPayload;
            appContainer().getExecutorService().execute(() -> {
                Bitmap qr = QrCodeHelper.generateQrBitmap(qrPayload, 520);
                if (qr != null && isAdded()) {
                    requireActivity().runOnUiThread(() -> {
                        if (binding != null && qrPayload.equals(lastQrPayload)) {
                            binding.ivQrCode.setImageBitmap(qr);
                        }
                    });
                }
            });
        }
    }

    private void exportCard(boolean asPdf) {
        Bitmap cardBitmap = QrCodeHelper.captureViewBitmap(binding.cardMembershipVisual);
        String fileName = "FreshMart_Card_" + currentMemberId.replaceAll("[^A-Za-z0-9_-]", "");
        appContainer().getExecutorService().execute(() -> {
            try {
                String savedPath = asPdf
                        ? QrCodeHelper.saveCardAsPdf(requireContext(), cardBitmap, fileName)
                        : QrCodeHelper.saveCardAsPng(requireContext(), cardBitmap, fileName);
                requireActivity().runOnUiThread(() -> {
                    if (binding != null) {
                        showSnackbar("Saved card to " + savedPath);
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    if (binding != null) {
                        showSnackbar("Export failed: " + e.getLocalizedMessage());
                    }
                });
            }
        });
    }
}
