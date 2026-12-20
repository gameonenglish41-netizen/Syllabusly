package com.example.domain

import com.example.data.db.ChapterEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.TopicEntity
import com.example.data.db.UserProfileEntity
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Rule-based syllabus progress, deadline countdown, streak, and smart planning engine.
 * All metrics are calculated dynamically from persisted Room records with zero mock numbers.
 */
object PlanningEngine {

    const val MIN_VALID_SESSION_SECONDS = 60L

    fun computeCountdown(deadlineEpochDay: Long, todayEpochDay: Long): CountdownInfo {
        val days = deadlineEpochDay - todayEpochDay
        val (headline, subtitle, urgency) = when {
            days > 14 -> Triple(
                "$days days to go!",
                "Steady daily progress keeps exam season stress-free.",
                CountdownUrgency.CALM
            )
            days > 7 -> Triple(
                "$days days to go!",
                "You're entering the home stretch. Stay consistent.",
                CountdownUrgency.APPROACHING
            )
            days > 3 -> Triple(
                "$days more days to go!",
                "Review priority chapters and lock in your daily target.",
                CountdownUrgency.APPROACHING
            )
            days in 2..3 -> Triple(
                "$days more days to go!",
                "Your syllabus deadline is approaching fast.",
                CountdownUrgency.URGENT
            )
            days == 1L -> Triple(
                "Tomorrow is your deadline!",
                "Focus on finishing key remaining topics and revising.",
                CountdownUrgency.URGENT
            )
            days == 0L -> Triple(
                "Your deadline is today!",
                "Wrap up final topics and celebrate how far you've come.",
                CountdownUrgency.TODAY
            )
            else -> Triple(
                "Your deadline has passed.",
                "Overdue by ${-days} day${if (-days == 1L) "" else "s"}. Update your target date to replan.",
                CountdownUrgency.OVERDUE
            )
        }
        return CountdownInfo(
            deadlineEpochDay = deadlineEpochDay,
            daysRemaining = days,
            headline = headline,
            subtitle = subtitle,
            urgency = urgency
        )
    }

    fun computeSubjectProgressList(
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        topics: List<TopicEntity>,
        sessions: List<StudySessionEntity>,
    ): List<SubjectProgress> {
        val chaptersBySubject = chapters.groupBy { it.subjectId }
        val topicsByChapter = topics.groupBy { it.chapterId }
        val studySecondsBySubject = sessions
            .filter { it.subjectId != null }
            .groupBy { it.subjectId!! }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        return subjects.sortedWith(compareBy<SubjectEntity> { it.sortOrder }.thenBy { it.name })
            .map { subject ->
                val subjectChapters = (chaptersBySubject[subject.id] ?: emptyList())
                    .sortedWith(compareBy<ChapterEntity> { it.sortOrder }.thenBy { it.id })

                val chapterProgressList = subjectChapters.map { chapter ->
                    val chTopics = (topicsByChapter[chapter.id] ?: emptyList())
                        .sortedWith(compareBy<TopicEntity> { it.sortOrder }.thenBy { it.id })
                    val completedCount = chTopics.count {
                        TopicStatus.fromName(it.status) == TopicStatus.COMPLETED
                    }
                    val inProgressCount = chTopics.count {
                        TopicStatus.fromName(it.status) == TopicStatus.IN_PROGRESS
                    }
                    val remainingCount = (chTopics.size - completedCount).coerceAtLeast(0)
                    val fraction = if (chTopics.isEmpty()) {
                        0f
                    } else {
                        (completedCount.toFloat() + inProgressCount * 0.35f) / chTopics.size.toFloat()
                    }.coerceIn(0f, 1f)
                    val isCompleted = chTopics.isNotEmpty() && completedCount == chTopics.size
                    val estRemMin = if (chTopics.isEmpty()) {
                        chapter.estimatedMinutes
                    } else {
                        chTopics.filter { TopicStatus.fromName(it.status) != TopicStatus.COMPLETED }
                            .sumOf { topic ->
                                val base = if (topic.estimatedMinutes > 0) topic.estimatedMinutes else 30
                                val diffFactor = Difficulty.fromName(topic.difficulty).weight
                                val statusFactor = if (TopicStatus.fromName(topic.status) == TopicStatus.IN_PROGRESS) 0.5f else 1f
                                (base * diffFactor * statusFactor).roundToInt()
                            }
                    }
                    ChapterProgress(
                        chapter = chapter,
                        topics = chTopics,
                        totalTopics = chTopics.size,
                        completedTopics = completedCount,
                        inProgressTopics = inProgressCount,
                        remainingTopics = remainingCount,
                        completionFraction = fraction,
                        isCompleted = isCompleted,
                        estimatedRemainingMinutes = estRemMin
                    )
                }

                val totalTopics = chapterProgressList.sumOf { it.totalTopics }
                val completedTopics = chapterProgressList.sumOf { it.completedTopics }
                val inProgressTopics = chapterProgressList.sumOf { it.inProgressTopics }
                val remainingTopics = (totalTopics - completedTopics).coerceAtLeast(0)
                val completedChapters = chapterProgressList.count { it.isCompleted }
                val remainingChapters = (chapterProgressList.size - completedChapters).coerceAtLeast(0)

                val subjectFraction = when {
                    totalTopics > 0 -> (completedTopics.toFloat() / totalTopics.toFloat()).coerceIn(0f, 1f)
                    chapterProgressList.isNotEmpty() -> completedChapters.toFloat() / chapterProgressList.size.toFloat()
                    else -> 0f
                }

                SubjectProgress(
                    subject = subject,
                    chapters = chapterProgressList,
                    totalChapters = chapterProgressList.size,
                    completedChapters = completedChapters,
                    remainingChapters = remainingChapters,
                    totalTopics = totalTopics,
                    completedTopics = completedTopics,
                    inProgressTopics = inProgressTopics,
                    remainingTopics = remainingTopics,
                    completionFraction = subjectFraction,
                    studySecondsTotal = studySecondsBySubject[subject.id] ?: 0L,
                    estimatedRemainingMinutes = chapterProgressList.sumOf { it.estimatedRemainingMinutes }
                )
            }
    }

    fun computeDashboardStats(
        profile: UserProfileEntity,
        subjectProgress: List<SubjectProgress>,
        sessions: List<StudySessionEntity>,
        todayEpochDay: Long,
    ): DashboardStats {
        val totalSubjects = subjectProgress.size
        val totalChapters = subjectProgress.sumOf { it.totalChapters }
        val completedChapters = subjectProgress.sumOf { it.completedChapters }
        val remainingChapters = (totalChapters - completedChapters).coerceAtLeast(0)
        val totalTopics = subjectProgress.sumOf { it.totalTopics }
        val completedTopics = subjectProgress.sumOf { it.completedTopics }
        val inProgressTopics = subjectProgress.sumOf { it.inProgressTopics }
        val remainingTopics = (totalTopics - completedTopics).coerceAtLeast(0)

        val overallFraction = when {
            totalTopics > 0 -> completedTopics.toFloat() / totalTopics.toFloat()
            totalChapters > 0 -> completedChapters.toFloat() / totalChapters.toFloat()
            else -> 0f
        }.coerceIn(0f, 1f)

        val todaySeconds = sessions.filter { it.dateEpochDay == todayEpochDay }.sumOf { it.durationSeconds }
        val weeklySeconds = sessions.filter { it.dateEpochDay in (todayEpochDay - 6)..todayEpochDay }.sumOf { it.durationSeconds }
        val monthlySeconds = sessions.filter { it.dateEpochDay in (todayEpochDay - 29)..todayEpochDay }.sumOf { it.durationSeconds }
        val totalSeconds = sessions.sumOf { it.durationSeconds }
        val dailyTargetSeconds = (profile.dailyTargetMinutes.coerceAtLeast(15)) * 60L
        val daysRemaining = profile.syllabusDeadlineEpochDay - todayEpochDay

        val (message, onTrack) = generateProgressMessage(
            totalTopics = totalTopics,
            totalChapters = totalChapters,
            completedChapters = completedChapters,
            remainingChapters = remainingChapters,
            overallFraction = overallFraction,
            daysRemaining = daysRemaining,
            todaySeconds = todaySeconds,
            dailyTargetSeconds = dailyTargetSeconds
        )

        return DashboardStats(
            overallCompletionFraction = overallFraction,
            totalSubjects = totalSubjects,
            totalChapters = totalChapters,
            completedChapters = completedChapters,
            remainingChapters = remainingChapters,
            totalTopics = totalTopics,
            completedTopics = completedTopics,
            inProgressTopics = inProgressTopics,
            remainingTopics = remainingTopics,
            todayStudySeconds = todaySeconds,
            weeklyStudySeconds = weeklySeconds,
            monthlyStudySeconds = monthlySeconds,
            totalStudySeconds = totalSeconds,
            dailyTargetSeconds = dailyTargetSeconds,
            progressMessage = message,
            isAheadOrOnTrack = onTrack
        )
    }

    fun generateProgressMessage(
        totalTopics: Int,
        totalChapters: Int,
        completedChapters: Int,
        remainingChapters: Int,
        overallFraction: Float,
        daysRemaining: Long,
        todaySeconds: Long,
        dailyTargetSeconds: Long,
    ): Pair<String, Boolean> {
        if (totalChapters == 0) {
            return "Add your CBSE subjects and chapters to unlock smart progress tracking." to true
        }
        if (totalTopics > 0 && overallFraction >= 1f) {
            return "Syllabus complete! Time to revise weak chapters and practice sample papers." to true
        }
        if (remainingChapters in 1..3 && completedChapters > 0) {
            return "Only $remainingChapters chapter${if (remainingChapters == 1) "" else "s"} left! Your finish line is in sight." to true
        }
        if (overallFraction >= 0.85f) {
            return "Your syllabus is almost complete! Keep up the steady momentum." to true
        }
        if (daysRemaining <= 0 && remainingChapters > 0) {
            return "Deadline reached with $remainingChapters chapter${if (remainingChapters == 1) "" else "s"} left. Update your target date and focus on essentials." to false
        }
        if (daysRemaining > 0 && remainingChapters > daysRemaining * 2) {
            return "You're behind your target pace. Focus on high-priority chapters today to catch up." to false
        }
        if (todaySeconds >= dailyTargetSeconds && dailyTargetSeconds > 0) {
            return "Daily target achieved! You're doing great — keep going." to true
        }
        if (daysRemaining in 1..14 && overallFraction < 0.6f) {
            return "You're slightly behind your target. Let's catch up with one focused session." to false
        }
        return "You're doing great! Consistent small sessions beat last-minute cramming." to true
    }

    fun computeStreaks(sessions: List<StudySessionEntity>, todayEpochDay: Long): StreakStats {
        val activeDays = sessions
            .groupBy { it.dateEpochDay }
            .filterValues { list -> list.sumOf { it.durationSeconds } >= MIN_VALID_SESSION_SECONDS }
            .keys
            .sorted()

        if (activeDays.isEmpty()) {
            return StreakStats(
                currentStreak = 0,
                longestStreak = 0,
                totalActiveDays = 0,
                weeklyActiveDays = 0,
                studiedToday = false,
                weeklyConsistencyPercent = 0,
                achievements = emptyList()
            )
        }

        val activeSet = activeDays.toSet()
        val studiedToday = todayEpochDay in activeSet

        var currentStreak = 0
        var cursor = if (studiedToday) todayEpochDay else todayEpochDay - 1
        while (cursor in activeSet) {
            currentStreak++
            cursor--
        }

        var longestStreak = 1
        var run = 1
        for (i in 1 until activeDays.size) {
            if (activeDays[i] == activeDays[i - 1] + 1) {
                run++
                if (run > longestStreak) longestStreak = run
            } else {
                run = 1
            }
        }

        val weeklyActiveDays = (0..6).count { (todayEpochDay - it) in activeSet }
        val weeklyConsistency = ((weeklyActiveDays / 7f) * 100f).roundToInt()

        val achievements = buildList {
            if (activeDays.isNotEmpty()) add("First Session")
            if (currentStreak >= 3 || longestStreak >= 3) add("3-Day Rhythm")
            if (currentStreak >= 7 || longestStreak >= 7) add("7-Day Scholar")
            if (currentStreak >= 14 || longestStreak >= 14) add("Fortnight Focus")
            val totalHours = sessions.sumOf { it.durationSeconds } / 3600L
            if (totalHours >= 10) add("10 Hours Logged")
            if (totalHours >= 50) add("50-Hour Milestone")
            if (weeklyActiveDays >= 5) add("Consistent Week")
        }

        return StreakStats(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            totalActiveDays = activeDays.size,
            weeklyActiveDays = weeklyActiveDays,
            studiedToday = studiedToday,
            weeklyConsistencyPercent = weeklyConsistency,
            achievements = achievements
        )
    }

    fun generatePlannerSummary(
        profile: UserProfileEntity,
        subjectProgress: List<SubjectProgress>,
        todayEpochDay: Long,
    ): PlannerSummary {
        val daysRemaining = profile.syllabusDeadlineEpochDay - todayEpochDay
        val effectiveDays = daysRemaining.coerceAtLeast(1L)
        val remainingChapters = subjectProgress.sumOf { it.remainingChapters }
        val remainingTopics = subjectProgress.sumOf { it.remainingTopics }
        val remainingMinutes = subjectProgress.sumOf { it.estimatedRemainingMinutes }
        val remainingHours = remainingMinutes / 60.0
        val availableDailyMinutes = profile.dailyTargetMinutes.coerceAtLeast(30)
        val totalAvailableHours = (availableDailyMinutes * effectiveDays) / 60.0

        val chaptersPerDay = if (remainingChapters == 0) 0.0 else remainingChapters.toDouble() / effectiveDays.toDouble()
        val topicsPerDay = if (remainingTopics == 0) 0.0 else remainingTopics.toDouble() / effectiveDays.toDouble()
        val isRealistic = remainingHours <= totalAvailableHours * 1.15 && chaptersPerDay <= 3.0

        val insights = mutableListOf<String>()
        if (subjectProgress.isEmpty()) {
            return PlannerSummary(
                daysRemaining = daysRemaining,
                chaptersPerDayRequired = 0.0,
                topicsPerDayRequired = 0.0,
                estimatedRemainingHours = 0.0,
                isPaceRealistic = true,
                headline = "Your syllabus plan starts here",
                insights = listOf("Add your subjects, chapters, and topics in Syllabus to generate personalized daily targets."),
                recommendedToday = emptyList()
            )
        }

        if (remainingChapters == 0 && remainingTopics == 0 && subjectProgress.any { it.totalChapters > 0 }) {
            insights.add("All chapters are marked complete! Focus on timed mock tests and quick revision notes.")
            return PlannerSummary(
                daysRemaining = daysRemaining,
                chaptersPerDayRequired = 0.0,
                topicsPerDayRequired = 0.0,
                estimatedRemainingHours = 0.0,
                isPaceRealistic = true,
                headline = "Ready for revision",
                insights = insights,
                recommendedToday = emptyList()
            )
        }

        if (remainingChapters > 0) {
            val rounded = ceil(chaptersPerDay).toInt()
            if (daysRemaining <= 0) {
                insights.add("Your deadline has passed with $remainingChapters chapter${if (remainingChapters == 1) "" else "s"} remaining. Extend your deadline in Settings or Planner to build a realistic schedule.")
            } else if (chaptersPerDay > 2.5) {
                insights.add("Your current pace needs ~${String.format(Locale.US, "%.1f", chaptersPerDay)} chapters/day — too heavy for one schedule. Prioritize High-priority chapters or adjust your deadline.")
            } else {
                insights.add("Complete approximately $rounded chapter${if (rounded == 1) "" else "s"} per day to finish before your deadline.")
            }
        }

        val laggingSubject = subjectProgress
            .filter { it.totalChapters > 0 && it.completionFraction < 0.7f }
            .maxByOrNull {
                val prioWeight = Priority.fromName(it.subject.priority).weight
                (1f - it.completionFraction) * prioWeight
            }
        if (laggingSubject != null) {
            insights.add("Your ${laggingSubject.subject.name} syllabus needs more attention (${laggingSubject.completionPercent}% done).")
        }

        val hardPendingChapters = subjectProgress.sumOf { sp ->
            sp.chapters.count { !it.isCompleted && Difficulty.fromName(it.chapter.difficulty) == Difficulty.HARD }
        }
        if (hardPendingChapters > 0) {
            insights.add("Consider distributing $hardPendingChapters hard chapter${if (hardPendingChapters == 1) "" else "s"} across multiple shorter sessions.")
        }

        if (!isRealistic && daysRemaining > 0) {
            insights.add(
                "Estimated remaining work (${formatHoursDecimal(remainingHours)}) exceeds available time (${formatHoursDecimal(totalAvailableHours)}). Consider adding ${
                    ((remainingMinutes / effectiveDays) - availableDailyMinutes).coerceAtLeast(15)
                } min/day or revising your deadline."
            )
        }

        // Build prioritized recommendations capped to daily available time (never impossible schedules)
        val candidates = mutableListOf<Pair<Double, RecommendedItem>>()
        subjectProgress.forEach { sp ->
            val subjectDeadlineUrgency = sp.subject.deadlineEpochDay?.let { dl ->
                val d = dl - todayEpochDay
                when {
                    d <= 0 -> 40.0
                    d <= 7 -> 28.0
                    d <= 21 -> 14.0
                    else -> 4.0
                }
            } ?: 0.0
            val subjectPrio = Priority.fromName(sp.subject.priority).weight * 8.0

            sp.chapters.filter { !it.isCompleted }.forEach { cp ->
                val chDeadlineUrgency = cp.chapter.deadlineEpochDay?.let { dl ->
                    val d = dl - todayEpochDay
                    when {
                        d <= 0 -> 45.0
                        d <= 5 -> 30.0
                        d <= 14 -> 15.0
                        else -> 5.0
                    }
                } ?: 0.0
                val chPrio = Priority.fromName(cp.chapter.priority).weight * 6.0

                val pendingTopics = cp.topics.filter { TopicStatus.fromName(it.status) != TopicStatus.COMPLETED }
                if (pendingTopics.isNotEmpty()) {
                    pendingTopics.take(2).forEach { topic ->
                        val isInProgress = TopicStatus.fromName(topic.status) == TopicStatus.IN_PROGRESS
                        val diff = Difficulty.fromName(topic.difficulty)
                        val prio = Priority.fromName(topic.priority)
                        val score = subjectPrio + chPrio + prio.weight * 5.0 +
                            subjectDeadlineUrgency + chDeadlineUrgency +
                            (if (isInProgress) 18.0 else 0.0) +
                            (1f - sp.completionFraction) * 10.0

                        val reason = when {
                            isInProgress -> "In progress — finish to build momentum"
                            cp.chapter.deadlineEpochDay != null && cp.chapter.deadlineEpochDay - todayEpochDay <= 7 -> "Chapter deadline approaching"
                            sp.subject.deadlineEpochDay != null && sp.subject.deadlineEpochDay - todayEpochDay <= 7 -> "Subject deadline soon"
                            prio == Priority.HIGH -> "High-priority topic"
                            diff == Difficulty.HARD -> "Tackle tough concepts fresh"
                            else -> "Steady syllabus progress"
                        }

                        candidates.add(
                            score to RecommendedItem(
                                subjectId = sp.subject.id,
                                subjectName = sp.subject.name,
                                subjectColorHex = sp.subject.colorHex,
                                chapterId = cp.chapter.id,
                                chapterName = cp.chapter.name,
                                topicId = topic.id,
                                topicName = topic.name,
                                priority = prio,
                                difficulty = diff,
                                estimatedMinutes = topic.estimatedMinutes.coerceAtLeast(15),
                                reason = reason
                            )
                        )
                    }
                } else {
                    val diff = Difficulty.fromName(cp.chapter.difficulty)
                    val prio = Priority.fromName(cp.chapter.priority)
                    val score = subjectPrio + chPrio + subjectDeadlineUrgency + chDeadlineUrgency +
                        (1f - sp.completionFraction) * 10.0
                    candidates.add(
                        score to RecommendedItem(
                            subjectId = sp.subject.id,
                            subjectName = sp.subject.name,
                            subjectColorHex = sp.subject.colorHex,
                            chapterId = cp.chapter.id,
                            chapterName = cp.chapter.name,
                            topicId = null,
                            topicName = null,
                            priority = prio,
                            difficulty = diff,
                            estimatedMinutes = cp.chapter.estimatedMinutes.coerceAtLeast(30),
                            reason = "Add topics or start studying this chapter"
                        )
                    )
                }
            }
        }

        val recommended = mutableListOf<RecommendedItem>()
        var accumulatedMinutes = 0
        val maxMinutes = (availableDailyMinutes * 1.15).roundToInt().coerceAtLeast(45)
        for ((_, item) in candidates.sortedByDescending { it.first }) {
            if (recommended.size >= 5) break
            if (recommended.isNotEmpty() && accumulatedMinutes + item.estimatedMinutes > maxMinutes) continue
            recommended.add(item)
            accumulatedMinutes += item.estimatedMinutes
        }

        if (recommended.isNotEmpty()) {
            insights.add(0, "Complete ${recommended.size} focused item${if (recommended.size == 1) "" else "s"} (~${formatMinutes(accumulatedMinutes)}) today.")
        }

        val headline = when {
            daysRemaining <= 0 -> "Time to replan"
            !isRealistic -> "Pace needs adjustment"
            remainingChapters <= 3 -> "Final push ahead"
            else -> "Balanced plan ready"
        }

        return PlannerSummary(
            daysRemaining = daysRemaining,
            chaptersPerDayRequired = chaptersPerDay,
            topicsPerDayRequired = topicsPerDay,
            estimatedRemainingHours = remainingHours,
            isPaceRealistic = isRealistic,
            headline = headline,
            insights = insights.distinct().take(4),
            recommendedToday = recommended
        )
    }

    fun computeWeeklyChart(
        sessions: List<StudySessionEntity>,
        todayEpochDay: Long,
        days: Int = 7,
    ): List<DailyStudyPoint> {
        val byDay = sessions.groupBy { it.dateEpochDay }
            .mapValues { (_, list) -> (list.sumOf { it.durationSeconds } / 60L).toInt() }
        return ((days - 1) downTo 0).map { offset ->
            val day = todayEpochDay - offset
            DailyStudyPoint(
                epochDay = day,
                label = if (offset == 0) "Today" else EpochDayHelper.dayOfWeekShort(day),
                totalMinutes = byDay[day] ?: 0,
                isToday = offset == 0
            )
        }
    }

    fun computeSubjectTimeStats(subjectProgress: List<SubjectProgress>): List<SubjectTimeStat> {
        val total = subjectProgress.sumOf { it.studySecondsTotal }.coerceAtLeast(1L)
        return subjectProgress
            .sortedByDescending { it.studySecondsTotal }
            .map { sp ->
                SubjectTimeStat(
                    subjectId = sp.subject.id,
                    subjectName = sp.subject.name,
                    colorHex = sp.subject.colorHex,
                    totalSeconds = sp.studySecondsTotal,
                    shareFraction = if (sp.studySecondsTotal == 0L) 0f else sp.studySecondsTotal.toFloat() / total.toFloat(),
                    completionFraction = sp.completionFraction
                )
            }
    }

    fun computeDeadlineItems(
        profile: UserProfileEntity,
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        todayEpochDay: Long,
    ): List<DeadlineItem> {
        val items = mutableListOf<DeadlineItem>()
        items.add(
            DeadlineItem(
                id = "syllabus_main",
                title = "Syllabus Completion",
                subtitle = "Class ${profile.cbseClass} • ${profile.academicSession}",
                type = DeadlineType.SYLLABUS,
                deadlineEpochDay = profile.syllabusDeadlineEpochDay,
                daysRemaining = profile.syllabusDeadlineEpochDay - todayEpochDay,
                colorHex = "#10B981"
            )
        )
        val subjectMap = subjects.associateBy { it.id }
        subjects.filter { it.deadlineEpochDay != null }.forEach { s ->
            val dl = s.deadlineEpochDay!!
            items.add(
                DeadlineItem(
                    id = "subject_${s.id}",
                    title = s.name,
                    subtitle = "Subject deadline",
                    type = DeadlineType.SUBJECT,
                    deadlineEpochDay = dl,
                    daysRemaining = dl - todayEpochDay,
                    colorHex = s.colorHex,
                    entityId = s.id
                )
            )
        }
        chapters.filter { it.deadlineEpochDay != null }.forEach { ch ->
            val dl = ch.deadlineEpochDay!!
            val subj = subjectMap[ch.subjectId]
            items.add(
                DeadlineItem(
                    id = "chapter_${ch.id}",
                    title = ch.name,
                    subtitle = subj?.name ?: "Chapter deadline",
                    type = DeadlineType.CHAPTER,
                    deadlineEpochDay = dl,
                    daysRemaining = dl - todayEpochDay,
                    colorHex = subj?.colorHex ?: SubjectColorPalette.defaultHex,
                    entityId = ch.id
                )
            )
        }
        return items.sortedBy { it.deadlineEpochDay }
    }

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val h = safe / 3600L
        val m = (safe % 3600L) / 60L
        val s = safe % 60L
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            m > 0 -> "${m}m"
            else -> "${s}s"
        }
    }

    fun formatMinutes(minutes: Int): String = formatDuration(minutes.coerceAtLeast(0) * 60L)

    fun formatHoursDecimal(hours: Double): String =
        if (hours < 10.0) String.format(Locale.US, "%.1f hrs", hours)
        else String.format(Locale.US, "%.0f hrs", hours)

    fun formatTimerClock(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val h = safe / 3600L
        val m = (safe % 3600L) / 60L
        val s = safe % 60L
        return if (h > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun formatCountdownBadge(daysRemaining: Long): String = when {
        daysRemaining > 1 -> "$daysRemaining days left"
        daysRemaining == 1L -> "Tomorrow"
        daysRemaining == 0L -> "Today"
        else -> "${-daysRemaining}d overdue"
    }
}
