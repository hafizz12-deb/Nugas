package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MoodType
import com.example.ui.JournalUiState
import com.example.ui.components.EditorialConfirmDialog
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.HairlineRule
import com.example.ui.components.MonoEyebrow
import com.example.ui.components.MoodSelectorStrip
import com.example.ui.components.moodDotColor
import com.example.ui.theme.JejakThemeTokens
import com.example.ui.theme.MonoMetricLarge
import com.example.util.DateUtils

private val reflectionPrompts = listOf(
    "Satu hal kecil yang layak disyukuri hari ini...",
    "Apa yang paling menyita pikiranmu hari ini, dan apa pelajaran darinya?",
    "Momen mana hari ini yang terasa paling tenang?",
    "Hal sederhana apa yang ingin kamu lakukan lebih baik besok?",
)

@Composable
fun JournalScreen(
    state: JournalUiState,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleMoodFilter: (MoodType) -> Unit,
    onOpenEntry: (JournalEntryEntity) -> Unit,
    onNewEntry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val grouped = remember(state.filteredEntries) {
        state.filteredEntries.groupBy { DateUtils.monthYearHeader(it.dateKey) }
    }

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
                MonoEyebrow(text = "Arsip refleksi", color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("journal_theme_toggle")) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.action_toggle_theme),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Jurnal",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(
                        text = state.allEntries.size.toString(),
                        style = MonoMetricLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "ENTRI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari judul atau isi catatan...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.hairline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_search_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MoodType.entries) { mood ->
                    val selected = state.moodFilter == mood
                    val dot = moodDotColor(mood)
                    val bg by animateColorAsState(
                        targetValue = if (selected) dot.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        label = "jMoodBg",
                    )
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(
                                1.dp,
                                if (selected) dot else ext.hairline,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { onToggleMoodFilter(mood) }
                            .padding(horizontal = 14.dp)
                            .testTag("journal_mood_filter_${mood.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dot),
                        )
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HairlineRule()
        }

        if (state.filteredEntries.isEmpty()) {
            item {
                val filteredEmpty = state.allEntries.isNotEmpty()
                EditorialEmptyState(
                    title = if (filteredEmpty) "Tidak ada catatan cocok" else stringResource(R.string.empty_journal_title),
                    description = if (filteredEmpty) {
                        "Coba ubah kata kunci pencarian atau hapus filter suasana hati."
                    } else {
                        stringResource(R.string.empty_journal_desc)
                    },
                    actionLabel = stringResource(R.string.action_add_journal),
                    onAction = onNewEntry,
                    showArtwork = !filteredEmpty,
                    actionTestTag = "empty_add_journal_button",
                )
            }
        } else {
            grouped.forEach { (monthHeader, entries) ->
                item(key = "header_$monthHeader") {
                    Text(
                        text = monthHeader.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp),
                    )
                    HairlineRule()
                }
                items(entries, key = { it.id }) { entry ->
                    EditorialJournalRow(
                        entry = entry,
                        completedHabitsCount = state.habitCountByDate[entry.dateKey] ?: 0,
                        onClick = { onOpenEntry(entry) },
                    )
                    HairlineRule()
                }
            }
        }
    }
}

@Composable
private fun EditorialJournalRow(
    entry: JournalEntryEntity,
    completedHabitsCount: Int,
    onClick: () -> Unit,
) {
    val mood = entry.moodEnum()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 16.dp)
            .testTag("journal_row_${entry.id}"),
        verticalAlignment = Alignment.Top,
    ) {
        // Left editorial date margin
        Column(
            modifier = Modifier.width(56.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = DateUtils.dayNumberLabel(entry.dateKey),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = DateUtils.monthShortLabel(entry.dateKey),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (mood != null) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(moodDotColor(mood)),
                    )
                    Text(
                        text = mood.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = moodDotColor(mood),
                    )
                }
                if (completedHabitsCount > 0) {
                    Text(
                        text = "· $completedHabitsCount kebiasaan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = entry.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${entry.wordCount} kata",
                style = MaterialTheme.typography.labelSmall,
                color = JejakThemeTokens.colors.inkSubtle,
            )
        }
    }
}

@Composable
fun JournalEditorScreen(
    existingEntry: JournalEntryEntity?,
    initialDateKey: String,
    onBack: () -> Unit,
    onSave: (
        id: Long,
        dateKey: String,
        title: String,
        body: String,
        mood: MoodType?,
        promptUsed: String,
        createdAt: Long,
    ) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val dateKey = existingEntry?.dateKey ?: initialDateKey
    var title by remember(existingEntry) { mutableStateOf(existingEntry?.title.orEmpty()) }
    var body by remember(existingEntry) { mutableStateOf(existingEntry?.body.orEmpty()) }
    var mood by remember(existingEntry) { mutableStateOf(existingEntry?.moodEnum()) }
    var promptIndex by remember { mutableIntStateOf(0) }
    var showPrompt by remember(existingEntry) { mutableStateOf(existingEntry == null || existingEntry.promptUsed.isNotBlank()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != existingEntry?.title.orEmpty() ||
        body != existingEntry?.body.orEmpty() ||
        mood != existingEntry?.moodEnum()

    fun attemptExit() {
        if (hasUnsavedChanges) showDiscardConfirm = true else onBack()
    }

    BackHandler { attemptExit() }

    val activePrompt = if (existingEntry != null && existingEntry.promptUsed.isNotBlank() && promptIndex == 0) {
        existingEntry.promptUsed
    } else {
        reflectionPrompts[promptIndex % reflectionPrompts.size]
    }
    val wordCount = remember(title, body) { DateUtils.countWords("$title $body") }
    val canSave = title.trim().isNotEmpty() || body.trim().isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Minimal editorial top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = { attemptExit() }, modifier = Modifier.testTag("journal_editor_back")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            MonoEyebrow(
                text = DateUtils.fullDateLabel(dateKey),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (existingEntry != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("journal_editor_delete"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus entri jurnal",
                            tint = ext.danger,
                        )
                    }
                }
                Button(
                    onClick = {
                        onSave(
                            existingEntry?.id ?: 0L,
                            dateKey,
                            title,
                            body,
                            mood,
                            if (showPrompt) activePrompt else "",
                            existingEntry?.createdAt ?: System.currentTimeMillis(),
                        )
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .padding(end = 8.dp)
                        .testTag("journal_save_button"),
                ) {
                    Text("Simpan", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        HairlineRule()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            MonoEyebrow(text = "Suasana hati saat menulis")
            Spacer(modifier = Modifier.height(10.dp))
            MoodSelectorStrip(
                selectedMood = mood,
                onSelectMood = { tapped -> mood = if (mood == tapped) null else tapped },
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (showPrompt) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                        .clickable { promptIndex++ }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ext.brass,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activePrompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Ketuk untuk ganti pemantik",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkSubtle,
                        )
                    }
                    IconButton(onClick = { showPrompt = false }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Sembunyikan pemantik",
                            tint = ext.inkSubtle,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Editorial Serif Title Input
            Box(modifier = Modifier.fillMaxWidth()) {
                if (title.isEmpty()) {
                    Text(
                        text = "Judul refleksi...",
                        style = MaterialTheme.typography.displaySmall,
                        color = ext.inkSubtle,
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = MaterialTheme.typography.displaySmall.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_title_input"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(18.dp))

            // Distraction-free body editor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp),
            ) {
                if (body.isEmpty()) {
                    Text(
                        text = "Mulai menulis dengan tenang...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ext.inkSubtle,
                    )
                }
                BasicTextField(
                    value = body,
                    onValueChange = { body = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 280.dp)
                        .testTag("journal_body_input"),
                )
            }
        }

        HairlineRule()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "TERSIMPAN LOKAL",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkSubtle,
            )
            Text(
                text = "$wordCount KATA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showDeleteConfirm && existingEntry != null) {
        EditorialConfirmDialog(
            title = "Hapus entri jurnal?",
            message = "Catatan \"${existingEntry.title}\" akan dihapus permanen dari perangkat ini.",
            confirmLabel = "Hapus",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingEntry.id)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showDiscardConfirm) {
        EditorialConfirmDialog(
            title = "Buang perubahan?",
            message = "Catatan yang belum disimpan akan hilang jika kamu kembali sekarang.",
            confirmLabel = "Buang",
            onConfirm = {
                showDiscardConfirm = false
                onBack()
            },
            onDismiss = { showDiscardConfirm = false },
        )
    }
}
