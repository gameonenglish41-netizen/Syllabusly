package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R

object NotificationChannels {
    const val DAILY_STUDY = "syllabusly_daily_study"
    const val DEADLINE_COUNTDOWN = "syllabusly_deadline_countdown"
    const val MISSED_TARGET = "syllabusly_missed_target"
    const val STUDY_SESSION = "syllabusly_study_session"
    const val STUDY_STREAK = "syllabusly_study_streak"
    const val COMPLETION = "syllabusly_completion"
    const val WEEKLY_SUMMARY = "syllabusly_weekly_summary"

    fun ensureAllCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels = listOf(
            NotificationChannel(
                DAILY_STUDY,
                context.getString(R.string.channel_daily_study_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.channel_daily_study_desc) },
            NotificationChannel(
                DEADLINE_COUNTDOWN,
                context.getString(R.string.channel_deadline_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = context.getString(R.string.channel_deadline_desc) },
            NotificationChannel(
                MISSED_TARGET,
                context.getString(R.string.channel_missed_target_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.channel_missed_target_desc) },
            NotificationChannel(
                STUDY_SESSION,
                context.getString(R.string.channel_session_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.channel_session_desc) },
            NotificationChannel(
                STUDY_STREAK,
                context.getString(R.string.channel_streak_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.channel_streak_desc) },
            NotificationChannel(
                COMPLETION,
                context.getString(R.string.channel_completion_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.channel_completion_desc) },
            NotificationChannel(
                WEEKLY_SUMMARY,
                context.getString(R.string.channel_weekly_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = context.getString(R.string.channel_weekly_desc) },
        )
        manager.createNotificationChannels(channels)
    }
}
