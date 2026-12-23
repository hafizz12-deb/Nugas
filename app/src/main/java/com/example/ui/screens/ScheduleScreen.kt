package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttendanceStatus
import com.example.data.local.ExamEntity
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.SubjectEntity
import com.example.ui.ScheduleUiState
import com.example.ui.components.ExamEditorDialog
import com.example.ui.components.HairlineRule
import com.example.ui.components.KasEditorDialog
import com.example.ui.components.MonoEyebrow
import com.example.ui.components.PiketEditorDialog
import com.example.ui.components.ScheduleSlotSheet
import com.example.ui.components.UniformEditorDialog
import com.example.ui.components.formatDurationId
import com.example.ui.components.formatMinutesDot
import com.example.ui.components.formatRupiah
import com.example.ui.components.schoolDayFullName
import com.example.ui.components.schoolDayShortName
import com.example.ui.theme.JejakThemeTokens
import com.example.util.DateUtils
import java.util.Calendar

private enum class ScheduleTab(val label: String) {
    MINGGUAN("Mingguan"),
    UJIAN("Ujian"),
    KALENDER("Kalender"),
}

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenAssistant: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onAddSubject: (name: String, colorHex: Long, onCreated: (Long) -> Unit) -> Unit,
    onSaveSlot: (
        id: Long,
        dayOfWeek: Int,
        isBreak: Boolean,
        subjectId: Long?,
        customTitle: String,
        startMinutes: Int,
        endMinutes: Int,
        booksNote: String,
    ) -> Unit,
    onDeleteSlot: (Long) -> Unit,
    onSaveUniform: (dayOfWeek: Int, uniform: String) -> Unit,
    onSavePiket: (dayOfWeek: Int, piket: String) -> Unit,
    onSaveKas: (dayOfWeek: Int, amount: Int) -> Unit,
    onToggleAttendance: (dateKey: String, status: AttendanceStatus) -> Unit,
    onSaveExam: (
        id: Long,
        subjectId: Long?,
        title: String,
        dateKey: String,
        startMinutes: Int,
        roomOrNote: String,
    ) -> Unit,
    onDeleteExam: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val subjectsById = remember(state.subjects) { state.subjects.associateBy { it.id } }

    var activeTab by remember { mutableStateOf(ScheduleTab.MINGGUAN) }
    var showSlotSheet by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<ScheduleSlotEntity?>(null) }

    var showUniformDialog by remember { mutableStateOf(false) }
    var showPiketDialog by remember { mutableStateOf(false) }
    var showKasDialog by remember { mutableStateOf(false) }

    var showExamDialog by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<ExamEntity?>(null) }

    var calendarMonthOffset by remember { mutableIntStateOf(0) }
    var selectedCalendarDateKey by remember(state.todayKey) { mutableStateOf(state.todayKey) }

    val selectedDateKey = state.weekDates[state.selectedDayOfWeek] ?: state.todayKey
    val selectedDayMeta = state.dayMetaMap[state.selectedDayOfWeek]
    val selectedAttendance = state.attendanceMap[selectedDateKey]
    val nowMinutes = remember {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    val openAddAction: () -> Unit = {
        if (activeTab == ScheduleTab.UJIAN) {
            editingExam = null
            showExamDialog = true
        } else {
            editingSlot = null
            showSlotSheet = true
        }
    }

    val defaultNextStart = remember(state.slotsForSelectedDay) {
        val lastEnd = state.slotsForSelectedDay.maxOfOrNull { it.endMinutes }
        if (lastEnd != null && lastEnd < 22 * 60) lastEnd else 7 * 60
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header (matches Image 1: Jadwal + subtitle + circular '+' button)
        item(key = "header") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jadwal",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Pelajaran, seragam, piket & kas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onOpenAssistant,
                            modifier = Modifier.testTag("schedule_open_ai_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = "Edit jadwal dengan AI",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("schedule_theme_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = stringResource(R.string.action_toggle_theme),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable { openAddAction() }
                                .testTag("schedule_add_top_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add_schedule),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Segmented switcher: Mingguan | Ujian | Kalender
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, ext.hairline, CircleShape)
                        .padding(4.dp),
                ) {
                    ScheduleTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                )
                                .clickable { activeTab = tab }
                                .testTag("schedule_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        when (activeTab) {
            ScheduleTab.MINGGUAN -> {
                // Day Strip (Sen..Sab) with lesson indicator dots
                item(key = "day_strip") {
                    val slotCountByDay = remember(state.allSlots) {
                        state.allSlots.filter { !it.isBreak }.groupingBy { it.dayOfWeek }.eachCount()
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (1..6).forEach { dow ->
                            val dateKey = state.weekDates[dow] ?: state.todayKey
                            val selected = dow == state.selectedDayOfWeek
                            val isToday = dateKey == state.todayKey
                            val lessonDots = (slotCountByDay[dow] ?: 0).coerceAtMost(3)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                            else -> ext.hairline
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clickable { onSelectDay(dow) }
                                    .testTag("schedule_day_$dow"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = schoolDayShortName(dow),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = DateUtils.dayNumberLabel(dateKey),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onBackground,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        if (lessonDots == 0) {
                                            Box(modifier = Modifier.size(5.dp))
                                        } else {
                                            repeat(lessonDots) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                selected -> ext.brass
                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                            },
                                                        ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily Summary Banner Card
                item(key = "summary_banner") {
                    val lessons = remember(state.slotsForSelectedDay) {
                        state.slotsForSelectedDay.filter { !it.isBreak }
                    }
                    val allBooks = remember(lessons) {
                        lessons.flatMap { it.booksList() }.distinct()
                    }
                    val isToday = selectedDateKey == state.todayKey
                    val timeSpan = if (lessons.isNotEmpty()) {
                        "${formatMinutesDot(lessons.first().startMinutes)}–${formatMinutesDot(lessons.last().endMinutes)}"
                    } else null
                    val summaryLine = if (lessons.isNotEmpty()) {
                        "${lessons.size} pelajaran · $timeSpan"
                    } else {
                        "Belum ada pelajaran diatur"
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                    ),
                                ),
                            )
                            .padding(18.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                            modifier = Modifier
                                .size(76.dp)
                                .align(Alignment.CenterEnd),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 56.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${schoolDayFullName(state.selectedDayOfWeek)}, ${DateUtils.dayMonthShortLabel(selectedDateKey)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                                )
                                if (isToday) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(ext.brass)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "Hari ini",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF1A1613),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = summaryLine,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Text(
                                text = if (allBooks.isEmpty()) {
                                    "Tidak ada buku khusus yang dibawa"
                                } else {
                                    "Bawa: ${allBooks.joinToString(", ")}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Seragam + Piket 2-column Row
                item(key = "uniform_piket") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickMetaCard(
                            icon = Icons.Outlined.Checkroom,
                            label = "Seragam",
                            value = selectedDayMeta?.uniform.orEmpty(),
                            emptyText = "Atur",
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { showUniformDialog = true },
                            modifier = Modifier.weight(1f),
                            testTag = "schedule_uniform_card",
                        )
                        QuickMetaCard(
                            icon = Icons.Outlined.CleaningServices,
                            label = "Piket",
                            value = selectedDayMeta?.piket.orEmpty(),
                            emptyText = "Atur",
                            accent = ext.brass,
                            onClick = { showPiketDialog = true },
                            modifier = Modifier.weight(1f),
                            testTag = "schedule_piket_card",
                        )
                    }
                }

                // Uang kas Full-width Card
                item(key = "uang_kas") {
                    val kasAmount = selectedDayMeta?.kasAmount ?: 0
                    val dayName = schoolDayFullName(state.selectedDayOfWeek)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ext.sage.copy(alpha = if (ext.isDark) 0.16f else 0.10f))
                            .border(1.dp, ext.sage.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .clickable { showKasDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("schedule_kas_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = "Uang kas",
                            tint = ext.sage,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uang kas",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (kasAmount > 0) formatRupiah(kasAmount) else "Atur nominal kas hari $dayName",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (kasAmount > 0) ext.sage else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.AddCircleOutline,
                            contentDescription = "Ubah uang kas",
                            tint = ext.sage,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Kehadiran Card (Hadir | Izin | Sakit | Alpa)
                item(key = "kehadiran") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.HowToReg,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Kehadiran",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Text(
                                text = selectedAttendance?.label ?: "Belum dicatat",
                                style = MaterialTheme.typography.labelSmall,
                                color = attendanceColor(selectedAttendance, ext),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AttendanceStatus.entries.forEach { status ->
                                val selected = selectedAttendance == status
                                val tint = attendanceColor(status, ext)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) tint.copy(alpha = 0.24f)
                                            else tint.copy(alpha = if (ext.isDark) 0.10f else 0.08f),
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) tint else tint.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onToggleAttendance(selectedDateKey, status) }
                                        .testTag("attendance_${status.key}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = tint,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Section Header: Pelajaran + Tambah
                item(key = "pelajaran_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Pelajaran",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    editingSlot = null
                                    showSlotSheet = true
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("schedule_add_lesson_inline"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Tambah",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (state.slotsForSelectedDay.isEmpty()) {
                    item(key = "empty_slots") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                                .clickable {
                                    editingSlot = null
                                    showSlotSheet = true
                                }
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Belum ada jadwal ${schoolDayFullName(state.selectedDayOfWeek)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Ketuk + di kanan atas untuk menambah mata pelajaran atau istirahat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    items(
                        items = state.slotsForSelectedDay,
                        key = { it.id },
                        contentType = { if (it.isBreak) "break_slot" else "lesson_slot" },
                    ) { slot ->
                        val isNow = selectedDateKey == state.todayKey &&
                            nowMinutes in slot.startMinutes until slot.endMinutes
                        if (slot.isBreak) {
                            BreakSlotRow(
                                slot = slot,
                                isNow = isNow,
                                onClick = {
                                    editingSlot = slot
                                    showSlotSheet = true
                                },
                            )
                        } else {
                            LessonSlotRow(
                                slot = slot,
                                subject = slot.subjectId?.let { subjectsById[it] },
                                isNow = isNow,
                                onClick = {
                                    editingSlot = slot
                                    showSlotSheet = true
                                },
                            )
                        }
                    }
                }
            }

            ScheduleTab.UJIAN -> {
                item(key = "exam_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            MonoEyebrow(text = "Persiapan tes", color = MaterialTheme.colorScheme.primary)
                            Text("Daftar ujian", style = MaterialTheme.typography.headlineSmall)
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    editingExam = null
                                    showExamDialog = true
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("schedule_add_exam_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Tambah ujian", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                if (state.exams.isEmpty()) {
                    item(key = "empty_exams") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                                .clickable {
                                    editingExam = null
                                    showExamDialog = true
                                }
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp),
                            )
                            Text("Belum ada jadwal ujian", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Catat ulangan harian, PTS, atau PAS lengkap dengan tanggal dan ruangnya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    items(
                        items = state.exams,
                        key = { it.id },
                        contentType = { "exam_row" },
                    ) { exam ->
                        val subj = exam.subjectId?.let { subjectsById[it] }
                        val accent = subj?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
                        val isPast = exam.dateKey < state.todayKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                                .clickable {
                                    editingExam = exam
                                    showExamDialog = true
                                }
                                .padding(14.dp)
                                .testTag("exam_row_${exam.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isPast) ext.hairline else accent),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (subj != null) {
                                    Text(
                                        text = subj.name.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPast) ext.inkSubtle else accent,
                                    )
                                }
                                Text(
                                    text = exam.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = buildString {
                                        append(DateUtils.fullDateLabel(exam.dateKey))
                                        append(" · ")
                                        append(formatMinutesDot(exam.startMinutes))
                                        if (exam.roomOrNote.isNotBlank()) {
                                            append(" · ")
                                            append(exam.roomOrNote)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            ScheduleTab.KALENDER -> {
                item(key = "calendar_view") {
                    CalendarMonthCard(
                        monthOffset = calendarMonthOffset,
                        selectedDateKey = selectedCalendarDateKey,
                        todayKey = state.todayKey,
                        attendanceMap = state.attendanceMap,
                        exams = state.exams,
                        onPrevMonth = { calendarMonthOffset -= 1 },
                        onNextMonth = { calendarMonthOffset += 1 },
                        onSelectDate = { selectedCalendarDateKey = it },
                    )
                }
                item(key = "calendar_day_detail") {
                    val calAtt = state.attendanceMap[selectedCalendarDateKey]
                    val dayExams = remember(state.exams, selectedCalendarDateKey) {
                        state.exams.filter { it.dateKey == selectedCalendarDateKey }
                    }
                    val calDow = remember(selectedCalendarDateKey) {
                        val c = DateUtils.dateKeyToCalendar(selectedCalendarDateKey)
                        when (c.get(Calendar.DAY_OF_WEEK)) {
                            Calendar.MONDAY -> 1
                            Calendar.TUESDAY -> 2
                            Calendar.WEDNESDAY -> 3
                            Calendar.THURSDAY -> 4
                            Calendar.FRIDAY -> 5
                            Calendar.SATURDAY -> 6
                            else -> 0
                        }
                    }
                    val dayLessons = remember(state.allSlots, calDow) {
                        if (calDow in 1..6) state.allSlots.filter { it.dayOfWeek == calDow && !it.isBreak } else emptyList()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = DateUtils.fullDateLabel(selectedCalendarDateKey),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = calAtt?.label ?: "Belum ada absen",
                                style = MaterialTheme.typography.labelSmall,
                                color = attendanceColor(calAtt, ext),
                            )
                        }
                        if (dayExams.isNotEmpty()) {
                            HairlineRule()
                            MonoEyebrow(text = "Ujian", color = ext.danger)
                            dayExams.forEach { exam ->
                                Text(
                                    text = "${formatMinutesDot(exam.startMinutes)} · ${exam.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                        if (dayLessons.isNotEmpty()) {
                            HairlineRule()
                            MonoEyebrow(text = "Pelajaran", color = MaterialTheme.colorScheme.primary)
                            dayLessons.forEach { slot ->
                                val title = slot.subjectId?.let { subjectsById[it]?.name } ?: slot.customTitle
                                Text(
                                    text = "${formatMinutesDot(slot.startMinutes)}–${formatMinutesDot(slot.endMinutes)} · $title",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        } else if (dayExams.isEmpty()) {
                            Text(
                                text = if (calDow == 0) "Hari Minggu — libur sekolah." else "Belum ada pelajaran atau ujian tercatat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSlotSheet) {
        ScheduleSlotSheet(
            dayOfWeek = state.selectedDayOfWeek,
            editingSlot = editingSlot,
            defaultStartMinutes = defaultNextStart,
            subjects = state.subjects,
            onAddSubject = onAddSubject,
            onSave = { id, dow, isBreak, subjectId, customTitle, start, end, books ->
                onSaveSlot(id, dow, isBreak, subjectId, customTitle, start, end, books)
                showSlotSheet = false
            },
            onDelete = { slotId ->
                onDeleteSlot(slotId)
                showSlotSheet = false
            },
            onDismiss = { showSlotSheet = false },
        )
    }

    if (showUniformDialog) {
        UniformEditorDialog(
            dayOfWeek = state.selectedDayOfWeek,
            currentUniform = selectedDayMeta?.uniform.orEmpty(),
            onSave = { uniform ->
                onSaveUniform(state.selectedDayOfWeek, uniform)
                showUniformDialog = false
            },
            onDismiss = { showUniformDialog = false },
        )
    }

    if (showPiketDialog) {
        PiketEditorDialog(
            dayOfWeek = state.selectedDayOfWeek,
            currentPiket = selectedDayMeta?.piket.orEmpty(),
            onSave = { piket ->
                onSavePiket(state.selectedDayOfWeek, piket)
                showPiketDialog = false
            },
            onDismiss = { showPiketDialog = false },
        )
    }

    if (showKasDialog) {
        KasEditorDialog(
            dayOfWeek = state.selectedDayOfWeek,
            currentAmount = selectedDayMeta?.kasAmount ?: 0,
            onSave = { amount ->
                onSaveKas(state.selectedDayOfWeek, amount)
                showKasDialog = false
            },
            onDismiss = { showKasDialog = false },
        )
    }

    if (showExamDialog) {
        ExamEditorDialog(
            editingExam = editingExam,
            defaultDateKey = selectedDateKey,
            subjects = state.subjects,
            onAddSubject = onAddSubject,
            onSave = { id, subjectId, title, dateKey, startMinutes, room ->
                onSaveExam(id, subjectId, title, dateKey, startMinutes, room)
                showExamDialog = false
            },
            onDelete = { examId ->
                onDeleteExam(examId)
                showExamDialog = false
            },
            onDismiss = { showExamDialog = false },
        )
    }
}

@Composable
private fun QuickMetaCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    emptyText: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    val ext = JejakThemeTokens.colors
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = if (ext.isDark) 0.12f else 0.08f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (value.isNotBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Outlined.AddCircleOutline,
                    contentDescription = "Atur $label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonSlotRow(
    slot: ScheduleSlotEntity,
    subject: SubjectEntity?,
    isNow: Boolean,
    onClick: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val title = subject?.name ?: slot.customTitle.ifBlank { "Pelajaran" }
    val subjColor = subject?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val books = remember(slot.booksNote) { slot.booksList() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .width(46.dp)
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = formatMinutesDot(slot.startMinutes),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = formatMinutesDot(slot.endMinutes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(if (isNow) MaterialTheme.colorScheme.primary else subjColor.copy(alpha = 0.25f))
                    .border(2.dp, if (isNow) MaterialTheme.colorScheme.primary else subjColor, CircleShape),
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(42.dp)
                    .background(ext.hairline),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                )
                .border(
                    width = if (isNow) 1.5.dp else 1.dp,
                    color = if (isNow) MaterialTheme.colorScheme.primary else ext.hairline,
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("schedule_slot_${slot.id}"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(subjColor),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isNow) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "Sekarang",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            Text(
                text = formatDurationId(slot.startMinutes, slot.endMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (books.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    books.forEach { book ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = book,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakSlotRow(
    slot: ScheduleSlotEntity,
    isNow: Boolean,
    onClick: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 66.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ext.brassContainer.copy(alpha = if (ext.isDark) 0.25f else 0.35f))
            .border(
                width = if (isNow) 1.5.dp else 1.dp,
                color = if (isNow) ext.brass else ext.brass.copy(alpha = 0.28f),
                shape = RoundedCornerShape(12.dp),
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("schedule_break_${slot.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.FreeBreakfast,
            contentDescription = "Istirahat",
            tint = ext.brass,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Istirahat · ${formatMinutesDot(slot.startMinutes)}–${formatMinutesDot(slot.endMinutes)} · ${formatDurationId(slot.startMinutes, slot.endMinutes)}",
            style = MaterialTheme.typography.labelMedium,
            color = ext.brass,
        )
    }
}

@Composable
private fun CalendarMonthCard(
    monthOffset: Int,
    selectedDateKey: String,
    todayKey: String,
    attendanceMap: Map<String, AttendanceStatus>,
    exams: List<ExamEntity>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val examDates = remember(exams) { exams.map { it.dateKey }.toSet() }
    val monthData = remember(monthOffset) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }
        val header = DateUtils.monthYearHeader(DateUtils.epochToDateKey(cal.timeInMillis))
        val firstDayDow = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = buildList<String?> {
            repeat(firstDayDow) { add(null) }
            for (d in 1..daysInMonth) {
                cal.set(Calendar.DAY_OF_MONTH, d)
                add(DateUtils.epochToDateKey(cal.timeInMillis))
            }
            while (size % 7 != 0) add(null)
        }
        header to cells.chunked(7)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, ext.hairline, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
            }
            Text(
                text = monthData.first.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "S", "R", "K", "J", "S", "M").forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        monthData.second.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { key ->
                    if (key == null) {
                        Box(modifier = Modifier.weight(1f).height(44.dp))
                    } else {
                        val selected = key == selectedDateKey
                        val isToday = key == todayKey
                        val att = attendanceMap[key]
                        val hasExam = key in examDates
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent,
                                )
                                .border(
                                    width = if (isToday && !selected) 1.dp else 0.dp,
                                    color = if (isToday && !selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { onSelectDate(key) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = DateUtils.dayNumberLabel(key),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (att != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) MaterialTheme.colorScheme.onPrimary else attendanceColor(att, ext)),
                                    )
                                }
                                if (hasExam) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) ext.brass else ext.danger),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun attendanceColor(status: AttendanceStatus?, ext: com.example.ui.theme.JejakExtendedColors): Color =
    when (status) {
        AttendanceStatus.HADIR -> ext.sage
        AttendanceStatus.IZIN -> ext.brass
        AttendanceStatus.SAKIT -> Color(0xFFC96A52)
        AttendanceStatus.ALPA -> ext.danger
        null -> ext.inkSubtle
    }
