package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.data.local.TaskWithMembers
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
import com.example.util.HolidayKind
import com.example.util.IndonesianHoliday
import com.example.util.IndonesianHolidays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

private enum class ScheduleTab(val label: String) {
    MINGGUAN("Mingguan"),
    UJIAN("Ujian"),
    KALENDER("Kalender"),
}

private enum class CalendarAgendaKind(val tagLabel: String) {
    LIBUR_NASIONAL("Libur nasional"),
    CUTI_BERSAMA("Cuti bersama"),
    UJIAN("Ujian"),
    TUGAS("Tenggat tugas"),
}

private data class CalendarAgendaItem(
    val dateKey: String,
    val title: String,
    val kind: CalendarAgendaKind,
    val extraDetail: String? = null,
)

private val CUTI_OR_EXAM_ACCENT = Color(0xFFE07A3A)

@OptIn(ExperimentalLayoutApi::class)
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
    onExportScheduleJson: () -> String,
    onImportScheduleJson: (rawJson: String, onComplete: (Result<Int>) -> Unit) -> Unit,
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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

    var jsonFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = onExportScheduleJson()
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                        os.flush()
                    } ?: error("Tidak dapat menulis ke file tujuan.")
                }
            }
            jsonFeedback = result.fold(
                onSuccess = { true to "Berhasil mengekspor jadwal mapel (.json)." },
                onFailure = { false to (it.localizedMessage ?: "Gagal mengekspor jadwal.") },
            )
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Tidak dapat membaca file JSON.")
                }
            }
            readResult.fold(
                onSuccess = { rawJson ->
                    onImportScheduleJson(rawJson) { importRes ->
                        jsonFeedback = importRes.fold(
                            onSuccess = { count -> true to "Berhasil mengimpor $count slot jadwal pelajaran." },
                            onFailure = { err -> false to (err.localizedMessage ?: "Format file JSON tidak valid.") },
                        )
                    }
                },
                onFailure = { err ->
                    jsonFeedback = false to (err.localizedMessage ?: "Gagal membuka file JSON.")
                },
            )
        }
    }

    val selectedDateKey = state.weekDates[state.selectedDayOfWeek] ?: state.todayKey
    val selectedDayMeta = state.dayMetaMap[state.selectedDayOfWeek]
    val selectedAttendance = state.attendanceMap[selectedDateKey]
    val nowMinutes = remember {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    val openAddAction: () -> Unit = {
        when (activeTab) {
            ScheduleTab.UJIAN, ScheduleTab.KALENDER -> {
                editingExam = null
                showExamDialog = true
            }
            ScheduleTab.MINGGUAN -> {
                editingSlot = null
                showSlotSheet = true
            }
        }
    }

    val defaultNextStart = remember(state.slotsForSelectedDay) {
        val lastEnd = state.slotsForSelectedDay.maxOfOrNull { it.endMinutes }
        if (lastEnd != null && lastEnd < 22 * 60) lastEnd else 7 * 60
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
    ) {
        // Fixed Top Header + Sliding Segmented Pill Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
        ) {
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
                        text = when (activeTab) {
                            ScheduleTab.MINGGUAN -> "Pelajaran, seragam, piket & kas"
                            ScheduleTab.UJIAN -> "Ulangan harian, PTS & PAS"
                            ScheduleTab.KALENDER -> "Libur nasional & agenda sekolah"
                        },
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

            // Animated Sliding Segmented Pill: Mingguan | Ujian | Kalender
            SlidingScheduleSegmentedBar(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
            )
        }

        // Smooth directional horizontal slide between Mingguan <-> Ujian <-> Kalender
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val slideIn = slideInHorizontally(
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                ) { fullWidth -> if (forward) fullWidth / 3 else -fullWidth / 3 } +
                    fadeIn(animationSpec = tween(durationMillis = 200))
                val slideOut = slideOutHorizontally(
                    animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                ) { fullWidth -> if (forward) -fullWidth / 3 else fullWidth / 3 } +
                    fadeOut(animationSpec = tween(durationMillis = 160))
                slideIn togetherWith slideOut
            },
            label = "schedule_tab_slide",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { currentTab ->
            when (currentTab) {
                ScheduleTab.MINGGUAN -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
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

                        // Export / Import Weekly Lesson Schedule (.json) below Pelajaran
                        item(key = "schedule_json_io") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    MonoEyebrow(
                                        text = "Cadangkan & bagikan jadwal",
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Ekspor atau impor jadwal mapel Senin–Sabtu (.json)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { exportJsonLauncher.launch("jadwal-mapel-nugas.json") },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("schedule_export_json_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FileUpload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Ekspor .json",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            importJsonLauncher.launch(
                                                arrayOf("application/json", "text/plain", "*/*"),
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("schedule_import_json_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FileDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Impor .json",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                jsonFeedback?.let { (isSuccess, msg) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSuccess) ext.sage.copy(alpha = 0.14f) else ext.dangerContainer)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (isSuccess) ext.sage else ext.danger,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = { jsonFeedback = null }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Tutup info",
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

                ScheduleTab.UJIAN -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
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
                }

                ScheduleTab.KALENDER -> {
                    val displayedMonthKey = remember(calendarMonthOffset) {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_MONTH, 1)
                            add(Calendar.MONTH, calendarMonthOffset)
                        }
                        DateUtils.epochToDateKey(cal.timeInMillis).take(7) // YYYY-MM
                    }
                    val displayedMonthName = remember(displayedMonthKey) {
                        DateUtils.monthOnlyName("$displayedMonthKey-01")
                    }
                    val taskDates = remember(state.tasks) {
                        state.tasks.mapNotNull { item ->
                            val dl = item.task.deadlineEpochMillis
                            if (!item.task.isCompleted && dl != null) {
                                DateUtils.epochToDateKey(dl)
                            } else null
                        }.toSet()
                    }
                    val monthAgendas = remember(displayedMonthKey, state.exams, state.tasks) {
                        buildMonthAgendaItems(
                            yearMonthPrefix = displayedMonthKey,
                            exams = state.exams,
                            tasks = state.tasks,
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "calendar_view") {
                            CalendarMonthCard(
                                monthOffset = calendarMonthOffset,
                                selectedDateKey = selectedCalendarDateKey,
                                todayKey = state.todayKey,
                                attendanceMap = state.attendanceMap,
                                exams = state.exams,
                                taskDates = taskDates,
                                onPrevMonth = { calendarMonthOffset -= 1 },
                                onNextMonth = { calendarMonthOffset += 1 },
                                onSelectDate = { selectedCalendarDateKey = it },
                            )
                        }

                        // Selected Day Section (matching "Hari ini · Rabu, 23 Des")
                        item(key = "calendar_day_detail") {
                            val selectedHoliday = remember(selectedCalendarDateKey) {
                                IndonesianHolidays.forDate(selectedCalendarDateKey)
                            }
                            val dayExams = remember(state.exams, selectedCalendarDateKey) {
                                state.exams.filter { it.dateKey == selectedCalendarDateKey }
                            }
                            val dayTasks = remember(state.tasks, selectedCalendarDateKey) {
                                state.tasks.filter { item ->
                                    val dl = item.task.deadlineEpochMillis
                                    !item.task.isCompleted && dl != null && DateUtils.epochToDateKey(dl) == selectedCalendarDateKey
                                }
                            }
                            val dayTitle = if (selectedCalendarDateKey == state.todayKey) {
                                "Hari ini · ${DateUtils.dayNameAndDateShort(selectedCalendarDateKey)}"
                            } else {
                                DateUtils.dayNameAndDateShort(selectedCalendarDateKey)
                            }

                            val dayAgendaItems = buildList {
                                if (selectedHoliday != null) {
                                    add(
                                        CalendarAgendaItem(
                                            dateKey = selectedHoliday.dateKey,
                                            title = selectedHoliday.title,
                                            kind = if (selectedHoliday.kind == HolidayKind.NASIONAL) {
                                                CalendarAgendaKind.LIBUR_NASIONAL
                                            } else {
                                                CalendarAgendaKind.CUTI_BERSAMA
                                            },
                                        ),
                                    )
                                }
                                dayExams.forEach { exam ->
                                    add(
                                        CalendarAgendaItem(
                                            dateKey = exam.dateKey,
                                            title = exam.title,
                                            kind = CalendarAgendaKind.UJIAN,
                                            extraDetail = formatMinutesDot(exam.startMinutes) +
                                                if (exam.roomOrNote.isNotBlank()) " · ${exam.roomOrNote}" else "",
                                        ),
                                    )
                                }
                                dayTasks.forEach { taskItem ->
                                    val dl = taskItem.task.deadlineEpochMillis
                                    val timeSuffix = if (dl != null && taskItem.task.hasDeadlineTime) {
                                        DateUtils.timeOnlyLabel(dl)
                                    } else null
                                    add(
                                        CalendarAgendaItem(
                                            dateKey = selectedCalendarDateKey,
                                            title = taskItem.task.title,
                                            kind = CalendarAgendaKind.TUGAS,
                                            extraDetail = timeSuffix,
                                        ),
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = dayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                if (dayAgendaItems.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                                            .clickable {
                                                editingExam = null
                                                showExamDialog = true
                                            }
                                            .padding(horizontal = 16.dp, vertical = 16.dp)
                                            .testTag("calendar_empty_day_card"),
                                    ) {
                                        Text(
                                            text = "Tidak ada agenda. Ketuk + untuk menambah.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    dayAgendaItems.forEach { item ->
                                        CalendarAgendaRowCard(
                                            item = item,
                                            onClick = {},
                                        )
                                    }
                                }
                            }
                        }

                        // Monthly Agenda Header + Cards (matching "Agenda Desember" | "2 agenda")
                        item(key = "calendar_monthly_agenda_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Agenda $displayedMonthName",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${monthAgendas.size} agenda",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (monthAgendas.isEmpty()) {
                            item(key = "calendar_monthly_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        text = "Belum ada libur nasional atau agenda tercatat di bulan $displayedMonthName.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            items(
                                items = monthAgendas,
                                key = { "${it.dateKey}_${it.kind}_${it.title}" },
                            ) { agenda ->
                                CalendarAgendaRowCard(
                                    item = agenda,
                                    onClick = { selectedCalendarDateKey = agenda.dateKey },
                                )
                            }
                        }

                        item(key = "calendar_footer_note") {
                            Text(
                                text = "Libur nasional sesuai SKB 3 Menteri. Tanggal hari besar dapat bergeser; cek pengumuman resmi. Agenda ujian & tenggat tugas otomatis disinkronkan dari daftar Anda, atau tambahkan agenda baru lewat tombol +.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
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
        val defaultExamDate = if (activeTab == ScheduleTab.KALENDER) {
            selectedCalendarDateKey
        } else {
            selectedDateKey
        }
        ExamEditorDialog(
            editingExam = editingExam,
            defaultDateKey = defaultExamDate,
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
private fun SlidingScheduleSegmentedBar(
    activeTab: ScheduleTab,
    onSelectTab: (ScheduleTab) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val tabs = ScheduleTab.entries
    val animatedIndex by animateFloatAsState(
        targetValue = activeTab.ordinal.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = 460f,
        ),
        label = "schedule_segmented_pill",
    )
    var barWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, ext.hairline, CircleShape)
            .padding(4.dp)
            .onSizeChanged { barWidthPx = it.width },
    ) {
        if (barWidthPx > 0 && tabs.isNotEmpty()) {
            val slotWidthPx = barWidthPx.toFloat() / tabs.size
            val slotWidthDp = with(density) { slotWidthPx.toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = animatedIndex * slotWidthPx
                    }
                    .width(slotWidthDp)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = activeTab == tab
                val labelColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(durationMillis = 180),
                    label = "schedule_tab_text_${tab.name}",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .clickable { onSelectTab(tab) }
                        .testTag("schedule_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = labelColor,
                    )
                }
            }
        }
    }
}

private fun buildMonthAgendaItems(
    yearMonthPrefix: String,
    exams: List<ExamEntity>,
    tasks: List<TaskWithMembers>,
): List<CalendarAgendaItem> {
    val list = mutableListOf<CalendarAgendaItem>()
    IndonesianHolidays.forMonth(yearMonthPrefix).forEach { holiday ->
        list.add(
            CalendarAgendaItem(
                dateKey = holiday.dateKey,
                title = holiday.title,
                kind = if (holiday.kind == HolidayKind.NASIONAL) {
                    CalendarAgendaKind.LIBUR_NASIONAL
                } else {
                    CalendarAgendaKind.CUTI_BERSAMA
                },
            ),
        )
    }
    exams.filter { it.dateKey.startsWith(yearMonthPrefix) }.forEach { exam ->
        list.add(
            CalendarAgendaItem(
                dateKey = exam.dateKey,
                title = exam.title,
                kind = CalendarAgendaKind.UJIAN,
                extraDetail = formatMinutesDot(exam.startMinutes) +
                    if (exam.roomOrNote.isNotBlank()) " · ${exam.roomOrNote}" else "",
            ),
        )
    }
    tasks.forEach { item ->
        val dl = item.task.deadlineEpochMillis
        if (!item.task.isCompleted && dl != null) {
            val dateKey = DateUtils.epochToDateKey(dl)
            if (dateKey.startsWith(yearMonthPrefix)) {
                list.add(
                    CalendarAgendaItem(
                        dateKey = dateKey,
                        title = item.task.title,
                        kind = CalendarAgendaKind.TUGAS,
                        extraDetail = if (item.task.hasDeadlineTime) DateUtils.timeOnlyLabel(dl) else null,
                    ),
                )
            }
        }
    }
    return list.sortedBy { it.dateKey }
}

@Composable
private fun CalendarAgendaRowCard(
    item: CalendarAgendaItem,
    onClick: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val accent = when (item.kind) {
        CalendarAgendaKind.LIBUR_NASIONAL -> ext.danger
        CalendarAgendaKind.CUTI_BERSAMA, CalendarAgendaKind.UJIAN -> CUTI_OR_EXAM_ACCENT
        CalendarAgendaKind.TUGAS -> MaterialTheme.colorScheme.primary
    }
    val icon: ImageVector = when (item.kind) {
        CalendarAgendaKind.LIBUR_NASIONAL -> Icons.Rounded.Flag
        CalendarAgendaKind.CUTI_BERSAMA -> Icons.Outlined.EventBusy
        CalendarAgendaKind.UJIAN -> Icons.Outlined.EventNote
        CalendarAgendaKind.TUGAS -> Icons.Outlined.TaskAlt
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = if (ext.isDark) 0.18f else 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.kind.tagLabel,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = buildString {
                append(DateUtils.dayNameAndDateShort(item.dateKey))
                append(" · ")
                append(item.kind.tagLabel)
                if (!item.extraDetail.isNullOrBlank()) {
                    append(" · ")
                    append(item.extraDetail)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickMetaCard(
    icon: ImageVector,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarMonthCard(
    monthOffset: Int,
    selectedDateKey: String,
    todayKey: String,
    attendanceMap: Map<String, AttendanceStatus>,
    exams: List<ExamEntity>,
    taskDates: Set<String>,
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
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, ext.hairline, RoundedCornerShape(20.dp))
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
                text = monthData.first.replaceFirstChar { it.uppercase(Locale.forLanguageTag("id-ID")) },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
            }
        }

        // Weekday header: Sen Sel Rab Kam Jum Sab Min (Min in red)
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEachIndexed { idx, lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (idx == 6) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        monthData.second.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEachIndexed { dayColIndex, key ->
                    if (key == null) {
                        Box(modifier = Modifier.weight(1f).height(46.dp))
                    } else {
                        val selected = key == selectedDateKey
                        val isToday = key == todayKey
                        val isSunday = dayColIndex == 6
                        val holiday: IndonesianHoliday? = IndonesianHolidays.forDate(key)
                        val isNationalHoliday = holiday?.kind == HolidayKind.NASIONAL
                        val isCutiBersama = holiday?.kind == HolidayKind.CUTI_BERSAMA
                        val hasExam = key in examDates
                        val hasTask = key in taskDates
                        val att = attendanceMap[key]

                        val numberColor = when {
                            selected -> MaterialTheme.colorScheme.onPrimary
                            isSunday || isNationalHoliday -> ext.danger
                            else -> MaterialTheme.colorScheme.onBackground
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent,
                                )
                                .border(
                                    width = if (isToday && !selected) 1.5.dp else 0.dp,
                                    color = if (isToday && !selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { onSelectDate(key) }
                                .testTag("calendar_day_$key"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = DateUtils.dayNumberLabel(key),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = numberColor,
                            )
                            val dotColors = buildList {
                                if (isNationalHoliday) add(ext.danger)
                                if (isCutiBersama || hasExam) add(CUTI_OR_EXAM_ACCENT)
                                if (att != null) add(ext.sage)
                                if (hasTask) add(MaterialTheme.colorScheme.primary)
                            }
                            if (dotColors.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    dotColors.forEach { dotColor ->
                                        Box(
                                            modifier = Modifier
                                                .size(4.5.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) MaterialTheme.colorScheme.onPrimary else dotColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HairlineRule()

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CalendarLegendDot(color = ext.danger, label = "Libur nasional")
            CalendarLegendDot(color = CUTI_OR_EXAM_ACCENT, label = "Cuti bersama / ujian")
            CalendarLegendDot(color = ext.sage, label = "Libur sekolah / hadir")
            CalendarLegendDot(color = MaterialTheme.colorScheme.primary, label = "Tenggat tugas")
        }
    }
}

@Composable
private fun CalendarLegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
