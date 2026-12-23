package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JejakDao {
    // Habits
    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY sortOrder ASC, createdAt ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY archived ASC, sortOrder ASC, createdAt ASC")
    fun observeAllHabits(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabitById(habitId: Long)

    // Daily Check-ins
    @Query("SELECT * FROM daily_checkins ORDER BY dateKey DESC")
    fun observeAllCheckins(): Flow<List<DailyCheckinEntity>>

    @Query("SELECT * FROM daily_checkins WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getCheckinByDate(dateKey: String): DailyCheckinEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckin(checkin: DailyCheckinEntity)

    // Tasks & Group Members
    @Transaction
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, CASE WHEN deadlineEpochMillis IS NULL THEN 1 ELSE 0 END, deadlineEpochMillis ASC, updatedAt DESC")
    fun observeTasksWithMembers(): Flow<List<TaskWithMembers>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND deadlineEpochMillis IS NOT NULL")
    suspend fun getUpcomingIncompleteTasks(): List<TaskWithMembers>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM task_members WHERE taskId = :taskId")
    suspend fun clearMembersForTask(taskId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<TaskMemberEntity>)

    @Transaction
    suspend fun upsertTaskWithMembers(
        task: TaskEntity,
        memberNames: List<String>,
    ): Long {
        val taskId = if (task.id == 0L) {
            insertTask(task)
        } else {
            updateTask(task)
            task.id
        }
        clearMembersForTask(taskId)
        if (task.isGroup && memberNames.isNotEmpty()) {
            val cleaned = memberNames
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
            val entities = cleaned.mapIndexed { index, name ->
                TaskMemberEntity(taskId = taskId, name = name, sortOrder = index)
            }
            if (entities.isNotEmpty()) {
                insertMembers(entities)
            }
        }
        return taskId
    }

    // Subjects (Mata Pelajaran)
    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, name ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun countSubjects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubjects(subjects: List<SubjectEntity>)

    @Query("DELETE FROM subjects WHERE id = :subjectId")
    suspend fun deleteSubjectById(subjectId: Long)

    // Journals
    @Query("SELECT * FROM journal_entries ORDER BY dateKey DESC, updatedAt DESC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE id = :entryId LIMIT 1")
    suspend fun getJournalEntryById(entryId: Long): JournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournal(entry: JournalEntryEntity): Long

    @Update
    suspend fun updateJournal(entry: JournalEntryEntity)

    @Delete
    suspend fun deleteJournal(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :entryId")
    suspend fun deleteJournalById(entryId: Long)

    // Schedule Slots
    @Query("SELECT * FROM schedule_slots ORDER BY dayOfWeek ASC, startMinutes ASC, id ASC")
    fun observeScheduleSlots(): Flow<List<ScheduleSlotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleSlot(slot: ScheduleSlotEntity): Long

    @Update
    suspend fun updateScheduleSlot(slot: ScheduleSlotEntity)

    @Query("DELETE FROM schedule_slots WHERE id = :slotId")
    suspend fun deleteScheduleSlotById(slotId: Long)

    @Query("DELETE FROM schedule_slots")
    suspend fun clearAllScheduleSlots()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleSlots(slots: List<ScheduleSlotEntity>)

    @Transaction
    suspend fun replaceAllScheduleSlots(slots: List<ScheduleSlotEntity>) {
        clearAllScheduleSlots()
        if (slots.isNotEmpty()) {
            insertScheduleSlots(slots)
        }
    }

    // Daily Schedule Metadata (Seragam, Piket, Uang Kas)
    @Query("SELECT * FROM day_schedule_meta ORDER BY dayOfWeek ASC")
    fun observeDayScheduleMeta(): Flow<List<DayScheduleMetaEntity>>

    @Query("SELECT * FROM day_schedule_meta WHERE dayOfWeek = :dayOfWeek LIMIT 1")
    suspend fun getDayScheduleMeta(dayOfWeek: Int): DayScheduleMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayScheduleMeta(meta: DayScheduleMetaEntity)

    // Attendance
    @Query("SELECT * FROM attendance_records ORDER BY dateKey DESC")
    fun observeAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance_records WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getAttendanceByDate(dateKey: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceEntity)

    @Query("DELETE FROM attendance_records WHERE dateKey = :dateKey")
    suspend fun deleteAttendanceByDate(dateKey: String)

    // Exams
    @Query("SELECT * FROM exams ORDER BY dateKey ASC, startMinutes ASC, id ASC")
    fun observeExams(): Flow<List<ExamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: ExamEntity): Long

    @Update
    suspend fun updateExam(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE id = :examId")
    suspend fun deleteExamById(examId: Long)
}
