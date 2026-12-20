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
import com.example.data.db.TopicEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.Difficulty
import com.example.domain.Priority
import com.example.domain.SubjectColorPalette
import com.example.domain.TopicStatus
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
    val topicsFlow: Flow<List<TopicEntity>> = db.topicDao().observeAll()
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
        val id = if (subject.id == 0L) {
            db.subjectDao().insert(subject)
        } else {
            db.subjectDao().update(subject)
            subject.id
        }
        return id
    }

    suspend fun deleteSubject(subject: SubjectEntity) = db.subjectDao().delete(subject)

    suspend fun upsertChapter(chapter: ChapterEntity): Long {
        return if (chapter.id == 0L) {
            db.chapterDao().insert(chapter)
        } else {
            db.chapterDao().update(chapter)
            chapter.id
        }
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

    suspend fun upsertTopic(topic: TopicEntity): Boolean {
        val wasChapterCompleted = if (topic.id != 0L) isChapterCompleted(topic.chapterId) else false
        val updatedTopic = topic.copy(
            completedAt = if (TopicStatus.fromName(topic.status) == TopicStatus.COMPLETED) {
                topic.completedAt ?: System.currentTimeMillis()
            } else null
        )
        if (updatedTopic.id == 0L) {
            db.topicDao().insert(updatedTopic)
        } else {
            db.topicDao().update(updatedTopic)
        }
        val nowCompleted = isChapterCompleted(updatedTopic.chapterId)
        val justCompletedChapter = !wasChapterCompleted && nowCompleted
        if (justCompletedChapter) {
            val prefs = db.notificationPreferenceDao().getOnce() ?: NotificationPreferenceEntity()
            if (prefs.completionEnabled) {
                val chapter = db.chapterDao().getAllOnce().firstOrNull { it.id == updatedTopic.chapterId }
                ReminderScheduler.postNotification(
                    context = context,
                    kind = ReminderKind.COMPLETION,
                    title = "Chapter completed!",
                    message = "Congratulations! You have completed ${chapter?.name ?: "another chapter"}.",
                    notificationIdOverride = ReminderKind.COMPLETION.notificationId + (updatedTopic.chapterId.toInt() % 100)
                )
            }
        }
        return justCompletedChapter
    }

    private suspend fun isChapterCompleted(chapterId: Long): Boolean {
        val topics = db.topicDao().getByChapterOnce(chapterId)
        return topics.isNotEmpty() && topics.all { TopicStatus.fromName(it.status) == TopicStatus.COMPLETED }
    }

    suspend fun deleteTopic(topic: TopicEntity) = db.topicDao().delete(topic)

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
            topics = db.topicDao().getAllOnce(),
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
                db.topicDao().clear()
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

                parsed.topics.forEach { t ->
                    val mappedCh = chapterIdMap[t.chapterId] ?: return@forEach
                    val mappedSubj = subjectIdMap[t.subjectId] ?: return@forEach
                    db.topicDao().insert(t.copy(id = 0L, chapterId = mappedCh, subjectId = mappedSubj))
                }

                parsed.sessions.forEach { ss ->
                    db.studySessionDao().insertReplace(
                        ss.copy(
                            id = 0L,
                            subjectId = ss.subjectId?.let { subjectIdMap[it] },
                            chapterId = ss.chapterId?.let { chapterIdMap[it] },
                            topicId = null
                        )
                    )
                }

                parsed.tasks.forEach { dt ->
                    db.dailyTaskDao().insert(
                        dt.copy(
                            id = 0L,
                            subjectId = dt.subjectId?.let { subjectIdMap[it] },
                            chapterId = dt.chapterId?.let { chapterIdMap[it] },
                            topicId = null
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
            db.topicDao().clear()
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
