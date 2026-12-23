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

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
)

object SubjectPalette {
    val swatches: List<Long> = listOf(
        0xFF5E84A2, // Biru Tinta
        0xFFC96A52, // Terakota
        0xFF6B8E78, // Sage
        0xFF8B72A8, // Lembayung
        0xFFC4934E, // Oker Emas
        0xFF5D8E5A, // Daun Zaitun
        0xFFA87B5A, // Karamel
        0xFF4F8A8B, // Pirus Teduh
        0xFF9C6A82, // Mawar Debu
        0xFF4F7DA1, // Biru Baja
        0xFFB85A5A, // Merah Bata
        0xFF5E9484, // Zamrud Lembut
    )

    val defaultSmaSubjects: List<Pair<String, Long>> = listOf(
        "Matematika" to 0xFF5E84A2,
        "Bahasa Indonesia" to 0xFFC96A52,
        "Bahasa Inggris" to 0xFF6B8E78,
        "Fisika" to 0xFF8B72A8,
        "Kimia" to 0xFFC4934E,
        "Biologi" to 0xFF5D8E5A,
        "Sejarah" to 0xFFA87B5A,
        "Geografi" to 0xFF4F8A8B,
        "Ekonomi" to 0xFFB88642,
        "Sosiologi" to 0xFF9C6A82,
        "Informatika" to 0xFF4F7DA1,
        "Pendidikan Agama" to 0xFF7B8C5E,
        "PPKn" to 0xFFB85A5A,
        "Seni Budaya" to 0xFFB07898,
        "Penjasorkes" to 0xFF5E9484,
    )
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
    val subjectId: Long? = null,
    val photoPath: String? = null,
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

enum class AttendanceStatus(val key: String, val label: String) {
    HADIR("hadir", "Hadir"),
    IZIN("izin", "Izin"),
    SAKIT("sakit", "Sakit"),
    ALPA("alpa", "Alpa");

    companion object {
        fun fromKey(key: String?): AttendanceStatus? = entries.firstOrNull { it.key == key }
    }
}

@Entity(tableName = "schedule_slots")
data class ScheduleSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dayOfWeek: Int, // 1 = Senin .. 6 = Sabtu
    val isBreak: Boolean = false,
    val subjectId: Long? = null,
    val customTitle: String = "",
    val startMinutes: Int, // minutes from midnight
    val endMinutes: Int,
    val booksNote: String = "",
) {
    fun booksList(): List<String> =
        booksNote.lines().map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(tableName = "day_schedule_meta")
data class DayScheduleMetaEntity(
    @PrimaryKey val dayOfWeek: Int, // 1 = Senin .. 6 = Sabtu
    val uniform: String = "",
    val piket: String = "",
    val kasAmount: Int = 0,
)

@Entity(tableName = "attendance_records")
data class AttendanceEntity(
    @PrimaryKey val dateKey: String,
    val statusKey: String,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun statusEnum(): AttendanceStatus? = AttendanceStatus.fromKey(statusKey)
}

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subjectId: Long? = null,
    val title: String,
    val dateKey: String,
    val startMinutes: Int = 7 * 60 + 30,
    val roomOrNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
