package com.example.domain

import androidx.compose.ui.graphics.Color
import com.example.data.db.ChapterEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.TopicEntity

enum class TopicStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    companion object {
        fun fromName(value: String): TopicStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NOT_STARTED
    }
}

enum class Difficulty(val label: String, val weight: Float) {
    EASY("Easy", 0.85f),
    MEDIUM("Medium", 1.0f),
    HARD("Hard", 1.4f);

    companion object {
        fun fromName(value: String): Difficulty =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MEDIUM
    }
}

enum class Priority(val label: String, val weight: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3);

    companion object {
        fun fromName(value: String): Priority =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MEDIUM
    }
}

data class SubjectColorOption(val name: String, val hex: String) {
    val color: Color get() = parseSubjectColor(hex)
}

object SubjectColorPalette {
    val options: List<SubjectColorOption> = listOf(
        SubjectColorOption("Emerald", "#10B981"),
        SubjectColorOption("Sky", "#3B82F6"),
        SubjectColorOption("Indigo", "#6366F1"),
        SubjectColorOption("Violet", "#8B5CF6"),
        SubjectColorOption("Fuchsia", "#D946EF"),
        SubjectColorOption("Rose", "#F43F5E"),
        SubjectColorOption("Coral", "#FB7185"),
        SubjectColorOption("Amber", "#F59E0B"),
        SubjectColorOption("Orange", "#F97316"),
        SubjectColorOption("Lime", "#84CC16"),
        SubjectColorOption("Teal", "#14B8A6"),
        SubjectColorOption("Cyan", "#06B6D4"),
    )

    val defaultHex: String = options.first().hex

    fun pickNextHex(existingCount: Int): String = options[existingCount % options.size].hex
}

fun parseSubjectColor(hex: String, fallback: Color = Color(0xFF10B981)): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val normalized = when (cleaned.length) {
            6 -> "FF$cleaned"
            8 -> cleaned
            else -> return fallback
        }
        Color(normalized.toLong(16).toInt())
    } catch (_: Exception) {
        fallback
    }
}

fun isValidHexColor(input: String): Boolean {
    val cleaned = input.trim().removePrefix("#")
    return cleaned.length == 6 && cleaned.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
}

data class ChapterProgress(
    val chapter: ChapterEntity,
    val topics: List<TopicEntity>,
    val totalTopics: Int,
    val completedTopics: Int,
    val inProgressTopics: Int,
    val remainingTopics: Int,
    val completionFraction: Float,
    val isCompleted: Boolean,
    val estimatedRemainingMinutes: Int,
) {
    val completionPercent: Int get() = (completionFraction * 100f).toInt().coerceIn(0, 100)
}

data class SubjectProgress(
    val subject: SubjectEntity,
    val chapters: List<ChapterProgress>,
    val totalChapters: Int,
    val completedChapters: Int,
    val remainingChapters: Int,
    val totalTopics: Int,
    val completedTopics: Int,
    val inProgressTopics: Int,
    val remainingTopics: Int,
    val completionFraction: Float,
    val studySecondsTotal: Long,
    val estimatedRemainingMinutes: Int,
) {
    val completionPercent: Int get() = (completionFraction * 100f).toInt().coerceIn(0, 100)
    val accentColor: Color get() = parseSubjectColor(subject.colorHex)
}

enum class CountdownUrgency {
    CALM,
    APPROACHING,
    URGENT,
    TODAY,
    OVERDUE
}

data class CountdownInfo(
    val deadlineEpochDay: Long,
    val daysRemaining: Long,
    val headline: String,
    val subtitle: String,
    val urgency: CountdownUrgency,
)

data class StreakStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalActiveDays: Int,
    val weeklyActiveDays: Int,
    val studiedToday: Boolean,
    val weeklyConsistencyPercent: Int,
    val achievements: List<String>,
)

data class RecommendedItem(
    val subjectId: Long,
    val subjectName: String,
    val subjectColorHex: String,
    val chapterId: Long,
    val chapterName: String,
    val topicId: Long?,
    val topicName: String?,
    val priority: Priority,
    val difficulty: Difficulty,
    val estimatedMinutes: Int,
    val reason: String,
) {
    val accentColor: Color get() = parseSubjectColor(subjectColorHex)
}

data class PlannerSummary(
    val daysRemaining: Long,
    val chaptersPerDayRequired: Double,
    val topicsPerDayRequired: Double,
    val estimatedRemainingHours: Double,
    val isPaceRealistic: Boolean,
    val headline: String,
    val insights: List<String>,
    val recommendedToday: List<RecommendedItem>,
)

data class DailyStudyPoint(
    val epochDay: Long,
    val label: String,
    val totalMinutes: Int,
    val isToday: Boolean,
)

data class SubjectTimeStat(
    val subjectId: Long,
    val subjectName: String,
    val colorHex: String,
    val totalSeconds: Long,
    val shareFraction: Float,
    val completionFraction: Float,
) {
    val accentColor: Color get() = parseSubjectColor(colorHex)
}

enum class DeadlineType(val label: String) {
    SYLLABUS("Overall Syllabus"),
    SUBJECT("Subject"),
    CHAPTER("Chapter")
}

data class DeadlineItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: DeadlineType,
    val deadlineEpochDay: Long,
    val daysRemaining: Long,
    val colorHex: String,
    val entityId: Long? = null,
) {
    val accentColor: Color get() = parseSubjectColor(colorHex)
}

data class DashboardStats(
    val overallCompletionFraction: Float,
    val totalSubjects: Int,
    val totalChapters: Int,
    val completedChapters: Int,
    val remainingChapters: Int,
    val totalTopics: Int,
    val completedTopics: Int,
    val inProgressTopics: Int,
    val remainingTopics: Int,
    val todayStudySeconds: Long,
    val weeklyStudySeconds: Long,
    val monthlyStudySeconds: Long,
    val totalStudySeconds: Long,
    val dailyTargetSeconds: Long,
    val progressMessage: String,
    val isAheadOrOnTrack: Boolean,
) {
    val overallCompletionPercent: Int get() = (overallCompletionFraction * 100f).toInt().coerceIn(0, 100)
    val todayTargetFraction: Float
        get() = if (dailyTargetSeconds <= 0L) 0f
        else (todayStudySeconds.toFloat() / dailyTargetSeconds.toFloat()).coerceIn(0f, 1f)
    val remainingTodaySeconds: Long get() = (dailyTargetSeconds - todayStudySeconds).coerceAtLeast(0L)
}
