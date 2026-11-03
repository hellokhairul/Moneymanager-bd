package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.AppPreferences

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = AppPreferences(context)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Re-schedule daily reminder upon phone reboot
            if (prefs.isDailyReminderEnabled) {
                NotificationHelper.scheduleDailyReminder(context)
            }
        } else {
            // Fired alarm at 10 PM
            if (prefs.isDailyReminderEnabled) {
                NotificationHelper.sendDailyReminderNotification(context)
            }
        }
    }
}
