package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.data.local.TaskWithMembers
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.EditorialBackdrop
import com.example.ui.components.QuizAttemptState
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TaskDetailSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.TaskQuizDialog
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.JejakThemeTokens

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
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_TODAY

    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val activeQuizId by viewModel.activeQuizId.collectAsStateWithLifecycle()

    var detailTaskId by remember { mutableStateOf<Long?>(null) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskWithMembers?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }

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

    val navigateTop = remember(navController) {
        { route: String ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val toggleTheme = remember(viewModel) { { viewModel.toggleTheme() } }

    EditorialBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                                onClick = { if (!selected) navigateTop(dest.route) },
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
                                onNavigate = { route ->
                                    if (currentRoute != route) navigateTop(route)
                                },
                            )
                        }
                    },
                    floatingActionButton = {
                        if (currentRoute == ROUTE_TASKS) {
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
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        // GPU-only directional fade + slight slide for silky 60fps tab transitions.
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_TODAY,
                            enterTransition = {
                                val fromIdx = topDestinationIndexByRoute[initialState.destination.route] ?: 0
                                val toIdx = topDestinationIndexByRoute[targetState.destination.route] ?: 0
                                val forward = toIdx >= fromIdx
                                fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { fullWidth ->
                                        if (forward) fullWidth / 14 else -fullWidth / 14
                                    }
                            },
                            exitTransition = {
                                val fromIdx = topDestinationIndexByRoute[initialState.destination.route] ?: 0
                                val toIdx = topDestinationIndexByRoute[targetState.destination.route] ?: 0
                                val forward = toIdx >= fromIdx
                                fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(animationSpec = tween(180, easing = FastOutSlowInEasing)) { fullWidth ->
                                        if (forward) -fullWidth / 18 else fullWidth / 18
                                    }
                            },
                            popEnterTransition = {
                                fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { -it / 14 }
                            },
                            popExitTransition = {
                                fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(animationSpec = tween(180, easing = FastOutSlowInEasing)) { it / 18 }
                            },
                        ) {
                            composable(ROUTE_TODAY) {
                                val todayState by viewModel.todayState.collectAsStateWithLifecycle()
                                TodayScreen(
                                    state = todayState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = toggleTheme,
                                    onOpenSettings = { showSettingsSheet = true },
                                    onOpenTasks = { navigateTop(ROUTE_TASKS) },
                                    onOpenTaskDetail = { taskId -> detailTaskId = taskId },
                                    onOpenSchedule = { dayOfWeek ->
                                        if (dayOfWeek != null) viewModel.selectScheduleDay(dayOfWeek)
                                        navigateTop(ROUTE_SCHEDULE)
                                    },
                                )
                            }

                            composable(ROUTE_TASKS) {
                                val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
                                TasksScreen(
                                    state = tasksState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = toggleTheme,
                                    onOpenAssistant = {
                                        requestNotifPermissionIfNeeded()
                                        navigateTop(ROUTE_ASSISTANT)
                                    },
                                    onFilterChange = { viewModel.setTaskFilter(it) },
                                    onSubjectFilterChange = { viewModel.setSubjectFilter(it) },
                                    onToggleSortBySubject = { viewModel.toggleSortBySubject() },
                                    onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                    onOpenTaskDetail = { task -> detailTaskId = task.task.id },
                                    onAddTask = {
                                        editingTask = null
                                        showTaskSheet = true
                                    },
                                )
                            }

                            composable(ROUTE_SCHEDULE) {
                                val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
                                ScheduleScreen(
                                    state = scheduleState,
                                    isDarkMode = isDarkMode,
                                    onToggleTheme = toggleTheme,
                                    onOpenAssistant = { navigateTop(ROUTE_ASSISTANT) },
                                    onSelectDay = { viewModel.selectScheduleDay(it) },
                                    onAddSubject = { name, colorHex, onCreated ->
                                        viewModel.addSubject(name, colorHex, onCreated)
                                    },
                                    onSaveSlot = { id, dow, isBreak, subjectId, customTitle, start, end, books ->
                                        viewModel.saveScheduleSlot(id, dow, isBreak, subjectId, customTitle, start, end, books)
                                    },
                                    onDeleteSlot = { viewModel.deleteScheduleSlot(it) },
                                    onSaveUniform = { dow, uniform -> viewModel.saveDayUniform(dow, uniform) },
                                    onSavePiket = { dow, piket -> viewModel.saveDayPiket(dow, piket) },
                                    onSaveKas = { dow, amount -> viewModel.saveDayKas(dow, amount) },
                                    onToggleAttendance = { dateKey, status -> viewModel.toggleAttendance(dateKey, status) },
                                    onSaveExam = { id, subjectId, title, dateKey, startMinutes, room ->
                                        viewModel.saveExam(id, subjectId, title, dateKey, startMinutes, room)
                                    },
                                    onDeleteExam = { viewModel.deleteExam(it) },
                                )
                            }

                            composable(ROUTE_ASSISTANT) {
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
                                    onToggleTheme = toggleTheme,
                                    onAttachTask = { viewModel.attachTaskToAssistant(it) },
                                    onClearAttachedTask = { viewModel.clearAttachedAssistantTask() },
                                    onClearChat = { viewModel.clearAssistantChat() },
                                    onSendMessage = { text, photoPath ->
                                        viewModel.sendAssistantMessage(text, photoPath)
                                    },
                                    onGenerateQuiz = { topic, count ->
                                        viewModel.generateQuiz(topicPrompt = topic, questionCount = count)
                                    },
                                    onOpenQuiz = { quizId -> viewModel.openQuiz(quizId) },
                                )
                            }
                        }
                    }
                }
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
                    navigateTop(ROUTE_ASSISTANT)
                },
                onCreateQuiz = {
                    val targetId = liveDetailTask.task.id
                    detailTaskId = null
                    viewModel.attachTaskToAssistant(targetId)
                    navigateTop(ROUTE_ASSISTANT)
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
 * Floating pill bottom navigation bar with 4 balanced tabs (Hari Ini, Tugas, Jadwal, Asisten).
 * Animates the active circular indicator purely on the GPU via graphicsLayer translationX.
 */
@Composable
private fun FloatingPillNavigationBar(
    destinations: List<NavDestination>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMedium,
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = if (ext.isDark) 10.dp else 8.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = Color.Black.copy(alpha = if (ext.isDark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (ext.isDark) 0.45f else 0.14f),
                )
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f))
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
                            translationX = animatedIndex * slotWidthPx + targetCenterOffsetPx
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
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = Spring.StiffnessMediumLow,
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
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                    }
                }
            }
        }
    }
}
