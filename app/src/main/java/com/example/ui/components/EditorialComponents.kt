package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MoodType
import com.example.ui.HeatmapDay
import com.example.ui.WeekDaySummary
import com.example.ui.theme.JejakThemeTokens

@Composable
fun EditorialBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val bg = MaterialTheme.colorScheme.background
    val glow = JejakThemeTokens.colors.atmosphereGlow
    val isDark = JejakThemeTokens.colors.isDark
    val glowAlpha = if (isDark) 0.72f else 0.55f

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val center = Offset(size.width * 0.88f, size.height * 0.04f)
                val radius = size.width * 0.95f
                val brush = Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = glowAlpha), Color.Transparent),
                    center = center,
                    radius = radius.coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(color = bg)
                    drawCircle(brush = brush, center = center, radius = radius)
                }
            },
    ) {
        content()
    }
}

@Composable
fun HairlineRule(
    modifier: Modifier = Modifier,
    color: Color = JejakThemeTokens.colors.hairline,
) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = color,
    )
}

@Composable
fun MonoEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun EditorialStampCheckbox(
    checked: Boolean,
    contentDescription: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = JejakThemeTokens.colors.sage,
    onActiveColor: Color = MaterialTheme.colorScheme.onSecondary,
    testTag: String = "stamp_checkbox",
) {
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "stampScale",
    )
    val fill by animateColorAsState(
        targetValue = if (checked) activeColor else Color.Transparent,
        label = "stampFill",
    )
    val stroke by animateColorAsState(
        targetValue = if (checked) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        label = "stampStroke",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .scale(scale)
                .size(26.dp)
                .clip(CircleShape)
                .background(fill)
                .border(width = 1.5.dp, color = stroke, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = onActiveColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun moodDotColor(mood: MoodType): Color {
    val ext = JejakThemeTokens.colors
    return when (mood) {
        MoodType.TENANG -> ext.sage
        MoodType.FOKUS -> MaterialTheme.colorScheme.primary
        MoodType.SYUKUR -> ext.brass
        MoodType.LELAH -> MaterialTheme.colorScheme.onSurfaceVariant
        MoodType.GELISAH -> ext.danger
    }
}

@Composable
fun EditorialWeekStrip(
    days: List<WeekDaySummary>,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        days.forEach { day ->
            val selected = day.isSelected
            val containerColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    Color.Transparent
                },
                label = "dayContainer",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    selected -> MaterialTheme.colorScheme.primary
                    day.isToday -> JejakThemeTokens.colors.hairline
                    else -> Color.Transparent
                },
                label = "dayBorder",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerColor)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .clickable { onSelectDate(day.dateKey) }
                    .padding(vertical = 8.dp)
                    .testTag("week_day_${day.dateKey}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = day.dayShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = day.dayNumber,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = if (selected || day.isToday) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                val dotColor = when {
                    day.totalCount > 0 && day.completedCount >= day.totalCount -> JejakThemeTokens.colors.sage
                    day.completedCount > 0 -> MaterialTheme.colorScheme.primary
                    else -> JejakThemeTokens.colors.hairline.copy(alpha = 0.7f)
                }
                Box(
                    modifier = Modifier
                        .size(if (day.completedCount > 0) 5.dp else 4.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
    }
}

@Composable
fun EditorialEmptyState(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    showArtwork: Boolean = true,
    actionTestTag: String = "empty_action_button",
) {
    val isDark = JejakThemeTokens.colors.isDark
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showArtwork) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, JejakThemeTokens.colors.hairline, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_editorial_empty_1797950968732),
                    contentDescription = stringResource(id = R.string.editorial_artwork_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = if (isDark) {
                        null
                    } else {
                        // Gentle warm sepia tint so dark artwork still blends harmoniously in light mode
                        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.85f) })
                    },
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .height(48.dp)
                .testTag(actionTestTag),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun MoodSelectorStrip(
    selectedMood: MoodType?,
    onSelectMood: (MoodType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MoodType.entries.forEach { mood ->
            val selected = selectedMood == mood
            val dotColor = moodDotColor(mood)
            val bg by animateColorAsState(
                targetValue = if (selected) dotColor.copy(alpha = 0.16f) else Color.Transparent,
                label = "moodBg",
            )
            val border by animateColorAsState(
                targetValue = if (selected) dotColor else JejakThemeTokens.colors.hairline,
                label = "moodBorder",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(10.dp))
                    .clickable { onSelectMood(mood) }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("mood_chip_${mood.key}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (selected) dotColor else dotColor.copy(alpha = 0.55f)),
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = mood.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun HeatmapCanvas12Weeks(
    weeks: List<List<HeatmapDay>>,
    selectedDateKey: String?,
    onDayTap: (HeatmapDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val accentColor = MaterialTheme.colorScheme.primary
    val selectedOutline = MaterialTheme.colorScheme.onBackground
    val gapDp: Dp = 5.dp

    if (weeks.isEmpty()) return

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(152.dp)
            .pointerInput(weeks) {
                detectTapGestures { offset ->
                    val cols = weeks.size
                    if (cols == 0) return@detectTapGestures
                    val rows = 7
                    val gapPx = gapDp.toPx()
                    val cellW = (size.width - gapPx * (cols - 1)) / cols
                    val cellH = (size.height - gapPx * (rows - 1)) / rows
                    val side = minOf(cellW, cellH)
                    val totalGridWidth = side * cols + gapPx * (cols - 1)
                    val totalGridHeight = side * rows + gapPx * (rows - 1)
                    val startX = (size.width - totalGridWidth) / 2f
                    val relX = offset.x - startX
                    val relY = offset.y
                    if (relX < 0f || relX > totalGridWidth || relY < 0f || relY > totalGridHeight) {
                        return@detectTapGestures
                    }
                    val step = side + gapPx
                    val col = (relX / step).toInt().coerceIn(0, cols - 1)
                    val row = (relY / step).toInt().coerceIn(0, rows - 1)
                    weeks.getOrNull(col)?.getOrNull(row)?.takeIf { !it.isFuture }?.let(onDayTap)
                }
            }
            .semantics { contentDescription = "Peta panas konsistensi kebiasaan dua belas minggu" },
    ) {
        val cols = weeks.size
        val rows = 7
        val gapPx = gapDp.toPx()
        val cellW = (size.width - gapPx * (cols - 1)) / cols
        val cellH = (size.height - gapPx * (rows - 1)) / rows
        val side = minOf(cellW, cellH)
        val cellSize = Size(side, side)
        val cellRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        val selectedRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        val selectedOffset = 1.5.dp.toPx()
        val selectedSize = Size(side + 3.dp.toPx(), side + 3.dp.toPx())
        val selectedStroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
        val totalGridWidth = side * cols + gapPx * (cols - 1)
        val startX = (size.width - totalGridWidth) / 2f

        for (col in 0 until cols) {
            val week = weeks[col]
            for (row in 0 until week.size) {
                val day = week[row]
                if (day.isFuture) continue
                val x = startX + col * (side + gapPx)
                val y = row * (side + gapPx)
                val cellColor = when {
                    day.ratio <= 0f -> emptyColor
                    day.ratio < 0.34f -> accentColor.copy(alpha = 0.28f)
                    day.ratio < 0.67f -> accentColor.copy(alpha = 0.56f)
                    day.ratio < 1f -> accentColor.copy(alpha = 0.80f)
                    else -> accentColor
                }
                drawRoundRect(
                    color = cellColor,
                    topLeft = Offset(x, y),
                    size = cellSize,
                    cornerRadius = cellRadius,
                )
                if (day.dateKey == selectedDateKey) {
                    drawRoundRect(
                        color = selectedOutline,
                        topLeft = Offset(x - selectedOffset, y - selectedOffset),
                        size = selectedSize,
                        cornerRadius = selectedRadius,
                        style = selectedStroke,
                    )
                }
            }
        }
    }
}
