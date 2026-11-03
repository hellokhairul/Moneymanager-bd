package com.example

import android.app.Application
import com.example.data.preferences.AppPreferences
import com.example.notification.NotificationHelper

class MoneyManagerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize notification channels
        NotificationHelper.createNotificationChannels(this)

        // Schedule 10:00 PM daily reminder if enabled
        val prefs = AppPreferences(this)
        if (prefs.isDailyReminderEnabled) {
            NotificationHelper.scheduleDailyReminder(this)
        }
    }
}
