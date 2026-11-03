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

    /**
     * Schedule a recurring daily alarm at 10:00 PM (22:00)
     */
    fun scheduleDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyReminderReceiver::class.java).apply {
            action = "com.example.moneymanager.DAILY_REMINDER"
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 22) // 10:00 PM
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            // If it is already past 10 PM today, schedule for tomorrow
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            alarmManager.setRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (_: SecurityException) {
            // In Android 12+, inexact repeating fallback
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        }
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
