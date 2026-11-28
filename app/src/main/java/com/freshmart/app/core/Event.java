package com.freshmart.app.core;

import androidx.annotation.Nullable;

/**
 * One-shot event wrapper for LiveData Snackbars, Toasts, and navigation events.
 */
public final class Event<T> {
    private final T content;
    private boolean handled = false;

    public Event(T content) {
        this.content = content;
    }

    @Nullable
    public T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    public T peekContent() {
        return content;
    }
}
