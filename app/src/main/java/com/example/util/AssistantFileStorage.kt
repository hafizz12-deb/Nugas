package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

data class AssistantFileAttachment(
    val localPath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isImage: Boolean,
)

sealed interface PreparedGeminiFile {
    data class InlineBytes(
        val bytes: ByteArray,
        val mimeType: String,
        val displayName: String,
    ) : PreparedGeminiFile

    data class ExtractedText(
        val text: String,
        val displayName: String,
    ) : PreparedGeminiFile
}

/**
 * Handles importing user-picked files (images, PDF, DOCX, PPTX, TXT/CSV/JSON, audio)
 * into app-private storage and preparing them for Firebase AI Logic (`InlineDataPart` or text).
 */
object AssistantFileStorage {

    private const val FILES_DIR = "assistant_files"
    private const val MAX_FILE_BYTES = 15L * 1024L * 1024L // Safe margin under Gemini's 20 MB inline limit
    private const val MAX_TEXT_CHARS = 60_000

    private val SUPPORTED_TEXT_EXTENSIONS = setOf(
        "txt", "md", "markdown", "csv", "tsv", "json", "xml", "html", "htm",
        "kt", "java", "py", "js", "ts", "css", "sql", "yaml", "yml", "log",
    )

    private val MIME_BY_EXTENSION = mapOf(
        "pdf" to "application/pdf",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "txt" to "text/plain",
        "md" to "text/markdown",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml",
        "html" to "text/html",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "m4a" to "audio/mp4",
        "ogg" to "audio/ogg",
        "aac" to "audio/aac",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
    )

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
    ): Result<AssistantFileAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawName = queryDisplayName(context, uri) ?: "lampiran_${System.currentTimeMillis()}"
            val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
            val detectedMime = resolver.getType(uri)?.lowercase(Locale.US).orEmpty()
            val resolvedMime = when {
                detectedMime.isNotBlank() && detectedMime != "application/octet-stream" -> detectedMime
                ext in MIME_BY_EXTENSION -> MIME_BY_EXTENSION.getValue(ext)
                ext in SUPPORTED_TEXT_EXTENSIONS -> "text/plain"
                else -> detectedMime.ifBlank { "application/octet-stream" }
            }

            if (resolvedMime.startsWith("image/")) {
                val savedPhotoPath = TaskPhotoStorage.saveFromUri(context, uri)
                    ?: throw IllegalArgumentException("Gagal membaca gambar. Coba pilih foto lain (maks. 20 MB).")
                val savedFile = File(savedPhotoPath)
                return@runCatching AssistantFileAttachment(
                    localPath = savedPhotoPath,
                    displayName = rawName,
                    mimeType = "image/jpeg",
                    sizeBytes = savedFile.length(),
                    isImage = true,
                )
            }

            val isSupportedNonImage = isSupportedDocumentOrAudio(resolvedMime, ext)
            if (!isSupportedNonImage) {
                throw IllegalArgumentException(
                    "Format file belum didukung. Gunakan PDF, DOCX, PPTX, TXT/CSV/JSON, audio, atau foto.",
                )
            }

            val dir = File(context.filesDir, FILES_DIR).apply { if (!exists()) mkdirs() }
            val safeExt = ext.takeIf { it.isNotBlank() && it.length <= 8 } ?: "bin"
            val destFile = File(dir, "file_${UUID.randomUUID()}.$safeExt")

            try {
                var total = 0L
                val buf = ByteArray(16 * 1024)
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_FILE_BYTES) {
                                throw IllegalArgumentException("Ukuran file melebihi batas 15 MB.")
                            }
                            output.write(buf, 0, read)
                        }
                    }
                } ?: throw IllegalArgumentException("Tidak dapat membuka file yang dipilih.")

                if (!destFile.exists() || destFile.length() == 0L) {
                    throw IllegalArgumentException("File kosong atau gagal dibaca.")
                }

                // Quick sanity parse for DOCX/PPTX so broken archives surface right away.
                if (isDocx(resolvedMime, ext) || isPptx(resolvedMime, ext)) {
                    val extracted = extractOfficeXmlText(destFile.readBytes(), isPptx = isPptx(resolvedMime, ext))
                    if (extracted.isBlank()) {
                        throw IllegalArgumentException("Tidak ada teks yang bisa dibaca dari dokumen tersebut.")
                    }
                }

                AssistantFileAttachment(
                    localPath = destFile.absolutePath,
                    displayName = rawName,
                    mimeType = resolvedMime,
                    sizeBytes = destFile.length(),
                    isImage = false,
                )
            } catch (t: Throwable) {
                runCatching { destFile.delete() }
                throw t
            }
        }
    }

    suspend fun prepareForGemini(attachment: AssistantFileAttachment): PreparedGeminiFile? =
        withContext(Dispatchers.IO) {
            if (attachment.isImage) return@withContext null
            val file = File(attachment.localPath)
            if (!file.exists() || !file.canRead()) return@withContext null
            val ext = attachment.displayName.substringAfterLast('.', "").lowercase(Locale.US)
            val mime = attachment.mimeType.lowercase(Locale.US)

            when {
                mime == "application/pdf" || ext == "pdf" -> {
                    val bytes = file.readBytes()
                    PreparedGeminiFile.InlineBytes(bytes, "application/pdf", attachment.displayName)
                }
                mime.startsWith("audio/") -> {
                    val bytes = file.readBytes()
                    PreparedGeminiFile.InlineBytes(bytes, mime, attachment.displayName)
                }
                isDocx(mime, ext) -> {
                    val text = extractOfficeXmlText(file.readBytes(), isPptx = false)
                        .take(MAX_TEXT_CHARS)
                    PreparedGeminiFile.ExtractedText(text, attachment.displayName)
                }
                isPptx(mime, ext) -> {
                    val text = extractOfficeXmlText(file.readBytes(), isPptx = true)
                        .take(MAX_TEXT_CHARS)
                    PreparedGeminiFile.ExtractedText(text, attachment.displayName)
                }
                mime.startsWith("text/") || mime == "application/json" || mime == "application/xml" || ext in SUPPORTED_TEXT_EXTENSIONS -> {
                    val raw = file.readText(Charsets.UTF_8).take(MAX_TEXT_CHARS)
                    PreparedGeminiFile.ExtractedText(raw, attachment.displayName)
                }
                else -> null
            }
        }

    fun deleteIfInternal(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        val dir = File(context.filesDir, FILES_DIR)
        val file = File(path)
        if (file.parentFile?.absolutePath == dir.absolutePath) {
            runCatching { file.delete() }
        } else {
            TaskPhotoStorage.deleteIfInternal(context, path)
        }
    }

    private fun isSupportedDocumentOrAudio(mime: String, ext: String): Boolean {
        return mime == "application/pdf" ||
            ext == "pdf" ||
            isDocx(mime, ext) ||
            isPptx(mime, ext) ||
            mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml" ||
            mime.startsWith("audio/") ||
            ext in SUPPORTED_TEXT_EXTENSIONS
    }

    private fun isDocx(mime: String, ext: String): Boolean =
        ext == "docx" || mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    private fun isPptx(mime: String, ext: String): Boolean =
        ext == "pptx" || mime == "application/vnd.openxmlformats-officedocument.presentationml.presentation"

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx)?.trim()?.takeIf { it.isNotEmpty() } else null
                } else null
            }
        }.getOrNull()
    }

    private fun extractOfficeXmlText(bytes: ByteArray, isPptx: Boolean): String {
        val parts = mutableListOf<Pair<String, String>>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name
                val matches = if (isPptx) {
                    name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
                } else {
                    name == "word/document.xml"
                }
                if (matches) {
                    val xmlBytes = zis.readBytes()
                    val text = parseWordOrSlideXml(xmlBytes)
                    if (text.isNotBlank()) {
                        parts.add(name to text)
                    }
                }
                zis.closeEntry()
            }
        }
        return if (isPptx) {
            parts.sortedBy { it.first }.mapIndexed { idx, (_, text) ->
                "--- Slide ${idx + 1} ---\n$text"
            }.joinToString("\n\n")
        } else {
            parts.joinToString("\n\n") { it.second }
        }
    }

    private fun parseWordOrSlideXml(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        var event = parser.eventType
        var insideTextTag = false
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    if (tag == "w:t" || tag == "a:t" || tag == "t") {
                        insideTextTag = true
                    } else if (tag == "w:tab") {
                        sb.append(' ')
                    } else if (tag == "w:br") {
                        sb.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideTextTag) {
                        sb.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name
                    if (tag == "w:t" || tag == "a:t" || tag == "t") {
                        insideTextTag = false
                    } else if (tag == "w:p" || tag == "a:p" || tag == "p") {
                        if (sb.isNotEmpty() && !sb.endsWith("\n")) {
                            sb.append('\n')
                        }
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString().trim()
    }
}
