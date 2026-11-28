package com.freshmart.app;

import android.app.Application;

import androidx.annotation.NonNull;

import com.freshmart.app.di.AppContainer;
import com.google.firebase.FirebaseApp;

/**
 * FreshMart Application entry point initializing Firebase, AppContainer (manual DI),
 * and saved Dark/Light theme preferences.
 */
public class FreshMartApplication extends Application {
    private AppContainer appContainer;

    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp.initializeApp(this);
        appContainer = new AppContainer(this);
        appContainer.getPrefs().applySavedSettings();
    }

    @NonNull
    public AppContainer getAppContainer() {
        return appContainer;
    }
}
