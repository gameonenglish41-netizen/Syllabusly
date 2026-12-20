package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SubjectEntity::class,
        ChapterEntity::class,
        StudySessionEntity::class,
        DailyTaskEntity::class,
        NotificationPreferenceEntity::class,
        TimerStateEntity::class,
    ],
    version = 2,
    exportSchema = false
)
abstract class SyllabuslyDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun subjectDao(): SubjectDao
    abstract fun chapterDao(): ChapterDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun dailyTaskDao(): DailyTaskDao
    abstract fun notificationPreferenceDao(): NotificationPreferenceDao
    abstract fun timerStateDao(): TimerStateDao

    companion object {
        @Volatile
        private var INSTANCE: SyllabuslyDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Rebuild chapters with status & completedAt derived from legacy topics if present
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chapters_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `status` TEXT NOT NULL DEFAULT 'NOT_STARTED',
                        `difficulty` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `estimatedMinutes` INTEGER NOT NULL,
                        `deadlineEpochDay` INTEGER,
                        `completedAt` INTEGER,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `chapters_new` (
                        `id`, `subjectId`, `name`, `status`, `difficulty`, `priority`,
                        `estimatedMinutes`, `deadlineEpochDay`, `completedAt`, `sortOrder`, `createdAt`
                    )
                    SELECT
                        c.`id`,
                        c.`subjectId`,
                        c.`name`,
                        CASE
                            WHEN (SELECT COUNT(*) FROM `topics` t WHERE t.`chapterId` = c.`id`) > 0
                                 AND (SELECT COUNT(*) FROM `topics` t WHERE t.`chapterId` = c.`id` AND t.`status` != 'COMPLETED') = 0
                                THEN 'COMPLETED'
                            WHEN (SELECT COUNT(*) FROM `topics` t WHERE t.`chapterId` = c.`id` AND t.`status` IN ('IN_PROGRESS', 'COMPLETED')) > 0
                                THEN 'IN_PROGRESS'
                            ELSE 'NOT_STARTED'
                        END,
                        c.`difficulty`,
                        c.`priority`,
                        c.`estimatedMinutes`,
                        c.`deadlineEpochDay`,
                        NULL,
                        c.`sortOrder`,
                        c.`createdAt`
                    FROM `chapters` c
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `chapters`")
                db.execSQL("ALTER TABLE `chapters_new` RENAME TO `chapters`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chapters_subjectId` ON `chapters` (`subjectId`)")

                // Drop legacy topics table
                db.execSQL("DROP TABLE IF EXISTS `topics`")

                // Rebuild study_sessions without topicId / topicNameSnapshot
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_sessions_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionKey` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `startTimeMillis` INTEGER NOT NULL,
                        `endTimeMillis` INTEGER NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `subjectId` INTEGER,
                        `chapterId` INTEGER,
                        `subjectNameSnapshot` TEXT NOT NULL,
                        `subjectColorSnapshot` TEXT NOT NULL,
                        `chapterNameSnapshot` TEXT NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `study_sessions_new` (
                        `id`, `sessionKey`, `dateEpochDay`, `startTimeMillis`, `endTimeMillis`,
                        `durationSeconds`, `subjectId`, `chapterId`, `subjectNameSnapshot`,
                        `subjectColorSnapshot`, `chapterNameSnapshot`, `notes`
                    )
                    SELECT
                        `id`, `sessionKey`, `dateEpochDay`, `startTimeMillis`, `endTimeMillis`,
                        `durationSeconds`, `subjectId`, `chapterId`, `subjectNameSnapshot`,
                        `subjectColorSnapshot`, `chapterNameSnapshot`, `notes`
                    FROM `study_sessions`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `study_sessions`")
                db.execSQL("ALTER TABLE `study_sessions_new` RENAME TO `study_sessions`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_study_sessions_sessionKey` ON `study_sessions` (`sessionKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_dateEpochDay` ON `study_sessions` (`dateEpochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_subjectId` ON `study_sessions` (`subjectId`)")

                // Rebuild daily_tasks without topicId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_tasks_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `subjectId` INTEGER,
                        `chapterId` INTEGER,
                        `isCompleted` INTEGER NOT NULL,
                        `isAutoSuggested` INTEGER NOT NULL,
                        `estimatedMinutes` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `daily_tasks_new` (
                        `id`, `dateEpochDay`, `title`, `subjectId`, `chapterId`,
                        `isCompleted`, `isAutoSuggested`, `estimatedMinutes`, `notes`, `createdAt`
                    )
                    SELECT
                        `id`, `dateEpochDay`, `title`, `subjectId`, `chapterId`,
                        `isCompleted`, `isAutoSuggested`, `estimatedMinutes`, `notes`, `createdAt`
                    FROM `daily_tasks`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `daily_tasks`")
                db.execSQL("ALTER TABLE `daily_tasks_new` RENAME TO `daily_tasks`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_tasks_dateEpochDay` ON `daily_tasks` (`dateEpochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_tasks_subjectId` ON `daily_tasks` (`subjectId`)")

                // Rebuild timer_state without topicId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `timer_state_new` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `isRunning` INTEGER NOT NULL,
                        `isPaused` INTEGER NOT NULL,
                        `startTimeMillis` INTEGER NOT NULL,
                        `lastResumeMillis` INTEGER NOT NULL,
                        `accumulatedSeconds` INTEGER NOT NULL,
                        `subjectId` INTEGER,
                        `chapterId` INTEGER,
                        `notes` TEXT NOT NULL,
                        `sessionKey` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `timer_state_new` (
                        `id`, `isRunning`, `isPaused`, `startTimeMillis`, `lastResumeMillis`,
                        `accumulatedSeconds`, `subjectId`, `chapterId`, `notes`, `sessionKey`
                    )
                    SELECT
                        `id`, `isRunning`, `isPaused`, `startTimeMillis`, `lastResumeMillis`,
                        `accumulatedSeconds`, `subjectId`, `chapterId`, `notes`, `sessionKey`
                    FROM `timer_state`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `timer_state`")
                db.execSQL("ALTER TABLE `timer_state_new` RENAME TO `timer_state`")
            }
        }

        fun getInstance(context: Context): SyllabuslyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SyllabuslyDatabase::class.java,
                    "syllabusly_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
