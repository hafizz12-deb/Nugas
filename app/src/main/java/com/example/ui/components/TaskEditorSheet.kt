package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskWithMembers
import com.example.ui.theme.JejakThemeTokens
import com.example.util.DateUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    editingTask: TaskWithMembers?,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        note: String,
        deadlineEpochMillis: Long?,
        hasDeadlineTime: Boolean,
        isGroup: Boolean,
        memberNames: List<String>,
        isCompleted: Boolean,
        completedAt: Long?,
        createdAt: Long,
    ) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingTask) { mutableStateOf(editingTask?.task?.title.orEmpty()) }
    var note by remember(editingTask) { mutableStateOf(editingTask?.task?.note.orEmpty()) }
    var deadlineMillis by remember(editingTask) { mutableStateOf(editingTask?.task?.deadlineEpochMillis) }
    var hasDeadlineTime by remember(editingTask) { mutableStateOf(editingTask?.task?.hasDeadlineTime ?: false) }

    val initialCal = remember(editingTask) {
        Calendar.getInstance().apply {
            if (editingTask?.task?.deadlineEpochMillis != null) {
                timeInMillis = editingTask.task.deadlineEpochMillis
            } else {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
            }
        }
    }
    var selectedHour by remember(editingTask) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember(editingTask) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    var isGroup by remember(editingTask) { mutableStateOf(editingTask?.task?.isGroup ?: false) }
    val members = remember(editingTask) {
        mutableStateListOf<String>().apply {
            if (editingTask != null) addAll(editingTask.orderedMemberNames())
        }
    }
    var memberInput by remember { mutableStateOf("") }
    var memberError by remember { mutableStateOf<String?>(null) }
    var titleError by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun addMember() {
        val cleaned = memberInput.trim()
        when {
            cleaned.isEmpty() -> memberError = "Tulis nama anggota terlebih dahulu."
            members.any { it.equals(cleaned, ignoreCase = true) } -> memberError = "Nama \"$cleaned\" sudah ada dalam daftar."
            else -> {
                members.add(cleaned)
                memberInput = ""
                memberError = null
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    MonoEyebrow(
                        text = if (editingTask == null) "Tugas baru" else "Ubah tugas",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (editingTask == null) "Catat rencana & tenggat" else "Perbarui detail tugas",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (editingTask != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_task_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus tugas",
                            tint = ext.danger,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.hairline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (titleError && it.isNotBlank()) titleError = false
                },
                label = { Text("Judul tugas") },
                placeholder = { Text("Mis. Presentasi Desain Produk") },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text("Judul tugas wajib diisi.") }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan singkat (opsional)") },
                placeholder = { Text("Poin penting atau tautan referensi...") },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_note_input"),
            )

            Spacer(modifier = Modifier.height(20.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(16.dp))

            // Deadline Section
            MonoEyebrow(text = "Tenggat waktu (deadline)")
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val quickPresets = listOf(
                    "Hari ini" to 0,
                    "Besok" to 1,
                    "+7 hari" to 7,
                )
                quickPresets.forEach { (label, offsetDays) ->
                    val presetKey = DateUtils.addDaysToKey(DateUtils.todayKey(), offsetDays)
                    val isSelected = deadlineMillis != null && DateUtils.epochToDateKey(deadlineMillis!!) == presetKey
                    QuickOptionPill(
                        label = label,
                        selected = isSelected,
                        onClick = {
                            deadlineMillis = DateUtils.endOfDayOffsetMillis(
                                daysFromToday = offsetDays,
                                hour = if (hasDeadlineTime) selectedHour else 23,
                                minute = if (hasDeadlineTime) selectedMinute else 59,
                            )
                        },
                        testTag = "deadline_preset_$offsetDays",
                    )
                }
                QuickOptionPill(
                    label = "Tanpa",
                    selected = deadlineMillis == null,
                    onClick = {
                        deadlineMillis = null
                        hasDeadlineTime = false
                    },
                    testTag = "deadline_preset_none",
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_deadline_date_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (deadlineMillis == null) {
                            "Pilih tanggal"
                        } else {
                            DateUtils.dayMonthShortLabel(DateUtils.epochToDateKey(deadlineMillis!!))
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (deadlineMillis != null) {
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_deadline_time_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasDeadlineTime) {
                                String.format(java.util.Locale.US, "%02d:%02d", selectedHour, selectedMinute)
                            } else {
                                "Atur jam"
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(16.dp))

            // Task Type: Individu / Kelompok
            MonoEyebrow(text = "Jenis tugas")
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TypeSegmentButton(
                    label = "Individu",
                    icon = Icons.Outlined.Person,
                    selected = !isGroup,
                    onClick = { isGroup = false },
                    modifier = Modifier.weight(1f),
                    testTag = "task_type_individual",
                )
                TypeSegmentButton(
                    label = "Kelompok",
                    icon = Icons.Outlined.Groups,
                    selected = isGroup,
                    onClick = { isGroup = true },
                    modifier = Modifier.weight(1f),
                    testTag = "task_type_group",
                )
            }

            // Dynamic Group Members Menu
            AnimatedVisibility(visible = isGroup) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MonoEyebrow(
                            text = "Anggota kelompok",
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${members.size} orang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        OutlinedTextField(
                            value = memberInput,
                            onValueChange = {
                                memberInput = it
                                if (memberError != null) memberError = null
                            },
                            placeholder = { Text("Tulis nama anggota...") },
                            singleLine = true,
                            isError = memberError != null,
                            supportingText = memberError?.let { err -> { Text(err) } },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { addMember() }),
                            shape = RoundedCornerShape(10.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_name_input"),
                        )
                        Button(
                            onClick = { addMember() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("add_member_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah anggota",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (members.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "Belum ada anggota ditambahkan. Ketik nama lalu tekan Tambah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            members.forEachIndexed { idx, name ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                            RoundedCornerShape(10.dp),
                                        )
                                        .padding(start = 12.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { members.removeAt(idx) }
                                            .testTag("remove_member_$idx"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus anggota $name",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Batal", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            titleError = true
                            return@Button
                        }
                        // If user typed a member name but forgot to press Add, gracefully include it
                        val finalMembers = members.toMutableList()
                        val pendingMember = memberInput.trim()
                        if (isGroup && pendingMember.isNotEmpty() && finalMembers.none { it.equals(pendingMember, ignoreCase = true) }) {
                            finalMembers.add(pendingMember)
                        }
                        onSave(
                            editingTask?.task?.id ?: 0L,
                            title.trim(),
                            note.trim(),
                            deadlineMillis,
                            hasDeadlineTime,
                            isGroup,
                            if (isGroup) finalMembers else emptyList(),
                            editingTask?.task?.isCompleted ?: false,
                            editingTask?.task?.completedAt,
                            editingTask?.task?.createdAt ?: System.currentTimeMillis(),
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_task_button"),
                ) {
                    Text("Simpan tugas", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = deadlineMillis?.let { DateUtils.localMillisToUtcDatePickerMillis(it) }
                ?: DateUtils.localMillisToUtcDatePickerMillis(DateUtils.startOfTodayMillis()),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            deadlineMillis = DateUtils.mergeUtcDateWithLocalTime(
                                utcDateMillis = utcMillis,
                                hour = if (hasDeadlineTime) selectedHour else 23,
                                minute = if (hasDeadlineTime) selectedMinute else 59,
                            )
                        }
                        showDatePicker = false
                    },
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedHour = timePickerState.hour
                        selectedMinute = timePickerState.minute
                        hasDeadlineTime = true
                        val currentDeadline = deadlineMillis ?: DateUtils.startOfTodayMillis()
                        val utc = DateUtils.localMillisToUtcDatePickerMillis(currentDeadline)
                        deadlineMillis = DateUtils.mergeUtcDateWithLocalTime(utc, selectedHour, selectedMinute)
                        showTimePicker = false
                    },
                ) { Text("Simpan jam") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        hasDeadlineTime = false
                        deadlineMillis?.let { current ->
                            val utc = DateUtils.localMillisToUtcDatePickerMillis(current)
                            deadlineMillis = DateUtils.mergeUtcDateWithLocalTime(utc, 23, 59)
                        }
                        showTimePicker = false
                    },
                ) { Text("Hapus jam") }
            },
            title = { Text("Jam tenggat", style = MaterialTheme.typography.headlineSmall) },
            text = { TimePicker(state = timePickerState) },
        )
    }

    if (showDeleteConfirm && editingTask != null) {
        EditorialConfirmDialog(
            title = "Hapus tugas ini?",
            message = "Tugas \"${editingTask.task.title}\" beserta daftar anggotanya akan dihapus dari perangkat.",
            confirmLabel = "Hapus",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editingTask.task.id)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun QuickOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val ext = JejakThemeTokens.colors
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        label = "pillBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
        label = "pillBorder",
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TypeSegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        label = "segBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "segFg",
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable { onClick() }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}
