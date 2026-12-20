package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PdfReportData
import com.example.data.PdfReportExporter
import com.example.data.SyllabuslyRepository
import com.example.data.db.ChapterEntity
import com.example.data.db.DailyTaskEntity
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.SyllabuslyDatabase
import com.example.data.db.TimerStateEntity
import com.example.data.db.TopicEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.CountdownInfo
import com.example.domain.DailyStudyPoint
import com.example.domain.DashboardStats
import com.example.domain.DeadlineItem
import com.example.domain.Difficulty
import com.example.domain.EpochDayHelper
import com.example.domain.PlannerSummary
import com.example.domain.PlanningEngine
import com.example.domain.Priority
import com.example.domain.RecommendedItem
import com.example.domain.StreakStats
import com.example.domain.SubjectColorPalette
import com.example.domain.SubjectProgress
import com.example.domain.SubjectTimeStat
import com.example.domain.TopicStatus
import com.example.domain.isValidHexColor
import com.example.notifications.ReminderKind
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppTab(val label: String) {
    HOME("Home"),
    SYLLABUS("Syllabus"),
    STUDY("Study"),
    PLANNER("Planner"),
    STATS("Stats")
}

data class PendingSessionSave(
    val sessionKey: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationSeconds: Long,
    val subjectId: Long?,
    val chapterId: Long?,
    val topicId: Long?,
    val subjectName: String,
    val subjectColorHex: String,
    val chapterName: String,
    val topicName: String,
    val notes: String,
)

data class SyllabuslyUiState(
    val isLoading: Boolean = true,
    val todayEpochDay: Long = EpochDayHelper.todayEpochDay(),
    val profile: UserProfileEntity = UserProfileEntity(),
    val notificationPrefs: NotificationPreferenceEntity = NotificationPreferenceEntity(),
    val subjects: List<SubjectEntity> = emptyList(),
    val chapters: List<ChapterEntity> = emptyList(),
    val topics: List<TopicEntity> = emptyList(),
    val sessions: List<StudySessionEntity> = emptyList(),
    val tasks: List<DailyTaskEntity> = emptyList(),
    val timerState: TimerStateEntity = TimerStateEntity(),
    val subjectProgress: List<SubjectProgress> = emptyList(),
    val dashboardStats: DashboardStats = PlanningEngine.computeDashboardStats(
        UserProfileEntity(), emptyList(), emptyList(), EpochDayHelper.todayEpochDay()
    ),
    val countdown: CountdownInfo = PlanningEngine.computeCountdown(
        EpochDayHelper.todayEpochDay() + 60, EpochDayHelper.todayEpochDay()
    ),
    val streaks: StreakStats = StreakStats(0, 0, 0, 0, false, 0, emptyList()),
    val plannerSummary: PlannerSummary = PlannerSummary(
        60, 0.0, 0.0, 0.0, true, "Your syllabus plan starts here", emptyList(), emptyList()
    ),
    val weeklyChart: List<DailyStudyPoint> = emptyList(),
    val subjectTimeStats: List<SubjectTimeStat> = emptyList(),
    val deadlines: List<DeadlineItem> = emptyList(),
)

private data class RawDataBundle(
    val profile: UserProfileEntity?,
    val subjects: List<SubjectEntity>,
    val chapters: List<ChapterEntity>,
    val topics: List<TopicEntity>,
    val sessions: List<StudySessionEntity>,
    val tasks: List<DailyTaskEntity>,
    val notifPrefs: NotificationPreferenceEntity,
    val timerState: TimerStateEntity,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = SyllabuslyDatabase.getInstance(application)
    private val repo = SyllabuslyRepository(application, db)

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _timerDisplaySeconds = MutableStateFlow(0L)
    val timerDisplaySeconds: StateFlow<Long> = _timerDisplaySeconds.asStateFlow()

    private val _pendingSessionSave = MutableStateFlow<PendingSessionSave?>(null)
    val pendingSessionSave: StateFlow<PendingSessionSave?> = _pendingSessionSave.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private val _todayTick = MutableStateFlow(EpochDayHelper.todayEpochDay())

    private val rawFirst = combine(
        repo.profileFlow,
        repo.subjectsFlow,
        repo.chaptersFlow,
        repo.topicsFlow
    ) { profile, subjects, chapters, topics ->
        listOf(profile, subjects, chapters, topics)
    }

    private val rawSecond = combine(
        repo.sessionsFlow,
        repo.tasksFlow,
        repo.notificationPrefsFlow,
        repo.timerStateFlow
    ) { sessions, tasks, prefs, timer ->
        listOf(sessions, tasks, prefs, timer)
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<SyllabuslyUiState> = combine(rawFirst, rawSecond, _todayTick) { first, second, today ->
        val profileOrNull = first[0] as UserProfileEntity?
        val subjects = first[1] as List<SubjectEntity>
        val chapters = first[2] as List<ChapterEntity>
        val topics = first[3] as List<TopicEntity>
        val sessions = second[0] as List<StudySessionEntity>
        val tasks = second[1] as List<DailyTaskEntity>
        val prefs = second[2] as NotificationPreferenceEntity
        val timer = second[3] as TimerStateEntity

        val bundle = RawDataBundle(profileOrNull, subjects, chapters, topics, sessions, tasks, prefs, timer)
        val profile = bundle.profile ?: UserProfileEntity(onboardingComplete = false)
        val subjectProgress = PlanningEngine.computeSubjectProgressList(
            bundle.subjects, bundle.chapters, bundle.topics, bundle.sessions
        )
        val stats = PlanningEngine.computeDashboardStats(profile, subjectProgress, bundle.sessions, today)
        val countdown = PlanningEngine.computeCountdown(profile.syllabusDeadlineEpochDay, today)
        val streaks = PlanningEngine.computeStreaks(bundle.sessions, today)
        val planner = PlanningEngine.generatePlannerSummary(profile, subjectProgress, today)
        val weekly = PlanningEngine.computeWeeklyChart(bundle.sessions, today, 7)
        val timeStats = PlanningEngine.computeSubjectTimeStats(subjectProgress)
        val deadlines = PlanningEngine.computeDeadlineItems(profile, bundle.subjects, bundle.chapters, today)

        SyllabuslyUiState(
            isLoading = false,
            todayEpochDay = today,
            profile = profile,
            notificationPrefs = bundle.notifPrefs,
            subjects = bundle.subjects,
            chapters = bundle.chapters,
            topics = bundle.topics,
            sessions = bundle.sessions,
            tasks = bundle.tasks,
            timerState = bundle.timerState,
            subjectProgress = subjectProgress,
            dashboardStats = stats,
            countdown = countdown,
            streaks = streaks,
            plannerSummary = planner,
            weeklyChart = weekly,
            subjectTimeStats = timeStats,
            deadlines = deadlines
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyllabuslyUiState(isLoading = true)
    )

    init {
        // Keep timer clock accurate even after backgrounding / reopening
        viewModelScope.launch {
            while (isActive) {
                val ts = uiState.value.timerState
                val elapsed = computeElapsedSeconds(ts)
                _timerDisplaySeconds.value = elapsed
                val currentToday = EpochDayHelper.todayEpochDay()
                if (currentToday != _todayTick.value) _todayTick.value = currentToday
                delay(500L)
            }
        }
    }

    private fun computeElapsedSeconds(ts: TimerStateEntity): Long {
        if (!ts.isRunning) return 0L
        return if (ts.isPaused || ts.lastResumeMillis <= 0L) {
            ts.accumulatedSeconds
        } else {
            val delta = ((System.currentTimeMillis() - ts.lastResumeMillis) / 1000L).coerceAtLeast(0L)
            ts.accumulatedSeconds + delta
        }
    }

    fun selectTab(tab: AppTab) {
        _showSettings.value = false
        _selectedTab.value = tab
    }

    fun openSettings() { _showSettings.value = true }
    fun closeSettings() { _showSettings.value = false }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    // --- Profile & Settings ---
    fun completeOnboarding(
        name: String,
        cbseClass: Int,
        academicSession: String,
        schoolName: String,
        dailyTargetMinutes: Int,
        reminderHour: Int,
        reminderMinute: Int,
        deadlineEpochDay: Long,
        addStarterSubjects: Boolean,
    ) {
        viewModelScope.launch {
            val profile = UserProfileEntity(
                id = 1,
                name = name.trim(),
                cbseClass = cbseClass.coerceIn(6, 12),
                academicSession = academicSession.trim().ifBlank { EpochDayHelper.defaultAcademicSession() },
                schoolName = schoolName.trim(),
                dailyTargetMinutes = dailyTargetMinutes.coerceIn(15, 720),
                reminderHour = reminderHour.coerceIn(0, 23),
                reminderMinute = reminderMinute.coerceIn(0, 59),
                syllabusDeadlineEpochDay = deadlineEpochDay,
                darkTheme = uiState.value.profile.darkTheme,
                onboardingComplete = true
            )
            repo.saveProfile(profile)
            if (addStarterSubjects) {
                repo.addCbseStarterSubjects(profile.cbseClass)
            }
            emitMessage("Welcome to Syllabusly, ${profile.name}!")
        }
    }

    fun updateProfile(transform: (UserProfileEntity) -> UserProfileEntity) {
        viewModelScope.launch {
            val updated = transform(uiState.value.profile).copy(id = 1, onboardingComplete = true)
            repo.saveProfile(updated)
        }
    }

    fun toggleTheme(darkTheme: Boolean) {
        viewModelScope.launch {
            val current = uiState.value.profile
            repo.saveProfile(current.copy(id = 1, darkTheme = darkTheme))
        }
    }

    fun updateNotificationPrefs(transform: (NotificationPreferenceEntity) -> NotificationPreferenceEntity) {
        viewModelScope.launch {
            val updated = transform(uiState.value.notificationPrefs).copy(id = 1)
            repo.saveNotificationPrefs(updated)
        }
    }

    fun sendTestNotification() {
        val ok = ReminderScheduler.postNotification(
            context = getApplication(),
            kind = ReminderKind.DAILY_STUDY,
            title = "Syllabusly reminders are active!",
            message = "You'll get smart study reminders and deadline alerts right here."
        )
        emitMessage(
            if (ok) "Test notification sent!"
            else "Enable notification permission in Android settings first."
        )
    }

    // --- Subjects (with Color Coding) ---
    fun saveSubject(
        id: Long = 0L,
        name: String,
        code: String,
        colorHex: String,
        priority: Priority,
        deadlineEpochDay: Long?,
        notes: String,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitMessage("Subject name cannot be empty.")
            return
        }
        val safeHex = if (isValidHexColor(colorHex)) {
            if (colorHex.startsWith("#")) colorHex.uppercase() else "#${colorHex.uppercase()}"
        } else {
            SubjectColorPalette.pickNextHex(uiState.value.subjects.size)
        }
        viewModelScope.launch {
            val existing = uiState.value.subjects.firstOrNull { it.id == id }
            repo.upsertSubject(
                SubjectEntity(
                    id = id,
                    name = cleanName,
                    code = code.trim().uppercase(),
                    colorHex = safeHex,
                    priority = priority.name,
                    deadlineEpochDay = deadlineEpochDay,
                    notes = notes.trim(),
                    sortOrder = existing?.sortOrder ?: uiState.value.subjects.size,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            emitMessage(if (id == 0L) "Added subject \"$cleanName\"" else "Updated \"$cleanName\"")
        }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            repo.deleteSubject(subject)
            emitMessage("Deleted \"${subject.name}\"")
        }
    }

    fun addCbseStarterSubjects() {
        viewModelScope.launch {
            repo.addCbseStarterSubjects(uiState.value.profile.cbseClass)
            emitMessage("Added starter CBSE subjects for Class ${uiState.value.profile.cbseClass}")
        }
    }

    // --- Chapters ---
    fun saveChapter(
        id: Long = 0L,
        subjectId: Long,
        name: String,
        difficulty: Difficulty,
        priority: Priority,
        estimatedMinutes: Int,
        deadlineEpochDay: Long?,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitMessage("Chapter name cannot be empty.")
            return
        }
        viewModelScope.launch {
            val existing = uiState.value.chapters.firstOrNull { it.id == id }
            val subjectCount = uiState.value.chapters.count { it.subjectId == subjectId }
            repo.upsertChapter(
                ChapterEntity(
                    id = id,
                    subjectId = subjectId,
                    name = cleanName,
                    difficulty = difficulty.name,
                    priority = priority.name,
                    estimatedMinutes = estimatedMinutes.coerceIn(15, 1200),
                    deadlineEpochDay = deadlineEpochDay,
                    sortOrder = existing?.sortOrder ?: subjectCount,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            emitMessage(if (id == 0L) "Added chapter \"$cleanName\"" else "Updated \"$cleanName\"")
        }
    }

    fun addChaptersBulk(subjectId: Long, rawLines: String, difficulty: Difficulty, priority: Priority) {
        val names = rawLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (names.isEmpty()) {
            emitMessage("Enter at least one chapter name.")
            return
        }
        viewModelScope.launch {
            val count = repo.addChaptersBulk(subjectId, names, difficulty, priority)
            emitMessage("Imported $count chapter${if (count == 1) "" else "s"}!")
        }
    }

    fun deleteChapter(chapter: ChapterEntity) {
        viewModelScope.launch {
            repo.deleteChapter(chapter)
            emitMessage("Deleted chapter \"${chapter.name}\"")
        }
    }

    // --- Topics ---
    fun saveTopic(
        id: Long = 0L,
        chapterId: Long,
        subjectId: Long,
        name: String,
        status: TopicStatus,
        difficulty: Difficulty,
        priority: Priority,
        estimatedMinutes: Int,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitMessage("Topic name cannot be empty.")
            return
        }
        viewModelScope.launch {
            val existing = uiState.value.topics.firstOrNull { it.id == id }
            val chapterCount = uiState.value.topics.count { it.chapterId == chapterId }
            val completedChapter = repo.upsertTopic(
                TopicEntity(
                    id = id,
                    chapterId = chapterId,
                    subjectId = subjectId,
                    name = cleanName,
                    status = status.name,
                    difficulty = difficulty.name,
                    priority = priority.name,
                    estimatedMinutes = estimatedMinutes.coerceIn(5, 600),
                    completedAt = existing?.completedAt,
                    sortOrder = existing?.sortOrder ?: chapterCount
                )
            )
            if (completedChapter) {
                emitMessage("Chapter completed! Great job!")
            } else {
                emitMessage(if (id == 0L) "Added topic \"$cleanName\"" else "Updated \"$cleanName\"")
            }
        }
    }

    fun cycleTopicStatus(topic: TopicEntity) {
        val next = when (TopicStatus.fromName(topic.status)) {
            TopicStatus.NOT_STARTED -> TopicStatus.IN_PROGRESS
            TopicStatus.IN_PROGRESS -> TopicStatus.COMPLETED
            TopicStatus.COMPLETED -> TopicStatus.NOT_STARTED
        }
        viewModelScope.launch {
            val completedChapter = repo.upsertTopic(topic.copy(status = next.name))
            if (completedChapter) {
                emitMessage("Chapter completed! Keep going!")
            }
        }
    }

    fun setTopicStatus(topic: TopicEntity, status: TopicStatus) {
        viewModelScope.launch {
            val completedChapter = repo.upsertTopic(topic.copy(status = status.name))
            if (completedChapter) {
                emitMessage("Chapter completed! Keep going!")
            }
        }
    }

    fun deleteTopic(topic: TopicEntity) {
        viewModelScope.launch {
            repo.deleteTopic(topic)
            emitMessage("Deleted topic \"${topic.name}\"")
        }
    }

    // --- Study Timer (Background-safe, duplicate-proof) ---
    fun updateTimerSelection(subjectId: Long?, chapterId: Long?, topicId: Long?) {
        viewModelScope.launch {
            val current = uiState.value.timerState
            repo.saveTimerState(current.copy(id = 1, subjectId = subjectId, chapterId = chapterId, topicId = topicId))
        }
    }

    fun startTimerFor(subjectId: Long?, chapterId: Long?, topicId: Long?) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.saveTimerState(
                TimerStateEntity(
                    id = 1,
                    isRunning = true,
                    isPaused = false,
                    startTimeMillis = now,
                    lastResumeMillis = now,
                    accumulatedSeconds = 0L,
                    subjectId = subjectId,
                    chapterId = chapterId,
                    topicId = topicId,
                    notes = "",
                    sessionKey = UUID.randomUUID().toString()
                )
            )
            _selectedTab.value = AppTab.STUDY
        }
    }

    fun startOrResumeTimer() {
        viewModelScope.launch {
            val current = uiState.value.timerState
            val now = System.currentTimeMillis()
            if (!current.isRunning) {
                repo.saveTimerState(
                    current.copy(
                        id = 1,
                        isRunning = true,
                        isPaused = false,
                        startTimeMillis = now,
                        lastResumeMillis = now,
                        accumulatedSeconds = 0L,
                        sessionKey = UUID.randomUUID().toString()
                    )
                )
            } else if (current.isPaused) {
                repo.saveTimerState(
                    current.copy(
                        id = 1,
                        isPaused = false,
                        lastResumeMillis = now
                    )
                )
            }
        }
    }

    fun pauseTimer() {
        viewModelScope.launch {
            val current = uiState.value.timerState
            if (current.isRunning && !current.isPaused) {
                val elapsed = computeElapsedSeconds(current)
                repo.saveTimerState(
                    current.copy(
                        id = 1,
                        isPaused = true,
                        lastResumeMillis = 0L,
                        accumulatedSeconds = elapsed
                    )
                )
            }
        }
    }

    fun prepareStopAndSaveTimer() {
        val current = uiState.value.timerState
        if (!current.isRunning) return
        val elapsed = computeElapsedSeconds(current).coerceAtLeast(1L)
        val now = System.currentTimeMillis()
        val subject = uiState.value.subjects.firstOrNull { it.id == current.subjectId }
        val chapter = uiState.value.chapters.firstOrNull { it.id == current.chapterId }
        val topic = uiState.value.topics.firstOrNull { it.id == current.topicId }

        _pendingSessionSave.value = PendingSessionSave(
            sessionKey = current.sessionKey.ifBlank { UUID.randomUUID().toString() },
            startTimeMillis = if (current.startTimeMillis > 0L) current.startTimeMillis else now - elapsed * 1000L,
            endTimeMillis = now,
            durationSeconds = elapsed,
            subjectId = subject?.id,
            chapterId = chapter?.id,
            topicId = topic?.id,
            subjectName = subject?.name ?: "General Study",
            subjectColorHex = subject?.colorHex ?: SubjectColorPalette.defaultHex,
            chapterName = chapter?.name ?: "",
            topicName = topic?.name ?: "",
            notes = current.notes
        )
        // Pause while user reviews save modal
        if (!current.isPaused) {
            pauseTimer()
        }
    }

    fun dismissPendingSessionSave() {
        _pendingSessionSave.value = null
    }

    fun confirmSaveSession(notes: String) {
        val pending = _pendingSessionSave.value ?: return
        _pendingSessionSave.value = null
        viewModelScope.launch {
            val saved = repo.saveStudySession(
                StudySessionEntity(
                    sessionKey = pending.sessionKey,
                    dateEpochDay = EpochDayHelper.millisToEpochDay(pending.endTimeMillis),
                    startTimeMillis = pending.startTimeMillis,
                    endTimeMillis = pending.endTimeMillis,
                    durationSeconds = pending.durationSeconds,
                    subjectId = pending.subjectId,
                    chapterId = pending.chapterId,
                    topicId = pending.topicId,
                    subjectNameSnapshot = pending.subjectName,
                    subjectColorSnapshot = pending.subjectColorHex,
                    chapterNameSnapshot = pending.chapterName,
                    topicNameSnapshot = pending.topicName,
                    notes = notes.trim()
                )
            )
            // Keep selected subject/chapter/topic for convenience, clear running state
            repo.saveTimerState(
                TimerStateEntity(
                    id = 1,
                    isRunning = false,
                    isPaused = false,
                    subjectId = pending.subjectId,
                    chapterId = pending.chapterId,
                    topicId = pending.topicId
                )
            )
            _timerDisplaySeconds.value = 0L
            emitMessage(
                if (saved) "Saved ${PlanningEngine.formatDuration(pending.durationSeconds)} study session!"
                else "Session already saved."
            )
        }
    }

    fun resetTimer() {
        viewModelScope.launch {
            val current = uiState.value.timerState
            _pendingSessionSave.value = null
            _timerDisplaySeconds.value = 0L
            repo.saveTimerState(
                TimerStateEntity(
                    id = 1,
                    isRunning = false,
                    isPaused = false,
                    subjectId = current.subjectId,
                    chapterId = current.chapterId,
                    topicId = current.topicId
                )
            )
            emitMessage("Timer reset.")
        }
    }

    fun deleteSession(session: StudySessionEntity) {
        viewModelScope.launch {
            repo.deleteStudySession(session)
            emitMessage("Study session deleted.")
        }
    }

    // --- Planner Tasks ---
    fun addTask(
        dateEpochDay: Long,
        title: String,
        subjectId: Long?,
        chapterId: Long?,
        topicId: Long?,
        estimatedMinutes: Int,
        notes: String = "",
        isAutoSuggested: Boolean = false,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            emitMessage("Task title cannot be empty.")
            return
        }
        viewModelScope.launch {
            repo.upsertTask(
                DailyTaskEntity(
                    dateEpochDay = dateEpochDay,
                    title = clean,
                    subjectId = subjectId,
                    chapterId = chapterId,
                    topicId = topicId,
                    estimatedMinutes = estimatedMinutes.coerceIn(5, 600),
                    notes = notes.trim(),
                    isAutoSuggested = isAutoSuggested
                )
            )
            emitMessage("Added task for ${EpochDayHelper.formatShortDate(dateEpochDay)}")
        }
    }

    fun addRecommendedToToday(item: RecommendedItem) {
        val title = item.topicName?.let { "${item.subjectName}: $it" } ?: "${item.subjectName}: ${item.chapterName}"
        addTask(
            dateEpochDay = uiState.value.todayEpochDay,
            title = title,
            subjectId = item.subjectId,
            chapterId = item.chapterId,
            topicId = item.topicId,
            estimatedMinutes = item.estimatedMinutes,
            notes = item.reason,
            isAutoSuggested = true
        )
    }

    fun toggleTaskCompleted(task: DailyTaskEntity) {
        viewModelScope.launch {
            repo.upsertTask(task.copy(isCompleted = !task.isCompleted))
        }
    }

    fun rescheduleTask(task: DailyTaskEntity, newDateEpochDay: Long) {
        viewModelScope.launch {
            repo.upsertTask(task.copy(dateEpochDay = newDateEpochDay))
            emitMessage("Rescheduled to ${EpochDayHelper.formatShortDate(newDateEpochDay)}")
        }
    }

    fun deleteTask(task: DailyTaskEntity) {
        viewModelScope.launch {
            repo.deleteTask(task)
            emitMessage("Task deleted.")
        }
    }

    // --- Backup & Restore (JSON via SAF) ---
    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repo.exportBackupJson()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output location.")
                }
                emitMessage("JSON backup saved successfully.")
            } catch (e: Exception) {
                emitMessage("Backup failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Unable to read selected file.")
                }
                val result = repo.restoreBackupJson(json)
                emitMessage(result.getOrElse { "Restore failed: ${it.message ?: "Invalid file"}" })
            } catch (e: Exception) {
                emitMessage("Restore failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    // --- PDF Export Summary Report (native PdfDocument via SAF) ---
    fun exportPdfReportToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val snapshot = uiState.value
                val reportData = PdfReportData(
                    profile = snapshot.profile,
                    stats = snapshot.dashboardStats,
                    countdown = snapshot.countdown,
                    streaks = snapshot.streaks,
                    subjectProgress = snapshot.subjectProgress,
                    plannerSummary = snapshot.plannerSummary,
                    deadlines = snapshot.deadlines,
                    upcomingTasks = snapshot.tasks.filter { it.dateEpochDay >= snapshot.todayEpochDay },
                    generatedEpochDay = snapshot.todayEpochDay
                )
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        PdfReportExporter.writePdf(reportData, out)
                    } ?: error("Unable to open PDF destination.")
                }
                emitMessage("PDF study summary exported!")
            } catch (e: Exception) {
                emitMessage("PDF export failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repo.clearAllData()
            _showSettings.value = false
            _selectedTab.value = AppTab.HOME
            _timerDisplaySeconds.value = 0L
            emitMessage("All Syllabusly data cleared.")
        }
    }
}
