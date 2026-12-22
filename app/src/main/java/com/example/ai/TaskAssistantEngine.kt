package com.example.ai

import android.util.Log
import com.example.data.local.TaskWithMembers
import com.example.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "TaskAssistantEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AssistantActionType {
    CREATE,
    UPDATE,
    COMPLETE,
    UNCOMPLETE,
    DELETE,
    NONE;

    companion object {
        fun fromRaw(raw: String): AssistantActionType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: NONE
    }
}

data class AssistantTaskAction(
    val type: AssistantActionType,
    val targetTaskId: Long = 0L,
    val title: String = "",
    val note: String = "",
    val deadlineIso: String? = null,
    val isGroup: Boolean? = null,
    val members: List<String> = emptyList(),
)

data class AssistantResult(
    val reply: String,
    val actions: List<AssistantTaskAction>,
)

class TaskAssistantEngine {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Balasan singkat, hangat, dan jelas dalam Bahasa Indonesia.",
            ),
            "actions" to Schema.array(
                description = "Daftar tindakan terhadap tugas lokal pengguna. Kosongkan jika pengguna hanya bertanya.",
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf("CREATE", "UPDATE", "COMPLETE", "UNCOMPLETE", "DELETE", "NONE"),
                            description = "Jenis tindakan tugas",
                        ),
                        "targetTaskId" to Schema.integer(
                            description = "ID tugas yang sudah ada untuk UPDATE/COMPLETE/UNCOMPLETE/DELETE, isi 0 untuk CREATE",
                        ),
                        "title" to Schema.string(
                            description = "Judul tugas yang bersih dan ringkas",
                        ),
                        "note" to Schema.string(
                            description = "Catatan opsional tugas",
                        ),
                        "deadlineIso" to Schema.string(
                            description = "Tenggat waktu dalam format YYYY-MM-DD atau YYYY-MM-DDTHH:mm. Kosongkan string jika tanpa tenggat.",
                            nullable = true,
                        ),
                        "isGroup" to Schema.boolean(
                            description = "true jika tugas kelompok, false jika individu",
                        ),
                        "members" to Schema.array(
                            items = Schema.string(),
                            description = "Daftar nama anggota jika tugas kelompok",
                        ),
                    ),
                    optionalProperties = listOf("targetTaskId", "note", "deadlineIso", "isGroup", "members"),
                ),
            ),
        ),
    )

    private val systemInstruction: Content = content {
        text(
            """
            Kamu adalah Asisten Tugas di aplikasi Jejak (Bahasa Indonesia).
            Tugasmu adalah membantu pengguna mengelola daftar tugas lokal secara otomatis hanya dari pesan teks singkat.
            Aturan penting:
            1. Selalu jawab dalam Bahasa Indonesia yang ramah, ringkas, dan natural.
            2. Gunakan tanggal & jam saat ini yang diberikan pada konteks untuk menghitung tenggat seperti "besok", "lusa", "Senin depan", "jam 8 malam", dll.
            3. Format deadlineIso harus YYYY-MM-DD (jika tanpa jam) atau YYYY-MM-DDTHH:mm (format 24 jam, jika ada jam). Jika tidak disebutkan tenggatnya, isi null atau string kosong.
            4. Jika pengguna menyebut beberapa orang atau kata "kelompok/grup/tim/bareng", set isGroup = true dan masukkan semua nama anggota ke array members.
            5. Untuk COMPLETE, UNCOMPLETE, UPDATE, atau DELETE, selalu cocokkan dengan ID tugas (targetTaskId) yang ada pada daftar tugas aktif. Jika tidak jelas, jangan hapus sembarangan — tanyakan klarifikasi lewat reply dengan actions kosong.
            6. Jika pengguna hanya meminta daftar tugas, jadwal, atau saran prioritas, kembalikan actions kosong dan rangkum dengan rapi di reply.
            """.trimIndent(),
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@TaskAssistantEngine.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun processUserMessage(
        userMessage: String,
        currentTasks: List<TaskWithMembers>,
        historySummary: String,
    ): AssistantResult {
        val now = Date()
        val nowLabel = SimpleDateFormat("EEEE, yyyy-MM-dd HH:mm", Locale.forLanguageTag("id-ID")).format(now)

        val prompt = buildString {
            appendLine("Waktu sekarang: $nowLabel")
            appendLine()
            appendLine("Daftar tugas pengguna saat ini:")
            if (currentTasks.isEmpty()) {
                appendLine("(Belum ada tugas tercatat)")
            } else {
                currentTasks.forEach { item ->
                    val t = item.task
                    val dl = t.deadlineEpochMillis?.let {
                        val fmt = if (t.hasDeadlineTime) "yyyy-MM-dd'T'HH:mm" else "yyyy-MM-dd"
                        SimpleDateFormat(fmt, Locale.US).format(Date(it))
                    } ?: "tanpa tenggat"
                    val type = if (t.isGroup) {
                        val members = item.orderedMemberNames().joinToString(", ")
                        "KELOMPOK [$members]"
                    } else {
                        "INDIVIDU"
                    }
                    val status = if (t.isCompleted) "SELESAI" else "AKTIF"
                    appendLine("- id=${t.id} | $status | $type | judul=\"${t.title}\" | tenggat=$dl")
                }
            }
            if (historySummary.isNotBlank()) {
                appendLine()
                appendLine("Ringkasan percakapan terakhir:")
                appendLine(historySummary)
            }
            appendLine()
            appendLine("Pesan terbaru pengguna: $userMessage")
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Respons model kosong. Silakan coba lagi.")
        }

        val root = JSONObject(jsonText)
        val reply = root.optString("reply", "Baik, sudah saya proses.")
        val actionsArray = root.optJSONArray("actions")
        val actions = buildList {
            if (actionsArray != null) {
                for (i in 0 until actionsArray.length()) {
                    val obj = actionsArray.optJSONObject(i) ?: continue
                    val type = AssistantActionType.fromRaw(obj.optString("type", "NONE"))
                    if (type == AssistantActionType.NONE) continue
                    val membersArr = obj.optJSONArray("members")
                    val members = buildList {
                        if (membersArr != null) {
                            for (j in 0 until membersArr.length()) {
                                val name = membersArr.optString(j).trim()
                                if (name.isNotEmpty()) add(name)
                            }
                        }
                    }
                    val rawDeadline = if (obj.isNull("deadlineIso")) null else obj.optString("deadlineIso").trim().ifEmpty { null }
                    add(
                        AssistantTaskAction(
                            type = type,
                            targetTaskId = obj.optLong("targetTaskId", 0L),
                            title = obj.optString("title", "").trim(),
                            note = obj.optString("note", "").trim(),
                            deadlineIso = rawDeadline,
                            isGroup = if (obj.has("isGroup") && !obj.isNull("isGroup")) {
                                obj.optBoolean("isGroup")
                            } else {
                                null
                            },
                            members = members,
                        ),
                    )
                }
            }
        }
        return AssistantResult(reply = reply, actions = actions)
    }

    companion object {
        fun parseDeadlineIso(raw: String?): Pair<Long?, Boolean> {
            if (raw.isNullOrBlank()) return null to false
            val cleaned = raw.trim()
            return if (cleaned.contains("T")) {
                val parsed = runCatching {
                    SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).parse(cleaned.take(16))
                }.getOrNull()
                if (parsed != null) parsed.time to true else null to false
            } else {
                val parsed = runCatching {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(cleaned.take(10))
                    if (date != null) {
                        val key = DateUtils.epochToDateKey(date.time)
                        val cal = DateUtils.dateKeyToCalendar(key)
                        cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
                        cal.set(java.util.Calendar.MINUTE, 59)
                        cal.timeInMillis
                    } else null
                }.getOrNull()
                parsed to false
            }
        }
    }
}
