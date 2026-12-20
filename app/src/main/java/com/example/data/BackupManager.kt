package com.example.data

import com.example.data.db.ChapterEntity
import com.example.data.db.DailyTaskEntity
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.TopicEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.SubjectColorPalette
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val profile: UserProfileEntity?,
    val subjects: List<SubjectEntity>,
    val chapters: List<ChapterEntity>,
    val topics: List<TopicEntity>,
    val sessions: List<StudySessionEntity>,
    val tasks: List<DailyTaskEntity>,
    val notificationPrefs: NotificationPreferenceEntity?,
)

object BackupManager {
    private const val SCHEMA_VERSION = 1

    fun serialize(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("app", "Syllabusly")
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())

            payload.profile?.let { p ->
                put("profile", JSONObject().apply {
                    put("name", p.name)
                    put("cbseClass", p.cbseClass)
                    put("academicSession", p.academicSession)
                    put("schoolName", p.schoolName)
                    put("dailyTargetMinutes", p.dailyTargetMinutes)
                    put("reminderHour", p.reminderHour)
                    put("reminderMinute", p.reminderMinute)
                    put("syllabusDeadlineEpochDay", p.syllabusDeadlineEpochDay)
                    put("darkTheme", p.darkTheme)
                    put("onboardingComplete", p.onboardingComplete)
                })
            }

            put("subjects", JSONArray().apply {
                payload.subjects.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("code", s.code)
                        put("colorHex", s.colorHex)
                        put("priority", s.priority)
                        if (s.deadlineEpochDay != null) put("deadlineEpochDay", s.deadlineEpochDay)
                        put("notes", s.notes)
                        put("sortOrder", s.sortOrder)
                        put("createdAt", s.createdAt)
                    })
                }
            })

            put("chapters", JSONArray().apply {
                payload.chapters.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("subjectId", c.subjectId)
                        put("name", c.name)
                        put("difficulty", c.difficulty)
                        put("priority", c.priority)
                        put("estimatedMinutes", c.estimatedMinutes)
                        if (c.deadlineEpochDay != null) put("deadlineEpochDay", c.deadlineEpochDay)
                        put("sortOrder", c.sortOrder)
                        put("createdAt", c.createdAt)
                    })
                }
            })

            put("topics", JSONArray().apply {
                payload.topics.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("chapterId", t.chapterId)
                        put("subjectId", t.subjectId)
                        put("name", t.name)
                        put("status", t.status)
                        put("difficulty", t.difficulty)
                        put("priority", t.priority)
                        put("estimatedMinutes", t.estimatedMinutes)
                        if (t.completedAt != null) put("completedAt", t.completedAt)
                        put("sortOrder", t.sortOrder)
                    })
                }
            })

            put("sessions", JSONArray().apply {
                payload.sessions.forEach { ss ->
                    put(JSONObject().apply {
                        put("sessionKey", ss.sessionKey)
                        put("dateEpochDay", ss.dateEpochDay)
                        put("startTimeMillis", ss.startTimeMillis)
                        put("endTimeMillis", ss.endTimeMillis)
                        put("durationSeconds", ss.durationSeconds)
                        if (ss.subjectId != null) put("subjectId", ss.subjectId)
                        if (ss.chapterId != null) put("chapterId", ss.chapterId)
                        if (ss.topicId != null) put("topicId", ss.topicId)
                        put("subjectNameSnapshot", ss.subjectNameSnapshot)
                        put("subjectColorSnapshot", ss.subjectColorSnapshot)
                        put("chapterNameSnapshot", ss.chapterNameSnapshot)
                        put("topicNameSnapshot", ss.topicNameSnapshot)
                        put("notes", ss.notes)
                    })
                }
            })

            put("tasks", JSONArray().apply {
                payload.tasks.forEach { dt ->
                    put(JSONObject().apply {
                        put("dateEpochDay", dt.dateEpochDay)
                        put("title", dt.title)
                        if (dt.subjectId != null) put("subjectId", dt.subjectId)
                        if (dt.chapterId != null) put("chapterId", dt.chapterId)
                        if (dt.topicId != null) put("topicId", dt.topicId)
                        put("isCompleted", dt.isCompleted)
                        put("isAutoSuggested", dt.isAutoSuggested)
                        put("estimatedMinutes", dt.estimatedMinutes)
                        put("notes", dt.notes)
                        put("createdAt", dt.createdAt)
                    })
                }
            })

            payload.notificationPrefs?.let { np ->
                put("notificationPrefs", JSONObject().apply {
                    put("permissionPrompted", np.permissionPrompted)
                    put("dailyStudyEnabled", np.dailyStudyEnabled)
                    put("deadlineCountdownEnabled", np.deadlineCountdownEnabled)
                    put("countdownDaysCsv", np.countdownDaysCsv)
                    put("missedTargetEnabled", np.missedTargetEnabled)
                    put("sessionReminderEnabled", np.sessionReminderEnabled)
                    put("streakReminderEnabled", np.streakReminderEnabled)
                    put("completionEnabled", np.completionEnabled)
                    put("weeklySummaryEnabled", np.weeklySummaryEnabled)
                    put("missedTargetHour", np.missedTargetHour)
                    put("missedTargetMinute", np.missedTargetMinute)
                })
            }
        }
        return root.toString(2)
    }

    fun deserialize(jsonString: String): Result<BackupPayload> {
        return runCatching {
            val root = JSONObject(jsonString)
            require(root.optString("app") == "Syllabusly") {
                "Selected file is not a valid Syllabusly backup."
            }
            val profile = root.optJSONObject("profile")?.let { p ->
                UserProfileEntity(
                    id = 1,
                    name = p.optString("name", ""),
                    cbseClass = p.optInt("cbseClass", 10).coerceIn(6, 12),
                    academicSession = p.optString("academicSession", ""),
                    schoolName = p.optString("schoolName", ""),
                    dailyTargetMinutes = p.optInt("dailyTargetMinutes", 120).coerceIn(15, 720),
                    reminderHour = p.optInt("reminderHour", 17).coerceIn(0, 23),
                    reminderMinute = p.optInt("reminderMinute", 0).coerceIn(0, 59),
                    syllabusDeadlineEpochDay = p.optLong("syllabusDeadlineEpochDay"),
                    darkTheme = p.optBoolean("darkTheme", true),
                    onboardingComplete = p.optBoolean("onboardingComplete", true)
                )
            }

            val subjectsArr = root.optJSONArray("subjects") ?: JSONArray()
            val subjects = (0 until subjectsArr.length()).map { i ->
                val o = subjectsArr.getJSONObject(i)
                SubjectEntity(
                    id = o.optLong("id", 0L),
                    name = o.getString("name"),
                    code = o.optString("code", ""),
                    colorHex = o.optString("colorHex", SubjectColorPalette.pickNextHex(i)),
                    priority = o.optString("priority", "MEDIUM"),
                    deadlineEpochDay = if (o.has("deadlineEpochDay")) o.getLong("deadlineEpochDay") else null,
                    notes = o.optString("notes", ""),
                    sortOrder = o.optInt("sortOrder", i),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val chaptersArr = root.optJSONArray("chapters") ?: JSONArray()
            val chapters = (0 until chaptersArr.length()).map { i ->
                val o = chaptersArr.getJSONObject(i)
                ChapterEntity(
                    id = o.optLong("id", 0L),
                    subjectId = o.getLong("subjectId"),
                    name = o.getString("name"),
                    difficulty = o.optString("difficulty", "MEDIUM"),
                    priority = o.optString("priority", "MEDIUM"),
                    estimatedMinutes = o.optInt("estimatedMinutes", 90),
                    deadlineEpochDay = if (o.has("deadlineEpochDay")) o.getLong("deadlineEpochDay") else null,
                    sortOrder = o.optInt("sortOrder", i),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val topicsArr = root.optJSONArray("topics") ?: JSONArray()
            val topics = (0 until topicsArr.length()).map { i ->
                val o = topicsArr.getJSONObject(i)
                TopicEntity(
                    id = o.optLong("id", 0L),
                    chapterId = o.getLong("chapterId"),
                    subjectId = o.getLong("subjectId"),
                    name = o.getString("name"),
                    status = o.optString("status", "NOT_STARTED"),
                    difficulty = o.optString("difficulty", "MEDIUM"),
                    priority = o.optString("priority", "MEDIUM"),
                    estimatedMinutes = o.optInt("estimatedMinutes", 30),
                    completedAt = if (o.has("completedAt")) o.getLong("completedAt") else null,
                    sortOrder = o.optInt("sortOrder", i)
                )
            }

            val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = (0 until sessionsArr.length()).map { i ->
                val o = sessionsArr.getJSONObject(i)
                StudySessionEntity(
                    sessionKey = o.getString("sessionKey"),
                    dateEpochDay = o.getLong("dateEpochDay"),
                    startTimeMillis = o.getLong("startTimeMillis"),
                    endTimeMillis = o.getLong("endTimeMillis"),
                    durationSeconds = o.getLong("durationSeconds"),
                    subjectId = if (o.has("subjectId")) o.getLong("subjectId") else null,
                    chapterId = if (o.has("chapterId")) o.getLong("chapterId") else null,
                    topicId = if (o.has("topicId")) o.getLong("topicId") else null,
                    subjectNameSnapshot = o.optString("subjectNameSnapshot", ""),
                    subjectColorSnapshot = o.optString("subjectColorSnapshot", SubjectColorPalette.defaultHex),
                    chapterNameSnapshot = o.optString("chapterNameSnapshot", ""),
                    topicNameSnapshot = o.optString("topicNameSnapshot", ""),
                    notes = o.optString("notes", "")
                )
            }

            val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
            val tasks = (0 until tasksArr.length()).map { i ->
                val o = tasksArr.getJSONObject(i)
                DailyTaskEntity(
                    dateEpochDay = o.getLong("dateEpochDay"),
                    title = o.getString("title"),
                    subjectId = if (o.has("subjectId")) o.getLong("subjectId") else null,
                    chapterId = if (o.has("chapterId")) o.getLong("chapterId") else null,
                    topicId = if (o.has("topicId")) o.getLong("topicId") else null,
                    isCompleted = o.optBoolean("isCompleted", false),
                    isAutoSuggested = o.optBoolean("isAutoSuggested", false),
                    estimatedMinutes = o.optInt("estimatedMinutes", 45),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val notifPrefs = root.optJSONObject("notificationPrefs")?.let { np ->
                NotificationPreferenceEntity(
                    id = 1,
                    permissionPrompted = np.optBoolean("permissionPrompted", false),
                    dailyStudyEnabled = np.optBoolean("dailyStudyEnabled", true),
                    deadlineCountdownEnabled = np.optBoolean("deadlineCountdownEnabled", true),
                    countdownDaysCsv = np.optString("countdownDaysCsv", "7,5,3,2,1,0"),
                    missedTargetEnabled = np.optBoolean("missedTargetEnabled", true),
                    sessionReminderEnabled = np.optBoolean("sessionReminderEnabled", false),
                    streakReminderEnabled = np.optBoolean("streakReminderEnabled", true),
                    completionEnabled = np.optBoolean("completionEnabled", true),
                    weeklySummaryEnabled = np.optBoolean("weeklySummaryEnabled", true),
                    missedTargetHour = np.optInt("missedTargetHour", 20),
                    missedTargetMinute = np.optInt("missedTargetMinute", 30)
                )
            }

            BackupPayload(
                profile = profile,
                subjects = subjects,
                chapters = chapters,
                topics = topics,
                sessions = sessions,
                tasks = tasks,
                notificationPrefs = notifPrefs
            )
        }
    }
}
