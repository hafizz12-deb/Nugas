package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AssistantActionType
import com.example.ai.TaskAssistantEngine
import com.example.ai.TaskQuiz
import com.example.data.JejakRepository
import com.example.data.ThemePreferences
import com.example.data.local.DailyCheckinEntity
import com.example.data.local.HabitCategory
import com.example.data.local.HabitEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MoodType
import com.example.data.local.SubjectEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskFilter
import com.example.data.local.TaskWithMembers
import com.example.focus.FocusMonitorService
import com.example.focus.FocusPreferences
import com.example.focus.FocusSessionConfig
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.QuizAttemptState
import com.example.ui.components.TaskPhotoMemoryCache
import com.example.ui.screens.AssistantChatMessage
import com.example.util.DateUtils
import com.example.util.TaskPhotoStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JejakViewModel"
private val TASK_NUMBER_REF_REGEX = Regex("(?:\\btugas|\\bnomor|\\bno\\.?|#)\\s*0?(\\d+)", RegexOption.IGNORE_CASE)
private val QUIZ_INTENT_REGEX = Regex("\\b(kuis|quiz|latihan\\s*soal|buat(?:kan)?\\s*soal|bikin\\s*soal)\\b", RegexOption.IGNORE_CASE)
private val QUIZ_COUNT_REGEX = Regex("(\\d+)\\s*soal\\b", RegexOption.IGNORE_CASE)

data class HabitDayItem(
    val habit: HabitEntity,
    val isDone: Boolean,
    val currentStreak: Int,
)

data class WeekDaySummary(
    val dateKey: String,
    val dayShort: String,
    val dayNumber: String,
    val completedCount: Int,
    val totalCount: Int,
    val isToday: Boolean,
    val isSelected: Boolean,
)

data class TodayUiState(
    val selectedDateKey: String = DateUtils.todayKey(),
    val weekDays: List<WeekDaySummary> = emptyList(),
    val habits: List<HabitDayItem> = emptyList(),
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val mood: MoodType? = null,
    val urgentTasksCount: Int = 0,
    val nextUrgentTask: TaskWithMembers? = null,
    val hasJournalForSelectedDay: Boolean = false,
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

data class JournalUiState(
    val allEntries: List<JournalEntryEntity> = emptyList(),
    val filteredEntries: List<JournalEntryEntity> = emptyList(),
    val searchQuery: String = "",
    val moodFilter: MoodType? = null,
    val habitCountByDate: Map<String, Int> = emptyMap(),
)

data class HeatmapDay(
    val dateKey: String,
    val completedCount: Int,
    val totalActiveHabits: Int,
    val ratio: Float,
    val isFuture: Boolean,
)

data class HabitBreakdownItem(
    val habit: HabitEntity,
    val completedIn30Days: Int,
    val rate: Float,
    val streak: Int,
)

data class InsightsUiState(
    val consistency30DaysPercent: Int = 0,
    val bestStreakDays: Int = 0,
    val totalJournalEntries: Int = 0,
    val completedTasksTotal: Int = 0,
    val activeTasksTotal: Int = 0,
    val heatmapWeeks: List<List<HeatmapDay>> = emptyList(),
    val habitBreakdown: List<HabitBreakdownItem> = emptyList(),
)

class JejakViewModel(
    private val appContext: Context,
    private val repository: JejakRepository,
    private val themePreferences: ThemePreferences,
    private val focusPreferences: FocusPreferences,
    private val assistantEngine: TaskAssistantEngine,
) : ViewModel() {

    val isDarkMode: StateFlow<Boolean> = themePreferences.isDarkMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false,
        )

    val focusConfig: StateFlow<FocusSessionConfig> = focusPreferences.config
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = FocusSessionConfig(),
        )

    private val selectedDateKey = MutableStateFlow(DateUtils.todayKey())
    private val taskFilter = MutableStateFlow(TaskFilter.SEMUA)
    private val selectedSubjectFilterId = MutableStateFlow<Long?>(null)
    private val sortTasksBySubject = MutableStateFlow(false)
    private val journalSearch = MutableStateFlow("")
    private val journalMoodFilter = MutableStateFlow<MoodType?>(null)

    init {
        viewModelScope.launch {
            repository.ensureDefaultSubjects()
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

    val allHabits: StateFlow<List<HabitEntity>> = repository.allHabits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val checkinMapFlow = repository.allCheckins

    val todayState: StateFlow<TodayUiState> = combine(
        selectedDateKey,
        repository.activeHabits,
        checkinMapFlow,
        repository.tasksWithMembers,
        repository.journalEntries,
    ) { dateKey, habits, checkins, tasks, journals ->
        val byDate = checkins.associateBy { it.dateKey }
        val activeIds = habits.map { it.id }.toSet()
        val selectedCheckin = byDate[dateKey]
        val completedForSelected = selectedCheckin?.completedIds()?.intersect(activeIds) ?: emptySet()

        val todayKey = DateUtils.todayKey()
        val weekKeys = DateUtils.recentDaysKeys(7, todayKey)
        val weekSummaries = weekKeys.map { key ->
            val count = byDate[key]?.completedIds()?.count { it in activeIds } ?: 0
            WeekDaySummary(
                dateKey = key,
                dayShort = DateUtils.dayShortLabel(key),
                dayNumber = DateUtils.dayNumberLabel(key),
                completedCount = count,
                totalCount = habits.size,
                isToday = key == todayKey,
                isSelected = key == dateKey,
            )
        }

        val habitItems = habits.map { habit ->
            HabitDayItem(
                habit = habit,
                isDone = habit.id in completedForSelected,
                currentStreak = calculateStreakForHabit(habit.id, byDate, todayKey),
            )
        }

        val urgentTasks = tasks
            .filter { !it.task.isCompleted && it.task.deadlineEpochMillis != null }
            .filter {
                val urgency = DateUtils.describeDeadline(
                    it.task.deadlineEpochMillis,
                    it.task.hasDeadlineTime,
                    false,
                ).urgency
                urgency == DateUtils.DeadlineUrgency.OVERDUE || urgency == DateUtils.DeadlineUrgency.TODAY
            }
            .sortedBy { it.task.deadlineEpochMillis }

        TodayUiState(
            selectedDateKey = dateKey,
            weekDays = weekSummaries,
            habits = habitItems,
            completedCount = completedForSelected.size,
            totalCount = habits.size,
            mood = selectedCheckin?.moodEnum(),
            urgentTasksCount = urgentTasks.size,
            nextUrgentTask = urgentTasks.firstOrNull(),
            hasJournalForSelectedDay = journals.any { it.dateKey == dateKey },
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

    val journalState: StateFlow<JournalUiState> = combine(
        repository.journalEntries,
        journalSearch,
        journalMoodFilter,
        checkinMapFlow,
    ) { entries, query, mood, checkins ->
        val q = query.trim().lowercase()
        val filtered = entries.filter { entry ->
            val matchesMood = mood == null || entry.moodKey == mood.key
            val matchesQuery = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.body.lowercase().contains(q) ||
                entry.dateKey.contains(q)
            matchesMood && matchesQuery
        }
        val habitCounts = checkins.associate { it.dateKey to it.completedIds().size }
        JournalUiState(
            allEntries = entries,
            filteredEntries = filtered,
            searchQuery = query,
            moodFilter = mood,
            habitCountByDate = habitCounts,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JournalUiState())

    val insightsState: StateFlow<InsightsUiState> = combine(
        repository.activeHabits,
        checkinMapFlow,
        repository.journalEntries,
        repository.tasksWithMembers,
    ) { habits, checkins, journals, tasks ->
        val byDate = checkins.associateBy { it.dateKey }
        val activeIds = habits.map { it.id }.toSet()
        val today = DateUtils.todayKey()

        val last30Keys = DateUtils.recentDaysKeys(30, today)
        val totalSlots = habits.size * 30
        val completedSlots = if (habits.isEmpty()) 0 else {
            last30Keys.sumOf { key -> byDate[key]?.completedIds()?.count { it in activeIds } ?: 0 }
        }
        val consistencyPct = if (totalSlots == 0) 0 else ((completedSlots * 100f) / totalSlots).toInt().coerceIn(0, 100)

        val breakdown = habits.map { habit ->
            val count30 = last30Keys.count { key -> byDate[key]?.completedIds()?.contains(habit.id) == true }
            val best = calculateBestStreakForHabit(habit.id, byDate)
            HabitBreakdownItem(
                habit = habit,
                completedIn30Days = count30,
                rate = (count30 / 30f).coerceIn(0f, 1f),
                streak = best,
            )
        }
        val overallBestStreak = breakdown.maxOfOrNull { it.streak } ?: 0

        val totalDays = 12 * 7
        val heatKeys = DateUtils.recentDaysKeys(totalDays, today)
        val heatmapWeeks = heatKeys.chunked(7).map { week ->
            week.map { key ->
                val count = byDate[key]?.completedIds()?.count { it in activeIds } ?: 0
                val ratio = if (habits.isEmpty()) 0f else (count.toFloat() / habits.size).coerceIn(0f, 1f)
                HeatmapDay(
                    dateKey = key,
                    completedCount = count,
                    totalActiveHabits = habits.size,
                    ratio = ratio,
                    isFuture = key > today,
                )
            }
        }

        InsightsUiState(
            consistency30DaysPercent = consistencyPct,
            bestStreakDays = overallBestStreak,
            totalJournalEntries = journals.size,
            completedTasksTotal = tasks.count { it.task.isCompleted },
            activeTasksTotal = tasks.count { !it.task.isCompleted },
            heatmapWeeks = heatmapWeeks,
            habitBreakdown = breakdown,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightsUiState())

    // Theme
    fun toggleTheme() {
        viewModelScope.launch { themePreferences.setDarkMode(!isDarkMode.value) }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { themePreferences.setDarkMode(dark) }
    }

    // Habits
    fun selectDate(dateKey: String) {
        selectedDateKey.value = dateKey
    }

    fun toggleHabitDone(habitId: Long, dateKey: String = selectedDateKey.value) {
        viewModelScope.launch { repository.toggleHabitForDate(habitId, dateKey) }
    }

    fun selectMoodForSelectedDate(mood: MoodType) {
        viewModelScope.launch { repository.setMoodForDate(selectedDateKey.value, mood) }
    }

    fun saveHabit(
        id: Long,
        title: String,
        note: String,
        category: HabitCategory,
        targetDaysPerWeek: Int,
        archived: Boolean = false,
    ) {
        viewModelScope.launch {
            val nextOrder = if (id == 0L) allHabits.value.size else {
                allHabits.value.firstOrNull { it.id == id }?.sortOrder ?: 0
            }
            repository.saveHabit(id, title, note, category, targetDaysPerWeek, archived, nextOrder)
        }
    }

    fun toggleArchiveHabit(habit: HabitEntity) {
        viewModelScope.launch { repository.toggleArchiveHabit(habit) }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch { repository.deleteHabit(habitId) }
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

    // Focus Mode / App Blocker
    fun setFocusDuration(minutes: Int) {
        viewModelScope.launch { focusPreferences.setDurationMinutes(minutes) }
    }

    fun startFocusSession() {
        viewModelScope.launch {
            val mins = focusConfig.value.durationMinutes
            focusPreferences.startSession(mins)
            runCatching { FocusMonitorService.start(appContext) }
                .onFailure { Log.e(TAG, "Failed to start FocusMonitorService", it) }
        }
    }

    fun stopFocusSession() {
        viewModelScope.launch {
            focusPreferences.stopSession()
            FocusMonitorService.stop(appContext)
        }
    }

    fun toggleBlockedApp(packageName: String) {
        viewModelScope.launch { focusPreferences.toggleBlockedPackage(packageName) }
    }

    fun addCustomBlockedPackage(packageName: String) {
        viewModelScope.launch { focusPreferences.addBlockedPackage(packageName) }
    }

    // AI Task Assistant (Task CRUD + Multimodal Photo Solver)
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
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = e.localizedMessage ?: "Gagal membuat kuis. Silakan coba lagi.",
                    isError = true,
                )
            } finally {
                _isAssistantLoading.value = false
            }
        }
    }

    fun sendAssistantMessage(userText: String, attachedPhotoPath: String? = null) {
        val clean = userText.trim()
        val linkedTask = attachedAssistantTask.value
        val effectivePhotoPath = attachedPhotoPath?.takeIf { it.isNotBlank() } ?: linkedTask?.task?.photoPath
        if ((clean.isEmpty() && effectivePhotoPath == null) || _isAssistantLoading.value) return

        val effectivePrompt = clean.ifEmpty {
            "Bantu jelaskan dan selesaikan soal atau tugas pada foto ini secara bertahap."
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
            taskTitleBadge = linkedTask?.task?.title,
        )
        _isAssistantLoading.value = true

        viewModelScope.launch {
            try {
                val displayTasks = tasksState.value.filteredTasks.ifEmpty { tasksState.value.allTasks }
                val allTasks = tasksState.value.allTasks
                val subjectsById = subjects.value.associate { it.id to it.name }

                val isDirectQuizRequest = linkedTask != null && QUIZ_INTENT_REGEX.containsMatchIn(effectivePrompt)
                if (isDirectQuizRequest) {
                    val refNum = TASK_NUMBER_REF_REGEX.find(effectivePrompt)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    val quizTask = if (refNum != null && refNum >= 1) {
                        displayTasks.getOrNull(refNum - 1) ?: allTasks.getOrNull(refNum - 1) ?: linkedTask
                    } else {
                        linkedTask
                    }
                    val requestedCount = QUIZ_COUNT_REGEX.find(effectivePrompt)
                        ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(3, 8) ?: 5
                    val subjectName = quizTask.task.subjectId?.let { subjectsById[it] }
                    val photoToRead = if (quizTask.task.id == linkedTask.task.id) {
                        effectivePhotoPath
                    } else {
                        quizTask.task.photoPath
                    }
                    val bitmap = TaskPhotoStorage.decodeBitmap(photoToRead, maxDimension = 1280)
                    val quiz = try {
                        assistantEngine.generateQuizFromTask(
                            topicPrompt = effectivePrompt,
                            taskContext = quizTask,
                            subjectName = subjectName,
                            photoBitmap = bitmap,
                            questionCount = requestedCount,
                        )
                    } finally {
                        bitmap?.recycle()
                    }
                    _quizAttempts.value = _quizAttempts.value + (quiz.id to QuizAttemptState())
                    _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                        isUser = false,
                        text = "Latihan soal dari tugas \"${quizTask.task.title}\" siap dikerjakan! Ketuk kartu di bawah untuk mulai menjawab dan melihat evaluasi tiap soal.",
                        taskTitleBadge = quizTask.task.title,
                        quiz = quiz,
                    )
                    _activeQuizId.value = quiz.id
                } else if (linkedTask != null || effectivePhotoPath != null) {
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
                    val result = assistantEngine.processUserMessage(
                        userMessage = effectivePrompt,
                        currentTasks = displayTasks,
                        historySummary = historySummary,
                        subjectsById = subjectsById,
                    )

                    val executedSummaries = mutableListOf<String>()
                    var createdQuiz: TaskQuiz? = null
                    var quizTaskTitle: String? = null
                    for (action in result.actions) {
                        when (action.type) {
                            AssistantActionType.CREATE -> {
                                if (action.title.isNotBlank()) {
                                    val (dlMillis, hasTime) = TaskAssistantEngine.parseDeadlineIso(action.deadlineIso)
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
                                    val (dlMillis, hasTime) = if (action.deadlineIso != null) {
                                        TaskAssistantEngine.parseDeadlineIso(action.deadlineIso)
                                    } else {
                                        target.task.deadlineEpochMillis to target.task.hasDeadlineTime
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
                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = e.localizedMessage ?: "Gagal menghubungi asisten AI.",
                    isError = true,
                )
            } finally {
                _isAssistantLoading.value = false
            }
        }
    }

    // Journals
    fun updateJournalSearch(query: String) {
        journalSearch.value = query
    }

    fun toggleJournalMoodFilter(mood: MoodType) {
        journalMoodFilter.value = if (journalMoodFilter.value == mood) null else mood
    }

    fun saveJournal(
        id: Long,
        dateKey: String,
        title: String,
        body: String,
        mood: MoodType?,
        promptUsed: String,
        createdAt: Long = System.currentTimeMillis(),
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.saveJournal(id, dateKey, title, body, mood, promptUsed, createdAt)
            onSaved()
        }
    }

    fun deleteJournal(entryId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteJournal(entryId)
            onDeleted()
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

    private fun calculateStreakForHabit(
        habitId: Long,
        byDate: Map<String, DailyCheckinEntity>,
        todayKey: String,
    ): Int {
        var cursor = if (byDate[todayKey]?.completedIds()?.contains(habitId) == true) {
            todayKey
        } else {
            DateUtils.addDaysToKey(todayKey, -1)
        }
        var streak = 0
        repeat(365) {
            if (byDate[cursor]?.completedIds()?.contains(habitId) == true) {
                streak++
                cursor = DateUtils.addDaysToKey(cursor, -1)
            } else {
                return streak
            }
        }
        return streak
    }

    private fun calculateBestStreakForHabit(
        habitId: Long,
        byDate: Map<String, DailyCheckinEntity>,
    ): Int {
        val doneDates = byDate.values
            .filter { it.completedIds().contains(habitId) }
            .map { it.dateKey }
            .sorted()
        if (doneDates.isEmpty()) return 0
        var best = 1
        var current = 1
        for (i in 1 until doneDates.size) {
            if (DateUtils.daysBetween(doneDates[i - 1], doneDates[i]) == 1) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }
}
