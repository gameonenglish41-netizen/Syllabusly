package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.EpochDayHelper
import java.util.Calendar

enum class ReminderKind(val requestCode: Int, val notificationId: Int, val channelId: String) {
    DAILY_STUDY(1001, 2001, NotificationChannels.DAILY_STUDY),
    DEADLINE_COUNTDOWN(1002, 2002, NotificationChannels.DEADLINE_COUNTDOWN),
    MISSED_TARGET(1003, 2003, NotificationChannels.MISSED_TARGET),
    STUDY_SESSION(1004, 2004, NotificationChannels.STUDY_SESSION),
    STUDY_STREAK(1005, 2005, NotificationChannels.STUDY_STREAK),
    COMPLETION(1006, 2006, NotificationChannels.COMPLETION),
    WEEKLY_SUMMARY(1007, 2007, NotificationChannels.WEEKLY_SUMMARY),
}

object ReminderScheduler {
    const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
    private const val PREFS_DEDUPE = "syllabusly_notif_dedupe"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun rescheduleAll(
        context: Context,
        profile: UserProfileEntity,
        prefs: NotificationPreferenceEntity,
    ) {
        NotificationChannels.ensureAllCreated(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // Daily Study Reminder
        if (prefs.dailyStudyEnabled) {
            scheduleNextDaily(context, alarmManager, ReminderKind.DAILY_STUDY, profile.reminderHour, profile.reminderMinute)
        } else {
            cancel(context, alarmManager, ReminderKind.DAILY_STUDY)
        }

        // Deadline Countdown daily morning check (9:00 AM local)
        if (prefs.deadlineCountdownEnabled) {
            scheduleNextDaily(context, alarmManager, ReminderKind.DEADLINE_COUNTDOWN, 9, 0)
        } else {
            cancel(context, alarmManager, ReminderKind.DEADLINE_COUNTDOWN)
        }

        // Missed daily target check (default 8:30 PM local)
        if (prefs.missedTargetEnabled) {
            scheduleNextDaily(context, alarmManager, ReminderKind.MISSED_TARGET, prefs.missedTargetHour, prefs.missedTargetMinute)
        } else {
            cancel(context, alarmManager, ReminderKind.MISSED_TARGET)
        }

        // Optional next-session reminder (3 hours after daily study time, clamped to 21:00)
        if (prefs.sessionReminderEnabled) {
            val sessionHour = (profile.reminderHour + 3).coerceIn(10, 21)
            scheduleNextDaily(context, alarmManager, ReminderKind.STUDY_SESSION, sessionHour, profile.reminderMinute)
        } else {
            cancel(context, alarmManager, ReminderKind.STUDY_SESSION)
        }

        // Streak reminder (8:00 PM local)
        if (prefs.streakReminderEnabled) {
            scheduleNextDaily(context, alarmManager, ReminderKind.STUDY_STREAK, 20, 0)
        } else {
            cancel(context, alarmManager, ReminderKind.STUDY_STREAK)
        }

        // Weekly progress summary (Sunday 6:00 PM local)
        if (prefs.weeklySummaryEnabled) {
            scheduleNextWeekly(context, alarmManager, ReminderKind.WEEKLY_SUMMARY, Calendar.SUNDAY, 18, 0)
        } else {
            cancel(context, alarmManager, ReminderKind.WEEKLY_SUMMARY)
        }
    }

    private fun scheduleNextDaily(
        context: Context,
        alarmManager: AlarmManager,
        kind: ReminderKind,
        hour: Int,
        minute: Int,
    ) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val pi = pendingIntentFor(context, kind)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
    }

    private fun scheduleNextWeekly(
        context: Context,
        alarmManager: AlarmManager,
        kind: ReminderKind,
        dayOfWeek: Int,
        hour: Int,
        minute: Int,
    ) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }
        val pi = pendingIntentFor(context, kind)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
    }

    private fun cancel(context: Context, alarmManager: AlarmManager, kind: ReminderKind) {
        alarmManager.cancel(pendingIntentFor(context, kind))
    }

    private fun pendingIntentFor(context: Context, kind: ReminderKind): PendingIntent {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_KIND, kind.name)
        }
        return PendingIntent.getBroadcast(
            context,
            kind.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun shouldSendOncePerDay(context: Context, key: String, todayEpochDay: Long = EpochDayHelper.todayEpochDay()): Boolean {
        val sp = context.getSharedPreferences(PREFS_DEDUPE, Context.MODE_PRIVATE)
        val lastDay = sp.getLong(key, -1L)
        return lastDay != todayEpochDay
    }

    fun markSentToday(context: Context, key: String, todayEpochDay: Long = EpochDayHelper.todayEpochDay()) {
        val sp = context.getSharedPreferences(PREFS_DEDUPE, Context.MODE_PRIVATE)
        sp.edit().putLong(key, todayEpochDay).apply()
    }

    fun postNotification(
        context: Context,
        kind: ReminderKind,
        title: String,
        message: String,
        notificationIdOverride: Int = kind.notificationId,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        NotificationChannels.ensureAllCreated(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            kind.requestCode + 500,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, kind.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setPriority(
                if (kind == ReminderKind.DEADLINE_COUNTDOWN) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationIdOverride, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
