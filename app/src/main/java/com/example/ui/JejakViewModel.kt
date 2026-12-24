package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ai.AssistantActionType
import com.example.ai.FormattedAiError
import com.example.ai.ScheduleAssistantContext
import com.example.ai.TaskAssistantEngine
import com.example.ai.TaskQuiz
import com.example.ai.ensureFirebaseInitialized
import com.example.ai.formatAppCheckFailureMessage
import com.example.ai.getAppCheckDiagnosticDetail
import com.example.ai.getDebugAppCheckToken
import com.example.ai.getSigningCertSha256
import com.example.ai.lastFirebaseInitError
import com.example.data.JejakRepository
import com.example.data.ThemePreferences
import com.example.data.local.AttendanceStatus
import com.example.data.local.DayScheduleMetaEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectPalette
import com.example.data.local.TaskEntity
import com.example.data.local.TaskFilter
import com.example.data.local.TaskWithMembers
import java.util.Calendar
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.QuizAttemptState
import com.example.ui.components.TaskPhotoMemoryCache
import com.example.ui.components.formatMinutesDot
import com.example.ui.components.formatRupiah
import com.example.ui.components.schoolDayFullName
import com.example.ui.screens.AssistantChatMessage
import com.example.util.AssistantFileAttachment
import com.example.util.AssistantFileStorage
import com.example.util.DateUtils
import com.example.util.ScheduleJsonCodec
import com.example.util.TaskPhotoStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "JejakViewModel"
private val TASK_NUMBER_REF_REGEX = Regex("(?:\\btugas|\\bnomor|\\bno\\.?|#)\\s*0?(\\d+)", RegexOption.IGNORE_CASE)
private val QUIZ_INTENT_REGEX = Regex("\\b(kuis|quiz|latihan\\s*soal|buat(?:kan)?\\s*soal|bikin\\s*soal)\\b", RegexOption.IGNORE_CASE)
private val QUIZ_COUNT_REGEX = Regex("(\\d+)\\s*soal\\b", RegexOption.IGNORE_CASE)
private val ATTACHMENT_ACTION_INTENT_REGEX = Regex("\\b(jadwal|pelajaran|mapel|seragam|piket|uang\\s*kas|kas|ujian|absen|kehadiran|tugas|pr|deadline|tenggat|masukkan|input|tambah|tambahkan|ubah|edit|ganti|hapus|pindah)\\b", RegexOption.IGNORE_CASE)
private val DATE_KEY_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

data class TodayUiState(
    val todayKey: String = DateUtils.todayKey(),
    val todayCalendarDayOfWeek: Int = Calendar.MONDAY, // Calendar.SUNDAY..SATURDAY
    val activeTasksCount: Int = 0,
    val dueWithin2DaysTasks: List<TaskWithMembers> = emptyList(),
    val scheduleSlots: List<ScheduleSlotEntity> = emptyList(),
    val dayMetaMap: Map<Int, DayScheduleMetaEntity> = emptyMap(),
    val exams: List<ExamEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
)

data class TasksUiState(
    val allTasks: List<TaskWithMembers> = emptyList(),
    val filteredTasks: List<TaskWithMembers> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val activeFilter: TaskFilter = TaskFilter.SEMUA,
    val selectedSubjectId: Long? = null,
    val sortBySubject: Boolean = false,
    val activeCount: Int = 0,
    val groupCount: Int = 0,
    val overdueCount: Int = 0,
    val completedCount: Int = 0,
)

data class ScheduleUiState(
    val selectedDayOfWeek: Int = 1, // 1 = Senin .. 6 = Sabtu
    val weekDates: Map<Int, String> = emptyMap(), // dayOfWeek -> yyyy-MM-dd
    val allSlots: List<ScheduleSlotEntity> = emptyList(),
    val slotsForSelectedDay: List<ScheduleSlotEntity> = emptyList(),
    val dayMetaMap: Map<Int, DayScheduleMetaEntity> = emptyMap(),
    val attendanceMap: Map<String, AttendanceStatus> = emptyMap(),
    val exams: List<ExamEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val tasks: List<TaskWithMembers> = emptyList(),
    val todayKey: String = DateUtils.todayKey(),
    val todayDayOfWeek: Int = 1,
)

private fun currentSchoolDayOfWeek(): Int {
    val cal = Calendar.getInstance()
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 1 // Minggu defaults to Senin
    }
}

private fun currentWeekDateKeys(): Map<Int, String> {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val diffFromMonday = when (dow) {
        Calendar.SUNDAY -> -6
        else -> Calendar.MONDAY - dow
    }
    cal.add(Calendar.DAY_OF_YEAR, diffFromMonday)
    return (1..6).associateWith { index ->
        val key = DateUtils.epochToDateKey(cal.timeInMillis)
        if (index < 6) cal.add(Calendar.DAY_OF_YEAR, 1)
        key
    }
}

class JejakViewModel(
    private val appContext: Context,
    private val repository: JejakRepository,
    private val themePreferences: ThemePreferences,
    private val assistantEngine: TaskAssistantEngine,
) : ViewModel() {

    val isDarkMode: StateFlow<Boolean> = themePreferences.isDarkMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false,
        )

    private val taskFilter = MutableStateFlow(TaskFilter.SEMUA)
    private val selectedSubjectFilterId = MutableStateFlow<Long?>(null)
    private val sortTasksBySubject = MutableStateFlow(false)
    private val selectedScheduleDay = MutableStateFlow(currentSchoolDayOfWeek())

    private val _isStartupReady = MutableStateFlow(false)
    val isStartupReady: StateFlow<Boolean> = _isStartupReady.asStateFlow()

    init {
        viewModelScope.launch {
            withTimeoutOrNull(1800L) {
                // Ensure saved theme & initial Room data settle before opening Hari Ini.
                runCatching { themePreferences.isDarkMode.first() }
                runCatching { repository.ensureDefaultSubjects() }
                runCatching { repository.subjects.first() }
                runCatching { repository.tasksWithMembers.first() }
            }
            _isStartupReady.value = true
        }
    }

    val subjects: StateFlow<List<SubjectEntity>> = repository.subjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatMessages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AssistantChatMessage>> = _chatMessages.asStateFlow()

    private val _isAssistantLoading = MutableStateFlow(false)
    val isAssistantLoading: StateFlow<Boolean> = _isAssistantLoading.asStateFlow()

    private val _attachedAssistantTaskId = MutableStateFlow<Long?>(null)
    val attachedAssistantTask: StateFlow<TaskWithMembers?> = combine(
        _attachedAssistantTaskId,
        repository.tasksWithMembers,
    ) { attachedId, tasks ->
        if (attachedId == null) null else tasks.firstOrNull { it.task.id == attachedId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _quizAttempts = MutableStateFlow<Map<Long, QuizAttemptState>>(emptyMap())
    val quizAttempts: StateFlow<Map<Long, QuizAttemptState>> = _quizAttempts.asStateFlow()

    private val _activeQuizId = MutableStateFlow<Long?>(null)
    val activeQuizId: StateFlow<Long?> = _activeQuizId.asStateFlow()

    val todayState: StateFlow<TodayUiState> = combine(
        repository.tasksWithMembers,
        repository.scheduleSlots,
        repository.dayScheduleMeta,
        repository.exams,
        repository.subjects,
    ) { tasks, slots, metas, examList, subjectList ->
        val todayKey = DateUtils.todayKey()
        val todayCalDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val activeTasks = tasks.filter { !it.task.isCompleted }

        // Only incomplete tasks/PR with deadline <= H-2 (overdue, today, tomorrow, or 2 days ahead)
        val dueH2Tasks = activeTasks
            .filter { it.task.deadlineEpochMillis != null }
            .filter { item ->
                val dlKey = DateUtils.epochToDateKey(item.task.deadlineEpochMillis!!)
                DateUtils.daysBetween(todayKey, dlKey) <= 2
            }
            .sortedBy { it.task.deadlineEpochMillis }

        TodayUiState(
            todayKey = todayKey,
            todayCalendarDayOfWeek = todayCalDow,
            activeTasksCount = activeTasks.size,
            dueWithin2DaysTasks = dueH2Tasks,
            scheduleSlots = slots,
            dayMetaMap = metas.associateBy { it.dayOfWeek },
            exams = examList,
            subjects = subjectList,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    val tasksState: StateFlow<TasksUiState> = combine(
        repository.tasksWithMembers,
        repository.subjects,
        taskFilter,
        selectedSubjectFilterId,
        sortTasksBySubject,
    ) { tasks, subjectList, filter, subjectFilterId, sortBySubject ->
        val subjectOrderMap = subjectList.mapIndexed { idx, s -> s.id to idx }.toMap()
        val activeTasks = tasks.filter { !it.task.isCompleted }
        val completedTasks = tasks.filter { it.task.isCompleted }
        val overdueCount = activeTasks.count {
            DateUtils.describeDeadline(
                it.task.deadlineEpochMillis,
                it.task.hasDeadlineTime,
                false,
            ).urgency == DateUtils.DeadlineUrgency.OVERDUE
        }
        val baseFiltered = when (filter) {
            TaskFilter.SEMUA -> activeTasks + completedTasks
            TaskFilter.INDIVIDU -> activeTasks.filter { !it.task.isGroup }
            TaskFilter.KELOMPOK -> activeTasks.filter { it.task.isGroup }
            TaskFilter.SELESAI -> completedTasks.sortedByDescending { it.task.completedAt ?: it.task.updatedAt }
        }
        val subjectFiltered = if (subjectFilterId != null) {
            baseFiltered.filter { it.task.subjectId == subjectFilterId }
        } else {
            baseFiltered
        }
        val sorted = if (sortBySubject) {
            subjectFiltered.sortedWith(
                compareBy<TaskWithMembers>(
                    { it.task.isCompleted },
                    { subjectOrderMap[it.task.subjectId] ?: Int.MAX_VALUE },
                    { it.task.deadlineEpochMillis ?: Long.MAX_VALUE },
                ),
            )
        } else {
            subjectFiltered
        }
        TasksUiState(
            allTasks = tasks,
            filteredTasks = sorted,
            subjects = subjectList,
            activeFilter = filter,
            selectedSubjectId = subjectFilterId,
            sortBySubject = sortBySubject,
            activeCount = activeTasks.size,
            groupCount = activeTasks.count { it.task.isGroup },
            overdueCount = overdueCount,
            completedCount = completedTasks.size,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasksUiState())


    val scheduleState: StateFlow<ScheduleUiState> = combine(
        selectedScheduleDay,
        repository.scheduleSlots,
        repository.dayScheduleMeta,
        repository.attendanceRecords,
        combine(repository.exams, repository.subjects, repository.tasksWithMembers) { e, s, t -> Triple(e, s, t) },
    ) { selectedDay, slots, metas, attendances, (examList, subjectList, taskList) ->
        val weekDates = currentWeekDateKeys()
        val today = DateUtils.todayKey()
        val todayDow = currentSchoolDayOfWeek()
        val attMap = attendances.mapNotNull { rec ->
            rec.statusEnum()?.let { rec.dateKey to it }
        }.toMap()
        ScheduleUiState(
            selectedDayOfWeek = selectedDay,
            weekDates = weekDates,
            allSlots = slots,
            slotsForSelectedDay = slots.filter { it.dayOfWeek == selectedDay },
            dayMetaMap = metas.associateBy { it.dayOfWeek },
            attendanceMap = attMap,
            exams = examList,
            subjects = subjectList,
            tasks = taskList,
            todayKey = today,
            todayDayOfWeek = todayDow,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduleUiState())

    // Schedule (Jadwal)
    fun selectScheduleDay(dayOfWeek: Int) {
        selectedScheduleDay.value = dayOfWeek.coerceIn(1, 6)
    }

    fun saveScheduleSlot(
        id: Long = 0L,
        dayOfWeek: Int,
        isBreak: Boolean,
        subjectId: Long?,
        customTitle: String,
        startMinutes: Int,
        endMinutes: Int,
        booksNote: String,
    ) {
        viewModelScope.launch {
            repository.saveScheduleSlot(
                id = id,
                dayOfWeek = dayOfWeek,
                isBreak = isBreak,
                subjectId = subjectId,
                customTitle = customTitle,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                booksNote = booksNote,
            )
        }
    }

    fun deleteScheduleSlot(slotId: Long) {
        viewModelScope.launch { repository.deleteScheduleSlot(slotId) }
    }

    fun exportScheduleJson(): String {
        val snapshot = scheduleState.value
        return ScheduleJsonCodec.exportToJson(
            slots = snapshot.allSlots,
            subjects = snapshot.subjects,
        )
    }

    fun importScheduleJson(
        rawJson: String,
        onComplete: (Result<Int>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                val parsed = ScheduleJsonCodec.parseFromJson(rawJson)
                val liveSubjects = repository.subjects.first().toMutableList()
                val subjectsById = liveSubjects.associate { it.id to it.name }.toMutableMap()
                val entities = parsed.slots.map { slot ->
                    val subjectId = if (slot.isBreak) {
                        null
                    } else {
                        resolveOrCreateSubjectId(
                            rawName = slot.subjectName ?: slot.customTitle.takeIf { it.isNotBlank() },
                            liveSubjects = liveSubjects,
                            subjectsById = subjectsById,
                        )
                    }
                    ScheduleSlotEntity(
                        dayOfWeek = slot.dayOfWeek,
                        isBreak = slot.isBreak,
                        subjectId = subjectId,
                        customTitle = if (slot.isBreak) slot.customTitle.ifBlank { "Istirahat" } else slot.customTitle,
                        startMinutes = slot.startMinutes,
                        endMinutes = slot.endMinutes,
                        booksNote = if (slot.isBreak) "" else slot.booksNote,
                    )
                }
                repository.replaceAllScheduleSlots(entities)
                parsed.daysPresent.minOrNull()?.let { firstDay ->
                    selectedScheduleDay.value = firstDay.coerceIn(1, 6)
                }
                entities.size
            }
            onComplete(result)
        }
    }

    fun saveDayUniform(dayOfWeek: Int, uniform: String) {
        viewModelScope.launch { repository.saveDayUniform(dayOfWeek, uniform) }
    }

    fun saveDayPiket(dayOfWeek: Int, piket: String) {
        viewModelScope.launch { repository.saveDayPiket(dayOfWeek, piket) }
    }

    fun saveDayKas(dayOfWeek: Int, amount: Int) {
        viewModelScope.launch { repository.saveDayKas(dayOfWeek, amount) }
    }

    fun toggleAttendance(dateKey: String, status: AttendanceStatus) {
        viewModelScope.launch { repository.toggleAttendance(dateKey, status) }
    }

    fun saveExam(
        id: Long = 0L,
        subjectId: Long?,
        title: String,
        dateKey: String,
        startMinutes: Int,
        roomOrNote: String,
    ) {
        viewModelScope.launch {
            repository.saveExam(
                id = id,
                subjectId = subjectId,
                title = title,
                dateKey = dateKey,
                startMinutes = startMinutes,
                roomOrNote = roomOrNote,
            )
        }
    }

    fun deleteExam(examId: Long) {
        viewModelScope.launch { repository.deleteExam(examId) }
    }

    // Theme
    fun toggleTheme() {
        viewModelScope.launch { themePreferences.setDarkMode(!isDarkMode.value) }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { themePreferences.setDarkMode(dark) }
    }

    // Tasks + Subjects + Deadline Notification Scheduling
    fun setTaskFilter(filter: TaskFilter) {
        taskFilter.value = filter
    }

    fun setSubjectFilter(subjectId: Long?) {
        selectedSubjectFilterId.value = if (selectedSubjectFilterId.value == subjectId) null else subjectId
    }

    fun toggleSortBySubject() {
        sortTasksBySubject.value = !sortTasksBySubject.value
    }

    fun addSubject(name: String, colorHex: Long, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.addSubject(name, colorHex)
            if (id != 0L) onCreated(id)
        }
    }

    fun saveTask(
        id: Long,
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
    ) {
        viewModelScope.launch {
            val previousPhoto = if (id != 0L) {
                tasksState.value.allTasks.firstOrNull { it.task.id == id }?.task?.photoPath
            } else null

            val savedId = repository.saveTask(
                id = id,
                title = title,
                note = note,
                deadlineEpochMillis = deadlineEpochMillis,
                hasDeadlineTime = hasDeadlineTime,
                isGroup = isGroup,
                memberNames = memberNames,
                subjectId = subjectId,
                photoPath = photoPath,
                isCompleted = isCompleted,
                completedAt = completedAt,
                createdAt = createdAt,
            )
            if (savedId != 0L) {
                if (previousPhoto != null && previousPhoto != photoPath) {
                    TaskPhotoMemoryCache.evictByPath(previousPhoto)
                    TaskPhotoStorage.deleteIfInternal(appContext, previousPhoto)
                }
                val taskEntity = TaskEntity(
                    id = savedId,
                    title = title.trim(),
                    note = note.trim(),
                    deadlineEpochMillis = deadlineEpochMillis,
                    hasDeadlineTime = deadlineEpochMillis != null && hasDeadlineTime,
                    isGroup = isGroup,
                    subjectId = subjectId,
                    photoPath = photoPath,
                    isCompleted = isCompleted,
                    completedAt = completedAt,
                    createdAt = createdAt,
                )
                TaskReminderScheduler.scheduleForTask(
                    context = appContext,
                    task = taskEntity,
                    memberCount = if (isGroup) memberNames.size else 0,
                )
            }
        }
    }

    fun toggleTaskCompleted(item: TaskWithMembers) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(item.task)
            val nextCompleted = !item.task.isCompleted
            if (nextCompleted) {
                TaskReminderScheduler.cancelForTask(appContext, item.task.id)
            } else {
                TaskReminderScheduler.scheduleForTask(
                    context = appContext,
                    task = item.task.copy(isCompleted = false, completedAt = null),
                    memberCount = item.members.size,
                )
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            val existingPhoto = tasksState.value.allTasks.firstOrNull { it.task.id == taskId }?.task?.photoPath
            TaskReminderScheduler.cancelForTask(appContext, taskId)
            repository.deleteTask(taskId)
            TaskPhotoMemoryCache.evictByPath(existingPhoto)
            TaskPhotoStorage.deleteIfInternal(appContext, existingPhoto)
            if (_attachedAssistantTaskId.value == taskId) {
                _attachedAssistantTaskId.value = null
            }
        }
    }

    // AI Task Assistant (Task CRUD + Schedule CRUD + Multimodal Photo Solver)
    fun attachTaskToAssistant(taskId: Long) {
        _attachedAssistantTaskId.value = taskId
    }

    fun clearAttachedAssistantTask() {
        _attachedAssistantTaskId.value = null
    }

    fun clearAssistantChat() {
        _chatMessages.value = emptyList()
        _quizAttempts.value = emptyMap()
        _activeQuizId.value = null
    }

    fun openQuiz(quizId: Long) {
        _activeQuizId.value = quizId
    }

    fun closeQuiz() {
        _activeQuizId.value = null
    }

    fun selectQuizOption(quizId: Long, questionIndex: Int, optionIndex: Int) {
        val current = _quizAttempts.value[quizId] ?: QuizAttemptState()
        if (current.isSubmitted) return
        val next = current.copy(selectedAnswers = current.selectedAnswers + (questionIndex to optionIndex))
        _quizAttempts.value = _quizAttempts.value + (quizId to next)
    }

    fun submitQuiz(quizId: Long) {
        val current = _quizAttempts.value[quizId] ?: QuizAttemptState()
        _quizAttempts.value = _quizAttempts.value + (quizId to current.copy(isSubmitted = true))
    }

    fun retryQuiz(quizId: Long) {
        _quizAttempts.value = _quizAttempts.value + (quizId to QuizAttemptState())
    }

    fun generateQuiz(
        topicPrompt: String,
        taskIdOverride: Long? = null,
        questionCount: Int = 5,
    ) {
        if (_isAssistantLoading.value) return
        val targetTaskId = taskIdOverride ?: _attachedAssistantTaskId.value
        if (taskIdOverride != null) {
            _attachedAssistantTaskId.value = taskIdOverride
        }
        val linkedTask = targetTaskId?.let { tid ->
            tasksState.value.allTasks.firstOrNull { it.task.id == tid }
        }
        val cleanTopic = topicPrompt.trim()
        if (linkedTask == null && cleanTopic.isEmpty()) return

        val subjectName = linkedTask?.task?.subjectId?.let { sid ->
            subjects.value.firstOrNull { it.id == sid }?.name
        }
        val userLabel = buildString {
            append("Buatkan kuis latihan ($questionCount soal)")
            if (linkedTask != null) {
                append(" dari tugas \"${linkedTask.task.title}\"")
                if (cleanTopic.isNotEmpty()) append(" — fokus: $cleanTopic")
            } else {
                append(" tentang $cleanTopic")
            }
        }

        _chatMessages.value = _chatMessages.value + AssistantChatMessage(
            isUser = true,
            text = userLabel,
            photoPath = linkedTask?.task?.photoPath,
            taskTitleBadge = linkedTask?.task?.title,
        )
        _isAssistantLoading.value = true

        viewModelScope.launch {
            if (!ensureFirebaseInitialized(appContext)) {
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = lastFirebaseInitError
                        ?: "Konfigurasi Firebase belum aktif di APK ini. Pastikan app/google-services.json disertakan saat build.",
                    isError = true,
                )
                _isAssistantLoading.value = false
                return@launch
            }
            try {
                val bitmap = TaskPhotoStorage.decodeBitmap(linkedTask?.task?.photoPath, maxDimension = 1280)
                val quiz = try {
                    assistantEngine.generateQuizFromTask(
                        topicPrompt = cleanTopic,
                        taskContext = linkedTask,
                        subjectName = subjectName,
                        photoBitmap = bitmap,
                        questionCount = questionCount,
                    )
                } finally {
                    bitmap?.recycle()
                }

                _quizAttempts.value = _quizAttempts.value + (quiz.id to QuizAttemptState())
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = "Kuis siap dikerjakan! Ketuk kartu di bawah untuk menjawab langsung dan melihat evaluasi tiap soal.",
                    quiz = quiz,
                )
                _activeQuizId.value = quiz.id
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = "Pembuatan kuis terlalu lama merespons. Periksa koneksi internet lalu coba lagi.",
                    isError = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                val formatted = formatAiError(e, "Gagal membuat kuis. Silakan coba lagi.")
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = formatted.message,
                    isError = true,
                    debugTokenToCopy = formatted.copyValue,
                    copyButtonLabel = formatted.copyLabel,
                )
            } finally {
                _isAssistantLoading.value = false
            }
        }
    }

    fun sendAssistantMessage(
        userText: String,
        attachedPhotoPath: String? = null,
        attachedFile: AssistantFileAttachment? = null,
    ) {
        val clean = userText.trim()
        val linkedTask = attachedAssistantTask.value
        val imageFromFile = attachedFile?.takeIf { it.isImage }?.localPath
        val nonImageFile = attachedFile?.takeIf { !it.isImage }
        val effectivePhotoPath = attachedPhotoPath?.takeIf { it.isNotBlank() }
            ?: imageFromFile
            ?: linkedTask?.task?.photoPath
        val hasAttachment = effectivePhotoPath != null || nonImageFile != null
        if ((clean.isEmpty() && !hasAttachment) || _isAssistantLoading.value) return

        val effectivePrompt = clean.ifEmpty {
            if (nonImageFile != null) {
                "Bantu baca, rangkum, atau selesaikan isi file \"${nonImageFile.displayName}\" ini."
            } else {
                "Bantu jelaskan dan selesaikan soal atau tugas pada foto ini secara bertahap."
            }
        }

        val historySummary = _chatMessages.value
            .takeLast(6)
            .joinToString("\n") { msg ->
                val role = if (msg.isUser) "Pengguna" else "Asisten"
                "$role: ${msg.text.take(400)}"
            }

        _chatMessages.value = _chatMessages.value + AssistantChatMessage(
            isUser = true,
            text = effectivePrompt,
            photoPath = effectivePhotoPath,
            fileName = nonImageFile?.displayName,
            fileSizeLabel = nonImageFile?.let { AssistantFileStorage.formatFileSize(it.sizeBytes) },
            taskTitleBadge = linkedTask?.task?.title,
        )
        _isAssistantLoading.value = true

        viewModelScope.launch {
            if (!ensureFirebaseInitialized(appContext)) {
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = lastFirebaseInitError
                        ?: "Konfigurasi Firebase belum aktif di APK ini. Pastikan app/google-services.json disertakan saat build.",
                    isError = true,
                )
                _isAssistantLoading.value = false
                return@launch
            }
            try {
                val allTasks = repository.tasksWithMembers.first()
                val displayTasks = tasksState.value.filteredTasks.ifEmpty { allTasks }
                val liveSubjects = repository.subjects.first().toMutableList()
                val subjectsById = liveSubjects.associate { it.id to it.name }.toMutableMap()
                val liveSlots = repository.scheduleSlots.first()
                val liveMeta = repository.dayScheduleMeta.first()
                val liveAttendance = repository.attendanceRecords.first()
                val liveExams = repository.exams.first()
                val scheduleContext = ScheduleAssistantContext(
                    selectedDayOfWeek = selectedScheduleDay.value,
                    weekDates = currentWeekDateKeys(),
                    slots = liveSlots,
                    dayMetaMap = liveMeta.associateBy { it.dayOfWeek },
                    attendanceMap = liveAttendance.mapNotNull { rec ->
                        rec.statusEnum()?.let { rec.dateKey to it }
                    }.toMap(),
                    exams = liveExams,
                    todayKey = DateUtils.todayKey(),
                )
                val preparedFile = if (nonImageFile != null) {
                    AssistantFileStorage.prepareForGemini(nonImageFile)
                } else null

                val isDirectQuizRequest = (linkedTask != null || hasAttachment) &&
                    QUIZ_INTENT_REGEX.containsMatchIn(effectivePrompt)
                val isActionWithAttachmentRequest = linkedTask == null && hasAttachment &&
                    ATTACHMENT_ACTION_INTENT_REGEX.containsMatchIn(effectivePrompt)
                if (isDirectQuizRequest) {
                    val refNum = TASK_NUMBER_REF_REGEX.find(effectivePrompt)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    val quizTask = if (linkedTask != null && refNum != null && refNum >= 1) {
                        displayTasks.getOrNull(refNum - 1) ?: allTasks.getOrNull(refNum - 1) ?: linkedTask
                    } else {
                        linkedTask
                    }
                    val requestedCount = QUIZ_COUNT_REGEX.find(effectivePrompt)
                        ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(3, 8) ?: 5
                    val subjectName = quizTask?.task?.subjectId?.let { subjectsById[it] }
                    val photoToRead = if (quizTask != null && linkedTask != null && quizTask.task.id == linkedTask.task.id) {
                        effectivePhotoPath
                    } else {
                        effectivePhotoPath ?: quizTask?.task?.photoPath
                    }
                    val bitmap = TaskPhotoStorage.decodeBitmap(photoToRead, maxDimension = 1280)
                    val quiz = try {
                        assistantEngine.generateQuizFromTask(
                            topicPrompt = effectivePrompt,
                            taskContext = quizTask,
                            subjectName = subjectName,
                            photoBitmap = bitmap,
                            questionCount = requestedCount,
                            attachedFile = preparedFile,
                        )
                    } finally {
                        bitmap?.recycle()
                    }
                    _quizAttempts.value = _quizAttempts.value + (quiz.id to QuizAttemptState())
                    _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                        isUser = false,
                        text = if (quizTask != null) {
                            "Latihan soal dari tugas \"${quizTask.task.title}\" siap dikerjakan! Ketuk kartu di bawah untuk mulai menjawab dan melihat evaluasi tiap soal."
                        } else {
                            "Latihan soal siap dikerjakan! Ketuk kartu di bawah untuk mulai menjawab dan melihat evaluasi tiap soal."
                        },
                        taskTitleBadge = quizTask?.task?.title,
                        quiz = quiz,
                    )
                    _activeQuizId.value = quiz.id
                } else if (!isActionWithAttachmentRequest && (linkedTask != null || hasAttachment)) {
                    val subjectName = linkedTask?.task?.subjectId?.let { subjectsById[it] }
                    val bitmap = TaskPhotoStorage.decodeBitmap(effectivePhotoPath, maxDimension = 1280)
                    val streamingMsgId = System.nanoTime()
                    var bubbleInserted = false

                    val finalReply = try {
                        assistantEngine.helpSolveTaskStream(
                            userMessage = effectivePrompt,
                            taskContext = linkedTask,
                            subjectName = subjectName,
                            photoBitmap = bitmap,
                            historySummary = historySummary,
                            scheduleContext = scheduleContext,
                            subjectsById = subjectsById,
                            attachedFile = preparedFile,
                            onPartialText = { partial ->
                                if (!bubbleInserted) {
                                    bubbleInserted = true
                                    _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                                        id = streamingMsgId,
                                        isUser = false,
                                        text = partial,
                                    )
                                } else {
                                    _chatMessages.value = _chatMessages.value.map { msg ->
                                        if (msg.id == streamingMsgId) msg.copy(text = partial) else msg
                                    }
                                }
                            },
                        )
                    } finally {
                        bitmap?.recycle()
                    }
                    if (!bubbleInserted) {
                        _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                            id = streamingMsgId,
                            isUser = false,
                            text = finalReply,
                        )
                    }
                } else {
                    val scheduleBitmap = if (isActionWithAttachmentRequest) {
                        TaskPhotoStorage.decodeBitmap(effectivePhotoPath, maxDimension = 1280)
                    } else null
                    val result = try {
                        assistantEngine.processUserMessage(
                            userMessage = effectivePrompt,
                            currentTasks = displayTasks,
                            historySummary = historySummary,
                            subjectsById = subjectsById,
                            scheduleContext = scheduleContext,
                            photoBitmap = scheduleBitmap,
                            attachedFile = if (isActionWithAttachmentRequest) preparedFile else null,
                        )
                    } finally {
                        scheduleBitmap?.recycle()
                    }

                    val executedSummaries = mutableListOf<String>()
                    var createdQuiz: TaskQuiz? = null
                    var quizTaskTitle: String? = null
                    for (action in result.actions) {
                        when (action.type) {
                            AssistantActionType.CREATE -> {
                                if (action.title.isNotBlank()) {
                                    val parsedDeadline = TaskAssistantEngine.parseDeadlineIso(action.deadlineIso)
                                    val (dlMillis, hasTime) = if (parsedDeadline.first != null) {
                                        parsedDeadline
                                    } else {
                                        TaskAssistantEngine.inferDeadlineFromIndonesianText(effectivePrompt)
                                    }
                                    val matchedSubject = action.subjectName?.let { raw ->
                                        subjects.value.firstOrNull {
                                            it.name.equals(raw, ignoreCase = true) ||
                                                it.name.contains(raw, ignoreCase = true) ||
                                                raw.contains(it.name, ignoreCase = true)
                                        }
                                    }
                                    val isGroup = action.isGroup ?: action.members.isNotEmpty()
                                    val savedId = repository.saveTask(
                                        title = action.title,
                                        note = action.note,
                                        deadlineEpochMillis = dlMillis,
                                        hasDeadlineTime = hasTime,
                                        isGroup = isGroup,
                                        memberNames = action.members,
                                        subjectId = matchedSubject?.id,
                                    )
                                    if (savedId != 0L) {
                                        TaskReminderScheduler.scheduleForTask(
                                            context = appContext,
                                            task = TaskEntity(
                                                id = savedId,
                                                title = action.title,
                                                note = action.note,
                                                deadlineEpochMillis = dlMillis,
                                                hasDeadlineTime = hasTime,
                                                isGroup = isGroup,
                                                subjectId = matchedSubject?.id,
                                            ),
                                            memberCount = action.members.size,
                                        )
                                        val subjLabel = matchedSubject?.let { " · ${it.name}" }.orEmpty()
                                        val dlLabel = dlMillis?.let { " · ${DateUtils.fullDateTimeLabel(it, hasTime)}" }.orEmpty()
                                        val groupLabel = if (isGroup) {
                                            if (action.members.isNotEmpty()) " · Kelompok (${action.members.joinToString(", ")})"
                                            else " · Kelompok"
                                        } else " · Individu"
                                        executedSummaries.add("Ditambahkan: ${action.title}$subjLabel$dlLabel$groupLabel")
                                    }
                                }
                            }
                            AssistantActionType.COMPLETE -> {
                                val target = resolveTaskById(action.targetTaskId, displayTasks, allTasks)
                                if (target != null && !target.task.isCompleted) {
                                    repository.toggleTaskCompleted(target.task)
                                    TaskReminderScheduler.cancelForTask(appContext, target.task.id)
                                    executedSummaries.add("Ditandai selesai: ${target.task.title}")
                                }
                            }
                            AssistantActionType.UNCOMPLETE -> {
                                val target = resolveTaskById(action.targetTaskId, displayTasks, allTasks)
                                if (target != null && target.task.isCompleted) {
                                    repository.toggleTaskCompleted(target.task)
                                    TaskReminderScheduler.scheduleForTask(appContext, target.task.copy(isCompleted = false), target.members.size)
                                    executedSummaries.add("Dibuka kembali: ${target.task.title}")
                                }
                            }
                            AssistantActionType.UPDATE -> {
                                val target = resolveTaskById(action.targetTaskId, displayTasks, allTasks)
                                if (target != null) {
                                    val lowerPrompt = effectivePrompt.lowercase()
                                    val clearDeadline = "hapus tenggat" in lowerPrompt ||
                                        "tanpa tenggat" in lowerPrompt ||
                                        "kosongkan tenggat" in lowerPrompt
                                    val (dlMillis, hasTime) = when {
                                        clearDeadline -> null to false
                                        action.deadlineIso != null -> {
                                            val parsed = TaskAssistantEngine.parseDeadlineIso(action.deadlineIso)
                                            if (parsed.first != null) parsed
                                            else {
                                                val inferred = TaskAssistantEngine.inferDeadlineFromIndonesianText(effectivePrompt)
                                                if (inferred.first != null) inferred else (target.task.deadlineEpochMillis to target.task.hasDeadlineTime)
                                            }
                                        }
                                        else -> {
                                            val inferred = TaskAssistantEngine.inferDeadlineFromIndonesianText(effectivePrompt)
                                            if (inferred.first != null) inferred else (target.task.deadlineEpochMillis to target.task.hasDeadlineTime)
                                        }
                                    }
                                    val nextTitle = action.title.ifBlank { target.task.title }
                                    val nextNote = action.note.ifBlank { target.task.note }
                                    val nextGroup = if (action.members.isNotEmpty()) true else (action.isGroup ?: target.task.isGroup)
                                    val nextMembers = if (nextGroup) {
                                        action.members.ifEmpty { target.orderedMemberNames() }
                                    } else emptyList()
                                    val nextSubjectId = action.subjectName?.let { raw ->
                                        subjects.value.firstOrNull {
                                            it.name.equals(raw, ignoreCase = true) ||
                                                it.name.contains(raw, ignoreCase = true) ||
                                                raw.contains(it.name, ignoreCase = true)
                                        }?.id
                                    } ?: target.task.subjectId
                                    repository.saveTask(
                                        id = target.task.id,
                                        title = nextTitle,
                                        note = nextNote,
                                        deadlineEpochMillis = dlMillis,
                                        hasDeadlineTime = hasTime,
                                        isGroup = nextGroup,
                                        memberNames = nextMembers,
                                        subjectId = nextSubjectId,
                                        photoPath = target.task.photoPath,
                                        isCompleted = target.task.isCompleted,
                                        completedAt = target.task.completedAt,
                                        createdAt = target.task.createdAt,
                                    )
                                    TaskReminderScheduler.scheduleForTask(
                                        context = appContext,
                                        task = target.task.copy(
                                            title = nextTitle,
                                            deadlineEpochMillis = dlMillis,
                                            hasDeadlineTime = hasTime,
                                            isGroup = nextGroup,
                                            subjectId = nextSubjectId,
                                        ),
                                        memberCount = nextMembers.size,
                                    )
                                    executedSummaries.add("Diperbarui: $nextTitle")
                                }
                            }
                            AssistantActionType.DELETE -> {
                                val target = resolveTaskById(action.targetTaskId, displayTasks, allTasks)
                                if (target != null) {
                                    TaskReminderScheduler.cancelForTask(appContext, target.task.id)
                                    repository.deleteTask(target.task.id)
                                    TaskPhotoMemoryCache.evictByPath(target.task.photoPath)
                                    TaskPhotoStorage.deleteIfInternal(appContext, target.task.photoPath)
                                    executedSummaries.add("Dihapus: ${target.task.title}")
                                }
                            }
                            AssistantActionType.CREATE_QUIZ -> {
                                val refNum = TASK_NUMBER_REF_REGEX.find(effectivePrompt)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                val quizTask = resolveTaskById(action.targetTaskId, displayTasks, allTasks)
                                    ?: refNum?.takeIf { it >= 1 }?.let { num ->
                                        displayTasks.getOrNull(num - 1) ?: allTasks.getOrNull(num - 1)
                                    }
                                val subjName = quizTask?.task?.subjectId?.let { subjectsById[it] } ?: action.subjectName
                                val topicPrompt = listOf(action.title, action.note)
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                    .joinToString(" — ")
                                val bitmap = TaskPhotoStorage.decodeBitmap(quizTask?.task?.photoPath, maxDimension = 1280)
                                val quiz = try {
                                    assistantEngine.generateQuizFromTask(
                                        topicPrompt = topicPrompt,
                                        taskContext = quizTask,
                                        subjectName = subjName,
                                        photoBitmap = bitmap,
                                        questionCount = action.questionCount,
                                    )
                                } finally {
                                    bitmap?.recycle()
                                }
                                _quizAttempts.value = _quizAttempts.value + (quiz.id to QuizAttemptState())
                                createdQuiz = quiz
                                quizTaskTitle = quizTask?.task?.title
                                _activeQuizId.value = quiz.id
                            }
                            AssistantActionType.SCHEDULE_ADD_SLOT -> {
                                val dow = (action.dayOfWeek ?: scheduleContext.selectedDayOfWeek).coerceIn(1, 6)
                                val isBreak = action.isBreak == true
                                val startMin = TaskAssistantEngine.parseTimeToMinutes(action.startTime) ?: (7 * 60)
                                val endMin = TaskAssistantEngine.parseTimeToMinutes(action.endTime)
                                    ?.takeIf { it > startMin }
                                    ?: (startMin + if (isBreak) 20 else 90).coerceAtMost(23 * 60 + 59)
                                val subjectId = if (isBreak) null else {
                                    resolveOrCreateSubjectId(
                                        rawName = action.subjectName ?: action.title.takeIf { it.isNotBlank() },
                                        liveSubjects = liveSubjects,
                                        subjectsById = subjectsById,
                                    )
                                }
                                val label = if (isBreak) {
                                    action.title.ifBlank { "Istirahat" }
                                } else {
                                    subjectId?.let { subjectsById[it] } ?: action.title.ifBlank { "Pelajaran" }
                                }
                                repository.saveScheduleSlot(
                                    dayOfWeek = dow,
                                    isBreak = isBreak,
                                    subjectId = subjectId,
                                    customTitle = if (isBreak) label else action.title,
                                    startMinutes = startMin,
                                    endMinutes = endMin,
                                    booksNote = if (isBreak) "" else action.booksNote.orEmpty(),
                                )
                                selectedScheduleDay.value = dow
                                executedSummaries.add(
                                    "Jadwal ditambah: $label · ${schoolDayFullName(dow)} ${formatMinutesDot(startMin)}–${formatMinutesDot(endMin)}",
                                )
                            }
                            AssistantActionType.SCHEDULE_UPDATE_SLOT -> {
                                val target = liveSlots.firstOrNull { it.id == action.targetSlotId }
                                if (target != null) {
                                    val nextDow = (action.dayOfWeek ?: target.dayOfWeek).coerceIn(1, 6)
                                    val nextIsBreak = action.isBreak ?: target.isBreak
                                    val nextStart = TaskAssistantEngine.parseTimeToMinutes(action.startTime) ?: target.startMinutes
                                    val parsedEnd = TaskAssistantEngine.parseTimeToMinutes(action.endTime)
                                    val duration = (target.endMinutes - target.startMinutes).coerceAtLeast(15)
                                    val nextEnd = when {
                                        parsedEnd != null && parsedEnd > nextStart -> parsedEnd
                                        action.startTime != null && parsedEnd == null -> (nextStart + duration).coerceAtMost(24 * 60)
                                        target.endMinutes > nextStart -> target.endMinutes
                                        else -> (nextStart + duration).coerceAtMost(24 * 60)
                                    }
                                    val nextSubjectId = if (nextIsBreak) null else {
                                        val requestedSubj = action.subjectName
                                        if (!requestedSubj.isNullOrBlank()) {
                                            resolveOrCreateSubjectId(requestedSubj, liveSubjects, subjectsById)
                                        } else {
                                            target.subjectId
                                        }
                                    }
                                    val nextTitle = if (nextIsBreak) {
                                        action.title.ifBlank { target.customTitle.ifBlank { "Istirahat" } }
                                    } else {
                                        action.title.ifBlank { target.customTitle }
                                    }
                                    val nextBooks = if (nextIsBreak) "" else (action.booksNote ?: target.booksNote)
                                    repository.saveScheduleSlot(
                                        id = target.id,
                                        dayOfWeek = nextDow,
                                        isBreak = nextIsBreak,
                                        subjectId = nextSubjectId,
                                        customTitle = nextTitle,
                                        startMinutes = nextStart,
                                        endMinutes = nextEnd,
                                        booksNote = nextBooks,
                                    )
                                    val label = if (nextIsBreak) nextTitle else {
                                        nextSubjectId?.let { subjectsById[it] } ?: nextTitle.ifBlank { "Pelajaran" }
                                    }
                                    selectedScheduleDay.value = nextDow
                                    executedSummaries.add(
                                        "Jadwal diubah: $label · ${schoolDayFullName(nextDow)} ${formatMinutesDot(nextStart)}–${formatMinutesDot(nextEnd)}",
                                    )
                                }
                            }
                            AssistantActionType.SCHEDULE_DELETE_SLOT -> {
                                val target = liveSlots.firstOrNull { it.id == action.targetSlotId }
                                if (target != null) {
                                    repository.deleteScheduleSlot(target.id)
                                    val label = if (target.isBreak) {
                                        target.customTitle.ifBlank { "Istirahat" }
                                    } else {
                                        target.subjectId?.let { subjectsById[it] } ?: target.customTitle.ifBlank { "Pelajaran" }
                                    }
                                    selectedScheduleDay.value = target.dayOfWeek
                                    executedSummaries.add(
                                        "Jadwal dihapus: $label · ${schoolDayFullName(target.dayOfWeek)} ${formatMinutesDot(target.startMinutes)}",
                                    )
                                }
                            }
                            AssistantActionType.SCHEDULE_SET_UNIFORM -> {
                                val dow = (action.dayOfWeek ?: scheduleContext.selectedDayOfWeek).coerceIn(1, 6)
                                val uniformVal = action.uniform.orEmpty().trim()
                                repository.saveDayUniform(dow, uniformVal)
                                selectedScheduleDay.value = dow
                                executedSummaries.add(
                                    if (uniformVal.isNotEmpty()) "Seragam ${schoolDayFullName(dow)}: $uniformVal"
                                    else "Seragam ${schoolDayFullName(dow)} dihapus",
                                )
                            }
                            AssistantActionType.SCHEDULE_SET_PIKET -> {
                                val dow = (action.dayOfWeek ?: scheduleContext.selectedDayOfWeek).coerceIn(1, 6)
                                val piketVal = action.piket.orEmpty().trim()
                                repository.saveDayPiket(dow, piketVal)
                                selectedScheduleDay.value = dow
                                executedSummaries.add(
                                    if (piketVal.isNotEmpty()) "Piket ${schoolDayFullName(dow)}: $piketVal"
                                    else "Piket ${schoolDayFullName(dow)} dihapus",
                                )
                            }
                            AssistantActionType.SCHEDULE_SET_KAS -> {
                                val dow = (action.dayOfWeek ?: scheduleContext.selectedDayOfWeek).coerceIn(1, 6)
                                val amount = (action.kasAmount ?: 0).coerceAtLeast(0)
                                repository.saveDayKas(dow, amount)
                                selectedScheduleDay.value = dow
                                executedSummaries.add(
                                    if (amount > 0) "Uang kas ${schoolDayFullName(dow)}: ${formatRupiah(amount)}"
                                    else "Uang kas ${schoolDayFullName(dow)} dihapus",
                                )
                            }
                            AssistantActionType.SCHEDULE_SET_ATTENDANCE -> {
                                val rawStatus = action.attendanceStatus?.trim()?.uppercase()
                                val status = AttendanceStatus.entries.firstOrNull { it.name == rawStatus }
                                val dateKey = action.examDate?.takeIf { DATE_KEY_REGEX.matches(it) }
                                    ?: action.dayOfWeek?.let { scheduleContext.weekDates[it] }
                                    ?: scheduleContext.todayKey
                                if (status != null) {
                                    repository.setAttendance(dateKey, status)
                                    val dateLabel = if (dateKey == scheduleContext.todayKey) "hari ini" else DateUtils.dayMonthShortLabel(dateKey)
                                    executedSummaries.add("Kehadiran $dateLabel: ${status.label}")
                                }
                            }
                            AssistantActionType.EXAM_ADD -> {
                                val examTitle = action.title.ifBlank { action.subjectName.orEmpty().ifBlank { "Ujian" } }
                                val examDate = action.examDate?.takeIf { DATE_KEY_REGEX.matches(it) }
                                    ?: action.deadlineIso?.take(10)?.takeIf { DATE_KEY_REGEX.matches(it) }
                                    ?: scheduleContext.todayKey
                                val startMin = TaskAssistantEngine.parseTimeToMinutes(action.startTime) ?: (7 * 60 + 30)
                                val subjectId = resolveOrCreateSubjectId(action.subjectName, liveSubjects, subjectsById)
                                val savedId = repository.saveExam(
                                    subjectId = subjectId,
                                    title = examTitle,
                                    dateKey = examDate,
                                    startMinutes = startMin,
                                    roomOrNote = action.roomOrNote.orEmpty(),
                                )
                                if (savedId != 0L) {
                                    executedSummaries.add(
                                        "Ujian ditambah: $examTitle · ${DateUtils.dayMonthShortLabel(examDate)} ${formatMinutesDot(startMin)}",
                                    )
                                }
                            }
                            AssistantActionType.EXAM_UPDATE -> {
                                val target = liveExams.firstOrNull { it.id == action.targetExamId }
                                if (target != null) {
                                    val nextTitle = action.title.ifBlank { target.title }
                                    val nextDate = action.examDate?.takeIf { DATE_KEY_REGEX.matches(it) } ?: target.dateKey
                                    val nextStart = TaskAssistantEngine.parseTimeToMinutes(action.startTime) ?: target.startMinutes
                                    val nextSubjectId = if (!action.subjectName.isNullOrBlank()) {
                                        resolveOrCreateSubjectId(action.subjectName, liveSubjects, subjectsById)
                                    } else {
                                        target.subjectId
                                    }
                                    val nextRoom = action.roomOrNote ?: target.roomOrNote
                                    repository.saveExam(
                                        id = target.id,
                                        subjectId = nextSubjectId,
                                        title = nextTitle,
                                        dateKey = nextDate,
                                        startMinutes = nextStart,
                                        roomOrNote = nextRoom,
                                    )
                                    executedSummaries.add(
                                        "Ujian diubah: $nextTitle · ${DateUtils.dayMonthShortLabel(nextDate)} ${formatMinutesDot(nextStart)}",
                                    )
                                }
                            }
                            AssistantActionType.EXAM_DELETE -> {
                                val target = liveExams.firstOrNull { it.id == action.targetExamId }
                                if (target != null) {
                                    repository.deleteExam(target.id)
                                    executedSummaries.add("Ujian dihapus: ${target.title}")
                                }
                            }
                            AssistantActionType.NONE -> Unit
                        }
                    }

                    _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                        isUser = false,
                        text = result.reply.ifBlank {
                            if (createdQuiz != null) {
                                "Latihan soal siap dikerjakan! Ketuk kartu di bawah untuk menjawab dan melihat evaluasi tiap soal."
                            } else {
                                "Baik, sudah saya proses."
                            }
                        },
                        actionSummaries = executedSummaries,
                        taskTitleBadge = quizTaskTitle,
                        quiz = createdQuiz,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant request timed out", e)
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = "Permintaan terlalu lama merespons. Periksa koneksi internet lalu coba kirim ulang.",
                    isError = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant request failed", e)
                val formatted = formatAiError(e, "Gagal menghubungi asisten AI.")
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = formatted.message,
                    isError = true,
                    debugTokenToCopy = formatted.copyValue,
                    copyButtonLabel = formatted.copyLabel,
                )
            } finally {
                _isAssistantLoading.value = false
            }
        }
    }

    private suspend fun formatAiError(e: Exception, fallback: String): FormattedAiError {
        val raw = e.localizedMessage?.trim().orEmpty()
        val lower = raw.lowercase()
        val isAppCheckError = "app check" in lower || "attestation" in lower || ("403" in lower && "firebase" in lower)
        return when {
            isAppCheckError -> {
                val diagnosticDetail = getAppCheckDiagnosticDetail(appContext)
                val debugToken = if (BuildConfig.DEBUG) getDebugAppCheckToken(appContext) else null
                val signingSha256 = if (!BuildConfig.DEBUG) getSigningCertSha256(appContext) else null
                formatAppCheckFailureMessage(
                    isDebugBuild = BuildConfig.DEBUG,
                    rawError = raw,
                    debugToken = debugToken,
                    signingSha256 = signingSha256,
                    diagnosticDetail = diagnosticDetail,
                )
            }
            "unable to resolve host" in lower || "failed to connect" in lower || "network" in lower ->
                FormattedAiError("Tidak ada koneksi internet atau server AI tidak terjangkau. Periksa jaringan lalu coba lagi.")
            raw.isNotEmpty() -> FormattedAiError(raw)
            else -> FormattedAiError(fallback)
        }
    }

    private fun resolveTaskById(
        targetTaskId: Long,
        displayTasks: List<TaskWithMembers>,
        allTasks: List<TaskWithMembers>,
    ): TaskWithMembers? {
        if (targetTaskId <= 0L) return null
        return displayTasks.firstOrNull { it.task.id == targetTaskId }
            ?: allTasks.firstOrNull { it.task.id == targetTaskId }
    }

    private suspend fun resolveOrCreateSubjectId(
        rawName: String?,
        liveSubjects: MutableList<SubjectEntity>,
        subjectsById: MutableMap<Long, String>,
    ): Long? {
        val cleaned = rawName?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val aliasMap = mapOf(
            "mtk" to "Matematika",
            "math" to "Matematika",
            "b. indo" to "Bahasa Indonesia",
            "b indo" to "Bahasa Indonesia",
            "bindo" to "Bahasa Indonesia",
            "indonesia" to "Bahasa Indonesia",
            "b. ing" to "Bahasa Inggris",
            "b ing" to "Bahasa Inggris",
            "bing" to "Bahasa Inggris",
            "inggris" to "Bahasa Inggris",
            "pjok" to "Penjasorkes",
            "olahraga" to "Penjasorkes",
            "penjas" to "Penjasorkes",
            "agama" to "Pendidikan Agama",
            "pai" to "Pendidikan Agama",
            "pkn" to "PPKn",
            "ppkn" to "PPKn",
            "tik" to "Informatika",
            "komputer" to "Informatika",
            "senbud" to "Seni Budaya",
        )
        val canonical = aliasMap[cleaned.lowercase()] ?: cleaned
        val matched = liveSubjects.firstOrNull {
            it.name.equals(canonical, ignoreCase = true) ||
                it.name.equals(cleaned, ignoreCase = true)
        } ?: liveSubjects.firstOrNull {
            it.name.contains(canonical, ignoreCase = true) ||
                canonical.contains(it.name, ignoreCase = true)
        }
        if (matched != null) return matched.id

        val swatch = SubjectPalette.swatches[liveSubjects.size % SubjectPalette.swatches.size]
        val newId = repository.addSubject(canonical, swatch)
        if (newId != 0L) {
            val entity = SubjectEntity(id = newId, name = canonical, colorHex = swatch, isDefault = false, sortOrder = liveSubjects.size)
            liveSubjects.add(entity)
            subjectsById[newId] = canonical
            return newId
        }
        return null
    }
}
