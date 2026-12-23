package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val idLocale = Locale.forLanguageTag("id-ID")

    private fun dateKeyFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun dayNameFormat() = SimpleDateFormat("EEEE", idLocale)
    private fun dayShortFormat() = SimpleDateFormat("EEE", idLocale)
    private fun dayMonthShortFormat() = SimpleDateFormat("d MMM", idLocale)
    private fun monthYearFormat() = SimpleDateFormat("MMMM yyyy", idLocale)
    private fun dayNumberFormat() = SimpleDateFormat("d", idLocale)
    private fun monthShortFormat() = SimpleDateFormat("MMM", idLocale)
    private fun timeFormat() = SimpleDateFormat("HH:mm", Locale.US)
    private fun fullDateFormat() = SimpleDateFormat("d MMMM yyyy", idLocale)

    fun todayKey(): String = dateKeyFormat().format(Date())

    fun epochToDateKey(epochMillis: Long): String = dateKeyFormat().format(Date(epochMillis))

    fun dateKeyToCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parsed = runCatching { dateKeyFormat().parse(dateKey) }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
        }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun startOfTodayMillis(): Long = dateKeyToCalendar(todayKey()).timeInMillis

    fun addDaysToKey(dateKey: String, days: Int): String {
        val cal = dateKeyToCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return dateKeyFormat().format(cal.time)
    }

    fun endOfDayOffsetMillis(daysFromToday: Int, hour: Int = 23, minute: Int = 59): Long {
        val cal = dateKeyToCalendar(todayKey())
        cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun recentDaysKeys(days: Int, endKey: String = todayKey()): List<String> {
        return (days - 1 downTo 0).map { offset -> addDaysToKey(endKey, -offset) }
    }

    fun dayNameUppercase(dateKey: String): String {
        val cal = dateKeyToCalendar(dateKey)
        val label = dayNameFormat().format(cal.time).uppercase(idLocale)
        return when (dateKey) {
            todayKey() -> "HARI INI · $label"
            addDaysToKey(todayKey(), -1) -> "KEMARIN · $label"
            else -> label
        }
    }

    fun dayShortLabel(dateKey: String): String {
        val cal = dateKeyToCalendar(dateKey)
        return dayShortFormat().format(cal.time).replace(".", "").take(3).uppercase(idLocale)
    }

    fun dayNumberLabel(dateKey: String): String =
        dayNumberFormat().format(dateKeyToCalendar(dateKey).time)

    fun dayMonthShortLabel(dateKey: String): String =
        dayMonthShortFormat().format(dateKeyToCalendar(dateKey).time)

    fun monthShortLabel(dateKey: String): String =
        monthShortFormat().format(dateKeyToCalendar(dateKey).time).replace(".", "").uppercase(idLocale)

    fun monthYearHeader(dateKey: String): String =
        monthYearFormat().format(dateKeyToCalendar(dateKey).time)

    fun monthOnlyName(dateKey: String): String =
        SimpleDateFormat("MMMM", idLocale).format(dateKeyToCalendar(dateKey).time)
            .replaceFirstChar { it.uppercase(idLocale) }

    fun dayNameAndDateShort(dateKey: String): String =
        SimpleDateFormat("EEEE, d MMM", idLocale).format(dateKeyToCalendar(dateKey).time)
            .replaceFirstChar { it.uppercase(idLocale) }

    fun fullDateLabel(dateKey: String): String =
        fullDateFormat().format(dateKeyToCalendar(dateKey).time)

    fun fullDateTimeLabel(epochMillis: Long, hasTime: Boolean): String {
        val d = Date(epochMillis)
        val datePart = dayMonthShortFormat().format(d)
        return if (hasTime) "$datePart · ${timeFormat().format(d)}" else datePart
    }

    fun timeOnlyLabel(epochMillis: Long): String = timeFormat().format(Date(epochMillis))

    enum class DeadlineUrgency {
        OVERDUE,
        TODAY,
        UPCOMING,
        NONE,
    }

    data class DeadlineInfo(
        val label: String,
        val urgency: DeadlineUrgency,
    )

    fun describeDeadline(
        deadlineMillis: Long?,
        hasTime: Boolean,
        isCompleted: Boolean,
    ): DeadlineInfo {
        if (deadlineMillis == null) return DeadlineInfo("Tanpa tenggat", DeadlineUrgency.NONE)

        val now = System.currentTimeMillis()
        val deadlineKey = epochToDateKey(deadlineMillis)
        val today = todayKey()
        val tomorrow = addDaysToKey(today, 1)
        val timeSuffix = if (hasTime) " · ${timeOnlyLabel(deadlineMillis)}" else ""

        if (isCompleted) {
            return DeadlineInfo(
                label = "${dayMonthShortLabel(deadlineKey)}$timeSuffix",
                urgency = DeadlineUrgency.NONE,
            )
        }

        val dayDiff = daysBetween(today, deadlineKey)
        val isTimeOverdue = hasTime && deadlineMillis < now
        return when {
            dayDiff < 0 || isTimeOverdue -> {
                val overdueLabel = when {
                    dayDiff == -1 -> "Terlewat kemarin$timeSuffix"
                    dayDiff < -1 -> "Terlewat ${-dayDiff} hr$timeSuffix"
                    else -> "Terlewat$timeSuffix"
                }
                DeadlineInfo(overdueLabel, DeadlineUrgency.OVERDUE)
            }
            deadlineKey == today -> DeadlineInfo("Hari ini$timeSuffix", DeadlineUrgency.TODAY)
            deadlineKey == tomorrow -> DeadlineInfo("Besok$timeSuffix", DeadlineUrgency.UPCOMING)
            dayDiff in 2..7 -> DeadlineInfo("$dayDiff hr lagi$timeSuffix", DeadlineUrgency.UPCOMING)
            else -> DeadlineInfo("${dayMonthShortLabel(deadlineKey)}$timeSuffix", DeadlineUrgency.UPCOMING)
        }
    }

    fun daysBetween(startKey: String, endKey: String): Int {
        val s = dateKeyToCalendar(startKey).timeInMillis
        val e = dateKeyToCalendar(endKey).timeInMillis
        val diff = e - s
        return kotlin.math.round(diff / 86_400_000.0).toInt()
    }

    /** Combine a UTC date picker selection (millis at 00:00 UTC) with local hour/minute. */
    fun mergeUtcDateWithLocalTime(utcDateMillis: Long, hour: Int, minute: Int): Long {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcDateMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun localMillisToUtcDatePickerMillis(localMillis: Long): Long {
        val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
            )
        }
        return utcCal.timeInMillis
    }

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
    }
}
