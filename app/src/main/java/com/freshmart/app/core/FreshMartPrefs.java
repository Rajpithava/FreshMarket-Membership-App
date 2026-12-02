package com.freshmart.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/**
 * Persists client-only UI preferences (onboarding state, language en/gu, dark mode).
 */
public final class FreshMartPrefs {
    private static final String PREF_NAME = "freshmart_prefs";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_MYSQL_API_URL = "mysql_api_url";

    private final SharedPreferences prefs;

    public FreshMartPrefs(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingDone() {
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingDone(boolean done) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply();
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }

    public void setDarkMode(boolean darkMode) {
        prefs.edit().putBoolean(KEY_DARK_MODE, darkMode).apply();
        applyTheme(darkMode);
    }

    @NonNull
    public String getLanguage() {
        return prefs.getString(KEY_LANGUAGE, "en");
    }

    public void setLanguage(@NonNull String langCode) {
        String safe = "gu".equals(langCode) ? "gu" : "en";
        prefs.edit().putString(KEY_LANGUAGE, safe).apply();
        applyLanguage(safe);
    }

    @NonNull
    public String getMySqlApiUrl() {
        return prefs.getString(KEY_MYSQL_API_URL, "");
    }

    public void setMySqlApiUrl(@NonNull String url) {
        prefs.edit().putString(KEY_MYSQL_API_URL, url.trim()).apply();
    }

    public void applySavedSettings() {
        applyTheme(isDarkMode());
    }

    public static void applyTheme(boolean darkMode) {
        int targetMode = darkMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
            AppCompatDelegate.setDefaultNightMode(targetMode);
        }
    }

    public static void applyLanguage(@NonNull String langCode) {
        LocaleListCompat locales = LocaleListCompat.forLanguageTags(langCode);
        AppCompatDelegate.setApplicationLocales(locales);
    }
}
