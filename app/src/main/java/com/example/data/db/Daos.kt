package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun clear()
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllOnce(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subject: SubjectEntity): Long

    @Update
    suspend fun update(subject: SubjectEntity)

    @Delete
    suspend fun delete(subject: SubjectEntity)

    @Query("DELETE FROM subjects")
    suspend fun clear()
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY sortOrder ASC, id ASC")
    suspend fun getBySubjectOnce(subjectId: Long): List<ChapterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chapter: ChapterEntity): Long

    @Update
    suspend fun update(chapter: ChapterEntity)

    @Delete
    suspend fun delete(chapter: ChapterEntity)

    @Query("DELETE FROM chapters")
    suspend fun clear()
}

@Dao
interface TopicDao {
    @Query("SELECT * FROM topics ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<TopicEntity>

    @Query("SELECT * FROM topics WHERE chapterId = :chapterId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByChapterOnce(chapterId: Long): List<TopicEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(topic: TopicEntity): Long

    @Update
    suspend fun update(topic: TopicEntity)

    @Delete
    suspend fun delete(topic: TopicEntity)

    @Query("DELETE FROM topics")
    suspend fun clear()
}

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY startTimeMillis DESC")
    suspend fun getAllOnce(): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(session: StudySessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(session: StudySessionEntity): Long

    @Delete
    suspend fun delete(session: StudySessionEntity)

    @Query("DELETE FROM study_sessions")
    suspend fun clear()
}

@Dao
interface DailyTaskDao {
    @Query("SELECT * FROM daily_tasks ORDER BY dateEpochDay ASC, isCompleted ASC, id ASC")
    fun observeAll(): Flow<List<DailyTaskEntity>>

    @Query("SELECT * FROM daily_tasks ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getAllOnce(): List<DailyTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: DailyTaskEntity): Long

    @Update
    suspend fun update(task: DailyTaskEntity)

    @Delete
    suspend fun delete(task: DailyTaskEntity)

    @Query("DELETE FROM daily_tasks")
    suspend fun clear()
}

@Dao
interface NotificationPreferenceDao {
    @Query("SELECT * FROM notification_preferences WHERE id = 1")
    fun observe(): Flow<NotificationPreferenceEntity?>

    @Query("SELECT * FROM notification_preferences WHERE id = 1")
    suspend fun getOnce(): NotificationPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pref: NotificationPreferenceEntity)

    @Query("DELETE FROM notification_preferences")
    suspend fun clear()
}

@Dao
interface TimerStateDao {
    @Query("SELECT * FROM timer_state WHERE id = 1")
    fun observe(): Flow<TimerStateEntity?>

    @Query("SELECT * FROM timer_state WHERE id = 1")
    suspend fun getOnce(): TimerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: TimerStateEntity)

    @Query("DELETE FROM timer_state")
    suspend fun clear()
}
