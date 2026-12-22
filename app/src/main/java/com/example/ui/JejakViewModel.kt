package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AssistantActionType
import com.example.ai.TaskAssistantEngine
import com.example.data.JejakRepository
import com.example.data.ThemePreferences
import com.example.data.local.DailyCheckinEntity
import com.example.data.local.HabitCategory
import com.example.data.local.HabitEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MoodType
import com.example.data.local.TaskEntity
import com.example.data.local.TaskFilter
import com.example.data.local.TaskWithMembers
import com.example.focus.FocusMonitorService
import com.example.focus.FocusPreferences
import com.example.focus.FocusSessionConfig
import com.example.notifications.TaskReminderScheduler
import com.example.ui.screens.AssistantChatMessage
import com.example.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JejakViewModel"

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
    val activeFilter: TaskFilter = TaskFilter.SEMUA,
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
            initialValue = true,
        )

    val focusConfig: StateFlow<FocusSessionConfig> = focusPreferences.config
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = FocusSessionConfig(),
        )

    private val selectedDateKey = MutableStateFlow(DateUtils.todayKey())
    private val taskFilter = MutableStateFlow(TaskFilter.SEMUA)
    private val journalSearch = MutableStateFlow("")
    private val journalMoodFilter = MutableStateFlow<MoodType?>(null)

    private val _chatMessages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AssistantChatMessage>> = _chatMessages.asStateFlow()

    private val _isAssistantLoading = MutableStateFlow(false)
    val isAssistantLoading: StateFlow<Boolean> = _isAssistantLoading.asStateFlow()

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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    val tasksState: StateFlow<TasksUiState> = combine(
        repository.tasksWithMembers,
        taskFilter,
    ) { tasks, filter ->
        val activeTasks = tasks.filter { !it.task.isCompleted }
        val completedTasks = tasks.filter { it.task.isCompleted }
        val overdueCount = activeTasks.count {
            DateUtils.describeDeadline(
                it.task.deadlineEpochMillis,
                it.task.hasDeadlineTime,
                false,
            ).urgency == DateUtils.DeadlineUrgency.OVERDUE
        }
        val filtered = when (filter) {
            TaskFilter.SEMUA -> activeTasks + completedTasks
            TaskFilter.INDIVIDU -> activeTasks.filter { !it.task.isGroup }
            TaskFilter.KELOMPOK -> activeTasks.filter { it.task.isGroup }
            TaskFilter.SELESAI -> completedTasks.sortedByDescending { it.task.completedAt ?: it.task.updatedAt }
        }
        TasksUiState(
            allTasks = tasks,
            filteredTasks = filtered,
            activeFilter = filter,
            activeCount = activeTasks.size,
            groupCount = activeTasks.count { it.task.isGroup },
            overdueCount = overdueCount,
            completedCount = completedTasks.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasksUiState())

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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JournalUiState())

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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightsUiState())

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

    // Tasks + Deadline Notification Scheduling
    fun setTaskFilter(filter: TaskFilter) {
        taskFilter.value = filter
    }

    fun saveTask(
        id: Long,
        title: String,
        note: String,
        deadlineEpochMillis: Long?,
        hasDeadlineTime: Boolean,
        isGroup: Boolean,
        memberNames: List<String>,
        isCompleted: Boolean = false,
        completedAt: Long? = null,
        createdAt: Long = System.currentTimeMillis(),
    ) {
        viewModelScope.launch {
            val savedId = repository.saveTask(
                id = id,
                title = title,
                note = note,
                deadlineEpochMillis = deadlineEpochMillis,
                hasDeadlineTime = hasDeadlineTime,
                isGroup = isGroup,
                memberNames = memberNames,
                isCompleted = isCompleted,
                completedAt = completedAt,
                createdAt = createdAt,
            )
            if (savedId != 0L) {
                val taskEntity = TaskEntity(
                    id = savedId,
                    title = title.trim(),
                    note = note.trim(),
                    deadlineEpochMillis = deadlineEpochMillis,
                    hasDeadlineTime = deadlineEpochMillis != null && hasDeadlineTime,
                    isGroup = isGroup,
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
            TaskReminderScheduler.cancelForTask(appContext, taskId)
            repository.deleteTask(taskId)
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

    // AI Task Assistant
    fun sendAssistantMessage(userText: String) {
        val clean = userText.trim()
        if (clean.isEmpty() || _isAssistantLoading.value) return

        val historySummary = _chatMessages.value
            .takeLast(6)
            .joinToString("\n") { msg ->
                val role = if (msg.isUser) "Pengguna" else "Asisten"
                "$role: ${msg.text}"
            }

        _chatMessages.value = _chatMessages.value + AssistantChatMessage(
            isUser = true,
            text = clean,
        )
        _isAssistantLoading.value = true

        viewModelScope.launch {
            try {
                val currentTasks = tasksState.value.allTasks
                val result = assistantEngine.processUserMessage(
                    userMessage = clean,
                    currentTasks = currentTasks,
                    historySummary = historySummary,
                )

                val executedSummaries = mutableListOf<String>()
                for (action in result.actions) {
                    when (action.type) {
                        AssistantActionType.CREATE -> {
                            if (action.title.isNotBlank()) {
                                val (dlMillis, hasTime) = TaskAssistantEngine.parseDeadlineIso(action.deadlineIso)
                                val createIsGroup = action.isGroup ?: action.members.isNotEmpty()
                                val savedId = repository.saveTask(
                                    title = action.title,
                                    note = action.note,
                                    deadlineEpochMillis = dlMillis,
                                    hasDeadlineTime = hasTime,
                                    isGroup = createIsGroup,
                                    memberNames = action.members,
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
                                            isGroup = createIsGroup,
                                        ),
                                        memberCount = action.members.size,
                                    )
                                    val dlLabel = dlMillis?.let { " · ${DateUtils.fullDateTimeLabel(it, hasTime)}" }.orEmpty()
                                    val groupLabel = if (createIsGroup) {
                                        if (action.members.isNotEmpty()) " · Kelompok (${action.members.joinToString(", ")})"
                                        else " · Kelompok"
                                    } else " · Individu"
                                    executedSummaries.add("Ditambahkan: ${action.title}$dlLabel$groupLabel")
                                }
                            }
                        }
                        AssistantActionType.COMPLETE -> {
                            val target = currentTasks.firstOrNull { it.task.id == action.targetTaskId }
                            if (target != null && !target.task.isCompleted) {
                                repository.toggleTaskCompleted(target.task)
                                TaskReminderScheduler.cancelForTask(appContext, target.task.id)
                                executedSummaries.add("Ditandai selesai: ${target.task.title}")
                            }
                        }
                        AssistantActionType.UNCOMPLETE -> {
                            val target = currentTasks.firstOrNull { it.task.id == action.targetTaskId }
                            if (target != null && target.task.isCompleted) {
                                repository.toggleTaskCompleted(target.task)
                                TaskReminderScheduler.scheduleForTask(appContext, target.task.copy(isCompleted = false), target.members.size)
                                executedSummaries.add("Dibuka kembali: ${target.task.title}")
                            }
                        }
                        AssistantActionType.UPDATE -> {
                            val target = currentTasks.firstOrNull { it.task.id == action.targetTaskId }
                            if (target != null) {
                                val (dlMillis, hasTime) = if (action.deadlineIso != null) {
                                    TaskAssistantEngine.parseDeadlineIso(action.deadlineIso)
                                } else {
                                    target.task.deadlineEpochMillis to target.task.hasDeadlineTime
                                }
                                val nextTitle = action.title.ifBlank { target.task.title }
                                val nextNote = action.note.ifBlank { target.task.note }
                                val nextGroup = when {
                                    action.members.isNotEmpty() -> true
                                    action.isGroup != null -> action.isGroup
                                    else -> target.task.isGroup
                                }
                                val nextMembers = if (nextGroup) {
                                    action.members.ifEmpty { target.orderedMemberNames() }
                                } else emptyList()
                                repository.saveTask(
                                    id = target.task.id,
                                    title = nextTitle,
                                    note = nextNote,
                                    deadlineEpochMillis = dlMillis,
                                    hasDeadlineTime = hasTime,
                                    isGroup = nextGroup,
                                    memberNames = nextMembers,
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
                                    ),
                                    memberCount = nextMembers.size,
                                )
                                executedSummaries.add("Diperbarui: $nextTitle")
                            }
                        }
                        AssistantActionType.DELETE -> {
                            val target = currentTasks.firstOrNull { it.task.id == action.targetTaskId }
                            if (target != null) {
                                TaskReminderScheduler.cancelForTask(appContext, target.task.id)
                                repository.deleteTask(target.task.id)
                                executedSummaries.add("Dihapus: ${target.task.title}")
                            }
                        }
                        AssistantActionType.NONE -> Unit
                    }
                }

                _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = result.reply,
                    actionSummaries = executedSummaries,
                )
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
