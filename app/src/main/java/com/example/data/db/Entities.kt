package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.Difficulty
import com.example.domain.EpochDayHelper
import com.example.domain.Priority
import com.example.domain.SubjectColorPalette
import com.example.domain.TopicStatus

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val cbseClass: Int = 10,
    val academicSession: String = EpochDayHelper.defaultAcademicSession(),
    val schoolName: String = "",
    val dailyTargetMinutes: Int = 120,
    val reminderHour: Int = 17,
    val reminderMinute: Int = 0,
    val syllabusDeadlineEpochDay: Long = EpochDayHelper.todayEpochDay() + 60,
    val darkTheme: Boolean = true,
    val onboardingComplete: Boolean = false,
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val code: String = "",
    val colorHex: String = SubjectColorPalette.defaultHex,
    val priority: String = Priority.MEDIUM.name,
    val deadlineEpochDay: Long? = null,
    val notes: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId")]
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val difficulty: String = Difficulty.MEDIUM.name,
    val priority: String = Priority.MEDIUM.name,
    val estimatedMinutes: Int = 90,
    val deadlineEpochDay: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "topics",
    foreignKeys = [
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("chapterId"), Index("subjectId")]
)
data class TopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chapterId: Long,
    val subjectId: Long,
    val name: String,
    val status: String = TopicStatus.NOT_STARTED.name,
    val difficulty: String = Difficulty.MEDIUM.name,
    val priority: String = Priority.MEDIUM.name,
    val estimatedMinutes: Int = 30,
    val completedAt: Long? = null,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "study_sessions",
    indices = [Index(value = ["sessionKey"], unique = true), Index("dateEpochDay"), Index("subjectId")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionKey: String,
    val dateEpochDay: Long,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationSeconds: Long,
    val subjectId: Long? = null,
    val chapterId: Long? = null,
    val topicId: Long? = null,
    val subjectNameSnapshot: String = "",
    val subjectColorSnapshot: String = SubjectColorPalette.defaultHex,
    val chapterNameSnapshot: String = "",
    val topicNameSnapshot: String = "",
    val notes: String = "",
)

@Entity(
    tableName = "daily_tasks",
    indices = [Index("dateEpochDay"), Index("subjectId")]
)
data class DailyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val title: String,
    val subjectId: Long? = null,
    val chapterId: Long? = null,
    val topicId: Long? = null,
    val isCompleted: Boolean = false,
    val isAutoSuggested: Boolean = false,
    val estimatedMinutes: Int = 45,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notification_preferences")
data class NotificationPreferenceEntity(
    @PrimaryKey val id: Int = 1,
    val permissionPrompted: Boolean = false,
    val dailyStudyEnabled: Boolean = true,
    val deadlineCountdownEnabled: Boolean = true,
    val countdownDaysCsv: String = "7,5,3,2,1,0",
    val missedTargetEnabled: Boolean = true,
    val sessionReminderEnabled: Boolean = false,
    val streakReminderEnabled: Boolean = true,
    val completionEnabled: Boolean = true,
    val weeklySummaryEnabled: Boolean = true,
    val missedTargetHour: Int = 20,
    val missedTargetMinute: Int = 30,
)

@Entity(tableName = "timer_state")
data class TimerStateEntity(
    @PrimaryKey val id: Int = 1,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val startTimeMillis: Long = 0L,
    val lastResumeMillis: Long = 0L,
    val accumulatedSeconds: Long = 0L,
    val subjectId: Long? = null,
    val chapterId: Long? = null,
    val topicId: Long? = null,
    val notes: String = "",
    val sessionKey: String = "",
)
