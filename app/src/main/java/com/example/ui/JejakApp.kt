package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.HabitEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.TaskWithMembers
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.EditorialBackdrop
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.JournalEditorScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TodayScreen
import com.example.util.DateUtils

private const val ROUTE_TODAY = "today"
private const val ROUTE_TASKS = "tasks"
private const val ROUTE_FOCUS = "focus"
private const val ROUTE_JOURNAL = "journal"
private const val ROUTE_INSIGHTS = "insights"
private const val ROUTE_JOURNAL_EDITOR = "journal_editor"
private const val ROUTE_ASSISTANT = "assistant"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topDestinations = listOf(
    NavDestination(ROUTE_TODAY, R.string.nav_today, Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle, "nav_today"),
    NavDestination(ROUTE_TASKS, R.string.nav_tasks, Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt, "nav_tasks"),
    NavDestination(ROUTE_FOCUS, R.string.nav_focus, Icons.Rounded.DoNotDisturbOn, Icons.Outlined.DoNotDisturbOn, "nav_focus"),
    NavDestination(ROUTE_JOURNAL, R.string.nav_journal, Icons.Rounded.Book, Icons.Outlined.Book, "nav_journal"),
    NavDestination(ROUTE_INSIGHTS, R.string.nav_insights, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_insights"),
)

@Composable
fun JejakApp(viewModel: JejakViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_TODAY
    val isTopLevel = currentRoute in topDestinations.map { it.route }

    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val todayState by viewModel.todayState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val focusConfig by viewModel.focusConfig.collectAsStateWithLifecycle()
    val journalState by viewModel.journalState.collectAsStateWithLifecycle()
    val insightsState by viewModel.insightsState.collectAsStateWithLifecycle()
    val allHabits by viewModel.allHabits.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAssistantLoading by viewModel.isAssistantLoading.collectAsStateWithLifecycle()

    var showHabitSheet by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }

    var showTaskSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskWithMembers?>(null) }

    var showSettingsSheet by remember { mutableStateOf(false) }

    var editingJournal by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var journalEditorDateKey by remember { mutableStateOf(DateUtils.todayKey()) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !TaskReminderScheduler.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openJournalEditor(entry: JournalEntryEntity?, dateKey: String = DateUtils.todayKey()) {
        editingJournal = entry
        journalEditorDateKey = entry?.dateKey ?: dateKey
        navController.navigate(ROUTE_JOURNAL_EDITOR) {
            launchSingleTop = true
        }
    }

    EditorialBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && isTopLevel) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useRail && isTopLevel) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                topDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTop(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        when (currentRoute) {
                            ROUTE_TODAY -> {
                                FloatingActionButton(
                                    onClick = {
                                        editingHabit = null
                                        showHabitSheet = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(2.dp),
                                    modifier = Modifier.testTag("fab_add_habit"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.action_add_habit),
                                    )
                                }
                            }
                            ROUTE_TASKS -> {
                                FloatingActionButton(
                                    onClick = {
                                        editingTask = null
                                        showTaskSheet = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(2.dp),
                                    modifier = Modifier.testTag("fab_add_task"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.action_add_task),
                                    )
                                }
                            }
                            ROUTE_JOURNAL -> {
                                FloatingActionButton(
                                    onClick = { openJournalEditor(null, DateUtils.todayKey()) },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(2.dp),
                                    modifier = Modifier.testTag("fab_add_journal"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.action_add_journal),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_TODAY,
                        ) {
                            composable(ROUTE_TODAY) {
                                TodayScreen(
                                    state = todayState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = { viewModel.toggleTheme() },
                                    onOpenSettings = { showSettingsSheet = true },
                                    onSelectDate = { viewModel.selectDate(it) },
                                    onToggleHabit = { viewModel.toggleHabitDone(it) },
                                    onEditHabit = { habit ->
                                        editingHabit = habit
                                        showHabitSheet = true
                                    },
                                    onAddHabit = {
                                        editingHabit = null
                                        showHabitSheet = true
                                    },
                                    onSelectMood = { viewModel.selectMoodForSelectedDate(it) },
                                    onOpenTasks = { navigateTop(ROUTE_TASKS) },
                                    onOpenJournalEditor = { dateKey ->
                                        val existing = journalState.allEntries.firstOrNull { it.dateKey == dateKey }
                                        openJournalEditor(existing, dateKey)
                                    },
                                )
                            }

                            composable(ROUTE_TASKS) {
                                TasksScreen(
                                    state = tasksState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = { viewModel.toggleTheme() },
                                    onOpenAssistant = {
                                        requestNotifPermissionIfNeeded()
                                        navController.navigate(ROUTE_ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onFilterChange = { viewModel.setTaskFilter(it) },
                                    onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                    onEditTask = { task ->
                                        editingTask = task
                                        showTaskSheet = true
                                    },
                                    onAddTask = {
                                        editingTask = null
                                        showTaskSheet = true
                                    },
                                )
                            }

                            composable(ROUTE_FOCUS) {
                                FocusScreen(
                                    config = focusConfig,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = { viewModel.toggleTheme() },
                                    onSetDuration = { viewModel.setFocusDuration(it) },
                                    onStartFocus = {
                                        requestNotifPermissionIfNeeded()
                                        viewModel.startFocusSession()
                                    },
                                    onStopFocus = { viewModel.stopFocusSession() },
                                    onToggleBlockedApp = { viewModel.toggleBlockedApp(it) },
                                    onAddCustomPackage = { viewModel.addCustomBlockedPackage(it) },
                                )
                            }

                            composable(ROUTE_JOURNAL) {
                                JournalScreen(
                                    state = journalState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = { viewModel.toggleTheme() },
                                    onSearchChange = { viewModel.updateJournalSearch(it) },
                                    onToggleMoodFilter = { viewModel.toggleJournalMoodFilter(it) },
                                    onOpenEntry = { entry -> openJournalEditor(entry) },
                                    onNewEntry = { openJournalEditor(null, DateUtils.todayKey()) },
                                )
                            }

                            composable(ROUTE_INSIGHTS) {
                                InsightsScreen(
                                    state = insightsState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = { viewModel.toggleTheme() },
                                )
                            }

                            composable(ROUTE_JOURNAL_EDITOR) {
                                JournalEditorScreen(
                                    existingEntry = editingJournal,
                                    initialDateKey = journalEditorDateKey,
                                    onBack = { navController.popBackStack() },
                                    onSave = { id, dateKey, title, body, mood, promptUsed, createdAt ->
                                        viewModel.saveJournal(
                                            id = id,
                                            dateKey = dateKey,
                                            title = title,
                                            body = body,
                                            mood = mood,
                                            promptUsed = promptUsed,
                                            createdAt = createdAt,
                                            onSaved = { navController.popBackStack() },
                                        )
                                    },
                                    onDelete = { entryId ->
                                        viewModel.deleteJournal(
                                            entryId = entryId,
                                            onDeleted = { navController.popBackStack() },
                                        )
                                    },
                                )
                            }

                            composable(ROUTE_ASSISTANT) {
                                AssistantScreen(
                                    messages = chatMessages,
                                    isLoading = isAssistantLoading,
                                    onSendMessage = { viewModel.sendAssistantMessage(it) },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHabitSheet) {
        HabitEditorSheet(
            editingHabit = editingHabit,
            onDismiss = { showHabitSheet = false },
            onSave = { id, title, note, category, targetDays, archived ->
                viewModel.saveHabit(id, title, note, category, targetDays, archived)
                showHabitSheet = false
            },
            onDelete = { habitId ->
                viewModel.deleteHabit(habitId)
                showHabitSheet = false
            },
        )
    }

    if (showTaskSheet) {
        TaskEditorSheet(
            editingTask = editingTask,
            onDismiss = { showTaskSheet = false },
            onSave = { id, title, note, deadline, hasTime, isGroup, members, isCompleted, completedAt, createdAt ->
                if (deadline != null) {
                    requestNotifPermissionIfNeeded()
                }
                viewModel.saveTask(
                    id = id,
                    title = title,
                    note = note,
                    deadlineEpochMillis = deadline,
                    hasDeadlineTime = hasTime,
                    isGroup = isGroup,
                    memberNames = members,
                    isCompleted = isCompleted,
                    completedAt = completedAt,
                    createdAt = createdAt,
                )
                showTaskSheet = false
            },
            onDelete = { taskId ->
                viewModel.deleteTask(taskId)
                showTaskSheet = false
            },
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            isDarkMode = isDarkMode,
            allHabits = allHabits,
            onSetDarkMode = { viewModel.setDarkMode(it) },
            onToggleArchiveHabit = { viewModel.toggleArchiveHabit(it) },
            onDeleteHabit = { viewModel.deleteHabit(it) },
            onDismiss = { showSettingsSheet = false },
        )
    }
}
