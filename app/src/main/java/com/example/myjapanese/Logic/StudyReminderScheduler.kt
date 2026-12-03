package com.example.myjapanese.Logic

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.myjapanese.Data.AppSettings
import com.example.myjapanese.Data.LanguagePreferenceStore
import com.example.myjapanese.MainActivity
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.R

object StudyReminderScheduler {
    private const val CHANNEL_ID = "nihongo_daily_reminder"
    private const val CHANNEL_NAME = "Study Reminders"
    private const val NOTIFICATION_ID = 1001
    private const val REQUEST_CODE = 2001
    private const val PREFS_NAME = "myjapanese_reminder_prefs"
    private const val KEY_LAST_ACTIVE_MS = "last_active_ms"
    private const val INACTIVITY_DELAY_MS = 24L * 60L * 60L * 1000L

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminds you to practice if you haven't studied in over 24 hours."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun recordAppActivityAndReschedule(context: Context) {
        createNotificationChannel(context)
        val now = System.currentTimeMillis()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_ACTIVE_MS, now)
            .apply()

        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        if (!AppSettings.studyReminders) {
            cancelAlarm(context)
            return
        }
        scheduleAlarmAt(context, now + INACTIVITY_DELAY_MS)
    }

    /** Called when the reminder switch in Settings changes. */
    fun applyReminderSetting(context: Context) = recordAppActivityAndReschedule(context)

    private fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildReminderPendingIntent(context))
    }

    fun restoreAfterBoot(context: Context) {
        createNotificationChannel(context)
        AppSettings.init(context)
        if (!AppSettings.studyReminders) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastActive = prefs.getLong(KEY_LAST_ACTIVE_MS, System.currentTimeMillis())
        val targetTime = maxOf(System.currentTimeMillis() + 60_000L, lastActive + INACTIVITY_DELAY_MS)
        scheduleAlarmAt(context, targetTime)
    }

    private fun scheduleAlarmAt(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildReminderPendingIntent(context)
        alarmManager.cancel(pendingIntent)
        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    private fun buildReminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showReminderNotification(context: Context) {
        AppSettings.init(context)
        if (!AppSettings.studyReminders) return
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Remind the learner about the language they picked last
        val language = LanguagePreferenceStore(context).lastLanguage() ?: LearningLanguage.JAPANESE
        val quizName = when (language) {
            LearningLanguage.JAPANESE -> "Kana"
            LearningLanguage.KOREAN -> "Hangul"
            LearningLanguage.CHINESE -> "Hanzi"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Time for your ${language.label} practice! ${language.greeting}")
            .setContentText("It's been over a day—do a quick $quizName quiz to keep your mastery sharp.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            StudyReminderScheduler.restoreAfterBoot(context)
        } else {
            StudyReminderScheduler.showReminderNotification(context)
        }
    }
}