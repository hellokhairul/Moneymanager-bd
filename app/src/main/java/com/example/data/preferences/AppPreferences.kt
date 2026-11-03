package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("mmbd_app_preferences", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_CURRENT_USER_MOBILE = "current_user_mobile"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_PIN_LOCK_ENABLED = "pin_lock_enabled"
        private const val KEY_DARK_MODE = "dark_mode" // "SYSTEM", "LIGHT", "DARK"
        private const val KEY_DAILY_REMINDER = "daily_reminder_enabled"
        private const val KEY_BUDGET_ALERT = "budget_alert_enabled"
        private const val KEY_LAST_SYNC_TIME = "last_sync_timestamp"
        private const val KEY_FIREBASE_URL = "firebase_database_url"
        private const val KEY_FIREBASE_AUTH_TOKEN = "firebase_auth_token"
        private const val KEY_AUTO_SYNC_ENABLED = "auto_sync_enabled"
        private const val KEY_APP_LANGUAGE = "app_language" // "en" (default), "bn"
        private const val DEFAULT_FIREBASE_URL = ""
    }

    var currentUserMobile: String?
        get() = prefs.getString(KEY_CURRENT_USER_MOBILE, null)
        set(value) = prefs.edit().putString(KEY_CURRENT_USER_MOBILE, value).apply()

    var isBiometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var isPinLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_PIN_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_PIN_LOCK_ENABLED, value).apply()

    var darkMode: String
        get() = prefs.getString(KEY_DARK_MODE, "SYSTEM") ?: "SYSTEM"
        set(value) = prefs.edit().putString(KEY_DARK_MODE, value).apply()

    var isDailyReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_DAILY_REMINDER, true)
        set(value) = prefs.edit().putBoolean(KEY_DAILY_REMINDER, value).apply()

    var isBudgetAlertEnabled: Boolean
        get() = prefs.getBoolean(KEY_BUDGET_ALERT, true)
        set(value) = prefs.edit().putBoolean(KEY_BUDGET_ALERT, value).apply()

    var isAutoSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SYNC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SYNC_ENABLED, value).apply()

    var appLanguage: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "en") ?: "en"
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value).apply()

    var lastSyncTimestamp: Long
        get() = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC_TIME, value).apply()

    var firebaseDatabaseUrl: String
        get() = prefs.getString(KEY_FIREBASE_URL, DEFAULT_FIREBASE_URL) ?: DEFAULT_FIREBASE_URL
        set(value) = prefs.edit().putString(KEY_FIREBASE_URL, value).apply()

    var firebaseAuthToken: String
        get() = prefs.getString(KEY_FIREBASE_AUTH_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FIREBASE_AUTH_TOKEN, value).apply()

    fun logout() {
        prefs.edit().remove(KEY_CURRENT_USER_MOBILE).apply()
    }
}
