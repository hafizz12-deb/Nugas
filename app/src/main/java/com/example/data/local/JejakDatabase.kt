package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HabitEntity::class,
        DailyCheckinEntity::class,
        SubjectEntity::class,
        TaskEntity::class,
        TaskMemberEntity::class,
        JournalEntryEntity::class,
        ScheduleSlotEntity::class,
        DayScheduleMetaEntity::class,
        AttendanceEntity::class,
        ExamEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class JejakDatabase : RoomDatabase() {
    abstract fun jejakDao(): JejakDao

    companion object {
        @Volatile
        private var INSTANCE: JejakDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subjects` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `subjectId` INTEGER DEFAULT NULL")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `photoPath` TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedule_slots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `isBreak` INTEGER NOT NULL,
                        `subjectId` INTEGER DEFAULT NULL,
                        `customTitle` TEXT NOT NULL,
                        `startMinutes` INTEGER NOT NULL,
                        `endMinutes` INTEGER NOT NULL,
                        `booksNote` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `day_schedule_meta` (
                        `dayOfWeek` INTEGER NOT NULL PRIMARY KEY,
                        `uniform` TEXT NOT NULL,
                        `piket` TEXT NOT NULL,
                        `kasAmount` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attendance_records` (
                        `dateKey` TEXT NOT NULL PRIMARY KEY,
                        `statusKey` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exams` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subjectId` INTEGER DEFAULT NULL,
                        `title` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `startMinutes` INTEGER NOT NULL,
                        `roomOrNote` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): JejakDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JejakDatabase::class.java,
                    "jejak_local.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
