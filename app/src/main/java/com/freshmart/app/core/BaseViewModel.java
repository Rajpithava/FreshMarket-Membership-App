package com.freshmart.app.core;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * Base MVVM ViewModel handling shared loading/message channels and Firestore listener teardown.
 */
public abstract class BaseViewModel extends ViewModel {
    protected final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    protected final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final List<ListenerRegistration> activeListeners = new ArrayList<>();

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public void clearToastMessage() {
        toastMessage.setValue(null);
    }

    public void consumeToast() {
        clearToastMessage();
    }

    protected synchronized void trackListener(@NonNull ListenerRegistration registration) {
        activeListeners.add(registration);
    }

    public synchronized void clearListeners() {
        for (ListenerRegistration reg : activeListeners) {
            try {
                reg.remove();
            } catch (Exception ignored) {
            }
        }
        activeListeners.clear();
    }

    @Override
    protected void onCleared() {
        clearListeners();
        super.onCleared();
    }
}
