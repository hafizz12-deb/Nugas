package com.example.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExamEntity
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.SubjectEntity
import com.example.ui.theme.JejakThemeTokens
import com.example.util.DateUtils
import java.util.Locale

fun schoolDayFullName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Senin"
    2 -> "Selasa"
    3 -> "Rabu"
    4 -> "Kamis"
    5 -> "Jumat"
    6 -> "Sabtu"
    else -> "Senin"
}

fun schoolDayShortName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Sen"
    2 -> "Sel"
    3 -> "Rab"
    4 -> "Kam"
    5 -> "Jum"
    6 -> "Sab"
    else -> "Sen"
}

fun formatMinutesDot(totalMinutes: Int): String {
    val safe = totalMinutes.coerceIn(0, 24 * 60)
    val h = (safe / 60).coerceIn(0, 23)
    val m = safe % 60
    return String.format(Locale.US, "%02d.%02d", h, m)
}

fun formatDurationId(startMinutes: Int, endMinutes: Int): String {
    val diff = (endMinutes - startMinutes).coerceAtLeast(1)
    val hours = diff / 60
    val mins = diff % 60
    return when {
        hours > 0 && mins > 0 -> "$hours jam $mins mnt"
        hours > 0 -> "$hours jam"
        else -> "$mins mnt"
    }
}

fun formatRupiah(amount: Int): String {
    if (amount <= 0) return ""
    val digits = amount.toString()
    val grouped = buildString {
        for (i in digits.indices) {
            append(digits[i])
            val remaining = digits.length - 1 - i
            if (remaining > 0 && remaining % 3 == 0) append('.')
        }
    }
    return "Rp $grouped"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleSlotSheet(
    dayOfWeek: Int,
    editingSlot: ScheduleSlotEntity?,
    defaultStartMinutes: Int,
    subjects: List<SubjectEntity>,
    onAddSubject: (name: String, colorHex: Long, onCreated: (Long) -> Unit) -> Unit,
    onSave: (
        id: Long,
        dayOfWeek: Int,
        isBreak: Boolean,
        subjectId: Long?,
        customTitle: String,
        startMinutes: Int,
        endMinutes: Int,
        booksNote: String,
    ) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dayName = remember(dayOfWeek) { schoolDayFullName(dayOfWeek) }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    var isBreak by remember(editingSlot) { mutableStateOf(editingSlot?.isBreak ?: false) }
    var selectedSubjectId by remember(editingSlot) { mutableStateOf(editingSlot?.subjectId) }
    var startMinutes by remember(editingSlot, defaultStartMinutes) {
        mutableIntStateOf(editingSlot?.startMinutes ?: defaultStartMinutes)
    }
    var endMinutes by remember(editingSlot, defaultStartMinutes) {
        mutableIntStateOf(
            editingSlot?.endMinutes ?: (defaultStartMinutes + 90).coerceAtMost(23 * 60 + 55),
        )
    }
    var booksNote by remember(editingSlot) { mutableStateOf(editingSlot?.booksNote.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var showSubjectPicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val selectedSubject = selectedSubjectId?.let { subjectsById[it] }
    val sheetTitle = when {
        editingSlot != null && isBreak -> "Ubah istirahat · $dayName"
        editingSlot != null -> "Ubah pelajaran · $dayName"
        isBreak -> "Tambah istirahat · $dayName"
        else -> "Tambah pelajaran · $dayName"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Text(
                text = sheetTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(18.dp))

            // Mode Pills: Pelajaran | Istirahat (matches Images 2 & 3)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScheduleModePill(
                    label = "Pelajaran",
                    selected = !isBreak,
                    onClick = {
                        if (isBreak) {
                            isBreak = false
                            errorText = null
                            if (endMinutes - startMinutes <= 45) {
                                endMinutes = (startMinutes + 90).coerceAtMost(23 * 60 + 55)
                            }
                        }
                    },
                    testTag = "schedule_mode_lesson",
                )
                ScheduleModePill(
                    label = "Istirahat",
                    selected = isBreak,
                    onClick = {
                        if (!isBreak) {
                            isBreak = true
                            errorText = null
                            if (editingSlot == null) {
                                endMinutes = (startMinutes + 30).coerceAtMost(23 * 60 + 55)
                            }
                        }
                    },
                    testTag = "schedule_mode_break",
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!isBreak) {
                Text(
                    text = "Mata pelajaran",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(
                            width = 1.dp,
                            color = if (errorText != null && selectedSubject == null) ext.danger else ext.hairline,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { showSubjectPicker = true }
                        .padding(horizontal = 16.dp)
                        .testTag("schedule_subject_picker"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (selectedSubject != null) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(selectedSubject.colorHex)),
                            )
                            Text(
                                text = selectedSubject.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(
                                text = "Pilih mapel",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Pilih mata pelajaran",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // Side-by-side Jam mulai | Jam selesai (matches Images 2 & 3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimeFieldCard(
                    label = "Jam mulai",
                    timeText = formatMinutesDot(startMinutes),
                    onClick = { showStartTimePicker = true },
                    modifier = Modifier.weight(1f),
                    testTag = "schedule_start_time",
                )
                TimeFieldCard(
                    label = "Jam selesai",
                    timeText = formatMinutesDot(endMinutes),
                    onClick = { showEndTimePicker = true },
                    modifier = Modifier.weight(1f),
                    testTag = "schedule_end_time",
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isBreak) {
                    "Jam istirahat di sekolah."
                } else {
                    "Jam pelajaran di sekolah."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isBreak) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Buku yang dibawa",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = booksNote,
                    onValueChange = { booksNote = it },
                    placeholder = {
                        Text(
                            "Satu buku per baris\nmis. Buku paket\nLKS",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_books_input"),
                )
            }

            if (errorText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.danger,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = {
                    if (!isBreak && selectedSubject == null) {
                        errorText = "Pilih mata pelajaran terlebih dahulu."
                        return@Button
                    }
                    if (endMinutes <= startMinutes) {
                        errorText = "Jam selesai harus lebih akhir dari jam mulai."
                        return@Button
                    }
                    onSave(
                        editingSlot?.id ?: 0L,
                        dayOfWeek,
                        isBreak,
                        if (isBreak) null else selectedSubject?.id,
                        if (isBreak) "Istirahat" else selectedSubject?.name.orEmpty(),
                        startMinutes,
                        endMinutes,
                        if (isBreak) "" else booksNote,
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("schedule_save_button"),
            ) {
                Text(
                    text = "Simpan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            if (editingSlot != null) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = { onDelete(editingSlot.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("schedule_delete_button"),
                ) {
                    Text(
                        text = if (isBreak) "Hapus istirahat" else "Hapus pelajaran",
                        color = ext.danger,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showSubjectPicker) {
        SubjectPickerDialog(
            subjects = subjects,
            selectedSubjectId = selectedSubjectId,
            onSelect = { id ->
                selectedSubjectId = id
                errorText = null
                showSubjectPicker = false
            },
            onCreateNew = { name, colorHex ->
                onAddSubject(name, colorHex) { newId ->
                    selectedSubjectId = newId
                    errorText = null
                }
                showSubjectPicker = false
            },
            onDismiss = { showSubjectPicker = false },
        )
    }

    if (showStartTimePicker) {
        SimpleTimePickerDialog(
            title = "Pilih jam mulai",
            initialMinutes = startMinutes,
            onConfirm = { picked ->
                val duration = (endMinutes - startMinutes).coerceAtLeast(15)
                startMinutes = picked
                if (endMinutes <= picked) {
                    endMinutes = (picked + duration).coerceAtMost(23 * 60 + 55)
                }
                errorText = null
                showStartTimePicker = false
            },
            onDismiss = { showStartTimePicker = false },
        )
    }

    if (showEndTimePicker) {
        SimpleTimePickerDialog(
            title = "Pilih jam selesai",
            initialMinutes = endMinutes,
            onConfirm = { picked ->
                endMinutes = picked
                errorText = null
                showEndTimePicker = false
            },
            onDismiss = { showEndTimePicker = false },
        )
    }
}

@Composable
private fun ScheduleModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val ext = JejakThemeTokens.colors
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(42.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainer,
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                shape = CircleShape,
            )
            .clickable { onClick() }
            .padding(horizontal = 20.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimeFieldCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    val ext = JejakThemeTokens.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, ext.hairline, RoundedCornerShape(14.dp))
                .clickable { onClick() }
                .padding(horizontal = 14.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleTimePickerDialog(
    title: String,
    initialMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val safe = initialMinutes.coerceIn(0, 23 * 60 + 59)
    val state = rememberTimePickerState(
        initialHour = safe / 60,
        initialMinute = safe % 60,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Pilih", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniformEditorDialog(
    dayOfWeek: Int,
    currentUniform: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    var value by remember(currentUniform) { mutableStateOf(currentUniform) }
    val presets = remember { listOf("OSIS Putih-Abu", "Batik", "Pramuka", "Olahraga", "Baju Muslim", "Bebas Rapi") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Column {
                MonoEyebrow(text = "Seragam · ${schoolDayFullName(dayOfWeek)}", color = MaterialTheme.colorScheme.primary)
                Text("Atur seragam", style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    placeholder = { Text("Mis. Batik, OSIS Putih-Abu") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { preset ->
                        val selected = value.equals(preset, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                )
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { value = preset }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(value) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
fun PiketEditorDialog(
    dayOfWeek: Int,
    currentPiket: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember(currentPiket) { mutableStateOf(currentPiket) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Column {
                MonoEyebrow(text = "Piket · ${schoolDayFullName(dayOfWeek)}", color = MaterialTheme.colorScheme.primary)
                Text("Atur jadwal piket", style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text("Mis. Sapu kelas · Raka, Sinta") },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(value) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KasEditorDialog(
    dayOfWeek: Int,
    currentAmount: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    var rawText by remember(currentAmount) {
        mutableStateOf(if (currentAmount > 0) currentAmount.toString() else "")
    }
    val presets = remember { listOf(2000, 5000, 10000) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Column {
                MonoEyebrow(text = "Uang kas · ${schoolDayFullName(dayOfWeek)}", color = MaterialTheme.colorScheme.primary)
                Text("Atur nominal kas", style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { input -> rawText = input.filter { it.isDigit() }.take(8) },
                    label = { Text("Nominal (Rp)") },
                    placeholder = { Text("Mis. 5000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { amount ->
                        val selected = rawText.toIntOrNull() == amount
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                )
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { rawText = amount.toString() }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = formatRupiah(amount),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (currentAmount > 0 || rawText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                                .clickable { rawText = "" }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Kosongkan",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.danger,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(rawText.toIntOrNull() ?: 0) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamEditorDialog(
    editingExam: ExamEntity?,
    defaultDateKey: String,
    subjects: List<SubjectEntity>,
    onAddSubject: (name: String, colorHex: Long, onCreated: (Long) -> Unit) -> Unit,
    onSave: (
        id: Long,
        subjectId: Long?,
        title: String,
        dateKey: String,
        startMinutes: Int,
        roomOrNote: String,
    ) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    var selectedSubjectId by remember(editingExam) { mutableStateOf(editingExam?.subjectId) }
    var title by remember(editingExam) { mutableStateOf(editingExam?.title.orEmpty()) }
    var dateKey by remember(editingExam, defaultDateKey) {
        mutableStateOf(editingExam?.dateKey ?: defaultDateKey)
    }
    var startMinutes by remember(editingExam) { mutableIntStateOf(editingExam?.startMinutes ?: (7 * 60 + 30)) }
    var roomOrNote by remember(editingExam) { mutableStateOf(editingExam?.roomOrNote.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var showSubjectPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val selectedSubject = selectedSubjectId?.let { subjectsById[it] }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Column {
                MonoEyebrow(text = "Jadwal ujian", color = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (editingExam == null) "Tambah ujian" else "Ubah ujian",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                        .clickable { showSubjectPicker = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (selectedSubject != null) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(selectedSubject.colorHex)),
                            )
                            Text(selectedSubject.name, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(
                                "Pilih mapel (opsional)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Judul ujian / materi") },
                    placeholder = { Text("Mis. UH SPLDV, PTS Fisika") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Tanggal ujian",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = DateUtils.dayMonthShortLabel(dateKey),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .width(104.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                            .clickable { showTimePicker = true }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = "Jam ujian",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = formatMinutesDot(startMinutes),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                        )
                    }
                }

                OutlinedTextField(
                    value = roomOrNote,
                    onValueChange = { roomOrNote = it },
                    label = { Text("Ruang / catatan (opsional)") },
                    placeholder = { Text("Mis. Ruang 12, bawa kalkulator") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.danger,
                    )
                }
                if (editingExam != null) {
                    TextButton(
                        onClick = { onDelete(editingExam.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Hapus ujian", color = ext.danger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isEmpty()) {
                        errorText = "Masukkan judul ujian terlebih dahulu."
                        return@Button
                    }
                    onSave(
                        editingExam?.id ?: 0L,
                        selectedSubjectId,
                        clean,
                        dateKey,
                        startMinutes,
                        roomOrNote,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )

    if (showSubjectPicker) {
        SubjectPickerDialog(
            subjects = subjects,
            selectedSubjectId = selectedSubjectId,
            onSelect = { id ->
                selectedSubjectId = id
                showSubjectPicker = false
            },
            onCreateNew = { name, colorHex ->
                onAddSubject(name, colorHex) { newId -> selectedSubjectId = newId }
                showSubjectPicker = false
            },
            onDismiss = { showSubjectPicker = false },
        )
    }

    if (showDatePicker) {
        val initialUtc = remember(dateKey) {
            val localMillis = DateUtils.dateKeyToCalendar(dateKey).timeInMillis
            DateUtils.localMillisToUtcDatePickerMillis(localMillis)
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utc ->
                            val merged = DateUtils.mergeUtcDateWithLocalTime(utc, 12, 0)
                            dateKey = DateUtils.epochToDateKey(merged)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Pilih", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        SimpleTimePickerDialog(
            title = "Jam mulai ujian",
            initialMinutes = startMinutes,
            onConfirm = { picked ->
                startMinutes = picked
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}
