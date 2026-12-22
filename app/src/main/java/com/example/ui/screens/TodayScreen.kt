package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HabitEntity
import com.example.data.local.MoodType
import com.example.ui.HabitDayItem
import com.example.ui.TodayUiState
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialStampCheckbox
import com.example.ui.components.EditorialWeekStrip
import com.example.ui.components.HairlineRule
import com.example.ui.components.MonoEyebrow
import com.example.ui.components.MoodSelectorStrip
import com.example.ui.theme.JejakThemeTokens
import com.example.ui.theme.MonoMetricLarge
import com.example.util.DateUtils

@Composable
fun TodayScreen(
    state: TodayUiState,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectDate: (String) -> Unit,
    onToggleHabit: (Long) -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onAddHabit: () -> Unit,
    onSelectMood: (MoodType) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenJournalEditor: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val progressRatio = if (state.totalCount == 0) 0f else state.completedCount.toFloat() / state.totalCount
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = spring(),
        label = "dailyProgress",
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
    ) {
        // Editorial Masthead
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(
                    text = DateUtils.dayNameUppercase(state.selectedDateKey),
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.action_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.action_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = DateUtils.dayMonthShortLabel(state.selectedDateKey),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(
                        text = "${state.completedCount}/${state.totalCount}",
                        style = MonoMetricLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "SELESAI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(ext.hairline),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(2.dp)
                        .background(if (progressRatio >= 1f && state.totalCount > 0) ext.sage else MaterialTheme.colorScheme.primary),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            EditorialWeekStrip(
                days = state.weekDays,
                onSelectDate = onSelectDate,
            )
            Spacer(modifier = Modifier.height(22.dp))
            HairlineRule()
        }

        // Urgent task highlight (if any task is overdue or due today)
        if (state.urgentTasksCount > 0 && state.nextUrgentTask != null) {
            item {
                val taskItem = state.nextUrgentTask
                val deadlineInfo = DateUtils.describeDeadline(
                    taskItem.task.deadlineEpochMillis,
                    taskItem.task.hasDeadlineTime,
                    false,
                )
                val accent = if (deadlineInfo.urgency == DateUtils.DeadlineUrgency.OVERDUE) ext.danger else ext.brass
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { onOpenTasks() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("urgent_task_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.urgentTasksCount == 1) {
                                "TENGGAT DEKAT"
                            } else {
                                "${state.urgentTasksCount} TUGAS MENDESAK"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                        Text(
                            text = "${taskItem.task.title} · ${deadlineInfo.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Buka daftar tugas",
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Mood Check-in
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(text = "Suasana hati")
                state.mood?.let { mood ->
                    Text(
                        text = mood.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            MoodSelectorStrip(
                selectedMood = state.mood,
                onSelectMood = onSelectMood,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(text = "Kebiasaan harian")
                if (state.totalCount > 0 && state.completedCount == state.totalCount) {
                    Text(
                        text = "Tuntas semua",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.sage,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HairlineRule()
        }

        if (state.habits.isEmpty()) {
            item {
                EditorialEmptyState(
                    title = stringResource(R.string.empty_habits_title),
                    description = stringResource(R.string.empty_habits_desc),
                    actionLabel = stringResource(R.string.action_add_habit),
                    onAction = onAddHabit,
                    actionTestTag = "empty_add_habit_button",
                )
            }
        } else {
            itemsIndexed(
                items = state.habits,
                key = { _, item -> item.habit.id },
            ) { index, item ->
                EditorialHabitRow(
                    index = index + 1,
                    item = item,
                    onToggle = { onToggleHabit(item.habit.id) },
                    onEdit = { onEditHabit(item.habit) },
                )
                HairlineRule()
            }
        }

        // Quick Journal Prompt Banner
        item {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                    .clickable { onOpenJournalEditor(state.selectedDateKey) }
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .testTag("quick_journal_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.hasJournalForSelectedDay) {
                            "Jurnal hari ini tercatat"
                        } else {
                            "Tulis refleksi ${DateUtils.dayMonthShortLabel(state.selectedDateKey)}"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (state.hasJournalForSelectedDay) {
                            "Ketuk untuk menambah catatan atau membaca kembali."
                        } else {
                            "Satu kalimat jujur pun cukup untuk menutup hari."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.action_add_journal),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EditorialHabitRow(
    index: Int,
    item: HabitDayItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val titleColor by animateColorAsState(
        targetValue = if (item.isDone) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onBackground
        },
        label = "habitTitleColor",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .padding(vertical = 10.dp)
            .testTag("habit_row_${item.habit.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = index.toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelMedium,
            color = if (item.isDone) ext.sage else ext.inkSubtle,
            modifier = Modifier.width(30.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = item.habit.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.habit.categoryEnum().label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.currentStreak > 0) {
                    Text(
                        text = "· ${item.currentStreak} HR",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.brass,
                    )
                }
                if (item.habit.note.isNotBlank()) {
                    Text(
                        text = "· ${item.habit.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        EditorialStampCheckbox(
            checked = item.isDone,
            contentDescription = if (item.isDone) {
                "Batalkan ${item.habit.title}"
            } else {
                "Tandai selesai ${item.habit.title}"
            },
            onToggle = onToggle,
            testTag = "habit_toggle_${item.habit.id}",
        )
    }
}
