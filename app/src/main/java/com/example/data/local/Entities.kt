package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class HabitCategory(val label: String) {
    PAGI("Pagi"),
    FOKUS("Fokus"),
    TUBUH("Tubuh"),
    TENANG("Tenang"),
    BELAJAR("Belajar"),
}

enum class MoodType(val key: String, val label: String) {
    TENANG("tenang", "Tenang"),
    FOKUS("fokus", "Fokus"),
    SYUKUR("syukur", "Syukur"),
    LELAH("lelah", "Lelah"),
    GELISAH("gelisah", "Gelisah");

    companion object {
        fun fromKey(key: String?): MoodType? = entries.firstOrNull { it.key == key }
    }
}

enum class TaskFilter(val label: String) {
    SEMUA("Semua"),
    INDIVIDU("Individu"),
    KELOMPOK("Kelompok"),
    SELESAI("Selesai"),
}

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val note: String = "",
    val category: String = HabitCategory.PAGI.name,
    val targetDaysPerWeek: Int = 7,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun categoryEnum(): HabitCategory =
        HabitCategory.entries.firstOrNull { it.name == category } ?: HabitCategory.PAGI
}

@Entity(tableName = "daily_checkins")
data class DailyCheckinEntity(
    @PrimaryKey val dateKey: String,
    val completedHabitIdsCsv: String = "",
    val moodKey: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun completedIds(): Set<Long> {
        if (completedHabitIdsCsv.isBlank()) return emptySet()
        return completedHabitIdsCsv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .toSet()
    }

    fun moodEnum(): MoodType? = MoodType.fromKey(moodKey)
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val note: String = "",
    val deadlineEpochMillis: Long? = null,
    val hasDeadlineTime: Boolean = false,
    val isGroup: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "task_members",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["taskId"])],
)
data class TaskMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long,
    val name: String,
    val sortOrder: Int = 0,
)

data class TaskWithMembers(
    @Embedded val task: TaskEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId",
    )
    val members: List<TaskMemberEntity> = emptyList(),
) {
    fun orderedMemberNames(): List<String> =
        members.sortedBy { it.sortOrder }.map { it.name }
}

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val title: String,
    val body: String,
    val moodKey: String? = null,
    val promptUsed: String = "",
    val wordCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun moodEnum(): MoodType? = MoodType.fromKey(moodKey)
}
