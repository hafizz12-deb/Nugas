package com.example.data

import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.DailyCheckinEntity
import com.example.data.local.DayScheduleMetaEntity
import com.example.data.local.ExamEntity
import com.example.data.local.HabitCategory
import com.example.data.local.HabitEntity
import com.example.data.local.JejakDao
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MoodType
import com.example.data.local.ScheduleSlotEntity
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
    val scheduleSlots: Flow<List<ScheduleSlotEntity>> = dao.observeScheduleSlots()
    val dayScheduleMeta: Flow<List<DayScheduleMetaEntity>> = dao.observeDayScheduleMeta()
    val attendanceRecords: Flow<List<AttendanceEntity>> = dao.observeAttendance()
    val exams: Flow<List<ExamEntity>> = dao.observeExams()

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

    // Schedule Slots
    suspend fun saveScheduleSlot(
        id: Long = 0L,
        dayOfWeek: Int,
        isBreak: Boolean,
        subjectId: Long?,
        customTitle: String,
        startMinutes: Int,
        endMinutes: Int,
        booksNote: String,
    ): Long {
        val safeStart = startMinutes.coerceIn(0, 23 * 60 + 59)
        val safeEnd = endMinutes.coerceIn(safeStart + 1, 24 * 60)
        val entity = ScheduleSlotEntity(
            id = id,
            dayOfWeek = dayOfWeek.coerceIn(1, 6),
            isBreak = isBreak,
            subjectId = if (isBreak) null else subjectId,
            customTitle = if (isBreak) "Istirahat" else customTitle.trim(),
            startMinutes = safeStart,
            endMinutes = safeEnd,
            booksNote = if (isBreak) "" else booksNote.trim(),
        )
        return if (id == 0L) {
            dao.insertScheduleSlot(entity)
        } else {
            dao.updateScheduleSlot(entity)
            id
        }
    }

    suspend fun deleteScheduleSlot(slotId: Long) {
        dao.deleteScheduleSlotById(slotId)
    }

    suspend fun replaceAllScheduleSlots(slots: List<ScheduleSlotEntity>) {
        dao.replaceAllScheduleSlots(slots)
    }

    // Day Metadata (Seragam, Piket, Uang Kas)
    suspend fun saveDayUniform(dayOfWeek: Int, uniform: String) {
        val existing = dao.getDayScheduleMeta(dayOfWeek) ?: DayScheduleMetaEntity(dayOfWeek = dayOfWeek)
        dao.upsertDayScheduleMeta(existing.copy(uniform = uniform.trim()))
    }

    suspend fun saveDayPiket(dayOfWeek: Int, piket: String) {
        val existing = dao.getDayScheduleMeta(dayOfWeek) ?: DayScheduleMetaEntity(dayOfWeek = dayOfWeek)
        dao.upsertDayScheduleMeta(existing.copy(piket = piket.trim()))
    }

    suspend fun saveDayKas(dayOfWeek: Int, amount: Int) {
        val existing = dao.getDayScheduleMeta(dayOfWeek) ?: DayScheduleMetaEntity(dayOfWeek = dayOfWeek)
        dao.upsertDayScheduleMeta(existing.copy(kasAmount = amount.coerceAtLeast(0)))
    }

    // Attendance
    suspend fun toggleAttendance(dateKey: String, status: AttendanceStatus) {
        val existing = dao.getAttendanceByDate(dateKey)
        if (existing?.statusKey == status.key) {
            dao.deleteAttendanceByDate(dateKey)
        } else {
            dao.upsertAttendance(
                AttendanceEntity(
                    dateKey = dateKey,
                    statusKey = status.key,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun setAttendance(dateKey: String, status: AttendanceStatus) {
        dao.upsertAttendance(
            AttendanceEntity(
                dateKey = dateKey,
                statusKey = status.key,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    // Exams
    suspend fun saveExam(
        id: Long = 0L,
        subjectId: Long?,
        title: String,
        dateKey: String,
        startMinutes: Int,
        roomOrNote: String,
    ): Long {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return 0L
        val entity = ExamEntity(
            id = id,
            subjectId = subjectId,
            title = cleanTitle,
            dateKey = dateKey,
            startMinutes = startMinutes.coerceIn(0, 23 * 60 + 59),
            roomOrNote = roomOrNote.trim(),
        )
        return if (id == 0L) {
            dao.insertExam(entity)
        } else {
            dao.updateExam(entity)
            id
        }
    }

    suspend fun deleteExam(examId: Long) {
        dao.deleteExamById(examId)
    }
}
