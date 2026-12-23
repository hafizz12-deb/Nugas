package com.example.util

import com.example.ai.TaskAssistantEngine
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.SubjectEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportedScheduleSlot(
    val dayOfWeek: Int,
    val isBreak: Boolean,
    val subjectName: String?,
    val customTitle: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val booksNote: String,
)

data class ScheduleImportResult(
    val slots: List<ImportedScheduleSlot>,
    val daysPresent: Set<Int>,
)

object ScheduleJsonCodec {

    private val DAY_NAMES = mapOf(
        1 to "Senin",
        2 to "Selasa",
        3 to "Rabu",
        4 to "Kamis",
        5 to "Jumat",
        6 to "Sabtu",
    )

    private val DAY_NAME_TO_INT = mapOf(
        "senin" to 1,
        "selasa" to 2,
        "rabu" to 3,
        "kamis" to 4,
        "jumat" to 5,
        "jum'at" to 5,
        "sabtu" to 6,
    )

    fun exportToJson(
        slots: List<ScheduleSlotEntity>,
        subjects: List<SubjectEntity>,
    ): String {
        val subjectsById = subjects.associateBy { it.id }
        val root = JSONObject().apply {
            put("app", "Nugas")
            put("version", 1)
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
        }

        val daysArray = JSONArray()
        for (dow in 1..6) {
            val daySlots = slots.filter { it.dayOfWeek == dow }.sortedBy { it.startMinutes }
            val slotsArray = JSONArray()
            daySlots.forEach { slot ->
                val subjectName = if (!slot.isBreak) {
                    slot.subjectId?.let { subjectsById[it]?.name }.orEmpty()
                } else ""
                val booksArray = JSONArray().apply {
                    slot.booksList().forEach { put(it) }
                }
                slotsArray.put(
                    JSONObject().apply {
                        put("isBreak", slot.isBreak)
                        put("subjectName", subjectName)
                        put("customTitle", slot.customTitle)
                        put("startTime", TaskAssistantEngine.formatMinutesColon(slot.startMinutes))
                        put("endTime", TaskAssistantEngine.formatMinutesColon(slot.endMinutes))
                        put("books", booksArray)
                    },
                )
            }
            daysArray.put(
                JSONObject().apply {
                    put("dayOfWeek", dow)
                    put("dayName", DAY_NAMES[dow] ?: "Hari $dow")
                    put("slots", slotsArray)
                },
            )
        }
        root.put("days", daysArray)
        return root.toString(2)
    }

    fun parseFromJson(rawJson: String): ScheduleImportResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("File JSON kosong.")
        }

        val collected = mutableListOf<ImportedScheduleSlot>()
        when {
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                parseSlotArray(arr, fallbackDayOfWeek = null, out = collected)
            }
            trimmed.startsWith("{") -> {
                val root = JSONObject(trimmed)
                val daysArr = root.optJSONArray("days")
                val slotsArr = root.optJSONArray("slots")
                when {
                    daysArr != null -> {
                        for (i in 0 until daysArr.length()) {
                            val dayObj = daysArr.optJSONObject(i) ?: continue
                            val dow = resolveDayOfWeek(
                                rawInt = if (dayObj.has("dayOfWeek") && !dayObj.isNull("dayOfWeek")) {
                                    dayObj.optInt("dayOfWeek", 0)
                                } else null,
                                rawName = dayObj.optString("dayName", dayObj.optString("day", "")),
                            ) ?: continue
                            val daySlots = dayObj.optJSONArray("slots") ?: continue
                            parseSlotArray(daySlots, fallbackDayOfWeek = dow, out = collected)
                        }
                    }
                    slotsArr != null -> {
                        parseSlotArray(slotsArr, fallbackDayOfWeek = null, out = collected)
                    }
                    else -> {
                        // Also support { "Senin": [...], "Selasa": [...] }
                        val keys = root.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val dow = resolveDayOfWeek(rawInt = key.toIntOrNull(), rawName = key) ?: continue
                            val daySlots = root.optJSONArray(key) ?: continue
                            parseSlotArray(daySlots, fallbackDayOfWeek = dow, out = collected)
                        }
                    }
                }
            }
            else -> throw IllegalArgumentException("Format file bukan JSON yang valid.")
        }

        if (collected.isEmpty()) {
            throw IllegalArgumentException("Tidak ditemukan jadwal pelajaran yang valid di dalam file JSON.")
        }

        val sorted = collected.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes }))
        return ScheduleImportResult(
            slots = sorted,
            daysPresent = sorted.map { it.dayOfWeek }.toSet(),
        )
    }

    private fun parseSlotArray(
        arr: JSONArray,
        fallbackDayOfWeek: Int?,
        out: MutableList<ImportedScheduleSlot>,
    ) {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dow = fallbackDayOfWeek ?: resolveDayOfWeek(
                rawInt = if (obj.has("dayOfWeek") && !obj.isNull("dayOfWeek")) obj.optInt("dayOfWeek", 0) else null,
                rawName = obj.optString("dayName", obj.optString("day", "")),
            ) ?: continue

            val isBreak = obj.optBoolean("isBreak", false)
            val subjectName = obj.optString("subjectName", "").trim()
                .ifEmpty { obj.optString("subject", "").trim() }
                .ifEmpty { obj.optString("mapel", "").trim() }
                .takeIf { it.isNotEmpty() && !isBreak }
            val customTitle = obj.optString("customTitle", "").trim()
                .ifEmpty { obj.optString("title", "").trim() }
                .let { raw -> if (isBreak && raw.isEmpty()) "Istirahat" else raw }

            if (!isBreak && subjectName == null && customTitle.isEmpty()) continue

            val startMin = TaskAssistantEngine.parseTimeToMinutes(
                obj.optString("startTime", obj.optString("start", "")),
            ) ?: (if (obj.has("startMinutes")) obj.optInt("startMinutes", 7 * 60) else 7 * 60)
                .coerceIn(0, 23 * 60 + 59)

            val parsedEnd = TaskAssistantEngine.parseTimeToMinutes(
                obj.optString("endTime", obj.optString("end", "")),
            ) ?: (if (obj.has("endMinutes")) obj.optInt("endMinutes", -1).takeIf { it > 0 } else null)

            val endMin = parsedEnd?.takeIf { it > startMin }?.coerceAtMost(24 * 60)
                ?: (startMin + if (isBreak) 15 else 45).coerceAtMost(24 * 60)

            val booksNote = buildString {
                val booksArr = obj.optJSONArray("books")
                if (booksArr != null) {
                    val lines = buildList {
                        for (b in 0 until booksArr.length()) {
                            val item = booksArr.optString(b).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                    append(lines.joinToString("\n"))
                } else {
                    append(obj.optString("booksNote", "").trim())
                }
            }

            out.add(
                ImportedScheduleSlot(
                    dayOfWeek = dow,
                    isBreak = isBreak,
                    subjectName = subjectName,
                    customTitle = customTitle,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    booksNote = booksNote,
                ),
            )
        }
    }

    private fun resolveDayOfWeek(rawInt: Int?, rawName: String?): Int? {
        if (rawInt != null && rawInt in 1..6) return rawInt
        val cleaned = rawName?.trim()?.lowercase(Locale.US).orEmpty()
        if (cleaned.isEmpty()) return null
        return DAY_NAME_TO_INT[cleaned]
    }
}
