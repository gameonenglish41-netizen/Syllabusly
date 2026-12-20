package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.data.db.ChapterEntity
import com.example.data.db.DailyTaskEntity
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.SyllabuslyDatabase
import com.example.data.db.TimerStateEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.ChapterStatus
import com.example.domain.Difficulty
import com.example.domain.Priority
import com.example.domain.SubjectColorPalette
import com.example.notifications.ReminderKind
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SyllabuslyRepository(
    private val context: Context,
    private val db: SyllabuslyDatabase,
) {
    val profileFlow: Flow<UserProfileEntity?> = db.userProfileDao().observeProfile()
    val subjectsFlow: Flow<List<SubjectEntity>> = db.subjectDao().observeAll()
    val chaptersFlow: Flow<List<ChapterEntity>> = db.chapterDao().observeAll()
    val sessionsFlow: Flow<List<StudySessionEntity>> = db.studySessionDao().observeAll()
    val tasksFlow: Flow<List<DailyTaskEntity>> = db.dailyTaskDao().observeAll()
    val notificationPrefsFlow: Flow<NotificationPreferenceEntity> =
        db.notificationPreferenceDao().observe().map { it ?: NotificationPreferenceEntity() }
    val timerStateFlow: Flow<TimerStateEntity> =
        db.timerStateDao().observe().map { it ?: TimerStateEntity() }

    suspend fun saveProfile(profile: UserProfileEntity) {
        db.userProfileDao().upsert(profile)
        val prefs = db.notificationPreferenceDao().getOnce() ?: NotificationPreferenceEntity()
        if (profile.onboardingComplete) {
            ReminderScheduler.rescheduleAll(context, profile, prefs)
        }
    }

    suspend fun saveNotificationPrefs(prefs: NotificationPreferenceEntity) {
        db.notificationPreferenceDao().upsert(prefs)
        val profile = db.userProfileDao().getProfileOnce()
        if (profile != null && profile.onboardingComplete) {
            ReminderScheduler.rescheduleAll(context, profile, prefs)
        }
    }

    suspend fun upsertSubject(subject: SubjectEntity): Long {
        return if (subject.id == 0L) {
            db.subjectDao().insert(subject)
        } else {
            db.subjectDao().update(subject)
            subject.id
        }
    }

    suspend fun deleteSubject(subject: SubjectEntity) = db.subjectDao().delete(subject)

    /**
     * Inserts or updates a chapter and returns true if it newly transitioned to COMPLETED.
     */
    suspend fun upsertChapter(chapter: ChapterEntity): Boolean {
        val previous = if (chapter.id != 0L) db.chapterDao().getByIdOnce(chapter.id) else null
        val wasCompleted = previous?.let { ChapterStatus.fromName(it.status) == ChapterStatus.COMPLETED } ?: false
        val isNowCompleted = ChapterStatus.fromName(chapter.status) == ChapterStatus.COMPLETED
        val updated = chapter.copy(
            completedAt = if (isNowCompleted) chapter.completedAt ?: System.currentTimeMillis() else null
        )
        val savedId = if (updated.id == 0L) {
            db.chapterDao().insert(updated)
        } else {
            db.chapterDao().update(updated)
            updated.id
        }
        val justCompleted = !wasCompleted && isNowCompleted
        if (justCompleted) {
            val prefs = db.notificationPreferenceDao().getOnce() ?: NotificationPreferenceEntity()
            if (prefs.completionEnabled) {
                ReminderScheduler.postNotification(
                    context = context,
                    kind = ReminderKind.COMPLETION,
                    title = "Chapter completed!",
                    message = "Congratulations! You have completed ${updated.name}.",
                    notificationIdOverride = ReminderKind.COMPLETION.notificationId + (savedId.toInt() % 100)
                )
            }
        }
        return justCompleted
    }

    suspend fun addChaptersBulk(subjectId: Long, names: List<String>, difficulty: Difficulty, priority: Priority): Int {
        val existing = db.chapterDao().getBySubjectOnce(subjectId).size
        var added = 0
        db.withTransaction {
            names.forEachIndexed { idx, raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) {
                    db.chapterDao().insert(
                        ChapterEntity(
                            subjectId = subjectId,
                            name = clean,
                            status = ChapterStatus.NOT_STARTED.name,
                            difficulty = difficulty.name,
                            priority = priority.name,
                            estimatedMinutes = 90,
                            sortOrder = existing + idx
                        )
                    )
                    added++
                }
            }
        }
        return added
    }

    suspend fun deleteChapter(chapter: ChapterEntity) = db.chapterDao().delete(chapter)

    suspend fun saveStudySession(session: StudySessionEntity): Boolean {
        val rowId = db.studySessionDao().insertIgnoreDuplicate(session)
        return rowId != -1L
    }

    suspend fun deleteStudySession(session: StudySessionEntity) = db.studySessionDao().delete(session)

    suspend fun upsertTask(task: DailyTaskEntity): Long {
        return if (task.id == 0L) {
            db.dailyTaskDao().insert(task)
        } else {
            db.dailyTaskDao().update(task)
            task.id
        }
    }

    suspend fun deleteTask(task: DailyTaskEntity) = db.dailyTaskDao().delete(task)

    suspend fun saveTimerState(state: TimerStateEntity) = db.timerStateDao().upsert(state)

    suspend fun exportBackupJson(): String {
        val payload = BackupPayload(
            profile = db.userProfileDao().getProfileOnce(),
            subjects = db.subjectDao().getAllOnce(),
            chapters = db.chapterDao().getAllOnce(),
            sessions = db.studySessionDao().getAllOnce(),
            tasks = db.dailyTaskDao().getAllOnce(),
            notificationPrefs = db.notificationPreferenceDao().getOnce()
        )
        return BackupManager.serialize(payload)
    }

    suspend fun restoreBackupJson(json: String): Result<String> {
        val parsed = BackupManager.deserialize(json).getOrElse { return Result.failure(it) }
        return runCatching {
            db.withTransaction {
                db.chapterDao().clear()
                db.subjectDao().clear()
                db.studySessionDao().clear()
                db.dailyTaskDao().clear()

                val subjectIdMap = mutableMapOf<Long, Long>()
                parsed.subjects.forEach { s ->
                    val newId = db.subjectDao().insert(s.copy(id = 0L))
                    subjectIdMap[s.id] = newId
                }

                val chapterIdMap = mutableMapOf<Long, Long>()
                parsed.chapters.forEach { c ->
                    val mappedSubj = subjectIdMap[c.subjectId] ?: return@forEach
                    val newId = db.chapterDao().insert(c.copy(id = 0L, subjectId = mappedSubj))
                    chapterIdMap[c.id] = newId
                }

                parsed.sessions.forEach { ss ->
                    db.studySessionDao().insertReplace(
                        ss.copy(
                            id = 0L,
                            subjectId = ss.subjectId?.let { subjectIdMap[it] },
                            chapterId = ss.chapterId?.let { chapterIdMap[it] }
                        )
                    )
                }

                parsed.tasks.forEach { dt ->
                    db.dailyTaskDao().insert(
                        dt.copy(
                            id = 0L,
                            subjectId = dt.subjectId?.let { subjectIdMap[it] },
                            chapterId = dt.chapterId?.let { chapterIdMap[it] }
                        )
                    )
                }

                parsed.profile?.let { db.userProfileDao().upsert(it) }
                parsed.notificationPrefs?.let { db.notificationPreferenceDao().upsert(it) }
            }
            val profile = db.userProfileDao().getProfileOnce()
            val prefs = db.notificationPreferenceDao().getOnce() ?: NotificationPreferenceEntity()
            if (profile != null && profile.onboardingComplete) {
                ReminderScheduler.rescheduleAll(context, profile, prefs)
            }
            "Restored ${parsed.subjects.size} subjects, ${parsed.chapters.size} chapters, ${parsed.sessions.size} study sessions."
        }
    }

    suspend fun clearAllData() {
        db.withTransaction {
            db.chapterDao().clear()
            db.subjectDao().clear()
            db.studySessionDao().clear()
            db.dailyTaskDao().clear()
            db.timerStateDao().clear()
            db.notificationPreferenceDao().clear()
            db.userProfileDao().clear()
        }
    }

    /**
     * Explicit opt-in helper for students who want starter CBSE subjects matching their class.
     * NEVER called automatically — only when the user taps "Add CBSE Starter Subjects".
     */
    suspend fun addCbseStarterSubjects(cbseClass: Int) {
        val existingCount = db.subjectDao().getAllOnce().size
        val presets = when {
            cbseClass >= 11 -> listOf(
                Triple("Physics", "PHY", "#3B82F6"),
                Triple("Chemistry", "CHEM", "#8B5CF6"),
                Triple("Mathematics", "MATH", "#10B981"),
                Triple("English Core", "ENG", "#F59E0B"),
            )
            else -> listOf(
                Triple("Mathematics", "MATH", "#10B981"),
                Triple("Science", "SCI", "#3B82F6"),
                Triple("Social Science", "SST", "#F59E0B"),
                Triple("English", "ENG", "#D946EF"),
                Triple("Hindi", "HIN", "#F43F5E"),
            )
        }
        val existingNames = db.subjectDao().getAllOnce().map { it.name.lowercase() }.toSet()
        db.withTransaction {
            presets.forEachIndexed { i, (name, code, hex) ->
                if (name.lowercase() !in existingNames) {
                    db.subjectDao().insert(
                        SubjectEntity(
                            name = name,
                            code = code,
                            colorHex = if (hex.isNotBlank()) hex else SubjectColorPalette.pickNextHex(existingCount + i),
                            priority = if (i < 2) Priority.HIGH.name else Priority.MEDIUM.name,
                            sortOrder = existingCount + i
                        )
                    )
                }
            }
        }
    }
}
