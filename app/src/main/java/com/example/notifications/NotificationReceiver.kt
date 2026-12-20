package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.SyllabuslyDatabase
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val kindName = intent?.getStringExtra(ReminderScheduler.EXTRA_REMINDER_KIND) ?: return
        val kind = ReminderKind.entries.firstOrNull { it.name == kindName } ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = SyllabuslyDatabase.getInstance(context)
                val profile = db.userProfileDao().getProfileOnce() ?: return@launch
                if (!profile.onboardingComplete) return@launch
                val prefs = db.notificationPreferenceDao().getOnce() ?: NotificationPreferenceEntity()
                val today = EpochDayHelper.todayEpochDay()

                val subjects = db.subjectDao().getAllOnce()
                val chapters = db.chapterDao().getAllOnce()
                val topics = db.topicDao().getAllOnce()
                val sessions = db.studySessionDao().getAllOnce()
                val progress = PlanningEngine.computeSubjectProgressList(subjects, chapters, topics, sessions)
                val stats = PlanningEngine.computeDashboardStats(profile, progress, sessions, today)
                val streaks = PlanningEngine.computeStreaks(sessions, today)

                when (kind) {
                    ReminderKind.DAILY_STUDY -> {
                        if (prefs.dailyStudyEnabled && ReminderScheduler.shouldSendOncePerDay(context, "daily_study", today)) {
                            ReminderScheduler.postNotification(
                                context,
                                kind,
                                "Time to study!",
                                "Your daily study target (${PlanningEngine.formatMinutes(profile.dailyTargetMinutes)}) is waiting. Start your study session now."
                            )
                            ReminderScheduler.markSentToday(context, "daily_study", today)
                        }
                    }

                    ReminderKind.DEADLINE_COUNTDOWN -> {
                        if (prefs.deadlineCountdownEnabled) {
                            val allowedDays = prefs.countdownDaysCsv.split(",")
                                .mapNotNull { it.trim().toLongOrNull() }
                                .toSet()
                            val daysLeft = profile.syllabusDeadlineEpochDay - today
                            if (daysLeft in allowedDays && stats.remainingChapters > 0) {
                                val key = "deadline_$daysLeft"
                                if (ReminderScheduler.shouldSendOncePerDay(context, key, today)) {
                                    val title = when (daysLeft) {
                                        0L -> "Your syllabus deadline is today!"
                                        1L -> "Only 1 day to go!"
                                        else -> "Only $daysLeft days to go!"
                                    }
                                    val msg = "Your syllabus deadline is approaching. You still have ${stats.remainingChapters} chapter${if (stats.remainingChapters == 1) "" else "s"} remaining. Check your study plan."
                                    ReminderScheduler.postNotification(context, kind, title, msg)
                                    ReminderScheduler.markSentToday(context, key, today)
                                }
                            }
                        }
                    }

                    ReminderKind.MISSED_TARGET -> {
                        if (prefs.missedTargetEnabled &&
                            stats.todayStudySeconds < stats.dailyTargetSeconds &&
                            ReminderScheduler.shouldSendOncePerDay(context, "missed_target", today)
                        ) {
                            val studiedStr = PlanningEngine.formatDuration(stats.todayStudySeconds)
                            val targetStr = PlanningEngine.formatDuration(stats.dailyTargetSeconds)
                            ReminderScheduler.postNotification(
                                context,
                                kind,
                                "Daily target not completed.",
                                "You studied $studiedStr today against your $targetStr target. Review your remaining tasks."
                            )
                            ReminderScheduler.markSentToday(context, "missed_target", today)
                        }
                    }

                    ReminderKind.STUDY_SESSION -> {
                        if (prefs.sessionReminderEnabled &&
                            stats.remainingChapters > 0 &&
                            ReminderScheduler.shouldSendOncePerDay(context, "session_reminder", today)
                        ) {
                            val plan = PlanningEngine.generatePlannerSummary(profile, progress, today)
                            val nextItem = plan.recommendedToday.firstOrNull()
                            val msg = if (nextItem != null) {
                                "Continue your progress with ${nextItem.subjectName}: ${nextItem.chapterName}."
                            } else {
                                "Open Syllabusly to pick your next chapter for a quick focused session."
                            }
                            ReminderScheduler.postNotification(context, kind, "Ready for your next session?", msg)
                            ReminderScheduler.markSentToday(context, "session_reminder", today)
                        }
                    }

                    ReminderKind.STUDY_STREAK -> {
                        if (prefs.streakReminderEnabled &&
                            !streaks.studiedToday &&
                            streaks.currentStreak > 0 &&
                            ReminderScheduler.shouldSendOncePerDay(context, "streak_reminder", today)
                        ) {
                            ReminderScheduler.postNotification(
                                context,
                                kind,
                                "Keep your streak alive!",
                                "Complete a study session today to maintain your ${streaks.currentStreak}-day study consistency."
                            )
                            ReminderScheduler.markSentToday(context, "streak_reminder", today)
                        }
                    }

                    ReminderKind.WEEKLY_SUMMARY -> {
                        if (prefs.weeklySummaryEnabled && ReminderScheduler.shouldSendOncePerDay(context, "weekly_summary", today)) {
                            val weeklyHours = PlanningEngine.formatDuration(stats.weeklyStudySeconds)
                            ReminderScheduler.postNotification(
                                context,
                                kind,
                                "Your weekly study report.",
                                "You studied $weeklyHours this week and have completed ${stats.completedChapters} of ${stats.totalChapters} chapters."
                            )
                            ReminderScheduler.markSentToday(context, "weekly_summary", today)
                        }
                    }

                    ReminderKind.COMPLETION -> Unit
                }

                // Schedule the next occurrence so alarms continue reliably
                ReminderScheduler.rescheduleAll(context, profile, prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
