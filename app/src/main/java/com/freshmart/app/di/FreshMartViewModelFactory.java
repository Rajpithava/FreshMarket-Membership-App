package com.freshmart.app.di;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.ui.MainViewModel;
import com.freshmart.app.ui.admin.AdminViewModel;

/**
 * Constructor-injection ViewModelProvider.Factory backed by AppContainer.
 */
public class FreshMartViewModelFactory implements ViewModelProvider.Factory {
    private final AppContainer container;

    public FreshMartViewModelFactory(@NonNull AppContainer container) {
        this.container = container;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(MainViewModel.class)) {
            return (T) new MainViewModel(container);
        }
        if (modelClass.isAssignableFrom(AdminViewModel.class)) {
            return (T) new AdminViewModel(container);
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}
