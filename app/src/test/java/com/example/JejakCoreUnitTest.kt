package com.example

import com.example.ai.AssistantActionType
import com.example.ai.TaskAssistantEngine
import com.example.data.local.DailyCheckinEntity
import com.example.data.local.MoodType
import com.example.data.local.TaskEntity
import com.example.data.local.TaskMemberEntity
import com.example.data.local.TaskWithMembers
import com.example.util.DateUtils
import com.example.util.HolidayKind
import com.example.util.IndonesianHolidays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JejakCoreUnitTest {

    @Test
    fun `countWords handles blanks and extra whitespace`() {
        assertEquals(0, DateUtils.countWords(""))
        assertEquals(0, DateUtils.countWords("   \n\t  "))
        assertEquals(3, DateUtils.countWords("Satu   dua\ntiga"))
    }

    @Test
    fun `daysBetween and addDaysToKey round trip accurately`() {
        val start = "2026-12-20"
        val end = DateUtils.addDaysToKey(start, 5)
        assertEquals("2026-12-25", end)
        assertEquals(5, DateUtils.daysBetween(start, end))
        assertEquals(-5, DateUtils.daysBetween(end, start))
    }

    @Test
    fun `recentDaysKeys returns exact count ending at endKey`() {
        val keys = DateUtils.recentDaysKeys(7, "2026-12-22")
        assertEquals(7, keys.size)
        assertEquals("2026-12-16", keys.first())
        assertEquals("2026-12-22", keys.last())
    }

    @Test
    fun `describeDeadline handles null and completed tasks`() {
        val noDeadline = DateUtils.describeDeadline(null, hasTime = false, isCompleted = false)
        assertEquals(DateUtils.DeadlineUrgency.NONE, noDeadline.urgency)

        val completed = DateUtils.describeDeadline(
            deadlineMillis = DateUtils.endOfDayOffsetMillis(-2),
            hasTime = true,
            isCompleted = true,
        )
        assertEquals(DateUtils.DeadlineUrgency.NONE, completed.urgency)
    }

    @Test
    fun `parseDeadlineIso supports date only, date time, and blank`() {
        val (blankMillis, blankHasTime) = TaskAssistantEngine.parseDeadlineIso("   ")
        assertNull(blankMillis)
        assertFalse(blankHasTime)

        val (dateMillis, dateHasTime) = TaskAssistantEngine.parseDeadlineIso("2026-12-25")
        assertNotNull(dateMillis)
        assertFalse(dateHasTime)
        assertEquals("2026-12-25", DateUtils.epochToDateKey(dateMillis!!))

        val (dtMillis, dtHasTime) = TaskAssistantEngine.parseDeadlineIso("2026-12-25T20:30")
        assertNotNull(dtMillis)
        assertTrue(dtHasTime)
        assertEquals("2026-12-25", DateUtils.epochToDateKey(dtMillis!!))
        assertEquals("20:30", DateUtils.timeOnlyLabel(dtMillis))

        val (spaceMillis, spaceHasTime) = TaskAssistantEngine.parseDeadlineIso("2026-12-25 8.05")
        assertNotNull(spaceMillis)
        assertTrue(spaceHasTime)
        assertEquals("2026-12-25", DateUtils.epochToDateKey(spaceMillis!!))
        assertEquals("08:05", DateUtils.timeOnlyLabel(spaceMillis))

        val (dmyMillis, dmyHasTime) = TaskAssistantEngine.parseDeadlineIso("25/12/2026")
        assertNotNull(dmyMillis)
        assertFalse(dmyHasTime)
        assertEquals("2026-12-25", DateUtils.epochToDateKey(dmyMillis!!))

        val (nullTextMillis, nullTextHasTime) = TaskAssistantEngine.parseDeadlineIso("null")
        assertNull(nullTextMillis)
        assertFalse(nullTextHasTime)
    }

    @Test
    fun `inferDeadlineFromIndonesianText resolves relative days and Indonesian times`() {
        // Tuesday, 2026-12-22 10:00 local time
        val anchorMillis = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 22, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val (tomorrowMillis, tomorrowHasTime) = TaskAssistantEngine.inferDeadlineFromIndonesianText(
            "Tambahkan PR Matematika besok jam 7 malam",
            nowMillis = anchorMillis,
        )
        assertNotNull(tomorrowMillis)
        assertTrue(tomorrowHasTime)
        assertEquals("2026-12-23", DateUtils.epochToDateKey(tomorrowMillis!!))
        assertEquals("19:00", DateUtils.timeOnlyLabel(tomorrowMillis))

        val (fridayMillis, fridayHasTime) = TaskAssistantEngine.inferDeadlineFromIndonesianText(
            "Tolong catat PR Fisika halaman 12 dikumpul hari Jumat",
            nowMillis = anchorMillis,
        )
        assertNotNull(fridayMillis)
        assertFalse(fridayHasTime)
        assertEquals("2026-12-25", DateUtils.epochToDateKey(fridayMillis!!))

        val (monthMillis, monthHasTime) = TaskAssistantEngine.inferDeadlineFromIndonesianText(
            "Tugas Biologi tanggal 28 Desember pukul 08.30",
            nowMillis = anchorMillis,
        )
        assertNotNull(monthMillis)
        assertTrue(monthHasTime)
        assertEquals("2026-12-28", DateUtils.epochToDateKey(monthMillis!!))
        assertEquals("08:30", DateUtils.timeOnlyLabel(monthMillis))
    }

    @Test
    fun `AssistantActionType parses case insensitively and falls back to NONE`() {
        assertEquals(AssistantActionType.CREATE, AssistantActionType.fromRaw("create"))
        assertEquals(AssistantActionType.UPDATE, AssistantActionType.fromRaw(" Update "))
        assertEquals(AssistantActionType.NONE, AssistantActionType.fromRaw("UNKNOWN"))
    }

    @Test
    fun `DailyCheckinEntity parses completed IDs and mood safely`() {
        val checkin = DailyCheckinEntity(
            dateKey = "2026-12-22",
            completedHabitIdsCsv = "3, 1, abc, , 2, 1",
            moodKey = "tenang",
        )
        assertEquals(setOf(1L, 2L, 3L), checkin.completedIds())
        assertEquals(MoodType.TENANG, checkin.moodEnum())

        val emptyCheckin = DailyCheckinEntity(dateKey = "2026-12-22", completedHabitIdsCsv = "", moodKey = "invalid")
        assertTrue(emptyCheckin.completedIds().isEmpty())
        assertNull(emptyCheckin.moodEnum())
    }

    @Test
    fun `TaskWithMembers orders member names by sortOrder`() {
        val task = TaskWithMembers(
            task = TaskEntity(id = 1L, title = "Laporan AI", isGroup = true),
            members = listOf(
                TaskMemberEntity(id = 2L, taskId = 1L, name = "Sinta", sortOrder = 1),
                TaskMemberEntity(id = 1L, taskId = 1L, name = "Raka", sortOrder = 0),
                TaskMemberEntity(id = 3L, taskId = 1L, name = "Budi", sortOrder = 2),
            ),
        )
        assertEquals(listOf("Raka", "Sinta", "Budi"), task.orderedMemberNames())
    }

    @Test
    fun `IndonesianHolidays provides December 2026 national holidays and joint leave`() {
        val cuti = IndonesianHolidays.forDate("2026-12-24")
        val natal = IndonesianHolidays.forDate("2026-12-25")
        val december = IndonesianHolidays.forMonth("2026-12")

        assertNotNull(cuti)
        assertEquals(HolidayKind.CUTI_BERSAMA, cuti?.kind)
        assertNotNull(natal)
        assertEquals(HolidayKind.NASIONAL, natal?.kind)
        assertEquals(2, december.size)
    }
}
