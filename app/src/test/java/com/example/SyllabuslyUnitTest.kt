package com.example

import com.example.data.db.ChapterEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.ChapterStatus
import com.example.domain.CountdownUrgency
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.domain.isValidHexColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyllabuslyUnitTest {

    @Test
    fun `countdown handles future tomorrow today and overdue accurately`() {
        val today = EpochDayHelper.toEpochDay(2026, 12, 20)

        val future = PlanningEngine.computeCountdown(today + 30, today)
        assertEquals(30L, future.daysRemaining)
        assertEquals("30 days to go!", future.headline)
        assertEquals(CountdownUrgency.CALM, future.urgency)

        val soon = PlanningEngine.computeCountdown(today + 3, today)
        assertEquals("3 more days to go!", soon.headline)
        assertEquals(CountdownUrgency.URGENT, soon.urgency)

        val tomorrow = PlanningEngine.computeCountdown(today + 1, today)
        assertEquals("Tomorrow is your deadline!", tomorrow.headline)

        val sameDay = PlanningEngine.computeCountdown(today, today)
        assertEquals("Your deadline is today!", sameDay.headline)
        assertEquals(CountdownUrgency.TODAY, sameDay.urgency)

        val overdue = PlanningEngine.computeCountdown(today - 2, today)
        assertEquals("Your deadline has passed.", overdue.headline)
        assertEquals(CountdownUrgency.OVERDUE, overdue.urgency)
    }

    @Test
    fun `epoch day round trip across leap year is exact`() {
        val d = EpochDayHelper.toEpochDay(2024, 2, 29)
        assertEquals(Triple(2024, 2, 29), EpochDayHelper.fromEpochDay(d))
        assertEquals(Triple(2024, 3, 1), EpochDayHelper.fromEpochDay(d + 1))
    }

    @Test
    fun `progress and planner calculate directly from chapters and color coded subjects`() {
        val today = EpochDayHelper.toEpochDay(2026, 12, 20)
        val profile = UserProfileEntity(name = "Riya", cbseClass = 10, dailyTargetMinutes = 120, syllabusDeadlineEpochDay = today + 10)
        val math = SubjectEntity(id = 1, name = "Mathematics", colorHex = "#3B82F6", priority = "HIGH")
        val ch1 = ChapterEntity(id = 10, subjectId = 1, name = "Quadratics", status = ChapterStatus.COMPLETED.name, difficulty = "HARD", priority = "HIGH")
        val ch2 = ChapterEntity(id = 11, subjectId = 1, name = "Polynomials", status = ChapterStatus.IN_PROGRESS.name, difficulty = "MEDIUM", priority = "MEDIUM")
        val sessions = listOf(
            StudySessionEntity(
                id = 1, sessionKey = "k1", dateEpochDay = today,
                startTimeMillis = 0L, endTimeMillis = 3600_000L, durationSeconds = 3600L,
                subjectId = 1, subjectNameSnapshot = "Mathematics", subjectColorSnapshot = "#3B82F6"
            )
        )

        val subjProgress = PlanningEngine.computeSubjectProgressList(listOf(math), listOf(ch1, ch2), sessions)
        assertEquals(1, subjProgress.size)
        assertEquals(50, subjProgress[0].completionPercent)
        assertEquals(1, subjProgress[0].completedChapters)
        assertEquals(1, subjProgress[0].inProgressChapters)
        assertEquals(1, subjProgress[0].remainingChapters)
        assertEquals(3600L, subjProgress[0].studySecondsTotal)

        val stats = PlanningEngine.computeDashboardStats(profile, subjProgress, sessions, today)
        assertEquals(50, stats.overallCompletionPercent)
        assertEquals(1, stats.completedChapters)
        assertEquals(1, stats.inProgressChapters)
        assertEquals(1, stats.remainingChapters)

        val plan = PlanningEngine.generatePlannerSummary(profile, subjProgress, today)
        assertTrue(plan.recommendedToday.isNotEmpty())
        assertEquals("#3B82F6", plan.recommendedToday.first().subjectColorHex)
        assertEquals("Polynomials", plan.recommendedToday.first().chapterName)
    }

    @Test
    fun `streak only counts days with valid study duration`() {
        val today = EpochDayHelper.toEpochDay(2026, 12, 20)
        val sessions = listOf(
            StudySessionEntity(sessionKey = "a", dateEpochDay = today, startTimeMillis = 0L, endTimeMillis = 120_000L, durationSeconds = 120L),
            StudySessionEntity(sessionKey = "b", dateEpochDay = today - 1, startTimeMillis = 0L, endTimeMillis = 180_000L, durationSeconds = 180L),
            StudySessionEntity(sessionKey = "c", dateEpochDay = today - 2, startTimeMillis = 0L, endTimeMillis = 10_000L, durationSeconds = 10L),
        )
        val streaks = PlanningEngine.computeStreaks(sessions, today)
        assertEquals(2, streaks.currentStreak)
        assertEquals(2, streaks.longestStreak)
        assertTrue(streaks.studiedToday)
    }

    @Test
    fun `hex color validator accepts valid 6 digit hex only`() {
        assertTrue(isValidHexColor("#10B981"))
        assertTrue(isValidHexColor("3b82f6"))
        assertFalse(isValidHexColor("#12345"))
        assertFalse(isValidHexColor("#ZZZZZZ"))
    }
}
