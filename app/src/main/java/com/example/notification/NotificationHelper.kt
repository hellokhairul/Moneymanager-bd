package com.example.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

object NotificationHelper {
    const val CHANNEL_DAILY_REMINDER = "daily_reminder_channel"
    const val CHANNEL_BUDGET_ALERT = "budget_alert_channel"

    const val NOTIFICATION_ID_DAILY = 1001
    const val NOTIFICATION_ID_BUDGET = 2001

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val reminderChannel = NotificationChannel(
                CHANNEL_DAILY_REMINDER,
                "দৈনন্দিন হিসাব রিমাইন্ডার",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "প্রতিদিন রাত ১০:০০ টায় হিসাব আপডেটের রিমাইন্ডার পাঠায়"
            }

            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET_ALERT,
                "বাজেট সতর্কতা",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "খরচ বাজেটের সীমা অতিক্রম করলে তাৎক্ষণিক সতর্কতা পাঠায়"
                enableVibration(true)
            }

            notificationManager.createNotificationChannel(reminderChannel)
            notificationManager.createNotificationChannel(budgetChannel)
        }
    }

    private const val WORK_TAG_DAILY_REMINDER = "work_daily_reminder_10pm"

    /**
     * Schedule recurring notification using WorkManager (every other day / periodic at 10:00 PM).
     * Complies 100% with Google Play Store policies without requiring SCHEDULE_EXACT_ALARM.
     */
    fun scheduleDailyReminder(context: Context) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 22) // 10:00 PM
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val initialDelayMillis = target.timeInMillis - now.timeInMillis

        // Periodic work every 48 hours (alternate days) or 24 hours at 10 PM
        val reminderWork = androidx.work.PeriodicWorkRequestBuilder<DailyReminderWorker>(
            48, java.util.concurrent.TimeUnit.HOURS
        )
            .setInitialDelay(initialDelayMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
            .addTag(WORK_TAG_DAILY_REMINDER)
            .build()

        androidx.work.WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_TAG_DAILY_REMINDER,
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            reminderWork
        )
    }

    fun cancelDailyReminder(context: Context) {
        androidx.work.WorkManager.getInstance(context).cancelUniqueWork(WORK_TAG_DAILY_REMINDER)
    }

    /**
     * Dispatch instant budget crossed alert notification
     */
    fun sendBudgetAlertNotification(
        context: Context,
        category: String,
        spentAmount: Double,
        budgetAmount: Double,
        currencySymbol: String = "৳"
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val percentage = ((spentAmount / budgetAmount) * 100).toInt()

        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET_ALERT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("⚠️ বাজেট সতর্কতা! খরচ সীমা অতিক্রম করেছে")
            .setContentText("আপনার '$category' বাজেটের $percentage% খরচ হয়েছে ($currencySymbol${spentAmount.toInt()} / $currencySymbol${budgetAmount.toInt()})")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("সতর্কতা: '$category' খাতে আপনার নির্ধারিত বাজেট ছিল $currencySymbol${budgetAmount.toInt()}, কিন্তু মোট খরচ হয়েছে $currencySymbol${spentAmount.toInt()} ($percentage%)। অপ্রয়োজনীয় খরচ নিয়ন্ত্রণ করুন।")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID_BUDGET + category.hashCode(), notification)
    }

    fun sendDailyReminderNotification(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_DAILY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_REMINDER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Money Manager BD — আজকের হিসাব")
            .setContentText("আজকের হিসাব আপডেট করেছেন? আপনার দৈনন্দিন আয়-ব্যয় রেকর্ড করুন।")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("আজকের সকল আয় ও ব্যয় কি লিপিবদ্ধ করেছেন? আর্থিক স্বচ্ছতা বজায় রাখতে এখনই হিসাব খাতা আপডেট করুন।")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID_DAILY, notification)
    }
}
