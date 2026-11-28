package com.freshmart.app.ui.dashboard;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.data.model.AppNotification;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentNotificationsBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.adapters.NotificationAdapter;

import java.util.ArrayList;
import java.util.List;

public class NotificationsFragment extends BaseFragment<FragmentNotificationsBinding> {

    private MainViewModel viewModel;
    private NotificationAdapter adapter;

    @NonNull
    @Override
    protected FragmentNotificationsBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentNotificationsBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        binding.btnNotifBack.setOnClickListener(v -> navController().navigateUp());
        adapter = new NotificationAdapter(n -> {
            if (!n.isRead() && n.getId() != null) {
                appContainer().getNotificationRepository().markAsRead(n.getId(), new DataCallback<>() {
                    @Override public void onSuccess(@Nullable Void data) {}
                    @Override public void onError(@NonNull String message) {
                        if (binding != null) showSnackbar(message);
                    }
                });
            }
        });

        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvNotifications.setAdapter(adapter);

        viewModel.getNotifications().observe(getViewLifecycleOwner(), list -> {
            List<AppNotification> items = list != null ? list : new ArrayList<>();
            adapter.submitList(items);
            binding.tvEmptyNotif.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
