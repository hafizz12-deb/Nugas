package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.TaskQuiz
import com.example.data.local.SubjectEntity
import com.example.data.local.TaskWithMembers
import com.example.ui.components.HairlineRule
import com.example.ui.components.LocalTaskPhoto
import com.example.ui.components.MonoEyebrow
import com.example.ui.components.QuizAttemptState
import com.example.ui.components.QuizBuilderDialog
import com.example.ui.components.TaskPhotoLightboxDialog
import com.example.ui.theme.JejakThemeTokens
import com.example.util.AssistantFileAttachment
import com.example.util.AssistantFileStorage
import com.example.util.TaskPhotoStorage
import kotlinx.coroutines.launch
import java.io.File

data class AssistantChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val actionSummaries: List<String> = emptyList(),
    val photoPath: String? = null,
    val fileName: String? = null,
    val fileSizeLabel: String? = null,
    val taskTitleBadge: String? = null,
    val quiz: TaskQuiz? = null,
    val isError: Boolean = false,
    val debugTokenToCopy: String? = null,
    val copyButtonLabel: String? = null,
)

private val quickSuggestions = listOf(
    "Tambah jadwal Senin: Matematika 07.00–08.30, istirahat 08.30–08.50",
    "Ubah seragam Rabu jadi Batik dan uang kas Jumat Rp 5.000",
    "Buat kuis berdasarkan tugas 01",
    "Besok pelajaran apa saja dan bawa buku apa?",
)

private val solverSuggestions = listOf(
    "Bantu jelaskan & selesaikan soal di foto ini",
    "Buatkan langkah pengerjaan bertahap",
    "Bantu rangkum poin penting tugas ini",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    messages: List<AssistantChatMessage>,
    isLoading: Boolean,
    isDarkMode: Boolean,
    allTasks: List<TaskWithMembers>,
    subjects: List<SubjectEntity>,
    attachedTask: TaskWithMembers?,
    quizAttempts: Map<Long, QuizAttemptState>,
    onToggleTheme: () -> Unit,
    onAttachTask: (Long) -> Unit,
    onClearAttachedTask: () -> Unit,
    onClearChat: () -> Unit,
    onSendMessage: (text: String, photoPath: String?, attachedFile: AssistantFileAttachment?) -> Unit,
    onGenerateQuiz: (topicPrompt: String, questionCount: Int) -> Unit,
    onOpenQuiz: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = JejakThemeTokens.colors
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }
    val attachedTaskSubject = attachedTask?.task?.subjectId?.let { subjectsById[it] }
    val activeTasks = remember(allTasks) { allTasks.filter { !it.task.isCompleted } }

    var input by remember { mutableStateOf(TextFieldValue("")) }
    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFileMime by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFileSize by rememberSaveable { mutableStateOf(0L) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var isPickingPhoto by remember { mutableStateOf(false) }
    var photoPickerError by remember { mutableStateOf<String?>(null) }
    var showPhotoSourceMenu by remember { mutableStateOf(false) }

    fun clearPendingFile(deleteInternal: Boolean) {
        val old = pendingFilePath
        pendingFilePath = null
        pendingFileName = null
        pendingFileMime = null
        pendingFileSize = 0L
        if (deleteInternal && !old.isNullOrBlank()) {
            AssistantFileStorage.deleteIfInternal(context, old)
        }
    }
    var lightboxPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showTaskPicker by remember { mutableStateOf(false) }
    var showQuizBuilder by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var speechPrefix by remember { mutableStateOf("") }
    var hadSpeechPartial by remember { mutableStateOf(false) }
    val speechRecognizerHolder = remember { mutableStateOf<SpeechRecognizer?>(null) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                speechRecognizerHolder.value?.cancel()
                speechRecognizerHolder.value?.destroy()
            }
            speechRecognizerHolder.value = null
        }
    }

    val speechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        isListening = false
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (spoken.isNotEmpty()) {
            val merged = if (speechPrefix.isBlank()) spoken else "${speechPrefix.trimEnd()} $spoken"
            input = TextFieldValue(text = merged, selection = TextRange(merged.length))
            photoPickerError = null
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun launchSystemSpeechDialog() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ucapkan perintah atau pertanyaanmu...")
        }
        runCatching {
            speechPrefix = input.text
            isListening = true
            photoPickerError = null
            speechIntentLauncher.launch(intent)
        }.onFailure {
            isListening = false
            photoPickerError = "Layanan pengenal suara tidak tersedia di perangkat ini."
        }
    }

    fun stopListening() {
        runCatching { speechRecognizerHolder.value?.stopListening() }
        isListening = false
    }

    fun startInlineSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            launchSystemSpeechDialog()
            return
        }
        photoPickerError = null
        speechPrefix = input.text
        hadSpeechPartial = false

        runCatching {
            speechRecognizerHolder.value?.cancel()
            speechRecognizerHolder.value?.destroy()
        }

        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (recognizer == null) {
            launchSystemSpeechDialog()
            return
        }
        speechRecognizerHolder.value = recognizer
        recognizer.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }

                override fun onBeginningOfSpeech() {
                    isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    if (error == SpeechRecognizer.ERROR_NO_MATCH && hadSpeechPartial) {
                        return
                    }
                    photoPickerError = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Suara belum terdengar jelas. Coba ucapkan lebih dekat ke mikrofon."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Izin mikrofon diperlukan untuk merekam suara."
                        SpeechRecognizer.ERROR_AUDIO,
                        SpeechRecognizer.ERROR_CLIENT ->
                            "Mikrofon sedang sibuk atau gagal diakses. Coba ulangi."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Koneksi internet diperlukan untuk mengenali suara."
                        else -> "Pengenalan suara terhenti. Silakan coba lagi."
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (spoken.isNotEmpty()) {
                        val merged = if (speechPrefix.isBlank()) spoken else "${speechPrefix.trimEnd()} $spoken"
                        input = TextFieldValue(text = merged, selection = TextRange(merged.length))
                        runCatching { focusRequester.requestFocus() }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        hadSpeechPartial = true
                        val merged = if (speechPrefix.isBlank()) partial else "${speechPrefix.trimEnd()} $partial"
                        input = TextFieldValue(text = merged, selection = TextRange(merged.length))
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            isListening = true
            recognizer.startListening(intent)
        }.onFailure {
            isListening = false
            launchSystemSpeechDialog()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted: Boolean ->
        if (granted) {
            startInlineSpeechRecognition()
        } else {
            val hasSpeechActivity = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .resolveActivity(context.packageManager) != null
            if (hasSpeechActivity) {
                launchSystemSpeechDialog()
            } else {
                photoPickerError = "Izin mikrofon ditolak. Aktifkan izin mikrofon di pengaturan perangkat untuk menggunakan fitur suara."
            }
        }
    }

    fun toggleVoiceInput() {
        if (isListening) {
            stopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startInlineSpeechRecognition()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            isPickingPhoto = true
            photoPickerError = null
            scope.launch {
                val saved = TaskPhotoStorage.saveFromUri(context, uri)
                if (saved != null) {
                    clearPendingFile(deleteInternal = true)
                    val prev = pendingPhotoPath
                    pendingPhotoPath = saved
                    if (prev != null && prev != attachedTask?.task?.photoPath) {
                        TaskPhotoStorage.deleteIfInternal(context, prev)
                    }
                } else {
                    photoPickerError = "Gagal membaca gambar dari galeri. Coba pilih foto lain (maks. 20 MB)."
                }
                isPickingPhoto = false
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            isPickingPhoto = true
            photoPickerError = null
            scope.launch {
                AssistantFileStorage.importFromUri(context, uri)
                    .onSuccess { attachment ->
                        if (attachment.isImage) {
                            clearPendingFile(deleteInternal = true)
                            val prev = pendingPhotoPath
                            pendingPhotoPath = attachment.localPath
                            if (prev != null && prev != attachedTask?.task?.photoPath) {
                                TaskPhotoStorage.deleteIfInternal(context, prev)
                            }
                        } else {
                            val prevPhoto = pendingPhotoPath
                            pendingPhotoPath = null
                            if (prevPhoto != null && prevPhoto != attachedTask?.task?.photoPath) {
                                TaskPhotoStorage.deleteIfInternal(context, prevPhoto)
                            }
                            val prevFile = pendingFilePath
                            pendingFilePath = attachment.localPath
                            pendingFileName = attachment.displayName
                            pendingFileMime = attachment.mimeType
                            pendingFileSize = attachment.sizeBytes
                            if (prevFile != null && prevFile != attachment.localPath) {
                                AssistantFileStorage.deleteIfInternal(context, prevFile)
                            }
                        }
                    }
                    .onFailure { err ->
                        photoPickerError = err.message ?: "Gagal membaca file yang dipilih."
                    }
                isPickingPhoto = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success: Boolean ->
        val path = pendingCameraPath
        pendingCameraPath = null
        val file = path?.let { File(it) }
        if (success && file != null && file.exists()) {
            isPickingPhoto = true
            photoPickerError = null
            scope.launch {
                val saved = TaskPhotoStorage.saveFromCameraFile(context, file)
                if (saved != null) {
                    clearPendingFile(deleteInternal = true)
                    val prev = pendingPhotoPath
                    pendingPhotoPath = saved
                    if (prev != null && prev != attachedTask?.task?.photoPath) {
                        TaskPhotoStorage.deleteIfInternal(context, prev)
                    }
                } else {
                    photoPickerError = "Gagal memproses foto kamera. Silakan coba ulang."
                }
                isPickingPhoto = false
            }
        } else {
            runCatching { file?.delete() }
        }
    }

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }

    val effectivePhotoPath = pendingPhotoPath ?: attachedTask?.task?.photoPath
    val hasPendingFile = !pendingFilePath.isNullOrBlank() && !pendingFileName.isNullOrBlank()
    val canSend = (input.text.isNotBlank() || !effectivePhotoPath.isNullOrBlank() || hasPendingFile) &&
        !isLoading && !isPickingPhoto

    fun send(overrideText: String? = null) {
        if (isListening) stopListening()
        val text = (overrideText ?: input.text).trim()
        if ((text.isEmpty() && effectivePhotoPath.isNullOrBlank() && !hasPendingFile) || isLoading || isPickingPhoto) return
        val photoToSend = pendingPhotoPath
        val fileToSend = if (hasPendingFile) {
            AssistantFileAttachment(
                localPath = pendingFilePath!!,
                displayName = pendingFileName!!,
                mimeType = pendingFileMime ?: "application/octet-stream",
                sizeBytes = pendingFileSize,
                isImage = false,
            )
        } else {
            null
        }
        if (overrideText == null) input = TextFieldValue("")
        pendingPhotoPath = null
        clearPendingFile(deleteInternal = false)
        photoPickerError = null
        onSendMessage(text, photoToSend, fileToSend)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Editorial Top-Level Masthead
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(
                    text = if (attachedTask != null) "Tutor & kuis tugas" else "Asisten pintar",
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("assistant_clear_chat_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "Bersihkan obrolan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("assistant_theme_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.action_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Asisten",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp, end = 8.dp),
                ) {
                    // Quick Quiz Builder Pill
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.brassContainer.copy(alpha = 0.72f))
                            .border(1.dp, ext.brass.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable(enabled = !isLoading) { showQuizBuilder = true }
                            .padding(horizontal = 12.dp)
                            .testTag("assistant_open_quiz_builder_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Quiz,
                            contentDescription = null,
                            tint = ext.brass,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Buat kuis",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Action Chips: Attach existing task (plain Row avoids LazyRow measure overhead)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (attachedTask != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                        )
                        .border(
                            1.dp,
                            if (attachedTask != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else ext.hairline,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { showTaskPicker = true }
                        .padding(horizontal = 12.dp)
                        .testTag("assistant_pick_task_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        tint = if (attachedTask != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = attachedTask?.task?.title ?: "Hubungkan tugas",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (attachedTask != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (attachedTask != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                            .clickable { onClearAttachedTask() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Lepas tugas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        HairlineRule()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = if (attachedTask != null) {
                                "Siap belajar & latihan soal."
                            } else {
                                "Tanya, atur tugas, atau buat kuis."
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (attachedTask != null) {
                                "Terhubung ke \"${attachedTask.task.title}\". Minta penjelasan langkah demi langkah atau langsung buat latihan soal pilihan ganda."
                            } else {
                                "Atur tugas, edit jadwal pelajaran, seragam, piket, kas, kehadiran & ujian lewat chat, atau unggah foto & file materi/jadwal."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Feature Card: Latihan soal
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ext.brassContainer.copy(alpha = 0.28f))
                                .border(1.dp, ext.brass.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .clickable(enabled = !isLoading) { showQuizBuilder = true }
                                .padding(16.dp)
                                .testTag("empty_create_quiz_card"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.brass.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Quiz,
                                    contentDescription = null,
                                    tint = ext.brass,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                MonoEyebrow(text = "Latihan soal", color = ext.brass)
                                Text(
                                    text = if (attachedTask != null) {
                                        "Buat kuis dari \"${attachedTask.task.title}\""
                                    } else {
                                        "Latihan soal pilihan ganda otomatis"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Pilih jawaban langsung tanpa mengetik + evaluasi tiap soal.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = ext.brass,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        MonoEyebrow(
                            text = if (attachedTask != null) "Pertanyaan cepat" else "Contoh perintah",
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Ketuk untuk menyalin ke kotak chat agar bisa kamu edit dulu.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val chips = if (attachedTask != null) solverSuggestions else quickSuggestions
                            chips.forEachIndexed { idx, sample ->
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                                        .clickable {
                                            input = TextFieldValue(
                                                text = sample,
                                                selection = TextRange(sample.length),
                                            )
                                            runCatching { focusRequester.requestFocus() }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("assistant_template_chip_$idx"),
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(
                items = messages,
                key = { it.id },
                contentType = { msg -> if (msg.quiz != null) "quiz_msg" else if (msg.isUser) "user_msg" else "ai_msg" },
            ) { msg ->
                ChatBubble(
                    msg = msg,
                    quizAttempt = msg.quiz?.let { quizAttempts[it.id] },
                    onOpenQuiz = onOpenQuiz,
                    onOpenPhoto = { path, title -> lightboxPhoto = path to title },
                )
            }

            if (isLoading) {
                item(key = "loading_indicator") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 6.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Asisten sedang menyiapkan jawaban...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Context Banner (linked task, pending photo, and/or pending file)
        if (attachedTask != null || pendingPhotoPath != null || hasPendingFile) {
            HairlineRule()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .background(ext.brassContainer.copy(alpha = 0.24f))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("assistant_attached_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val thumbPath = pendingPhotoPath ?: attachedTask?.task?.photoPath
                if (hasPendingFile) {
                    val isPdf = pendingFileMime == "application/pdf" ||
                        pendingFileName.orEmpty().endsWith(".pdf", ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ext.brassContainer.copy(alpha = 0.72f))
                            .border(1.dp, ext.brass.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                            contentDescription = "File terlampir",
                            tint = ext.brass,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else if (!thumbPath.isNullOrBlank()) {
                    LocalTaskPhoto(
                        photoPath = thumbPath,
                        contentDescription = "Foto terlampir",
                        contentScale = ContentScale.Crop,
                        maxDimension = 120,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, ext.brass.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .clickable {
                                lightboxPhoto = thumbPath to (attachedTask?.task?.title ?: "Lampiran foto")
                            },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ext.brassContainer.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = ext.brass,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (attachedTaskSubject != null && !hasPendingFile) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(attachedTaskSubject.colorHex)),
                            )
                        }
                        MonoEyebrow(
                            text = when {
                                hasPendingFile -> "File terlampir"
                                pendingPhotoPath != null -> "Foto tambahan terlampir"
                                else -> "Terhubung ke tugas"
                            },
                            color = ext.brass,
                        )
                    }
                    Text(
                        text = if (hasPendingFile) {
                            "${pendingFileName.orEmpty()} · ${AssistantFileStorage.formatFileSize(pendingFileSize)}"
                        } else {
                            attachedTask?.task?.title ?: "Siap dianalisis bersama pesanmu"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        when {
                            hasPendingFile -> clearPendingFile(deleteInternal = true)
                            pendingPhotoPath != null -> {
                                val old = pendingPhotoPath
                                pendingPhotoPath = null
                                if (old != attachedTask?.task?.photoPath) {
                                    TaskPhotoStorage.deleteIfInternal(context, old)
                                }
                            }
                            else -> onClearAttachedTask()
                        }
                    },
                    modifier = Modifier.testTag("assistant_detach_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Lepaskan lampiran",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (photoPickerError != null) {
            HairlineRule()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .background(ext.dangerContainer)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = ext.danger,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = photoPickerError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { photoPickerError = null }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup peringatan foto",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (isListening) {
            HairlineRule()
            val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(650),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "voice_alpha",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("assistant_listening_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha)),
                )
                Text(
                    text = "Mendengarkan suaramu (Bahasa Indonesia)...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { stopListening() },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(
                        text = "Selesai",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        HairlineRule()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box {
                IconButton(
                    onClick = { showPhotoSourceMenu = true },
                    enabled = !isLoading && !isPickingPhoto,
                    modifier = Modifier.testTag("assistant_attach_photo_button"),
                ) {
                    if (isPickingPhoto) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Lampirkan file atau foto",
                            tint = if (pendingPhotoPath != null || hasPendingFile) ext.brass else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                DropdownMenu(
                    expanded = showPhotoSourceMenu,
                    onDismissRequest = { showPhotoSourceMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    DropdownMenuItem(
                        text = { Text("Unggah dokumen / file") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            showPhotoSourceMenu = false
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "text/*",
                                    "application/json",
                                    "audio/*",
                                    "image/*",
                                ),
                            )
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Pilih foto dari galeri") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            showPhotoSourceMenu = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Ambil foto kamera") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            showPhotoSourceMenu = false
                            runCatching {
                                val (file, uri) = TaskPhotoStorage.createCameraCaptureUri(context)
                                pendingCameraPath = file.absolutePath
                                cameraLauncher.launch(uri)
                            }.onFailure {
                                photoPickerError = "Kamera tidak tersedia di perangkat ini."
                            }
                        },
                    )
                }
            }
            IconButton(
                onClick = { toggleVoiceInput() },
                enabled = !isLoading && !isPickingPhoto,
                modifier = Modifier.testTag("assistant_mic_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) MaterialTheme.colorScheme.primary
                            else Color.Transparent,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(
                            if (isListening) R.string.action_stop_voice else R.string.action_voice_input,
                        ),
                        tint = if (isListening) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = {
                    Text(
                        when {
                            isListening -> "Mendengarkan suara..."
                            attachedTask != null -> "Tanya tentang tugas ini..."
                            else -> "Ketik atau rekam suara..."
                        },
                    )
                },
                singleLine = false,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = { send() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.hairline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .testTag("assistant_message_input"),
            )
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSend) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .clickable(enabled = canSend) { send() }
                    .testTag("assistant_send_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Kirim pesan",
                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (showTaskPicker) {
        AssistantTaskPickerDialog(
            tasks = activeTasks,
            subjectsById = subjectsById,
            selectedTaskId = attachedTask?.task?.id,
            onSelect = { id ->
                if (id == null) onClearAttachedTask() else onAttachTask(id)
                showTaskPicker = false
            },
            onDismiss = { showTaskPicker = false },
        )
    }

    if (showQuizBuilder) {
        QuizBuilderDialog(
            attachedTask = attachedTask,
            attachedSubjectName = attachedTaskSubject?.name,
            onConfirm = { topic, count ->
                showQuizBuilder = false
                onGenerateQuiz(topic, count)
            },
            onDismiss = { showQuizBuilder = false },
        )
    }

    lightboxPhoto?.let { (path, title) ->
        TaskPhotoLightboxDialog(
            photoPath = path,
            title = title,
            onDismiss = { lightboxPhoto = null },
        )
    }
}

@Composable
private fun AssistantTaskPickerDialog(
    tasks: List<TaskWithMembers>,
    subjectsById: Map<Long, SubjectEntity>,
    selectedTaskId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Column {
                MonoEyebrow(text = "Konteks belajar", color = MaterialTheme.colorScheme.primary)
                Text("Pilih tugas", style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            if (tasks.isEmpty()) {
                Text(
                    text = "Belum ada tugas aktif. Anda tetap bisa membuat kuis dengan mengetik nama materi langsung.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    if (selectedTaskId != null) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelect(null) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Tanpa konteks tugas",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HairlineRule()
                        }
                    }
                    itemsIndexed(
                        items = tasks,
                        key = { _, it -> it.task.id },
                        contentType = { _, _ -> "picker_task" },
                    ) { index, item ->
                        val taskNumber = (index + 1).toString().padStart(2, '0')
                        val subj = item.task.subjectId?.let { subjectsById[it] }
                        val selected = selectedTaskId == item.task.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onSelect(item.task.id) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = taskNumber,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.inkSubtle,
                                modifier = Modifier.width(24.dp),
                            )
                            if (subj != null) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(subj.colorHex)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, ext.hairline, CircleShape),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (subj != null || !item.task.photoPath.isNullOrBlank()) {
                                    Text(
                                        text = buildString {
                                            if (subj != null) append(subj.name)
                                            if (!item.task.photoPath.isNullOrBlank()) {
                                                if (isNotEmpty()) append(" · ")
                                                append("Ada foto")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Terpilih",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        HairlineRule()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
private fun ChatBubble(
    msg: AssistantChatMessage,
    quizAttempt: QuizAttemptState?,
    onOpenQuiz: (Long) -> Unit,
    onOpenPhoto: (path: String, title: String) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val align = if (msg.isUser) Alignment.End else Alignment.Start
    val bg = when {
        msg.isError -> ext.dangerContainer
        msg.isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = when {
        msg.isError -> ext.danger.copy(alpha = 0.5f)
        msg.isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> ext.hairline
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (!msg.taskTitleBadge.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        tint = ext.brass,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = msg.taskTitleBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.brass,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            if (!msg.photoPath.isNullOrBlank()) {
                LocalTaskPhoto(
                    photoPath = msg.photoPath,
                    contentDescription = "Foto yang dikirim",
                    contentScale = ContentScale.Crop,
                    maxDimension = 720,
                    showSpinner = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                        .clickable {
                            onOpenPhoto(msg.photoPath, msg.taskTitleBadge ?: "Lampiran foto")
                        },
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (!msg.fileName.isNullOrBlank()) {
                val isPdf = msg.fileName.endsWith(".pdf", ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ext.brass.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isPdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                        contentDescription = null,
                        tint = ext.brass,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = msg.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!msg.fileSizeLabel.isNullOrBlank()) {
                            Text(
                                text = msg.fileSizeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (msg.isError) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ext.danger,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Gagal memproses",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.danger,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            if (!msg.debugTokenToCopy.isNullOrBlank()) {
                val clipboardManager = LocalClipboardManager.current
                var tokenCopied by remember(msg.id) { mutableStateOf(false) }
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ext.danger.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = msg.debugTokenToCopy,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(msg.debugTokenToCopy))
                            tokenCopied = true
                        },
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("copy_appcheck_token_button"),
                    ) {
                        Icon(
                            imageVector = if (tokenCopied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (tokenCopied) "Tersalin" else (msg.copyButtonLabel ?: "Salin token debug"),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            if (msg.quiz != null) {
                Spacer(modifier = Modifier.height(12.dp))
                QuizMessageCard(
                    quiz = msg.quiz,
                    attempt = quizAttempt ?: QuizAttemptState(),
                    onOpen = { onOpenQuiz(msg.quiz.id) },
                )
            }

            if (msg.actionSummaries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HairlineRule()
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    msg.actionSummaries.forEach { summary ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ext.sage,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.sage,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizMessageCard(
    quiz: TaskQuiz,
    attempt: QuizAttemptState,
    onOpen: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val total = quiz.questions.size
    val score = attempt.scoreFor(quiz)
    val accent = if (attempt.isSubmitted) ext.sage else ext.brass

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoEyebrow(text = quiz.subjectLabel, color = accent)
            Text(
                text = if (attempt.isSubmitted) "SKOR $score/$total" else "$total SOAL",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = quiz.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (quiz.topicSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = quiz.topicSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onOpen,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = Color(0xFF1A1613),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_quiz_card_${quiz.id}"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Quiz,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    attempt.isSubmitted -> "Lihat evaluasi & ulangi"
                    attempt.selectedAnswers.isNotEmpty() -> "Lanjutkan kuis (${attempt.selectedAnswers.size}/$total)"
                    else -> "Mulai kuis"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
