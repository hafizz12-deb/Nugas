package com.example.data

import com.example.data.local.DailyCheckinEntity
import com.example.data.local.HabitCategory
import com.example.data.local.HabitEntity
import com.example.data.local.JejakDao
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MoodType
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectPalette
import com.example.data.local.TaskEntity
import com.example.data.local.TaskWithMembers
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow

class JejakRepository(private val dao: JejakDao) {
    val activeHabits: Flow<List<HabitEntity>> = dao.observeActiveHabits()
    val allHabits: Flow<List<HabitEntity>> = dao.observeAllHabits()
    val allCheckins: Flow<List<DailyCheckinEntity>> = dao.observeAllCheckins()
    val subjects: Flow<List<SubjectEntity>> = dao.observeSubjects()
    val tasksWithMembers: Flow<List<TaskWithMembers>> = dao.observeTasksWithMembers()
    val journalEntries: Flow<List<JournalEntryEntity>> = dao.observeJournalEntries()

    suspend fun ensureDefaultSubjects() {
        if (dao.countSubjects() == 0) {
            val defaults = SubjectPalette.defaultSmaSubjects.mapIndexed { idx, (name, colorHex) ->
                SubjectEntity(
                    name = name,
                    colorHex = colorHex,
                    isDefault = true,
                    sortOrder = idx,
                )
            }
            dao.insertSubjects(defaults)
        }
    }

    suspend fun addSubject(name: String, colorHex: Long): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return 0L
        val nextOrder = dao.countSubjects()
        return dao.insertSubject(
            SubjectEntity(
                name = clean,
                colorHex = colorHex,
                isDefault = false,
                sortOrder = nextOrder,
            ),
        )
    }

    suspend fun saveHabit(
        id: Long = 0L,
        title: String,
        note: String,
        category: HabitCategory,
        targetDaysPerWeek: Int,
        archived: Boolean = false,
        sortOrder: Int = 0,
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val entity = HabitEntity(
            id = id,
            title = cleanTitle,
            note = note.trim(),
            category = category.name,
            targetDaysPerWeek = targetDaysPerWeek.coerceIn(1, 7),
            archived = archived,
            sortOrder = sortOrder,
        )
        if (id == 0L) {
            dao.insertHabit(entity)
        } else {
            dao.updateHabit(entity)
        }
    }

    suspend fun toggleArchiveHabit(habit: HabitEntity) {
        dao.updateHabit(habit.copy(archived = !habit.archived))
    }

    suspend fun deleteHabit(habitId: Long) {
        dao.deleteHabitById(habitId)
    }

    suspend fun toggleHabitForDate(habitId: Long, dateKey: String) {
        val current = dao.getCheckinByDate(dateKey)
        val updatedIds = current?.completedIds()?.toMutableSet() ?: mutableSetOf()
        if (!updatedIds.add(habitId)) {
            updatedIds.remove(habitId)
        }
        dao.upsertCheckin(
            DailyCheckinEntity(
                dateKey = dateKey,
                completedHabitIdsCsv = updatedIds.sorted().joinToString(","),
                moodKey = current?.moodKey,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun setMoodForDate(dateKey: String, mood: MoodType?) {
        val current = dao.getCheckinByDate(dateKey)
        val nextMood = if (current?.moodKey == mood?.key) null else mood?.key
        dao.upsertCheckin(
            DailyCheckinEntity(
                dateKey = dateKey,
                completedHabitIdsCsv = current?.completedHabitIdsCsv.orEmpty(),
                moodKey = nextMood,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveTask(
        id: Long = 0L,
        title: String,
        note: String,
        deadlineEpochMillis: Long?,
        hasDeadlineTime: Boolean,
        isGroup: Boolean,
        memberNames: List<String>,
        subjectId: Long? = null,
        photoPath: String? = null,
        isCompleted: Boolean = false,
        completedAt: Long? = null,
        createdAt: Long = System.currentTimeMillis(),
    ): Long {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return 0L
        val now = System.currentTimeMillis()
        val task = TaskEntity(
            id = id,
            title = cleanTitle,
            note = note.trim(),
            deadlineEpochMillis = deadlineEpochMillis,
            hasDeadlineTime = deadlineEpochMillis != null && hasDeadlineTime,
            isGroup = isGroup,
            subjectId = subjectId,
            photoPath = photoPath?.takeIf { it.isNotBlank() },
            isCompleted = isCompleted,
            completedAt = if (isCompleted) (completedAt ?: now) else null,
            createdAt = if (id == 0L) now else createdAt,
            updatedAt = now,
        )
        return dao.upsertTaskWithMembers(task, if (isGroup) memberNames else emptyList())
    }

    suspend fun toggleTaskCompleted(task: TaskEntity) {
        val now = System.currentTimeMillis()
        val completed = !task.isCompleted
        dao.updateTask(
            task.copy(
                isCompleted = completed,
                completedAt = if (completed) now else null,
                updatedAt = now,
            ),
        )
    }

    suspend fun deleteTask(taskId: Long) {
        dao.deleteTaskById(taskId)
    }

    suspend fun saveJournal(
        id: Long = 0L,
        dateKey: String,
        title: String,
        body: String,
        mood: MoodType?,
        promptUsed: String,
        createdAt: Long = System.currentTimeMillis(),
    ): Long {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isEmpty() && cleanBody.isEmpty()) return 0L
        val now = System.currentTimeMillis()
        val entry = JournalEntryEntity(
            id = id,
            dateKey = dateKey,
            title = cleanTitle.ifEmpty { "Catatan ${DateUtils.dayMonthShortLabel(dateKey)}" },
            body = cleanBody,
            moodKey = mood?.key,
            promptUsed = promptUsed,
            wordCount = DateUtils.countWords("$cleanTitle $cleanBody"),
            createdAt = if (id == 0L) now else createdAt,
            updatedAt = now,
        )
        return if (id == 0L) {
            dao.insertJournal(entry)
        } else {
            dao.updateJournal(entry)
            id
        }
    }

    suspend fun deleteJournal(entryId: Long) {
        dao.deleteJournalById(entryId)
    }
}
