package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupManager
import com.example.data.BackupPayload
import com.example.data.PdfReportData
import com.example.data.PdfReportExporter
import com.example.data.db.ChapterEntity
import com.example.data.db.StudySessionEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.SyllabuslyDatabase
import com.example.data.db.TopicEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.domain.TopicStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: SyllabuslyDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SyllabuslyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches Syllabusly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Syllabusly", context.getString(R.string.app_name))
    }

    @Test
    fun `room prevents duplicate study sessions by sessionKey`() = runBlocking {
        val today = EpochDayHelper.todayEpochDay()
        val first = db.studySessionDao().insertIgnoreDuplicate(
            StudySessionEntity(
                sessionKey = "unique-session-1",
                dateEpochDay = today,
                startTimeMillis = 1000L,
                endTimeMillis = 61000L,
                durationSeconds = 60L,
                subjectNameSnapshot = "Physics"
            )
        )
        val duplicate = db.studySessionDao().insertIgnoreDuplicate(
            StudySessionEntity(
                sessionKey = "unique-session-1",
                dateEpochDay = today,
                startTimeMillis = 1000L,
                endTimeMillis = 61000L,
                durationSeconds = 60L,
                subjectNameSnapshot = "Physics"
            )
        )
        assertTrue(first > 0L)
        assertEquals(-1L, duplicate)
        assertEquals(1, db.studySessionDao().getAllOnce().size)
    }

    @Test
    fun `json backup preserves subject custom colorHex`() {
        val payload = BackupPayload(
            profile = UserProfileEntity(name = "Aarav", cbseClass = 12, onboardingComplete = true),
            subjects = listOf(SubjectEntity(id = 1, name = "Chemistry", code = "CHEM", colorHex = "#D946EF")),
            chapters = listOf(ChapterEntity(id = 2, subjectId = 1, name = "Electrochemistry")),
            topics = listOf(TopicEntity(id = 3, chapterId = 2, subjectId = 1, name = "Nernst Equation", status = TopicStatus.COMPLETED.name)),
            sessions = emptyList(),
            tasks = emptyList(),
            notificationPrefs = null
        )
        val json = BackupManager.serialize(payload)
        val restored = BackupManager.deserialize(json).getOrThrow()
        assertEquals("Aarav", restored.profile?.name)
        assertEquals("#D946EF", restored.subjects.first().colorHex)
        assertEquals("Electrochemistry", restored.chapters.first().name)
        assertEquals(TopicStatus.COMPLETED.name, restored.topics.first().status)
    }

    @Test
    fun `subject custom color persists and cascades deletes to chapters and topics`() = runBlocking {
        val subjId = db.subjectDao().insert(
            SubjectEntity(name = "Biology", code = "BIO", colorHex = "#84CC16")
        )
        val chId = db.chapterDao().insert(
            ChapterEntity(subjectId = subjId, name = "Life Processes")
        )
        db.topicDao().insert(
            TopicEntity(chapterId = chId, subjectId = subjId, name = "Photosynthesis", status = TopicStatus.COMPLETED.name)
        )

        val storedSubj = db.subjectDao().getAllOnce().single()
        assertEquals("#84CC16", storedSubj.colorHex)
        assertEquals(1, db.chapterDao().getAllOnce().size)
        assertEquals(1, db.topicDao().getAllOnce().size)

        db.subjectDao().delete(storedSubj)
        assertTrue(db.subjectDao().getAllOnce().isEmpty())
        assertTrue(db.chapterDao().getAllOnce().isEmpty())
        assertTrue(db.topicDao().getAllOnce().isEmpty())
    }
}
