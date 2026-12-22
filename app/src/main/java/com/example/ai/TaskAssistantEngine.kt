package com.example.ai

import android.graphics.Bitmap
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
    CREATE_QUIZ,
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
    val subjectName: String? = null,
    val questionCount: Int = 5,
)

data class AssistantResult(
    val reply: String,
    val actions: List<AssistantTaskAction>,
)

data class QuizQuestion(
    val number: Int,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class TaskQuiz(
    val id: Long = System.nanoTime(),
    val title: String,
    val subjectLabel: String,
    val topicSummary: String,
    val questions: List<QuizQuestion>,
    val sourceTaskId: Long? = null,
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
                            values = listOf("CREATE", "UPDATE", "COMPLETE", "UNCOMPLETE", "DELETE", "CREATE_QUIZ", "NONE"),
                            description = "Jenis tindakan tugas atau CREATE_QUIZ untuk membuat kuis/latihan soal",
                        ),
                        "targetTaskId" to Schema.integer(
                            description = "ID tugas yang sudah ada untuk UPDATE/COMPLETE/UNCOMPLETE/DELETE/CREATE_QUIZ (cocokkan nomor=01/02/03 dari daftar tugas), isi 0 untuk CREATE atau kuis topik bebas",
                        ),
                        "title" to Schema.string(
                            description = "Judul tugas yang bersih dan ringkas, atau topik kuis untuk CREATE_QUIZ",
                        ),
                        "note" to Schema.string(
                            description = "Catatan opsional tugas atau fokus materi tambahan untuk CREATE_QUIZ",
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
                        "subjectName" to Schema.string(
                            description = "Nama mata pelajaran yang cocok (mis. Matematika, Fisika, Bahasa Indonesia), kosongkan jika tidak disebutkan",
                            nullable = true,
                        ),
                        "questionCount" to Schema.integer(
                            description = "Jumlah soal untuk CREATE_QUIZ (3 sampai 8, default 5)",
                            nullable = true,
                        ),
                    ),
                    optionalProperties = listOf("targetTaskId", "note", "deadlineIso", "isGroup", "members", "subjectName", "questionCount"),
                ),
            ),
        ),
    )

    private val systemInstruction: Content = content {
        text(
            """
            Kamu adalah Asisten Tugas & Belajar di aplikasi Nugas (Bahasa Indonesia).
            Tugasmu adalah membantu pengguna mengelola daftar tugas lokal DAN membuat latihan soal/kuis otomatis dari pesan teks singkat.
            Aturan penting:
            1. Selalu jawab dalam Bahasa Indonesia yang ramah, ringkas, dan natural.
            2. Setiap tugas di daftar memiliki nomor urut tampilan (mis. nomor=01, nomor=02, nomor=03) yang SAMA dengan angka di halaman Tugas, serta id database.
               Jika pengguna menyebut nomor seperti "tugas 03", "tugas 3", "nomor 03", "#3", "no. 3", atau "tugas ketiga", WAJIB cocokkan ke baris dengan nomor=03 dan isi targetTaskId dengan id database dari baris tersebut (BUKAN angka 3 jika id database berbeda!).
            3. Gunakan tanggal & jam saat ini yang diberikan pada konteks untuk menghitung tenggat seperti "besok", "lusa", "Senin depan", "jam 8 malam", dll.
            4. Format deadlineIso harus YYYY-MM-DD (jika tanpa jam) atau YYYY-MM-DDTHH:mm (format 24 jam, jika ada jam). Jika tidak disebutkan tenggatnya, isi null atau string kosong.
            5. Jika pengguna menyebut beberapa orang atau kata "kelompok/grup/tim/bareng", set isGroup = true dan masukkan semua nama anggota ke array members.
            6. Jika pengguna menyebut mata pelajaran (mis. "MTK", "Matematika", "Fisika", "B. Indo"), cocokkan nama mata pelajaran terbaik ke field subjectName (gunakan nama lengkap seperti "Matematika" atau "Bahasa Indonesia").
            7. Untuk COMPLETE, UNCOMPLETE, UPDATE, atau DELETE, selalu cocokkan dengan ID tugas (targetTaskId) yang ada pada daftar tugas. Jika nomor/judul tidak ditemukan di daftar, jangan hapus sembarangan — jelaskan lewat reply dengan actions kosong.
            8. Jika pengguna meminta membuat kuis atau latihan soal (kata kunci: "kuis", "quiz", "latihan soal", "buat soal", "tes", "ujian"), kembalikan action type = "CREATE_QUIZ":
               - Jika menyebut tugas (baik lewat nomor seperti "03" maupun judul/mapel), isi targetTaskId dengan id tugas yang cocok dan title dengan judul/fokus materi.
               - Jika menyebut topik bebas tanpa merujuk tugas tertentu (mis. "kuis MTK SPLDV"), isi targetTaskId = 0 dan title dengan topik materi tersebut.
               - Isi questionCount dengan jumlah soal yang diminta (3..8, default 5).
            9. Jika pengguna hanya meminta daftar tugas, jadwal, atau saran prioritas, kembalikan actions kosong dan rangkum dengan rapi di reply.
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

    private val solverSystemInstruction: Content = content {
        text(
            """
            Kamu adalah tutor belajar pribadi yang sabar, teliti, dan suportif di aplikasi Nugas (Bahasa Indonesia).
            Tugasmu adalah membantu pelajar memahami dan menyelesaikan tugas atau soal dari foto/catatan yang dilampirkan.
            Aturan penting:
            1. Selalu jawab dalam Bahasa Indonesia yang jelas, terstruktur, dan mudah diikuti.
            2. Jika ada foto soal, catatan papan tulis, atau lembar kerja: baca dengan teliti terlebih dahulu, tuliskan ulang inti soal singkat jika membantu, lalu jelaskan langkah penyelesaian secara bertahap hingga jawaban akhir.
            3. Gunakan teks polos yang rapi (baris baru, nomor 1, 2, 3, dan simbol matematika sederhana seperti ×, ÷, ², √, =). Hindari tanda markdown berlebihan seperti ** atau ##.
            4. Jika gambar kurang jelas atau terpotong, sebutkan bagian mana yang sulit terbaca dan sarankan cara memfoto ulang yang lebih jelas.
            5. Di akhir jawaban, berikan 1 tips singkat agar pengguna benar-benar paham konsepnya.
            """.trimIndent(),
        )
    }

    private fun buildSolverModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = solverSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primarySolverModel by lazy {
        buildSolverModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackSolverModel by lazy {
        buildSolverModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val quizResponseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Judul kuis singkat dan rapi dalam Bahasa Indonesia, mis. Kuis Latihan: SPLDV"),
            "subjectLabel" to Schema.string(description = "Nama mata pelajaran singkat, mis. Matematika"),
            "topicSummary" to Schema.string(description = "Ringkasan 1 kalimat cakupan materi kuis"),
            "questions" to Schema.array(
                description = "Daftar soal pilihan ganda dengan tepat 4 opsi (A-D) dan 1 jawaban benar",
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(description = "Pertanyaan jelas dalam Bahasa Indonesia"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Tepat 4 pilihan jawaban singkat tanpa awalan huruf A./B./C./D.",
                        ),
                        "correctIndex" to Schema.integer(description = "Indeks jawaban benar berbasis nol: 0, 1, 2, atau 3"),
                        "explanation" to Schema.string(description = "Evaluasi singkat (1-3 kalimat) yang menjelaskan kenapa jawaban tersebut benar dan langkah kuncinya"),
                    ),
                ),
            ),
        ),
    )

    private val quizSystemInstruction: Content = content {
        text(
            """
            Kamu adalah pembuat kuis latihan sekolah di aplikasi Nugas (Bahasa Indonesia).
            Tugasmu adalah membuat kuis pilihan ganda berkualitas tinggi dari konteks tugas, topik yang diketik pengguna, dan/atau foto soal/catatan yang dilampirkan.
            Aturan penting:
            1. Seluruh teks wajib dalam Bahasa Indonesia yang jelas, ramah pelajar, dan akurat.
            2. Setiap soal harus memiliki TEPAT 4 pilihan jawaban yang masuk akal (tanpa awalan "A.", "B.", dsb.), dengan tepat 1 jawaban benar (correctIndex 0..3).
            3. Pastikan hitungan matematika/sains benar-benar diverifikasi sebelum mengisi correctIndex dan explanation.
            4. Gunakan simbol matematika sederhana yang nyaman dibaca seperti ×, ÷, ², √, =, ≠, ≤, ≥ (tanpa LaTeX).
            5. Variasikan posisi jawaban benar (jangan selalu 0).
            6. explanation harus ringkas (1–3 kalimat), jelas, dan membantu siswa memahami cara mendapat jawaban yang benar.
            """.trimIndent(),
        )
    }

    private fun buildQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = quizSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizResponseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryQuizModel by lazy {
        buildQuizModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackQuizModel by lazy {
        buildQuizModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun processUserMessage(
        userMessage: String,
        currentTasks: List<TaskWithMembers>,
        historySummary: String,
        subjectsById: Map<Long, String> = emptyMap(),
    ): AssistantResult {
        val now = Date()
        val nowLabel = SimpleDateFormat("EEEE, yyyy-MM-dd HH:mm", Locale.forLanguageTag("id-ID")).format(now)

        val prompt = buildString {
            appendLine("Waktu sekarang: $nowLabel")
            appendLine()
            appendLine("Daftar tugas pengguna saat ini (nomor=01, 02, 03 sesuai urutan tampil di halaman Tugas):")
            if (currentTasks.isEmpty()) {
                appendLine("(Belum ada tugas tercatat)")
            } else {
                currentTasks.forEachIndexed { index, item ->
                    val displayNumber = (index + 1).toString().padStart(2, '0')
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
                    val mapel = t.subjectId?.let { subjectsById[it] } ?: "tanpa mapel"
                    val noteSnippet = t.note.replace('\n', ' ').trim().take(80)
                    val photoFlag = if (!t.photoPath.isNullOrBlank()) " | ada_foto=ya" else ""
                    appendLine(
                        "- nomor=$displayNumber | id=${t.id} | $status | $type | mapel=\"$mapel\" | judul=\"${t.title}\"" +
                            (if (noteSnippet.isNotEmpty()) " | catatan=\"$noteSnippet\"" else "") +
                            " | tenggat=$dl$photoFlag",
                    )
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
                    val rawSubject = if (obj.isNull("subjectName")) null else obj.optString("subjectName").trim().ifEmpty { null }
                    val rawCount = if (obj.isNull("questionCount")) 5 else obj.optInt("questionCount", 5)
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
                            subjectName = rawSubject,
                            questionCount = rawCount.coerceIn(3, 8),
                        ),
                    )
                }
            }
        }
        return AssistantResult(reply = reply, actions = actions)
    }

    /**
     * Multimodal task-solving tutor that reads an attached task + photo bitmap and streams
     * a step-by-step explanation in Bahasa Indonesia.
     */
    suspend fun helpSolveTaskStream(
        userMessage: String,
        taskContext: TaskWithMembers?,
        subjectName: String?,
        photoBitmap: Bitmap?,
        historySummary: String,
        onPartialText: (String) -> Unit,
    ): String {
        val promptText = buildString {
            if (taskContext != null) {
                val t = taskContext.task
                appendLine("Konteks tugas pengguna:")
                appendLine("- Judul: ${t.title}")
                if (!subjectName.isNullOrBlank()) appendLine("- Mata pelajaran: $subjectName")
                if (t.note.isNotBlank()) appendLine("- Catatan: ${t.note}")
                t.deadlineEpochMillis?.let {
                    appendLine("- Tenggat: ${DateUtils.fullDateTimeLabel(it, t.hasDeadlineTime)}")
                }
                if (t.isGroup && taskContext.members.isNotEmpty()) {
                    appendLine("- Tugas kelompok bersama: ${taskContext.orderedMemberNames().joinToString(", ")}")
                }
                appendLine()
            }
            if (historySummary.isNotBlank()) {
                appendLine("Ringkasan percakapan sebelumnya:")
                appendLine(historySummary)
                appendLine()
            }
            appendLine("Pertanyaan pengguna: $userMessage")
        }

        val prompt = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            text(promptText)
        }

        val fullText = runWithFallback(
            primary = primarySolverModel,
            fallback = fallbackSolverModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Respons asisten kosong. Silakan coba kirim ulang.")
        }
        return fullText
    }

    /**
     * Generates a structured multiple-choice interactive quiz (Google Form style)
     * from a task context, optional attached photo, and/or user-specified topic.
     */
    suspend fun generateQuizFromTask(
        topicPrompt: String,
        taskContext: TaskWithMembers?,
        subjectName: String?,
        photoBitmap: Bitmap?,
        questionCount: Int = 5,
    ): TaskQuiz {
        val safeCount = questionCount.coerceIn(3, 8)
        val promptText = buildString {
            appendLine("Buatkan kuis pilihan ganda sebanyak $safeCount soal.")
            if (taskContext != null) {
                val t = taskContext.task
                appendLine()
                appendLine("Konteks tugas:")
                appendLine("- Judul: ${t.title}")
                if (!subjectName.isNullOrBlank()) appendLine("- Mata pelajaran: $subjectName")
                if (t.note.isNotBlank()) appendLine("- Catatan materi: ${t.note}")
            } else if (!subjectName.isNullOrBlank()) {
                appendLine("- Mata pelajaran: $subjectName")
            }
            if (topicPrompt.isNotBlank()) {
                appendLine()
                appendLine("Fokus materi / permintaan pengguna: $topicPrompt")
            }
            if (photoBitmap != null) {
                appendLine()
                appendLine("Gunakan juga materi atau soal pada foto terlampir sebagai inspirasi utama pembuatan kuis yang relevan (buat soal latihan serupa yang menguji pemahaman konsepnya).")
            }
        }

        val prompt = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            text(promptText)
        }

        val jsonText = runWithFallback(
            primary = primaryQuizModel,
            fallback = fallbackQuizModel,
        ) { model ->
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
            throw IllegalStateException("Respons kuis kosong. Silakan coba lagi.")
        }

        val root = JSONObject(jsonText)
        val title = root.optString("title", "Kuis Latihan").trim().ifEmpty { "Kuis Latihan" }
        val resolvedSubject = root.optString("subjectLabel", subjectName.orEmpty()).trim().ifEmpty {
            subjectName ?: "Umum"
        }
        val summary = root.optString("topicSummary", "").trim()
        val arr = root.optJSONArray("questions")
            ?: throw IllegalStateException("Format soal kuis tidak valid. Silakan coba lagi.")

        val questions = buildList {
            for (i in 0 until arr.length()) {
                val qObj = arr.optJSONObject(i) ?: continue
                val qPrompt = qObj.optString("prompt", "").trim()
                val optArr = qObj.optJSONArray("options") ?: continue
                val options = buildList {
                    for (j in 0 until optArr.length()) {
                        val opt = optArr.optString(j).trim()
                        if (opt.isNotEmpty()) add(opt)
                    }
                }
                if (qPrompt.isEmpty() || options.size < 2) continue
                val correctIdx = qObj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
                val explanation = qObj.optString("explanation", "Pelajari kembali langkah penyelesaian materi ini.").trim()
                add(
                    QuizQuestion(
                        number = size + 1,
                        prompt = qPrompt,
                        options = options.take(4),
                        correctIndex = correctIdx.coerceIn(0, minOf(3, options.lastIndex)),
                        explanation = explanation,
                    ),
                )
            }
        }

        if (questions.isEmpty()) {
            throw IllegalStateException("Tidak ada soal yang berhasil dibuat. Coba perjelas topik materi.")
        }

        return TaskQuiz(
            title = title,
            subjectLabel = resolvedSubject,
            topicSummary = summary,
            questions = questions,
            sourceTaskId = taskContext?.task?.id,
        )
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
