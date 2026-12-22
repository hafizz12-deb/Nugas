package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        HabitEntity::class,
        DailyCheckinEntity::class,
        TaskEntity::class,
        TaskMemberEntity::class,
        JournalEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class JejakDatabase : RoomDatabase() {
    abstract fun jejakDao(): JejakDao

    companion object {
        @Volatile
        private var INSTANCE: JejakDatabase? = null

        fun getInstance(context: Context): JejakDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JejakDatabase::class.java,
                    "jejak_local.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
