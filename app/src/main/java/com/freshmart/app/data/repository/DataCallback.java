package com.freshmart.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Simple Java callback interface for asynchronous repository operations.
 */
public interface DataCallback<T> {
    void onSuccess(@Nullable T data);
    void onError(@NonNull String message);
}
