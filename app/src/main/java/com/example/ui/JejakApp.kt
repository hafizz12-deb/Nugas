package com.example.ui

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.TaskWithMembers
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.EditorialBackdrop
import com.example.ui.components.QuizAttemptState
import com.example.ui.components.SettingsSheet
import com.example.ui.components.StartupLoadingOverlay
import com.example.ui.components.TaskDetailSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.TaskQuizDialog
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.JejakThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val ROUTE_TODAY = "today"
private const val ROUTE_TASKS = "tasks"
private const val ROUTE_SCHEDULE = "schedule"
private const val ROUTE_ASSISTANT = "assistant"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topDestinations = listOf(
    NavDestination(ROUTE_TODAY, R.string.nav_today, Icons.Rounded.Home, Icons.Outlined.Home, "nav_today"),
    NavDestination(ROUTE_TASKS, R.string.nav_tasks, Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt, "nav_tasks"),
    NavDestination(ROUTE_SCHEDULE, R.string.nav_schedule, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
    NavDestination(ROUTE_ASSISTANT, R.string.nav_assistant, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_assistant"),
)

private val topDestinationIndexByRoute = topDestinations.mapIndexed { idx, dest -> dest.route to idx }.toMap()

@Composable
fun JejakApp(viewModel: JejakViewModel) {
    val context = LocalContext.current

    // Immediate local route state eliminates NavController backstack/state-save lag on tab taps.
    var currentRoute by remember { mutableStateOf(ROUTE_TODAY) }
    var previousIndex by remember { mutableIntStateOf(0) }
    var visitedRoutes by remember { mutableStateOf(setOf(ROUTE_TODAY)) }

    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val isStartupReady by viewModel.isStartupReady.collectAsStateWithLifecycle()
    val activeQuizId by viewModel.activeQuizId.collectAsStateWithLifecycle()

    var showStartupSplash by rememberSaveable { mutableStateOf(true) }
    val splashExitProgress = remember { Animatable(if (showStartupSplash) 0f else 1f) }

    var detailTaskId by remember { mutableStateOf<Long?>(null) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskWithMembers?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(showStartupSplash) {
        if (!showStartupSplash) return@LaunchedEffect
        val startMs = SystemClock.elapsedRealtime()
        withTimeoutOrNull(2200L) {
            snapshotFlow { isStartupReady }.first { it }
        }
        val elapsed = SystemClock.elapsedRealtime() - startMs
        val remaining = 1000L - elapsed
        if (remaining > 0L) {
            delay(remaining)
        }
        splashExitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 420,
                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
            ),
        )
        showStartupSplash = false
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val requestNotifPermissionIfNeeded = remember(context, notifPermissionLauncher) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !TaskReminderScheduler.hasNotificationPermission(context)
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val selectTab: (String) -> Unit = remember {
        { target ->
            if (target != currentRoute) {
                previousIndex = topDestinationIndexByRoute[currentRoute] ?: 0
                visitedRoutes = visitedRoutes + target
                currentRoute = target
            }
        }
    }

    // Keep the 1s startup animation fluid, then pre-warm remaining 3 tabs smoothly in background.
    LaunchedEffect(showStartupSplash) {
        if (showStartupSplash) return@LaunchedEffect
        val prewarmOrder = listOf(ROUTE_TASKS, ROUTE_SCHEDULE, ROUTE_ASSISTANT)
        for (route in prewarmOrder) {
            withFrameNanos { }
            delay(140L)
            if (route !in visitedRoutes) {
                visitedRoutes = visitedRoutes + route
            }
        }
    }

    // Return to Hari Ini on system back from secondary tabs.
    BackHandler(enabled = currentRoute != ROUTE_TODAY) {
        selectTab(ROUTE_TODAY)
    }

    val toggleTheme = remember(viewModel) { { viewModel.toggleTheme() } }
    val onOpenSettings = remember { { showSettingsSheet = true } }
    val onOpenTasks = remember { { selectTab(ROUTE_TASKS) } }
    val onOpenTaskDetailById = remember { { taskId: Long -> detailTaskId = taskId } }
    val onOpenSchedule = remember(viewModel) {
        { dayOfWeek: Int? ->
            if (dayOfWeek != null) viewModel.selectScheduleDay(dayOfWeek)
            selectTab(ROUTE_SCHEDULE)
        }
    }
    val onOpenAssistantWithPerm = remember(requestNotifPermissionIfNeeded) {
        {
            requestNotifPermissionIfNeeded()
            selectTab(ROUTE_ASSISTANT)
        }
    }
    val onOpenAssistantPlain = remember { { selectTab(ROUTE_ASSISTANT) } }
    val onAddTaskClick = remember {
        {
            editingTask = null
            showTaskSheet = true
        }
    }

    EditorialBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (showStartupSplash) {
                            val p = splashExitProgress.value.coerceIn(0f, 1f)
                            alpha = p
                            val zoomScale = 0.96f + 0.04f * p
                            scaleX = zoomScale
                            scaleY = zoomScale
                        }
                    },
            ) {
                val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(dest.route) },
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
                        if (!useRail) {
                            FloatingPillNavigationBar(
                                destinations = topDestinations,
                                currentRoute = currentRoute,
                                onNavigate = selectTab,
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .clipToBounds(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val currentIndex = topDestinationIndexByRoute[currentRoute] ?: 0

                        // Persistent GPU-layered tab slots: zero teardown, zero recomposition, zero flicker.
                        PersistentTabSlot(
                            route = ROUTE_TODAY,
                            tabIndex = 0,
                            isVisited = ROUTE_TODAY in visitedRoutes,
                            isSelected = currentRoute == ROUTE_TODAY,
                            currentIndex = currentIndex,
                            previousIndex = previousIndex,
                        ) {
                            TodayTabRoute(
                                viewModel = viewModel,
                                isDarkMode = isDarkMode,
                                onToggleTheme = toggleTheme,
                                onOpenSettings = onOpenSettings,
                                onOpenTasks = onOpenTasks,
                                onOpenTaskDetail = onOpenTaskDetailById,
                                onOpenSchedule = onOpenSchedule,
                            )
                        }

                        PersistentTabSlot(
                            route = ROUTE_TASKS,
                            tabIndex = 1,
                            isVisited = ROUTE_TASKS in visitedRoutes,
                            isSelected = currentRoute == ROUTE_TASKS,
                            currentIndex = currentIndex,
                            previousIndex = previousIndex,
                        ) {
                            TasksTabRoute(
                                viewModel = viewModel,
                                isDarkMode = isDarkMode,
                                onToggleTheme = toggleTheme,
                                onOpenAssistant = onOpenAssistantWithPerm,
                                onOpenTaskDetail = onOpenTaskDetailById,
                                onAddTask = onAddTaskClick,
                            )
                        }

                        PersistentTabSlot(
                            route = ROUTE_SCHEDULE,
                            tabIndex = 2,
                            isVisited = ROUTE_SCHEDULE in visitedRoutes,
                            isSelected = currentRoute == ROUTE_SCHEDULE,
                            currentIndex = currentIndex,
                            previousIndex = previousIndex,
                        ) {
                            ScheduleTabRoute(
                                viewModel = viewModel,
                                isDarkMode = isDarkMode,
                                onToggleTheme = toggleTheme,
                                onOpenAssistant = onOpenAssistantPlain,
                            )
                        }

                        PersistentTabSlot(
                            route = ROUTE_ASSISTANT,
                            tabIndex = 3,
                            isVisited = ROUTE_ASSISTANT in visitedRoutes,
                            isSelected = currentRoute == ROUTE_ASSISTANT,
                            currentIndex = currentIndex,
                            previousIndex = previousIndex,
                        ) {
                            AssistantTabRoute(
                                viewModel = viewModel,
                                isDarkMode = isDarkMode,
                                onToggleTheme = toggleTheme,
                            )
                        }

                        // Overlay FAB so Scaffold never re-layouts its body slot when switching tabs.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = currentRoute == ROUTE_TASKS,
                            enter = fadeIn(tween(150)) + scaleIn(tween(180, easing = FastOutSlowInEasing), initialScale = 0.85f),
                            exit = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.85f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 18.dp, bottom = 14.dp),
                        ) {
                            FloatingActionButton(
                                onClick = onAddTaskClick,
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
                    }
                }
            }
            }

            if (showStartupSplash) {
                StartupLoadingOverlay(
                    exitProgress = splashExitProgress.value,
                    modifier = Modifier.zIndex(50f),
                )
            }
        }
    }

    detailTaskId?.let { selectedId ->
        val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
        val subjects by viewModel.subjects.collectAsStateWithLifecycle()
        val liveDetailTask = tasksState.allTasks.firstOrNull { it.task.id == selectedId }
        if (liveDetailTask != null) {
            val detailSubject = liveDetailTask.task.subjectId?.let { sid ->
                subjects.firstOrNull { it.id == sid }
            }
            TaskDetailSheet(
                item = liveDetailTask,
                subject = detailSubject,
                onDismiss = { detailTaskId = null },
                onToggleComplete = { viewModel.toggleTaskCompleted(liveDetailTask) },
                onEdit = {
                    detailTaskId = null
                    editingTask = liveDetailTask
                    showTaskSheet = true
                },
                onDelete = {
                    detailTaskId = null
                    viewModel.deleteTask(liveDetailTask.task.id)
                },
                onAskAssistant = {
                    detailTaskId = null
                    viewModel.attachTaskToAssistant(liveDetailTask.task.id)
                    selectTab(ROUTE_ASSISTANT)
                },
                onCreateQuiz = {
                    val targetId = liveDetailTask.task.id
                    detailTaskId = null
                    viewModel.attachTaskToAssistant(targetId)
                    selectTab(ROUTE_ASSISTANT)
                    viewModel.generateQuiz(topicPrompt = "", taskIdOverride = targetId, questionCount = 5)
                },
            )
        }
    }

    activeQuizId?.let { qid ->
        val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
        val quizAttempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
        val activeQuiz = chatMessages.firstNotNullOfOrNull { msg -> msg.quiz?.takeIf { it.id == qid } }
        if (activeQuiz != null) {
            TaskQuizDialog(
                quiz = activeQuiz,
                attempt = quizAttempts[activeQuiz.id] ?: QuizAttemptState(),
                onSelectOption = { qIdx, optIdx ->
                    viewModel.selectQuizOption(activeQuiz.id, qIdx, optIdx)
                },
                onSubmit = { viewModel.submitQuiz(activeQuiz.id) },
                onRetry = { viewModel.retryQuiz(activeQuiz.id) },
                onDismiss = { viewModel.closeQuiz() },
            )
        }
    }

    if (showTaskSheet) {
        val subjects by viewModel.subjects.collectAsStateWithLifecycle()
        TaskEditorSheet(
            editingTask = editingTask,
            subjects = subjects,
            onAddSubject = { name, colorHex, onCreated ->
                viewModel.addSubject(name, colorHex, onCreated)
            },
            onDismiss = { showTaskSheet = false },
            onSave = { id, title, note, deadline, hasTime, isGroup, members, subjectId, photoPath, isCompleted, completedAt, createdAt ->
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
                    subjectId = subjectId,
                    photoPath = photoPath,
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
            onSetDarkMode = { viewModel.setDarkMode(it) },
            onDismiss = { showSettingsSheet = false },
        )
    }
}

/**
 * Keeps a tab screen alive in composition while skipping placement (draw + touch + focus)
 * whenever it is completely hidden. Uses per-tab [animateFloatAsState] read inside GPU
 * graphicsLayer lambdas so Frame 1 never flashes or jumps when switching tabs.
 */
@Composable
private fun PersistentTabSlot(
    route: String,
    tabIndex: Int,
    isVisited: Boolean,
    isSelected: Boolean,
    currentIndex: Int,
    previousIndex: Int,
    content: @Composable () -> Unit,
) {
    if (!isVisited) return

    val visibilityState = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "tabVisibility_$route",
    )
    val isPlaced by remember(isSelected) {
        derivedStateOf { isSelected || visibilityState.value > 0.001f }
    }
    val slideSign = if (isSelected) {
        if (tabIndex >= previousIndex) 1f else -1f
    } else {
        if (tabIndex < currentIndex) -1f else 1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (isSelected) 1f else 0f)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    if (!isPlaced) {
                        // Hidden tab: stays warm in memory, zero GPU draw calls, zero touch interception.
                        return@layout
                    }
                    val slideSpan = placeable.width * 0.045f
                    placeable.placeWithLayer(x = 0, y = 0) {
                        val p = visibilityState.value
                        alpha = p
                        translationX = slideSign * slideSpan * (1f - p)
                    }
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        content()
    }
}

@Composable
private fun TodayTabRoute(
    viewModel: JejakViewModel,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTaskDetail: (Long) -> Unit,
    onOpenSchedule: (Int?) -> Unit,
) {
    val todayState by viewModel.todayState.collectAsStateWithLifecycle()
    TodayScreen(
        state = todayState,
        isDarkMode = isDarkMode,
        onToggleTheme = onToggleTheme,
        onOpenSettings = onOpenSettings,
        onOpenTasks = onOpenTasks,
        onOpenTaskDetail = onOpenTaskDetail,
        onOpenSchedule = onOpenSchedule,
    )
}

@Composable
private fun TasksTabRoute(
    viewModel: JejakViewModel,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenTaskDetail: (Long) -> Unit,
    onAddTask: () -> Unit,
) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    TasksScreen(
        state = tasksState,
        isDarkMode = isDarkMode,
        onToggleTheme = onToggleTheme,
        onOpenAssistant = onOpenAssistant,
        onFilterChange = remember(viewModel) { { viewModel.setTaskFilter(it) } },
        onSubjectFilterChange = remember(viewModel) { { viewModel.setSubjectFilter(it) } },
        onToggleSortBySubject = remember(viewModel) { { viewModel.toggleSortBySubject() } },
        onToggleTask = remember(viewModel) { { viewModel.toggleTaskCompleted(it) } },
        onOpenTaskDetail = remember(onOpenTaskDetail) { { task: TaskWithMembers -> onOpenTaskDetail(task.task.id) } },
        onAddTask = onAddTask,
    )
}

@Composable
private fun ScheduleTabRoute(
    viewModel: JejakViewModel,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenAssistant: () -> Unit,
) {
    val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
    ScheduleScreen(
        state = scheduleState,
        isDarkMode = isDarkMode,
        onToggleTheme = onToggleTheme,
        onOpenAssistant = onOpenAssistant,
        onSelectDay = remember(viewModel) { { viewModel.selectScheduleDay(it) } },
        onAddSubject = remember(viewModel) {
            { name: String, colorHex: Long, onCreated: (Long) -> Unit ->
                viewModel.addSubject(name, colorHex, onCreated)
            }
        },
        onSaveSlot = remember(viewModel) {
            { id: Long, dow: Int, isBreak: Boolean, subjectId: Long?, customTitle: String, start: Int, end: Int, books: String ->
                viewModel.saveScheduleSlot(id, dow, isBreak, subjectId, customTitle, start, end, books)
            }
        },
        onDeleteSlot = remember(viewModel) { { viewModel.deleteScheduleSlot(it) } },
        onExportScheduleJson = remember(viewModel) { { viewModel.exportScheduleJson() } },
        onImportScheduleJson = remember(viewModel) {
            { rawJson: String, onComplete: (Result<Int>) -> Unit ->
                viewModel.importScheduleJson(rawJson, onComplete)
            }
        },
        onSaveUniform = remember(viewModel) { { dow: Int, uniform: String -> viewModel.saveDayUniform(dow, uniform) } },
        onSavePiket = remember(viewModel) { { dow: Int, piket: String -> viewModel.saveDayPiket(dow, piket) } },
        onSaveKas = remember(viewModel) { { dow: Int, amount: Int -> viewModel.saveDayKas(dow, amount) } },
        onToggleAttendance = remember(viewModel) { { dateKey: String, status -> viewModel.toggleAttendance(dateKey, status) } },
        onSaveExam = remember(viewModel) {
            { id: Long, subjectId: Long?, title: String, dateKey: String, startMinutes: Int, room: String ->
                viewModel.saveExam(id, subjectId, title, dateKey, startMinutes, room)
            }
        },
        onDeleteExam = remember(viewModel) { { viewModel.deleteExam(it) } },
    )
}

@Composable
private fun AssistantTabRoute(
    viewModel: JejakViewModel,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAssistantLoading by viewModel.isAssistantLoading.collectAsStateWithLifecycle()
    val attachedAssistantTask by viewModel.attachedAssistantTask.collectAsStateWithLifecycle()
    val quizAttempts by viewModel.quizAttempts.collectAsStateWithLifecycle()

    AssistantScreen(
        messages = chatMessages,
        isLoading = isAssistantLoading,
        isDarkMode = isDarkMode,
        allTasks = tasksState.allTasks,
        subjects = subjects,
        attachedTask = attachedAssistantTask,
        quizAttempts = quizAttempts,
        onToggleTheme = onToggleTheme,
        onAttachTask = remember(viewModel) { { viewModel.attachTaskToAssistant(it) } },
        onClearAttachedTask = remember(viewModel) { { viewModel.clearAttachedAssistantTask() } },
        onClearChat = remember(viewModel) { { viewModel.clearAssistantChat() } },
        onSendMessage = remember(viewModel) {
            { text: String, photoPath: String?, attachedFile ->
                viewModel.sendAssistantMessage(text, photoPath, attachedFile)
            }
        },
        onGenerateQuiz = remember(viewModel) {
            { topic: String, count: Int ->
                viewModel.generateQuiz(topicPrompt = topic, questionCount = count)
            }
        },
        onOpenQuiz = remember(viewModel) { { quizId: Long -> viewModel.openQuiz(quizId) } },
    )
}

/**
 * Floating pill bottom navigation bar with 4 balanced tabs (Hari Ini, Tugas, Jadwal, Asisten).
 * Reads animation state exclusively inside graphicsLayer lambdas so sliding never triggers recomposition.
 */
@Composable
private fun FloatingPillNavigationBar(
    destinations: List<NavDestination>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val animatedIndexState = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = 460f,
        ),
        label = "pillIndicatorIndex",
    )
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val indicatorSizePx = with(density) { 48.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .graphicsLayer { },
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.97f),
            shadowElevation = if (ext.isDark) 8.dp else 6.dp,
            tonalElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, ext.hairline.copy(alpha = 0.85f), RoundedCornerShape(32.dp))
                    .padding(horizontal = 10.dp)
                    .onSizeChanged { size -> rowWidthPx = size.width },
            ) {
                if (rowWidthPx > 0 && destinations.isNotEmpty()) {
                    val slotWidthPx = rowWidthPx.toFloat() / destinations.size
                    val targetCenterOffsetPx = (slotWidthPx - indicatorSizePx) / 2f
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                translationX = animatedIndexState.value * slotWidthPx + targetCenterOffsetPx
                            }
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    destinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        val interactionSource = remember(dest.route) { MutableInteractionSource() }
                        val iconScaleState = animateFloatAsState(
                            targetValue = if (selected) 1.08f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = 420f,
                            ),
                            label = "navIconScale_${dest.route}",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = false, radius = 26.dp),
                                    onClick = { onNavigate(dest.route) },
                                )
                                .testTag(dest.testTag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = stringResource(dest.labelRes),
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        val s = iconScaleState.value
                                        scaleX = s
                                        scaleY = s
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}
