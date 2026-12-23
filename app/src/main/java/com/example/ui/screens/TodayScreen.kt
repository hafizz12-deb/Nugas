package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.SubjectEntity
import com.example.ui.TodayUiState
import com.example.ui.components.CalculatorSheet
import com.example.ui.components.HairlineRule
import com.example.ui.components.formatMinutesDot
import com.example.ui.components.formatRupiah
import com.example.ui.components.schoolDayFullName
import com.example.ui.theme.JejakThemeTokens
import com.example.util.DateUtils
import kotlinx.coroutines.delay
import java.util.Calendar

private data class DisplayScheduleSummary(
    val displayedDayOfWeek: Int,
    val isTomorrow: Boolean,
    val lessons: List<ScheduleSlotEntity>,
    val activeSlotIndex: Int,
    val heroStatusLabel: String,
    val nextSchoolDayOfWeek: Int,
    val tomorrowBooksCount: Int,
)

private fun calendarDowToSchoolDow(calDow: Int): Int? = when (calDow) {
    Calendar.MONDAY -> 1
    Calendar.TUESDAY -> 2
    Calendar.WEDNESDAY -> 3
    Calendar.THURSDAY -> 4
    Calendar.FRIDAY -> 5
    Calendar.SATURDAY -> 6
    else -> null
}

private fun resolveNextSchoolDay(todayCalDow: Int, slots: List<ScheduleSlotEntity>): Int {
    // Immediate next calendar day converted to school day (Sun -> Mon)
    var candidateDow = when (todayCalDow) {
        Calendar.MONDAY -> 2
        Calendar.TUESDAY -> 3
        Calendar.WEDNESDAY -> 4
        Calendar.THURSDAY -> 5
        Calendar.FRIDAY -> 6
        Calendar.SATURDAY -> 1
        else -> 1 // Sunday -> Monday
    }
    if (slots.isEmpty()) return candidateDow
    // If immediate next day is empty (e.g. Saturday off), pick next day with lessons.
    for (step in 0 until 6) {
        val check = ((candidateDow - 1 + step) % 6) + 1
        if (slots.any { it.dayOfWeek == check && !it.isBreak }) {
            return check
        }
    }
    return candidateDow
}

private fun computeDisplaySchedule(
    todayCalDow: Int,
    nowMinutes: Int,
    slots: List<ScheduleSlotEntity>,
): DisplayScheduleSummary {
    val todaySchoolDow = calendarDowToSchoolDow(todayCalDow)
    val nextDow = resolveNextSchoolDay(todayCalDow, slots)
    val todayAllSlots = if (todaySchoolDow != null) {
        slots.filter { it.dayOfWeek == todaySchoolDow }.sortedBy { it.startMinutes }
    } else emptyList()
    val todayLessons = todayAllSlots.filter { !it.isBreak }.ifEmpty { todayAllSlots }

    val nextAllSlots = slots.filter { it.dayOfWeek == nextDow }.sortedBy { it.startMinutes }
    val nextLessons = nextAllSlots.filter { !it.isBreak }.ifEmpty { nextAllSlots }

    // Count unique books to bring for tomorrow's school day
    val tomorrowBooksCount = nextAllSlots
        .filter { !it.isBreak }
        .flatMap { it.booksList() }
        .map { it.lowercase() }
        .distinct()
        .size

    val allTodayFinished = todaySchoolDow == null ||
        (todayLessons.isNotEmpty() && todayLessons.all { it.endMinutes <= nowMinutes }) ||
        (todayLessons.isEmpty() && nextLessons.isNotEmpty())

    return if (allTodayFinished) {
        val dayName = schoolDayFullName(nextDow)
        DisplayScheduleSummary(
            displayedDayOfWeek = nextDow,
            isTomorrow = true,
            lessons = nextLessons,
            activeSlotIndex = 0,
            heroStatusLabel = if (nextLessons.isNotEmpty()) "Besok · $dayName" else "Jadwal sekolah",
            nextSchoolDayOfWeek = nextDow,
            tomorrowBooksCount = tomorrowBooksCount,
        )
    } else {
        val ongoingIdx = todayLessons.indexOfFirst { nowMinutes in it.startMinutes until it.endMinutes }
        val nextIdx = todayLessons.indexOfFirst { it.startMinutes > nowMinutes }
        val resolvedIdx = when {
            ongoingIdx >= 0 -> ongoingIdx
            nextIdx >= 0 -> nextIdx
            else -> 0
        }
        val status = when {
            todayLessons.isEmpty() -> "Jadwal sekolah"
            ongoingIdx >= 0 -> "Sedang berlangsung"
            else -> "Berikutnya"
        }
        DisplayScheduleSummary(
            displayedDayOfWeek = todaySchoolDow ?: 1,
            isTomorrow = false,
            lessons = todayLessons,
            activeSlotIndex = resolvedIdx,
            heroStatusLabel = status,
            nextSchoolDayOfWeek = nextDow,
            tomorrowBooksCount = tomorrowBooksCount,
        )
    }
}

private fun greetingForHour(hour: Int): String = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

private fun fullDayNameId(calDow: Int): String = when (calDow) {
    Calendar.SUNDAY -> "Minggu"
    Calendar.MONDAY -> "Senin"
    Calendar.TUESDAY -> "Selasa"
    Calendar.WEDNESDAY -> "Rabu"
    Calendar.THURSDAY -> "Kamis"
    Calendar.FRIDAY -> "Jumat"
    Calendar.SATURDAY -> "Sabtu"
    else -> "Hari ini"
}

@Composable
fun TodayScreen(
    state: TodayUiState,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTaskDetail: (Long) -> Unit,
    onOpenSchedule: (dayOfWeek: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val subjectsById = remember(state.subjects) { state.subjects.associateBy { it.id } }

    // Periodically refresh current minute so schedule flips to tomorrow right after last class ends.
    var nowMinutes by remember {
        val cal = Calendar.getInstance()
        mutableIntStateOf(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
    }
    var currentHour by remember {
        mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            val cal = Calendar.getInstance()
            nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            currentHour = cal.get(Calendar.HOUR_OF_DAY)
        }
    }

    val scheduleSummary = remember(state.todayCalendarDayOfWeek, nowMinutes, state.scheduleSlots) {
        computeDisplaySchedule(
            todayCalDow = state.todayCalendarDayOfWeek,
            nowMinutes = nowMinutes,
            slots = state.scheduleSlots,
        )
    }

    var heroDotOverride by remember(scheduleSummary.displayedDayOfWeek, scheduleSummary.lessons.size) {
        mutableIntStateOf(-1)
    }
    val heroIndex = if (heroDotOverride in scheduleSummary.lessons.indices) {
        heroDotOverride
    } else {
        scheduleSummary.activeSlotIndex.coerceIn(0, (scheduleSummary.lessons.size - 1).coerceAtLeast(0))
    }
    val heroSlot = scheduleSummary.lessons.getOrNull(heroIndex)

    // Nearest upcoming exam
    val nextExam = remember(state.exams, state.todayKey) {
        state.exams
            .filter { it.dateKey >= state.todayKey }
            .sortedWith(compareBy({ it.dateKey }, { it.startMinutes }))
            .firstOrNull()
    }

    // Lightweight calculator modal trigger
    var showCalculator by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Top Header (Badge + Greeting + Mini Calendar Tile + Theme/Settings)
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onOpenSchedule(scheduleSummary.displayedDayOfWeek) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = "Nugas",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${greetingForHour(currentHour)} · ${fullDayNameId(state.todayCalendarDayOfWeek)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Siap belajar hari ini?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Mini Calendar Tile (e.g. DES / 23)
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .width(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                        .clickable { onOpenSchedule(scheduleSummary.displayedDayOfWeek) }
                        .testTag("today_calendar_tile"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                            .padding(vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = DateUtils.monthShortLabel(state.todayKey).take(3),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Text(
                        text = DateUtils.dayNumberLabel(state.todayKey),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }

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

        // 2. Hero Card (Ongoing / Next / Tomorrow's First Lesson)
        item(key = "hero_banner") {
            val heroTitle = when {
                heroSlot == null -> "Atur jadwal sekolahmu"
                heroSlot.isBreak -> heroSlot.customTitle.ifBlank { "Istirahat" }
                else -> heroSlot.subjectId?.let { subjectsById[it]?.name } ?: heroSlot.customTitle.ifBlank { "Pelajaran" }
            }
            val heroTime = if (heroSlot != null) {
                "${formatMinutesDot(heroSlot.startMinutes)} – ${formatMinutesDot(heroSlot.endMinutes)}"
            } else {
                "Ketuk untuk menambah pelajaran"
            }
            val heroEyebrow = if (heroSlot != null && heroDotOverride in scheduleSummary.lessons.indices && heroDotOverride != scheduleSummary.activeSlotIndex) {
                if (scheduleSummary.isTomorrow) "Besok · ${schoolDayFullName(scheduleSummary.displayedDayOfWeek)}"
                else "Jadwal hari ini"
            } else {
                scheduleSummary.heroStatusLabel
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (ext.isDark) {
                                listOf(Color(0xFF9C4D35), Color(0xFFB55D41), Color(0xFF7D3B28))
                            } else {
                                listOf(Color(0xFFB55032), Color(0xFFC96846), Color(0xFFD9805B))
                            },
                        ),
                    )
                    .clickable { onOpenSchedule(scheduleSummary.displayedDayOfWeek) }
                    .padding(20.dp)
                    .testTag("today_hero_card"),
            ) {
                // Watermark graduation icon + check badge
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 8.dp, y = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.size(104.dp),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-10).dp, y = (-6).dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEBC36B))
                            .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF2B2118),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f),
                ) {
                    Text(
                        text = heroEyebrow,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = heroTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = heroTime,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    if (scheduleSummary.lessons.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            scheduleSummary.lessons.take(6).forEachIndexed { idx, _ ->
                                val selected = idx == heroIndex
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(if (selected) 20.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) Color.White else Color.White.copy(alpha = 0.42f),
                                        )
                                        .clickable { heroDotOverride = idx },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Info Strip (Next Exam or Tomorrow's Uniform/Piket/Kas)
        item(key = "info_strip") {
            val tomorrowMeta = state.dayMetaMap[scheduleSummary.nextSchoolDayOfWeek]
            val tomorrowName = schoolDayFullName(scheduleSummary.nextSchoolDayOfWeek)
            val infoTitle: String
            val infoSubtitle: String
            if (nextExam != null) {
                val diff = DateUtils.daysBetween(state.todayKey, nextExam.dateKey)
                val whenLabel = when (diff) {
                    0 -> "Ujian hari ini"
                    1 -> "Ujian besok"
                    else -> "Ujian $diff hari lagi"
                }
                val subjName = nextExam.subjectId?.let { subjectsById[it]?.name }
                infoTitle = whenLabel
                infoSubtitle = listOfNotNull(
                    nextExam.title.ifBlank { subjName },
                    DateUtils.dayMonthShortLabel(nextExam.dateKey),
                ).joinToString(" · ")
            } else if (tomorrowMeta != null && (tomorrowMeta.uniform.isNotBlank() || tomorrowMeta.piket.isNotBlank() || tomorrowMeta.kasAmount > 0)) {
                infoTitle = "Info $tomorrowName"
                infoSubtitle = buildList {
                    if (tomorrowMeta.uniform.isNotBlank()) add("Seragam ${tomorrowMeta.uniform}")
                    if (tomorrowMeta.piket.isNotBlank()) add("Piket: ${tomorrowMeta.piket}")
                    if (tomorrowMeta.kasAmount > 0) add("Kas ${formatRupiah(tomorrowMeta.kasAmount)}")
                }.joinToString(" · ")
            } else {
                infoTitle = "Belum ada ujian terdekat"
                infoSubtitle = "Ketuk untuk atur jadwal & ujian di tab Jadwal"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ext.sageContainer)
                    .border(1.dp, ext.sage.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .clickable { onOpenSchedule(scheduleSummary.nextSchoolDayOfWeek) }
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .testTag("today_info_strip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ext.sage.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventNote,
                        contentDescription = null,
                        tint = ext.sage,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = infoTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = infoSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 4. Jadwal hari ini / otomatis berganti ke Jadwal besok saat selesai
        item(key = "schedule_section") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (scheduleSummary.isTomorrow) "Jadwal besok" else "Jadwal hari ini",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (scheduleSummary.isTomorrow) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = schoolDayFullName(scheduleSummary.displayedDayOfWeek),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenSchedule(scheduleSummary.displayedDayOfWeek) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("today_see_schedule_link"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Lihat jadwal",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (scheduleSummary.lessons.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                            .clickable { onOpenSchedule(scheduleSummary.displayedDayOfWeek) }
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "Belum ada pelajaran terjadwal. Ketuk untuk menambah di tab Jadwal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        scheduleSummary.lessons.forEachIndexed { idx, slot ->
                            val isNow = !scheduleSummary.isTomorrow && nowMinutes in slot.startMinutes until slot.endMinutes
                            val subj = slot.subjectId?.let { subjectsById[it] }
                            TodayScheduleLessonCard(
                                slot = slot,
                                subject = subj,
                                isNow = isNow,
                                isTomorrowBadge = scheduleSummary.isTomorrow && idx == 0,
                                onClick = { onOpenSchedule(scheduleSummary.displayedDayOfWeek) },
                            )
                        }
                    }
                }
            }
        }

        // 5. Sticky-Note Card: PR / Tugas belum selesai dengan deadline <= H-2
        item(key = "homework_h2_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ext.brassContainer)
                        .border(1.dp, ext.brass.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clickable { onOpenTasks() }
                        .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 16.dp)
                        .testTag("today_h2_tasks_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "PR / Tugas mendekati deadline",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ext.brass.copy(alpha = 0.22f))
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "H-2",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ext.brass,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.dueWithin2DaysTasks.isEmpty()) {
                        Text(
                            text = "Tidak ada PR atau tugas belum selesai dengan deadline H-2. Mantap, lanjutkan belajarmu!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.dueWithin2DaysTasks.forEachIndexed { idx, taskItem ->
                            val dlMillis = taskItem.task.deadlineEpochMillis
                            val dlKey = dlMillis?.let { DateUtils.epochToDateKey(it) } ?: state.todayKey
                            val diff = DateUtils.daysBetween(state.todayKey, dlKey)
                            val badgeText = when {
                                diff < 0 -> "Terlewat"
                                diff == 0 -> "Hari ini"
                                diff == 1 -> "Besok"
                                else -> "H-$diff"
                            }
                            val badgeColor = when {
                                diff < 0 -> ext.danger
                                diff == 0 -> MaterialTheme.colorScheme.primary
                                else -> ext.brass
                            }
                            val subj = taskItem.task.subjectId?.let { subjectsById[it] }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenTaskDetail(taskItem.task.id) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(subj?.let { Color(it.colorHex) } ?: badgeColor),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = taskItem.task.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val metaText = buildString {
                                        if (subj != null) append(subj.name)
                                        if (taskItem.task.hasDeadlineTime && dlMillis != null) {
                                            if (isNotEmpty()) append(" · ")
                                            append(DateUtils.timeOnlyLabel(dlMillis))
                                        }
                                    }
                                    if (metaText.isNotEmpty()) {
                                        Text(
                                            text = metaText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = badgeColor,
                                    )
                                }
                            }
                            if (idx < state.dueWithin2DaysTasks.lastIndex) {
                                HairlineRule(color = ext.brass.copy(alpha = 0.22f))
                            }
                        }
                    }
                }
                // Little decorative tilted tape at top center of the sticky-note card
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-8).dp)
                        .graphicsLayer { rotationZ = -2.5f }
                        .width(68.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                )
            }
        }

        // 6. Two-Column Stat Cards (Tugas belum selesai & Buku dibawa besok)
        item(key = "stat_cards") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TodayStatCard(
                    count = state.activeTasksCount,
                    label = "Tugas belum\nselesai",
                    backgroundColor = if (ext.isDark) Color(0xFFD97253) else Color(0xFFD46A4B),
                    watermarkIcon = Icons.Outlined.Assignment,
                    onClick = onOpenTasks,
                    testTag = "today_active_tasks_stat",
                    modifier = Modifier.weight(1f),
                )
                TodayStatCard(
                    count = scheduleSummary.tomorrowBooksCount,
                    label = "Buku dibawa\nbesok",
                    backgroundColor = if (ext.isDark) Color(0xFF5D9E8E) else Color(0xFF4D8A7B),
                    watermarkIcon = Icons.Outlined.MenuBook,
                    onClick = { onOpenSchedule(scheduleSummary.nextSchoolDayOfWeek) },
                    testTag = "today_tomorrow_books_stat",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 7. Quick Calculator Card (replaces Fokus belajar timer)
        item(key = "calculator_card") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, ext.hairline, RoundedCornerShape(20.dp))
                    .clickable { showCalculator = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("today_calculator_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kalkulator",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Hitung cepat, akar, pangkat & persen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Buka kalkulator",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }

    if (showCalculator) {
        CalculatorSheet(onDismiss = { showCalculator = false })
    }
}

@Composable
private fun TodayScheduleLessonCard(
    slot: ScheduleSlotEntity,
    subject: SubjectEntity?,
    isNow: Boolean,
    isTomorrowBadge: Boolean,
    onClick: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val accent = subject?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val title = if (slot.isBreak) {
        slot.customTitle.ifBlank { "Istirahat" }
    } else {
        subject?.name ?: slot.customTitle.ifBlank { "Pelajaran" }
    }

    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .border(
                width = if (isNow) 1.5.dp else 1.dp,
                color = if (isNow) MaterialTheme.colorScheme.primary else ext.hairline,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable { onClick() }
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = formatMinutesDot(slot.startMinutes),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
            if (isNow) {
                Text(
                    text = "Sekarang",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (isTomorrowBadge) {
                Text(
                    text = "Besok",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "sampai ${formatMinutesDot(slot.endMinutes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodayStatCard(
    count: Int,
    label: String,
    backgroundColor: Color,
    watermarkIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(backgroundColor)
            .clickable { onClick() }
            .padding(16.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = watermarkIcon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.22f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 10.dp)
                .size(66.dp),
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(22.dp),
        )
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.94f),
                lineHeight = 16.sp,
            )
        }
    }
}
