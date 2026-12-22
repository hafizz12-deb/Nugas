package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.HeatmapDay
import com.example.ui.InsightsUiState
import com.example.ui.components.HairlineRule
import com.example.ui.components.HeatmapCanvas12Weeks
import com.example.ui.components.MonoEyebrow
import com.example.ui.theme.JejakThemeTokens
import com.example.util.DateUtils

@Composable
fun InsightsScreen(
    state: InsightsUiState,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    var selectedHeatDay by remember { mutableStateOf<HeatmapDay?>(null) }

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
                MonoEyebrow(text = "Kilas balik 12 minggu", color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("insights_theme_toggle")) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.action_toggle_theme),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Text(
                text = "Ritme",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(20.dp))
            HairlineRule()
        }

        // Big Serif KPI Grid (Editorial 2x2 separated by hairlines)
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                EditorialKpiCell(
                    label = "KONSISTENSI 30 HR",
                    value = "${state.consistency30DaysPercent}%",
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(92.dp)
                        .padding(vertical = 12.dp)
                        .background(ext.hairline),
                )
                EditorialKpiCell(
                    label = "RANGKAIAN TERBAIK",
                    value = "${state.bestStreakDays} hr",
                    modifier = Modifier.weight(1f),
                    accent = ext.brass,
                )
            }
            HairlineRule()
            Row(modifier = Modifier.fillMaxWidth()) {
                EditorialKpiCell(
                    label = "TUGAS TUNTAS",
                    value = "${state.completedTasksTotal}/${state.completedTasksTotal + state.activeTasksTotal}",
                    modifier = Modifier.weight(1f),
                    accent = ext.sage,
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(92.dp)
                        .padding(vertical = 12.dp)
                        .background(ext.hairline),
                )
                EditorialKpiCell(
                    label = "ENTRI JURNAL",
                    value = state.totalJournalEntries.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
            HairlineRule()
        }

        // 12-week Heatmap
        item {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(text = "Peta panas kebiasaan")
                Text(
                    text = selectedHeatDay?.let { day ->
                        "${DateUtils.dayMonthShortLabel(day.dateKey)} · ${day.completedCount}/${day.totalActiveHabits}"
                    } ?: "Ketuk kotak",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedHeatDay != null) MaterialTheme.colorScheme.primary else ext.inkSubtle,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, ext.hairline, RoundedCornerShape(14.dp))
                    .padding(16.dp),
            ) {
                HeatmapCanvas12Weeks(
                    weeks = state.heatmapWeeks,
                    selectedDateKey = selectedHeatDay?.dateKey,
                    onDayTap = { selectedHeatDay = it },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "TENANG",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkSubtle,
                )
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                listOf(0f, 0.3f, 0.6f, 1f).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (alpha == 0f) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = alpha)
                                },
                            ),
                    )
                }
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    text = "PENUH",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkSubtle,
                )
            }
        }

        // Breakdown per Habit
        item {
            Spacer(modifier = Modifier.height(28.dp))
            MonoEyebrow(text = "Rincian kebiasaan (30 hari)")
            Spacer(modifier = Modifier.height(10.dp))
            HairlineRule()
        }

        if (state.habitBreakdown.isEmpty()) {
            item {
                Text(
                    text = "Tambahkan kebiasaan di tab Hari Ini untuk melihat statistik konsistensi Anda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            items(state.habitBreakdown, key = { it.habit.id }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.habit.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        )
                        Text(
                            text = "${(item.rate * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.rate)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${item.completedIn30Days} dari 30 hari · Rangkaian terbaik ${item.streak} hr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HairlineRule()
            }
        }
    }
}

@Composable
private fun EditorialKpiCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground,
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.displayMedium,
            color = accent,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
