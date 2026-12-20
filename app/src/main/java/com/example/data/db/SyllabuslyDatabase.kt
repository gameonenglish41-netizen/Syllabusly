package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SubjectEntity::class,
        ChapterEntity::class,
        TopicEntity::class,
        StudySessionEntity::class,
        DailyTaskEntity::class,
        NotificationPreferenceEntity::class,
        TimerStateEntity::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class SyllabuslyDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun subjectDao(): SubjectDao
    abstract fun chapterDao(): ChapterDao
    abstract fun topicDao(): TopicDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun dailyTaskDao(): DailyTaskDao
    abstract fun notificationPreferenceDao(): NotificationPreferenceDao
    abstract fun timerStateDao(): TimerStateDao

    companion object {
        @Volatile
        private var INSTANCE: SyllabuslyDatabase? = null

        fun getInstance(context: Context): SyllabuslyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SyllabuslyDatabase::class.java,
                    "syllabusly_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
