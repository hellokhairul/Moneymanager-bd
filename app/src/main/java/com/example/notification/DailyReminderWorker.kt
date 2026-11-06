package com.example.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.preferences.AppPreferences

class DailyReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        if (prefs.isDailyReminderEnabled) {
            NotificationHelper.sendDailyReminderNotification(applicationContext)
        }
        return Result.success()
    }
}
