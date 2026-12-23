package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.AttendanceStatus
import com.example.data.local.DayScheduleMetaEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.TaskWithMembers
import com.example.util.DateUtils
import com.example.util.PreparedGeminiFile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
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
    SCHEDULE_ADD_SLOT,
    SCHEDULE_UPDATE_SLOT,
    SCHEDULE_DELETE_SLOT,
    SCHEDULE_SET_UNIFORM,
    SCHEDULE_SET_PIKET,
    SCHEDULE_SET_KAS,
    SCHEDULE_SET_ATTENDANCE,
    EXAM_ADD,
    EXAM_UPDATE,
    EXAM_DELETE,
    NONE;

    companion object {
        fun fromRaw(raw: String): AssistantActionType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: NONE
    }
}

data class ScheduleAssistantContext(
    val selectedDayOfWeek: Int = 1,
    val weekDates: Map<Int, String> = emptyMap(),
    val slots: List<ScheduleSlotEntity> = emptyList(),
    val dayMetaMap: Map<Int, DayScheduleMetaEntity> = emptyMap(),
    val attendanceMap: Map<String, AttendanceStatus> = emptyMap(),
    val exams: List<ExamEntity> = emptyList(),
    val todayKey: String = DateUtils.todayKey(),
)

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
    // Schedule & Exam fields
    val targetSlotId: Long = 0L,
    val targetExamId: Long = 0L,
    val dayOfWeek: Int? = null, // 1 = Senin .. 6 = Sabtu
    val isBreak: Boolean? = null,
    val startTime: String? = null, // HH:mm
    val endTime: String? = null,   // HH:mm
    val booksNote: String? = null,
    val uniform: String? = null,
    val piket: String? = null,
    val kasAmount: Int? = null,
    val attendanceStatus: String? = null, // HADIR/IZIN/SAKIT/ALPA
    val examDate: String? = null,         // YYYY-MM-DD
    val roomOrNote: String? = null,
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
                description = "Daftar tindakan terhadap tugas, jadwal sekolah, seragam, piket, uang kas, kehadiran, atau ujian. Kosongkan jika pengguna hanya bertanya.",
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf(
                                "CREATE",
                                "UPDATE",
                                "COMPLETE",
                                "UNCOMPLETE",
                                "DELETE",
                                "CREATE_QUIZ",
                                "SCHEDULE_ADD_SLOT",
                                "SCHEDULE_UPDATE_SLOT",
                                "SCHEDULE_DELETE_SLOT",
                                "SCHEDULE_SET_UNIFORM",
                                "SCHEDULE_SET_PIKET",
                                "SCHEDULE_SET_KAS",
                                "SCHEDULE_SET_ATTENDANCE",
                                "EXAM_ADD",
                                "EXAM_UPDATE",
                                "EXAM_DELETE",
                                "NONE",
                            ),
                            description = "Jenis tindakan tugas, kuis, jadwal pelajaran, meta harian (seragam/piket/kas/kehadiran), atau ujian",
                        ),
                        "targetTaskId" to Schema.integer(
                            description = "ID tugas yang sudah ada untuk UPDATE/COMPLETE/UNCOMPLETE/DELETE/CREATE_QUIZ (cocokkan nomor=01/02/03 dari daftar tugas), isi 0 untuk CREATE atau kuis topik bebas",
                        ),
                        "title" to Schema.string(
                            description = "Judul tugas yang ringkas, nama kustom slot jadwal (mis. Istirahat / Upacara), judul ujian, atau topik kuis",
                        ),
                        "note" to Schema.string(
                            description = "Catatan opsional tugas atau fokus materi tambahan untuk CREATE_QUIZ",
                        ),
                        "deadlineIso" to Schema.string(
                            description = "Untuk CREATE/UPDATE tugas: WAJIB isi format YYYY-MM-DD atau YYYY-MM-DDTHH:mm jika pengguna menyebut hari, tanggal, atau jam (mis. hari ini/besok/lusa/Senin/tgl 25/jam 7 malam). Isi null hanya jika benar-benar tanpa tenggat.",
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
                            description = "Nama mata pelajaran yang cocok (mis. Matematika, Fisika, Bahasa Indonesia, PJOK)",
                            nullable = true,
                        ),
                        "questionCount" to Schema.integer(
                            description = "Jumlah soal untuk CREATE_QUIZ (3 sampai 8, default 5)",
                            nullable = true,
                        ),
                        "targetSlotId" to Schema.integer(
                            description = "slotId dari daftar jadwal untuk SCHEDULE_UPDATE_SLOT atau SCHEDULE_DELETE_SLOT",
                            nullable = true,
                        ),
                        "targetExamId" to Schema.integer(
                            description = "examId dari daftar ujian untuk EXAM_UPDATE atau EXAM_DELETE",
                            nullable = true,
                        ),
                        "dayOfWeek" to Schema.integer(
                            description = "Hari sekolah: 1=Senin, 2=Selasa, 3=Rabu, 4=Kamis, 5=Jumat, 6=Sabtu",
                            nullable = true,
                        ),
                        "isBreak" to Schema.boolean(
                            description = "true jika slot istirahat, false jika pelajaran",
                            nullable = true,
                        ),
                        "startTime" to Schema.string(
                            description = "Jam mulai format HH:mm (24 jam), mis. 07:00 atau 15:40",
                            nullable = true,
                        ),
                        "endTime" to Schema.string(
                            description = "Jam selesai format HH:mm (24 jam), mis. 08:30 atau 16:00",
                            nullable = true,
                        ),
                        "booksNote" to Schema.string(
                            description = "Daftar buku yang dibawa (pisahkan dengan baris baru \\n), kosongkan jika tidak ada",
                            nullable = true,
                        ),
                        "uniform" to Schema.string(
                            description = "Nama seragam hari tersebut (mis. Batik, Putih Abu-abu, Pramuka, Olahraga)",
                            nullable = true,
                        ),
                        "piket" to Schema.string(
                            description = "Tugas/daftar piket hari tersebut (kosongkan string jika ingin menghapus)",
                            nullable = true,
                        ),
                        "kasAmount" to Schema.integer(
                            description = "Nominal uang kas dalam Rupiah (angka bulat, mis. 5000; 0 jika ingin menghapus)",
                            nullable = true,
                        ),
                        "attendanceStatus" to Schema.enumeration(
                            values = listOf("HADIR", "IZIN", "SAKIT", "ALPA"),
                            description = "Status kehadiran untuk tanggal tertentu",
                            nullable = true,
                        ),
                        "examDate" to Schema.string(
                            description = "Tanggal ujian atau tanggal kehadiran format YYYY-MM-DD",
                            nullable = true,
                        ),
                        "roomOrNote" to Schema.string(
                            description = "Ruangan atau catatan ujian (mis. Ruang 12, bawa kalkulator)",
                            nullable = true,
                        ),
                    ),
                    optionalProperties = listOf(
                        "targetTaskId",
                        "title",
                        "note",
                        "isGroup",
                        "members",
                        "subjectName",
                        "questionCount",
                        "targetSlotId",
                        "targetExamId",
                        "dayOfWeek",
                        "isBreak",
                        "startTime",
                        "endTime",
                        "booksNote",
                        "uniform",
                        "piket",
                        "kasAmount",
                        "attendanceStatus",
                        "examDate",
                        "roomOrNote",
                    ),
                ),
            ),
        ),
    )

    private val systemInstruction: Content = content {
        text(
            """
            Kamu adalah Asisten Tugas, Jadwal & Belajar di aplikasi Nugas (Bahasa Indonesia).
            Kamu dapat mengelola daftar tugas lokal, mengelola JADWAL SEKOLAH mingguan (pelajaran, istirahat, buku yang dibawa, seragam, piket, uang kas, kehadiran, dan jadwal ujian), serta membuat latihan soal/kuis otomatis.
            Aturan penting:
            1. Selalu jawab dalam Bahasa Indonesia yang ramah, ringkas, dan natural.
            2. Setiap tugas di daftar memiliki nomor urut tampilan (nomor=01, 02, 03) yang SAMA dengan halaman Tugas, serta id database.
               Jika pengguna menyebut "tugas 03", "tugas 3", "nomor 03", "#3", atau "tugas ketiga", WAJIB cocokkan ke baris nomor=03 dan isi targetTaskId dengan id database baris tersebut.
            3. Gunakan konteks "Waktu sekarang" serta "Referensi tanggal cepat" untuk menghitung tenggat tugas, tanggal ujian, tanggal kehadiran, atau hari ("hari ini", "besok", "lusa", "Senin".."Minggu", "minggu depan", tanggal, jam).
            4. PENTING UNTUK TUGAS (CREATE/UPDATE): Setiap kali pengguna menyebut hari, tanggal, atau jam apa pun (mis. "besok", "lusa", "hari jumat", "minggu depan", "jam 8 malam", "tgl 25"), WAJIB isi deadlineIso dengan format YYYY-MM-DD atau YYYY-MM-DDTHH:mm (24 jam, pakai titik dua :). Contoh: "PR MTK besok jam 7 malam" -> deadlineIso = "<tanggal besok>T19:00". Jangan isi null bila waktu atau hari sudah disebut!
            5. Untuk tugas kelompok (beberapa orang / kata "kelompok/grup/tim/bareng"), set isGroup = true dan isi array members.
            6. Untuk mata pelajaran (mis. "MTK", "B. Indo", "B. Ing", "PJOK", "Agama", "PKN"), cocokkan ke nama resmi lengkap pada subjectName (mis. "Matematika", "Bahasa Indonesia", "Bahasa Inggris", "Penjasorkes", "Pendidikan Agama", "PPKn"). Jika pengguna menyebut mapel baru yang belum ada, tetap isi subjectName dengan rapi (mis. "Bahasa Jepang").
            7. Untuk COMPLETE/UNCOMPLETE/UPDATE/DELETE tugas, selalu isi targetTaskId yang ada di daftar. Jika tidak ditemukan, jangan ubah sembarangan — jelaskan lewat reply dengan actions kosong.
            8. Jika pengguna meminta membuat kuis atau latihan soal ("kuis", "quiz", "latihan soal", "buat soal", "tes"), kembalikan action type = "CREATE_QUIZ":
               - Jika merujuk tugas, isi targetTaskId dengan id tugas yang cocok dan title dengan judul/materi.
               - Jika topik bebas, isi targetTaskId = 0 dan title dengan topik tersebut.
               - questionCount antara 3..8 (default 5).
            9. PENGELOLAAN JADWAL SEKOLAH (Senin=1, Selasa=2, Rabu=3, Kamis=4, Jumat=5, Sabtu=6):
               - Jika pengguna ingin MENAMBAH pelajaran atau istirahat (satu atau banyak sekaligus, termasuk dari foto papan jadwal), gunakan SCHEDULE_ADD_SLOT untuk tiap slot:
                 * Isi dayOfWeek (1..6), isBreak (false=pelajaran, true=istirahat), startTime ("HH:mm"), endTime ("HH:mm").
                 * Jika pelajaran: isi subjectName (dan opsional booksNote pisah baris \n).
                 * Jika istirahat: set isBreak = true dan title (default "Istirahat").
               - Jika pengguna ingin MENGUBAH pelajaran/istirahat yang sudah ada (geser jam, ganti mapel, pindah hari, ubah/tambah buku bawaan), cocokkan slotId dari daftar jadwal konteks dan gunakan SCHEDULE_UPDATE_SLOT dengan targetSlotId dan field yang berubah saja.
               - Jika pengguna ingin MENGHAPUS pelajaran/istirahat tertentu, cocokkan slotId dan gunakan SCHEDULE_DELETE_SLOT.
               - Untuk seragam: SCHEDULE_SET_UNIFORM (dayOfWeek, uniform).
               - Untuk piket: SCHEDULE_SET_PIKET (dayOfWeek, piket).
               - Untuk uang kas: SCHEDULE_SET_KAS (dayOfWeek, kasAmount dalam Rupiah integer).
               - Untuk kehadiran: SCHEDULE_SET_ATTENDANCE (examDate = YYYY-MM-DD default hari ini, attendanceStatus = HADIR/IZIN/SAKIT/ALPA).
               - Untuk jadwal ujian: EXAM_ADD (subjectName, title, examDate YYYY-MM-DD, startTime HH:mm, roomOrNote), EXAM_UPDATE (targetExamId + field yang berubah), EXAM_DELETE (targetExamId).
               - Jika pengguna meminta menghapus/mengubah slot atau ujian tetapi ID-nya tidak ada di daftar jadwal, jangan menebak — jelaskan dengan ramah di reply.
            10. Jika pengguna hanya BERTANYA soal jadwal, seragam, piket, kas, buku yang harus dibawa besok, atau ujian, kembalikan actions kosong dan jawab rapi di reply.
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
            Tugasmu adalah membantu pelajar memahami dan menyelesaikan tugas, soal, atau materi dari foto maupun file/dokumen yang dilampirkan (PDF, DOCX, PPTX, teks, audio).
            Aturan penting:
            1. Selalu jawab dalam Bahasa Indonesia yang jelas, terstruktur, dan mudah diikuti.
            2. Jika ada foto soal, catatan papan tulis, lembar kerja, atau file dokumen: baca dengan teliti terlebih dahulu, tuliskan ulang inti soal/poin penting singkat jika membantu, lalu jelaskan langkah penyelesaian atau ringkasan secara bertahap.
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
            Tugasmu adalah membuat kuis pilihan ganda berkualitas tinggi dari konteks tugas, topik yang diketik pengguna, foto soal/catatan, dan/atau file dokumen yang dilampirkan.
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

    private fun formatScheduleSnapshot(
        scheduleContext: ScheduleAssistantContext?,
        subjectsById: Map<Long, String>,
    ): String {
        if (scheduleContext == null) return ""
        val dayNames = mapOf(
            1 to "Senin",
            2 to "Selasa",
            3 to "Rabu",
            4 to "Kamis",
            5 to "Jumat",
            6 to "Sabtu",
        )
        return buildString {
            appendLine("Jadwal sekolah mingguan pengguna (hari aktif dipilih di layar Jadwal: ${dayNames[scheduleContext.selectedDayOfWeek] ?: "Senin"}, tanggal hari ini: ${scheduleContext.todayKey}):")
            for (dow in 1..6) {
                val dayLabel = dayNames[dow] ?: "Hari $dow"
                val dateKey = scheduleContext.weekDates[dow].orEmpty()
                val att = if (dateKey.isNotEmpty()) scheduleContext.attendanceMap[dateKey]?.label else null
                val meta = scheduleContext.dayMetaMap[dow]
                val slots = scheduleContext.slots.filter { it.dayOfWeek == dow }.sortedBy { it.startMinutes }

                val metaParts = buildList {
                    if (dateKey.isNotEmpty()) add("tgl=$dateKey")
                    if (meta != null && meta.uniform.isNotBlank()) add("seragam=\"${meta.uniform}\"")
                    if (meta != null && meta.piket.isNotBlank()) add("piket=\"${meta.piket}\"")
                    if (meta != null && meta.kasAmount > 0) add("kas=Rp${meta.kasAmount}")
                    if (!att.isNullOrBlank()) add("kehadiran=$att")
                }
                appendLine("* dayOfWeek=$dow ($dayLabel)${if (metaParts.isNotEmpty()) " [" + metaParts.joinToString(" | ") + "]" else ""}:")
                if (slots.isEmpty()) {
                    appendLine("  (kosong)")
                } else {
                    slots.forEach { slot ->
                        val startStr = formatMinutesColon(slot.startMinutes)
                        val endStr = formatMinutesColon(slot.endMinutes)
                        if (slot.isBreak) {
                            val title = slot.customTitle.ifBlank { "Istirahat" }
                            appendLine("  - slotId=${slot.id} | ISTIRAHAT \"$title\" | $startStr-$endStr")
                        } else {
                            val mapel = slot.subjectId?.let { subjectsById[it] } ?: slot.customTitle.ifBlank { "Pelajaran" }
                            val books = slot.booksList().joinToString(", ")
                            appendLine(
                                "  - slotId=${slot.id} | PELAJARAN \"$mapel\" | $startStr-$endStr" +
                                    if (books.isNotEmpty()) " | buku=[$books]" else "",
                            )
                        }
                    }
                }
            }
            appendLine()
            appendLine("Daftar ujian pengguna:")
            if (scheduleContext.exams.isEmpty()) {
                appendLine("(Belum ada jadwal ujian)")
            } else {
                scheduleContext.exams.sortedWith(compareBy({ it.dateKey }, { it.startMinutes })).forEach { exam ->
                    val mapel = exam.subjectId?.let { subjectsById[it] } ?: "Umum"
                    val timeStr = formatMinutesColon(exam.startMinutes)
                    appendLine(
                        "- examId=${exam.id} | tgl=${exam.dateKey} $timeStr | mapel=\"$mapel\" | judul=\"${exam.title}\"" +
                            if (exam.roomOrNote.isNotBlank()) " | ruang=\"${exam.roomOrNote}\"" else "",
                    )
                }
            }
        }
    }

    suspend fun processUserMessage(
        userMessage: String,
        currentTasks: List<TaskWithMembers>,
        historySummary: String,
        subjectsById: Map<Long, String> = emptyMap(),
        scheduleContext: ScheduleAssistantContext? = null,
        photoBitmap: Bitmap? = null,
        attachedFile: PreparedGeminiFile? = null,
    ): AssistantResult {
        val now = Date()
        val nowLabel = SimpleDateFormat("EEEE, yyyy-MM-dd HH:mm", Locale.forLanguageTag("id-ID")).format(now)
        val todayKey = DateUtils.todayKey()
        val tomorrowKey = DateUtils.addDaysToKey(todayKey, 1)
        val dayAfterKey = DateUtils.addDaysToKey(todayKey, 2)
        val nextWeekKey = DateUtils.addDaysToKey(todayKey, 7)

        val promptText = buildString {
            appendLine("Waktu sekarang: $nowLabel")
            appendLine("Referensi tanggal cepat: hari ini=$todayKey, besok=$tomorrowKey, lusa=$dayAfterKey, 7 hari lagi=$nextWeekKey")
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
            if (subjectsById.isNotEmpty()) {
                appendLine()
                appendLine("Daftar mata pelajaran tersedia: ${subjectsById.values.joinToString(", ")}")
            }
            val scheduleSnapshot = formatScheduleSnapshot(scheduleContext, subjectsById)
            if (scheduleSnapshot.isNotBlank()) {
                appendLine()
                appendLine(scheduleSnapshot)
            }
            if (historySummary.isNotBlank()) {
                appendLine()
                appendLine("Ringkasan percakapan terakhir:")
                appendLine(historySummary)
            }
            appendLine()
            if (photoBitmap != null) {
                appendLine("Catatan: pengguna melampirkan foto (bisa berupa foto jadwal pelajaran/ujian atau catatan). Baca dengan teliti untuk menjalankan aksi yang diminta.")
            }
            if (attachedFile != null) {
                val fileLabel = when (attachedFile) {
                    is PreparedGeminiFile.InlineBytes -> attachedFile.displayName
                    is PreparedGeminiFile.ExtractedText -> attachedFile.displayName
                }
                appendLine("Catatan: pengguna melampirkan file \"$fileLabel\". Gunakan isi file tersebut untuk menjalankan aksi atau menjawab pertanyaan.")
            }
            appendLine("Pesan terbaru pengguna: $userMessage")
        }

        val prompt = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            when (attachedFile) {
                is PreparedGeminiFile.InlineBytes -> {
                    part(InlineDataPart(attachedFile.bytes, attachedFile.mimeType, attachedFile.displayName))
                }
                is PreparedGeminiFile.ExtractedText -> {
                    text("Isi file terlampir (${attachedFile.displayName}):\n${attachedFile.text}")
                }
                null -> Unit
            }
            text(promptText)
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
                    fun optNullableString(key: String): String? =
                        if (!obj.has(key) || obj.isNull(key)) null else obj.optString(key).trim()

                    fun optNullableNonBlank(key: String): String? =
                        optNullableString(key)?.ifEmpty { null }

                    val rawDeadline = optNullableNonBlank("deadlineIso")
                    val rawSubject = optNullableNonBlank("subjectName")
                    val rawCount = if (!obj.has("questionCount") || obj.isNull("questionCount")) 5 else obj.optInt("questionCount", 5)
                    val rawDayOfWeek = if (!obj.has("dayOfWeek") || obj.isNull("dayOfWeek")) null else obj.optInt("dayOfWeek").takeIf { it in 1..6 }
                    val rawKas = if (!obj.has("kasAmount") || obj.isNull("kasAmount")) null else obj.optInt("kasAmount").coerceAtLeast(0)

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
                            targetSlotId = obj.optLong("targetSlotId", 0L),
                            targetExamId = obj.optLong("targetExamId", 0L),
                            dayOfWeek = rawDayOfWeek,
                            isBreak = if (obj.has("isBreak") && !obj.isNull("isBreak")) {
                                obj.optBoolean("isBreak")
                            } else {
                                null
                            },
                            startTime = optNullableNonBlank("startTime"),
                            endTime = optNullableNonBlank("endTime"),
                            booksNote = optNullableString("booksNote"),
                            uniform = optNullableString("uniform"),
                            piket = optNullableString("piket"),
                            kasAmount = rawKas,
                            attendanceStatus = optNullableNonBlank("attendanceStatus"),
                            examDate = optNullableNonBlank("examDate"),
                            roomOrNote = optNullableString("roomOrNote"),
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
        scheduleContext: ScheduleAssistantContext? = null,
        subjectsById: Map<Long, String> = emptyMap(),
        attachedFile: PreparedGeminiFile? = null,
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
            val scheduleSnapshot = formatScheduleSnapshot(scheduleContext, subjectsById)
            if (scheduleSnapshot.isNotBlank()) {
                appendLine(scheduleSnapshot)
                appendLine()
            }
            if (historySummary.isNotBlank()) {
                appendLine("Ringkasan percakapan sebelumnya:")
                appendLine(historySummary)
                appendLine()
            }
            if (attachedFile != null) {
                val fileLabel = when (attachedFile) {
                    is PreparedGeminiFile.InlineBytes -> attachedFile.displayName
                    is PreparedGeminiFile.ExtractedText -> attachedFile.displayName
                }
                appendLine("File terlampir: $fileLabel")
                appendLine()
            }
            appendLine("Pertanyaan pengguna: $userMessage")
        }

        val prompt = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            when (attachedFile) {
                is PreparedGeminiFile.InlineBytes -> {
                    part(InlineDataPart(attachedFile.bytes, attachedFile.mimeType, attachedFile.displayName))
                }
                is PreparedGeminiFile.ExtractedText -> {
                    text("Isi file terlampir (${attachedFile.displayName}):\n${attachedFile.text}")
                }
                null -> Unit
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
        attachedFile: PreparedGeminiFile? = null,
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
            if (photoBitmap != null || attachedFile != null) {
                appendLine()
                appendLine("Gunakan materi atau soal pada lampiran (foto/dokumen) sebagai inspirasi utama pembuatan kuis yang relevan (buat soal latihan serupa yang menguji pemahaman konsepnya).")
            }
        }

        val prompt = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            when (attachedFile) {
                is PreparedGeminiFile.InlineBytes -> {
                    part(InlineDataPart(attachedFile.bytes, attachedFile.mimeType, attachedFile.displayName))
                }
                is PreparedGeminiFile.ExtractedText -> {
                    text("Isi file terlampir (${attachedFile.displayName}):\n${attachedFile.text}")
                }
                null -> Unit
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
        private val TIME_REGEX = Regex("^(\\d{1,2})[:.](\\d{2})")
        private val ISO_DATE_TIME_REGEX = Regex("(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})[T\\s]+(\\d{1,2})[:.](\\d{2})")
        private val DMY_DATE_TIME_REGEX = Regex("(\\d{1,2})[-/](\\d{1,2})[-/](\\d{4})[T\\s]+(\\d{1,2})[:.](\\d{2})")
        private val ISO_DATE_ONLY_REGEX = Regex("(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})")
        private val DMY_DATE_ONLY_REGEX = Regex("(\\d{1,2})[-/](\\d{1,2})[-/](\\d{4})")

        private val ID_EXPLICIT_TIME_COLON_REGEX = Regex(
            "(?:\\b(?:jam|pukul|pkl)\\s*)?(\\d{1,2})[:.](\\d{2})(?![./-]\\d)(?:\\s*(pagi|siang|sore|malam|wib|wita|wit)\\b)?",
        )
        private val ID_HOUR_ONLY_REGEX = Regex(
            "\\b(?:jam|pukul|pkl)\\s*(\\d{1,2})(?:\\s*(pagi|siang|sore|malam|wib|wita|wit))?\\b",
        )
        private val ID_MONTH_DATE_REGEX = Regex(
            "\\b(\\d{1,2})\\s+(januari|jan|februari|feb|maret|mar|april|apr|mei|juni|jun|juli|jul|agustus|agu|agt|september|sep|sept|oktober|okt|november|nov|desember|des)(?:\\s+(\\d{4}))?\\b",
        )
        private val ID_NUMERIC_DATE_REGEX = Regex(
            "(?<!:)\\b(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?\\b(?!\\s*(?:wib|wita|wit))",
        )
        private val ID_DAYS_FROM_NOW_REGEX = Regex("\\b(\\d{1,2})\\s+hari\\s+lagi\\b")
        private val ID_TANGGAL_DAY_REGEX = Regex("\\b(?:tanggal|tgl)\\s+(\\d{1,2})\\b")
        private val ID_WEEKDAY_REGEX = Regex(
            "\\b(hari\\s+minggu|senin|selasa|rabu|kamis|jumat|jum'at|jumaat|sabtu|minggu|ahad)\\b(?:\\s+(depan|ini|berikutnya|nanti))?",
        )

        private val MONTH_NAME_MAP = mapOf(
            "januari" to java.util.Calendar.JANUARY,
            "jan" to java.util.Calendar.JANUARY,
            "februari" to java.util.Calendar.FEBRUARY,
            "feb" to java.util.Calendar.FEBRUARY,
            "maret" to java.util.Calendar.MARCH,
            "mar" to java.util.Calendar.MARCH,
            "april" to java.util.Calendar.APRIL,
            "apr" to java.util.Calendar.APRIL,
            "mei" to java.util.Calendar.MAY,
            "juni" to java.util.Calendar.JUNE,
            "jun" to java.util.Calendar.JUNE,
            "juli" to java.util.Calendar.JULY,
            "jul" to java.util.Calendar.JULY,
            "agustus" to java.util.Calendar.AUGUST,
            "agu" to java.util.Calendar.AUGUST,
            "agt" to java.util.Calendar.AUGUST,
            "september" to java.util.Calendar.SEPTEMBER,
            "sep" to java.util.Calendar.SEPTEMBER,
            "sept" to java.util.Calendar.SEPTEMBER,
            "oktober" to java.util.Calendar.OCTOBER,
            "okt" to java.util.Calendar.OCTOBER,
            "november" to java.util.Calendar.NOVEMBER,
            "nov" to java.util.Calendar.NOVEMBER,
            "desember" to java.util.Calendar.DECEMBER,
            "des" to java.util.Calendar.DECEMBER,
        )

        private val WEEKDAY_MAP = mapOf(
            "senin" to java.util.Calendar.MONDAY,
            "selasa" to java.util.Calendar.TUESDAY,
            "rabu" to java.util.Calendar.WEDNESDAY,
            "kamis" to java.util.Calendar.THURSDAY,
            "jumat" to java.util.Calendar.FRIDAY,
            "jum'at" to java.util.Calendar.FRIDAY,
            "jumaat" to java.util.Calendar.FRIDAY,
            "sabtu" to java.util.Calendar.SATURDAY,
            "minggu" to java.util.Calendar.SUNDAY,
            "hari minggu" to java.util.Calendar.SUNDAY,
            "ahad" to java.util.Calendar.SUNDAY,
        )

        fun formatMinutesColon(totalMinutes: Int): String {
            val safe = totalMinutes.coerceIn(0, 24 * 60 - 1)
            return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
        }

        fun parseTimeToMinutes(raw: String?): Int? {
            if (raw.isNullOrBlank()) return null
            val m = TIME_REGEX.find(raw.trim()) ?: return null
            val h = m.groupValues[1].toIntOrNull() ?: return null
            val min = m.groupValues[2].toIntOrNull() ?: return null
            if (h !in 0..23 || min !in 0..59) return null
            return h * 60 + min
        }

        private fun buildCalendarMillis(
            year: Int,
            monthZeroBased: Int,
            day: Int,
            hour: Int,
            minute: Int,
        ): Long? {
            if (year !in 2000..2100 || monthZeroBased !in 0..11 || hour !in 0..23 || minute !in 0..59) return null
            val cal = java.util.Calendar.getInstance().apply {
                isLenient = false
                set(year, monthZeroBased, 1, hour, minute, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            if (day !in 1..maxDay) return null
            cal.set(java.util.Calendar.DAY_OF_MONTH, day)
            return cal.timeInMillis
        }

        fun parseDeadlineIso(raw: String?, nowMillis: Long = System.currentTimeMillis()): Pair<Long?, Boolean> {
            if (raw.isNullOrBlank()) return null to false
            val cleaned = raw.trim()
            val lower = cleaned.lowercase(Locale.US)
            if (lower in setOf("null", "none", "n/a", "tidak ada", "tanpa tenggat", "-")) {
                return null to false
            }

            ISO_DATE_TIME_REGEX.find(cleaned)?.let { m ->
                val y = m.groupValues[1].toIntOrNull()
                val mon = m.groupValues[2].toIntOrNull()
                val d = m.groupValues[3].toIntOrNull()
                val h = m.groupValues[4].toIntOrNull()
                val min = m.groupValues[5].toIntOrNull()
                if (y != null && mon != null && d != null && h != null && min != null) {
                    val millis = buildCalendarMillis(y, mon - 1, d, h, min)
                    if (millis != null) return millis to true
                }
            }

            DMY_DATE_TIME_REGEX.find(cleaned)?.let { m ->
                val d = m.groupValues[1].toIntOrNull()
                val mon = m.groupValues[2].toIntOrNull()
                val y = m.groupValues[3].toIntOrNull()
                val h = m.groupValues[4].toIntOrNull()
                val min = m.groupValues[5].toIntOrNull()
                if (y != null && mon != null && d != null && h != null && min != null) {
                    val millis = buildCalendarMillis(y, mon - 1, d, h, min)
                    if (millis != null) return millis to true
                }
            }

            ISO_DATE_ONLY_REGEX.find(cleaned)?.let { m ->
                val y = m.groupValues[1].toIntOrNull()
                val mon = m.groupValues[2].toIntOrNull()
                val d = m.groupValues[3].toIntOrNull()
                if (y != null && mon != null && d != null) {
                    val millis = buildCalendarMillis(y, mon - 1, d, 23, 59)
                    if (millis != null) return millis to false
                }
            }

            DMY_DATE_ONLY_REGEX.find(cleaned)?.let { m ->
                val d = m.groupValues[1].toIntOrNull()
                val mon = m.groupValues[2].toIntOrNull()
                val y = m.groupValues[3].toIntOrNull()
                if (y != null && mon != null && d != null) {
                    val millis = buildCalendarMillis(y, mon - 1, d, 23, 59)
                    if (millis != null) return millis to false
                }
            }

            return inferDeadlineFromIndonesianText(cleaned, nowMillis)
        }

        private fun adjustIndonesianHour(rawHour: Int, period: String?): Pair<Int, Boolean>? {
            if (rawHour !in 0..24) return null
            val p = period?.lowercase(Locale.US).orEmpty()
            var h = rawHour
            var forceMinute59 = false
            when (p) {
                "pagi" -> if (h == 12) h = 0
                "siang" -> if (h in 1..5) h += 12
                "sore" -> if (h in 1..11) h += 12
                "malam" -> when {
                    h in 1..11 -> h += 12
                    h == 12 -> {
                        h = 23
                        forceMinute59 = true
                    }
                }
            }
            if (h == 24) {
                h = 23
                forceMinute59 = true
            }
            if (h !in 0..23) return null
            return h to forceMinute59
        }

        /**
         * Fallback natural-language deadline parser for Bahasa Indonesia prompts
         * when the LLM omits or misformats `deadlineIso`.
         */
        fun inferDeadlineFromIndonesianText(
            rawText: String?,
            nowMillis: Long = System.currentTimeMillis(),
        ): Pair<Long?, Boolean> {
            if (rawText.isNullOrBlank()) return null to false
            val text = rawText.lowercase(Locale.forLanguageTag("id-ID"))
            if ("tanpa tenggat" in text || "hapus tenggat" in text || "kosongkan tenggat" in text) {
                return null to false
            }

            val baseCal = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }

            // 1. Parse explicit time (e.g. "jam 19.30", "pukul 08:00", "jam 7 malam", "20:00 WIB")
            var parsedTime: Pair<Int, Int>? = null
            ID_EXPLICIT_TIME_COLON_REGEX.findAll(text).forEach { match ->
                if (parsedTime != null) return@forEach
                val full = match.value
                val rawHour = match.groupValues[1].toIntOrNull() ?: return@forEach
                val rawMin = match.groupValues[2].toIntOrNull() ?: return@forEach
                val period = match.groupValues[3].takeIf { it.isNotBlank() }
                val hasKeywordOrColon = full.contains(':') ||
                    full.contains("jam") ||
                    full.contains("pukul") ||
                    full.contains("pkl") ||
                    period != null
                if (!hasKeywordOrColon) return@forEach
                if (rawMin !in 0..59) return@forEach
                val adjusted = adjustIndonesianHour(rawHour, period) ?: return@forEach
                val finalMin = if (adjusted.second) 59 else rawMin
                parsedTime = adjusted.first to finalMin
            }
            if (parsedTime == null) {
                ID_HOUR_ONLY_REGEX.find(text)?.let { match ->
                    val rawHour = match.groupValues[1].toIntOrNull() ?: return@let
                    val period = match.groupValues[2].takeIf { it.isNotBlank() }
                    val adjusted = adjustIndonesianHour(rawHour, period) ?: return@let
                    val finalMin = if (adjusted.second) 59 else 0
                    parsedTime = adjusted.first to finalMin
                }
            }

            // 2. Parse explicit or relative date
            var targetDateCal: java.util.Calendar? = null

            // 2a. Explicit Indonesian month name: "25 Desember", "3 Jan 2027"
            ID_MONTH_DATE_REGEX.find(text)?.let { m ->
                val day = m.groupValues[1].toIntOrNull()
                val month = MONTH_NAME_MAP[m.groupValues[2]]
                val year = m.groupValues[3].toIntOrNull() ?: baseCal.get(java.util.Calendar.YEAR)
                if (day != null && month != null) {
                    val cal = java.util.Calendar.getInstance().apply {
                        isLenient = false
                        set(year, month, 1, 0, 0, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }
                    val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                    if (day in 1..maxDay) {
                        cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                        if (m.groupValues[3].isBlank() && cal.timeInMillis < nowMillis - 30L * 86_400_000L) {
                            cal.add(java.util.Calendar.YEAR, 1)
                        }
                        targetDateCal = cal
                    }
                }
            }

            // 2b. Numeric dd/MM or dd/MM/yyyy
            if (targetDateCal == null) {
                ID_NUMERIC_DATE_REGEX.findAll(text).forEach { m ->
                    if (targetDateCal != null) return@forEach
                    val day = m.groupValues[1].toIntOrNull() ?: return@forEach
                    val month = m.groupValues[2].toIntOrNull() ?: return@forEach
                    val rawYear = m.groupValues[3]
                    if (day !in 1..31 || month !in 1..12) return@forEach
                    val year = when (rawYear.length) {
                        4 -> rawYear.toIntOrNull() ?: baseCal.get(java.util.Calendar.YEAR)
                        2 -> 2000 + (rawYear.toIntOrNull() ?: return@forEach)
                        else -> baseCal.get(java.util.Calendar.YEAR)
                    }
                    val cal = java.util.Calendar.getInstance().apply {
                        isLenient = false
                        set(year, month - 1, 1, 0, 0, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }
                    val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                    if (day in 1..maxDay) {
                        cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                        if (rawYear.isBlank() && cal.timeInMillis < nowMillis - 30L * 86_400_000L) {
                            cal.add(java.util.Calendar.YEAR, 1)
                        }
                        targetDateCal = cal
                    }
                }
            }

            // 2c. Relative words & weekdays
            if (targetDateCal == null) {
                when {
                    Regex("\\b(besok\\s+lusa|lusa)\\b").containsMatchIn(text) -> {
                        targetDateCal = (baseCal.clone() as java.util.Calendar).apply {
                            add(java.util.Calendar.DAY_OF_YEAR, 2)
                        }
                    }
                    Regex("\\b(besok|esok)\\b").containsMatchIn(text) -> {
                        targetDateCal = (baseCal.clone() as java.util.Calendar).apply {
                            add(java.util.Calendar.DAY_OF_YEAR, 1)
                        }
                    }
                    Regex("\\b(hari\\s+ini|malam\\s+ini|nanti\\s+malam|sore\\s+ini|siang\\s+ini|pagi\\s+ini)\\b").containsMatchIn(text) -> {
                        targetDateCal = (baseCal.clone() as java.util.Calendar)
                    }
                    ID_DAYS_FROM_NOW_REGEX.containsMatchIn(text) -> {
                        val days = ID_DAYS_FROM_NOW_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()
                        if (days != null && days in 0..365) {
                            targetDateCal = (baseCal.clone() as java.util.Calendar).apply {
                                add(java.util.Calendar.DAY_OF_YEAR, days)
                            }
                        }
                    }
                    else -> {
                        val weekdayMatch = ID_WEEKDAY_REGEX.find(text)
                        if (weekdayMatch != null) {
                            val dayToken = weekdayMatch.groupValues[1]
                            val modifier = weekdayMatch.groupValues[2]
                            if (dayToken == "minggu" && (modifier == "depan" || modifier == "berikutnya")) {
                                targetDateCal = (baseCal.clone() as java.util.Calendar).apply {
                                    add(java.util.Calendar.DAY_OF_YEAR, 7)
                                }
                            } else {
                                val targetDow = WEEKDAY_MAP[dayToken]
                                if (targetDow != null) {
                                    val currentDow = baseCal.get(java.util.Calendar.DAY_OF_WEEK)
                                    var diff = (targetDow - currentDow + 7) % 7
                                    if (diff == 0 && (modifier == "depan" || modifier == "berikutnya")) {
                                        diff = 7
                                    }
                                    targetDateCal = (baseCal.clone() as java.util.Calendar).apply {
                                        add(java.util.Calendar.DAY_OF_YEAR, diff)
                                    }
                                }
                            }
                        } else if (Regex("\\b(minggu|pekan)\\s+(depan|berikutnya)\\b").containsMatchIn(text)) {
                            targetDateCal = (baseCal.clone() as java.util.Calendar).apply {
                                add(java.util.Calendar.DAY_OF_YEAR, 7)
                            }
                        } else {
                            ID_TANGGAL_DAY_REGEX.find(text)?.let { m ->
                                val day = m.groupValues[1].toIntOrNull()
                                if (day != null && day in 1..31) {
                                    val cal = (baseCal.clone() as java.util.Calendar)
                                    val todayDom = cal.get(java.util.Calendar.DAY_OF_MONTH)
                                    if (day < todayDom) {
                                        cal.add(java.util.Calendar.MONTH, 1)
                                    }
                                    val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                                    if (day <= maxDay) {
                                        cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                                        targetDateCal = cal
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (targetDateCal == null && parsedTime == null) {
                return null to false
            }

            val finalCal = targetDateCal ?: (baseCal.clone() as java.util.Calendar)
            val resolvedTime = parsedTime
            val hasTime = resolvedTime != null
            if (resolvedTime != null) {
                finalCal.set(java.util.Calendar.HOUR_OF_DAY, resolvedTime.first)
                finalCal.set(java.util.Calendar.MINUTE, resolvedTime.second)
                if (targetDateCal == null && finalCal.timeInMillis < nowMillis - 60_000L) {
                    finalCal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
            } else {
                finalCal.set(java.util.Calendar.HOUR_OF_DAY, 23)
                finalCal.set(java.util.Calendar.MINUTE, 59)
            }
            finalCal.set(java.util.Calendar.SECOND, 0)
            finalCal.set(java.util.Calendar.MILLISECOND, 0)
            return finalCal.timeInMillis to hasTime
        }
    }
}
