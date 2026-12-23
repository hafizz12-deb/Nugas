package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SubjectEntity
import com.example.data.local.TaskFilter
import com.example.data.local.TaskWithMembers
import com.example.ui.TasksUiState
import androidx.compose.ui.layout.ContentScale
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialStampCheckbox
import com.example.ui.components.HairlineRule
import com.example.ui.components.LocalTaskPhoto
import com.example.ui.components.MonoEyebrow
import com.example.ui.theme.JejakThemeTokens
import com.example.ui.theme.MonoMetricLarge
import com.example.util.DateUtils

@Composable
fun TasksScreen(
    state: TasksUiState,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenAssistant: () -> Unit,
    onFilterChange: (TaskFilter) -> Unit,
    onSubjectFilterChange: (Long?) -> Unit,
    onToggleSortBySubject: () -> Unit,
    onToggleTask: (TaskWithMembers) -> Unit,
    onOpenTaskDetail: (TaskWithMembers) -> Unit,
    onAddTask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val expandedMembers = remember { mutableStateMapOf<Long, Boolean>() }
    val subjectsById = remember(state.subjects) { state.subjects.associateBy { it.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(
                    text = "Daftar kerja & tenggat",
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.brassContainer.copy(alpha = 0.7f))
                            .border(1.dp, ext.brass.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable { onOpenAssistant() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("open_assistant_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = stringResource(R.string.action_open_assistant),
                            tint = ext.brass,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Asisten",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("tasks_theme_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.action_toggle_theme),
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
                    text = "Tugas",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    MiniCounter(label = "AKTIF", value = state.activeCount.toString())
                    if (state.overdueCount > 0) {
                        MiniCounter(
                            label = "LEWAT",
                            value = state.overdueCount.toString(),
                            valueColor = ext.danger,
                        )
                    }
                    MiniCounter(label = "GRUP", value = state.groupCount.toString())
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(14.dp))

            // Primary Filter Strip (plain scrollable Row avoids nested LazyRow overhead)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaskFilter.entries.forEach { filter ->
                    val selected = state.activeFilter == filter
                    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
                    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    val countSuffix = when (filter) {
                        TaskFilter.SEMUA -> ""
                        TaskFilter.INDIVIDU -> ""
                        TaskFilter.KELOMPOK -> if (state.groupCount > 0) " (${state.groupCount})" else ""
                        TaskFilter.SELESAI -> if (state.completedCount > 0) " (${state.completedCount})" else ""
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { onFilterChange(filter) }
                            .padding(horizontal = 16.dp)
                            .testTag("task_filter_${filter.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${filter.label}$countSuffix",
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                        )
                    }
                }
            }

            // Color-coded Subject Sort & Filter Strip
            if (state.subjects.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (state.sortBySubject) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else Color.Transparent,
                            )
                            .border(
                                1.dp,
                                if (state.sortBySubject) MaterialTheme.colorScheme.primary else ext.hairline,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { onToggleSortBySubject() }
                            .padding(horizontal = 10.dp)
                            .testTag("sort_by_subject_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Urutkan per mata pelajaran",
                            tint = if (state.sortBySubject) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (state.sortBySubject) "Mapel" else "Tenggat",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.sortBySubject) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.subjects, key = { it.id }) { subject ->
                            val selected = state.selectedSubjectId == subject.id
                            val subjColor = Color(subject.colorHex)
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) subjColor.copy(alpha = 0.20f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) subjColor else ext.hairline,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable { onSubjectFilterChange(subject.id) }
                                    .padding(horizontal = 12.dp)
                                    .testTag("subject_filter_${subject.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(subjColor),
                                )
                                Text(
                                    text = subject.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HairlineRule()
        }

        if (state.filteredTasks.isEmpty()) {
            item {
                val (emptyTitle, emptyDesc) = when {
                    state.selectedSubjectId != null -> {
                        val sName = subjectsById[state.selectedSubjectId]?.name ?: "mapel ini"
                        "Belum ada tugas $sName" to "Tambahkan tugas baru atau ketuk chip $sName lagi untuk menampilkan semua."
                    }
                    state.activeFilter == TaskFilter.SELESAI -> "Belum ada tugas selesai" to "Tugas yang sudah Anda tuntaskan akan diarsipkan rapi di sini."
                    state.activeFilter == TaskFilter.KELOMPOK -> "Belum ada tugas kelompok" to "Pilih opsi Kelompok saat menambah tugas untuk mencatat nama anggota."
                    state.activeFilter == TaskFilter.INDIVIDU -> "Belum ada tugas individu" to "Catat tugas pribadi lengkap dengan tenggat waktunya."
                    else -> stringResource(R.string.empty_tasks_title) to stringResource(R.string.empty_tasks_desc)
                }
                EditorialEmptyState(
                    title = emptyTitle,
                    description = emptyDesc,
                    actionLabel = stringResource(R.string.action_add_task),
                    onAction = onAddTask,
                    showArtwork = state.allTasks.isEmpty(),
                    actionTestTag = "empty_add_task_button",
                )
            }
        } else {
            itemsIndexed(
                items = state.filteredTasks,
                key = { _, item -> item.task.id },
                contentType = { _, _ -> "task_row" },
            ) { index, item ->
                val isExpanded = expandedMembers[item.task.id] ?: true
                val subject = item.task.subjectId?.let { subjectsById[it] }
                EditorialTaskRow(
                    index = index + 1,
                    item = item,
                    subject = subject,
                    isMembersExpanded = isExpanded,
                    onToggleMembersExpanded = {
                        expandedMembers[item.task.id] = !isExpanded
                    },
                    onToggleDone = { onToggleTask(item) },
                    onOpenDetail = { onOpenTaskDetail(item) },
                )
                HairlineRule()
            }
        }
    }
}

@Composable
private fun MiniCounter(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(text = value, style = MonoMetricLarge, color = valueColor)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialTaskRow(
    index: Int,
    item: TaskWithMembers,
    subject: SubjectEntity?,
    isMembersExpanded: Boolean,
    onToggleMembersExpanded: () -> Unit,
    onToggleDone: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val task = item.task
    val memberNames = remember(item.members) { item.orderedMemberNames() }
    val deadlineInfo = remember(task.deadlineEpochMillis, task.hasDeadlineTime, task.isCompleted) {
        DateUtils.describeDeadline(
            deadlineMillis = task.deadlineEpochMillis,
            hasTime = task.hasDeadlineTime,
            isCompleted = task.isCompleted,
        )
    }
    val deadlineColor = when (deadlineInfo.urgency) {
        DateUtils.DeadlineUrgency.OVERDUE -> ext.danger
        DateUtils.DeadlineUrgency.TODAY -> ext.brass
        DateUtils.DeadlineUrgency.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
        DateUtils.DeadlineUrgency.NONE -> ext.inkSubtle
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() }
            .padding(vertical = 12.dp)
            .testTag("task_row_${task.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = index.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelMedium,
                color = if (task.isCompleted) ext.sage else ext.inkSubtle,
                modifier = Modifier
                    .width(30.dp)
                    .padding(top = 3.dp),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (task.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Metadata: Colored Subject Badge + Deadline + Individu / Kelompok badge
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (subject != null) {
                        val subjColor = Color(subject.colorHex)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(subjColor.copy(alpha = 0.16f))
                                .border(1.dp, subjColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(subjColor),
                            )
                            Text(
                                text = subject.name.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = deadlineColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = deadlineInfo.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = deadlineColor,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (task.isGroup) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = if (task.isGroup) Icons.Outlined.Groups else Icons.Outlined.Person,
                            contentDescription = null,
                            tint = if (task.isGroup) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (task.isGroup) {
                                if (memberNames.isEmpty()) "KELOMPOK" else "KELOMPOK · ${memberNames.size}"
                            } else {
                                "INDIVIDU"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (task.isGroup) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (!task.photoPath.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ext.brassContainer.copy(alpha = 0.55f))
                                .border(1.dp, ext.brass.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = ext.brass,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "FOTO",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.brass,
                            )
                        }
                    }
                }
            }

            if (!task.photoPath.isNullOrBlank()) {
                LocalTaskPhoto(
                    photoPath = task.photoPath,
                    contentDescription = "Lampiran foto ${task.title}",
                    contentScale = ContentScale.Crop,
                    maxDimension = 160,
                    modifier = Modifier
                        .padding(end = 6.dp, top = 2.dp)
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, ext.hairline, RoundedCornerShape(8.dp)),
                )
            }

            EditorialStampCheckbox(
                checked = task.isCompleted,
                contentDescription = if (task.isCompleted) {
                    "Tandai belum selesai ${task.title}"
                } else {
                    "Tandai selesai ${task.title}"
                },
                onToggle = onToggleDone,
                testTag = "task_toggle_${task.id}",
            )
        }

        // Expandable Group Member List
        if (task.isGroup && memberNames.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .padding(start = 30.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleMembersExpanded() }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("task_members_toggle_${task.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (isMembersExpanded) "SEMBUNYIKAN ANGGOTA" else "LIHAT ${memberNames.size} ANGGOTA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = if (isMembersExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            AnimatedVisibility(visible = isMembersExpanded) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 30.dp, top = 4.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    memberNames.forEach { name ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(1.dp, ext.hairline, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
