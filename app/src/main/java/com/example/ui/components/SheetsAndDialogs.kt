package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HabitCategory
import com.example.data.local.HabitEntity
import com.example.ui.theme.JejakThemeTokens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitEditorSheet(
    editingHabit: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        note: String,
        category: HabitCategory,
        targetDaysPerWeek: Int,
        archived: Boolean,
    ) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingHabit) { mutableStateOf(editingHabit?.title.orEmpty()) }
    var note by remember(editingHabit) { mutableStateOf(editingHabit?.note.orEmpty()) }
    var category by remember(editingHabit) {
        mutableStateOf(editingHabit?.categoryEnum() ?: HabitCategory.PAGI)
    }
    var targetDays by remember(editingHabit) {
        mutableIntStateOf(editingHabit?.targetDaysPerWeek ?: 7)
    }
    var titleError by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    MonoEyebrow(
                        text = if (editingHabit == null) "Kebiasaan baru" else "Ubah kebiasaan",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (editingHabit == null) "Bangun ritual kecil" else editingHabit.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (editingHabit != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_habit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus kebiasaan",
                            tint = ext.danger,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.hairline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (titleError && it.isNotBlank()) titleError = false
                },
                label = { Text("Nama kebiasaan") },
                placeholder = { Text("Mis. Membaca 20 halaman") },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text("Nama kebiasaan wajib diisi.") }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_title_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Pemicu atau catatan (opsional)") },
                placeholder = { Text("Mis. Setelah minum teh pagi") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_note_input"),
            )

            Spacer(modifier = Modifier.height(20.dp))
            MonoEyebrow(text = "Kategori")
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HabitCategory.entries.forEach { item ->
                    val selected = category == item
                    val bg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        label = "catBg",
                    )
                    val border by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                        label = "catBorder",
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(10.dp))
                            .clickable { category = item }
                            .padding(horizontal = 16.dp)
                            .testTag("habit_category_${item.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(text = "Target mingguan")
                Text(
                    text = "$targetDays hari / minggu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (1..7).forEach { dayNum ->
                    val selected = targetDays == dayNum
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { targetDays = dayNum },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = dayNum.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                ) {
                    Text("Batal", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            titleError = true
                            return@Button
                        }
                        onSave(
                            editingHabit?.id ?: 0L,
                            title.trim(),
                            note.trim(),
                            category,
                            targetDays,
                            editingHabit?.archived ?: false,
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_habit_button"),
                ) {
                    Text("Simpan", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showDeleteConfirm && editingHabit != null) {
        EditorialConfirmDialog(
            title = "Hapus kebiasaan?",
            message = "\"${editingHabit.title}\" akan dihapus dari daftar lokal Anda.",
            confirmLabel = "Hapus",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editingHabit.id)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    isDarkMode: Boolean,
    allHabits: List<HabitEntity>,
    onSetDarkMode: (Boolean) -> Unit,
    onToggleArchiveHabit: (HabitEntity) -> Unit,
    onDeleteHabit: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var habitPendingDelete by remember { mutableStateOf<HabitEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            MonoEyebrow(text = "Preferensi", color = MaterialTheme.colorScheme.primary)
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(20.dp))
            MonoEyebrow(text = "Tampilan")
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ThemeOptionTile(
                    label = "Gelap",
                    icon = Icons.Outlined.DarkMode,
                    selected = isDarkMode,
                    onClick = { onSetDarkMode(true) },
                    modifier = Modifier.weight(1f),
                    testTag = "settings_theme_dark",
                )
                ThemeOptionTile(
                    label = "Terang",
                    icon = Icons.Outlined.LightMode,
                    selected = !isDarkMode,
                    onClick = { onSetDarkMode(false) },
                    modifier = Modifier.weight(1f),
                    testTag = "settings_theme_light",
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(18.dp))

            val ctx = androidx.compose.ui.platform.LocalContext.current
            var testResultText by remember { mutableStateOf<String?>(null) }
            val notifPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            ) { granted ->
                testResultText = if (granted) {
                    val sent = com.example.notifications.TaskReminderScheduler.sendTestNotification(ctx)
                    if (sent) "Notifikasi uji berhasil dikirim." else "Gagal mengirim notifikasi."
                } else {
                    "Izin notifikasi ditolak di perangkat."
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifikasi Tenggat Tugas",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = testResultText ?: "Pengingat otomatis 24 jam, 1 jam & 15 menit sebelum tenggat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (com.example.notifications.TaskReminderScheduler.hasNotificationPermission(ctx)) {
                            val sent = com.example.notifications.TaskReminderScheduler.sendTestNotification(ctx)
                            testResultText = if (sent) "Notifikasi uji terkirim." else "Gagal mengirim."
                        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(48.dp).testTag("test_notification_button"),
                ) {
                    Text("Tes", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, ext.hairline, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Storage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "Penyimpanan Lokal Aktif",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.local_storage_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (allHabits.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                HairlineRule()
                Spacer(modifier = Modifier.height(16.dp))
                MonoEyebrow(text = "Kelola kebiasaan (${allHabits.size})")
                Spacer(modifier = Modifier.height(8.dp))

                allHabits.forEach { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = habit.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (habit.archived) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                            )
                            Text(
                                text = if (habit.archived) "Diarsipkan" else habit.categoryEnum().label,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.inkSubtle,
                            )
                        }
                        IconButton(onClick = { onToggleArchiveHabit(habit) }) {
                            Icon(
                                imageVector = if (habit.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = if (habit.archived) "Aktifkan kembali" else "Arsipkan kebiasaan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { habitPendingDelete = habit }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus kebiasaan",
                                tint = ext.danger,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    HairlineRule()
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    habitPendingDelete?.let { habit ->
        EditorialConfirmDialog(
            title = "Hapus kebiasaan?",
            message = "\"${habit.title}\" akan dihapus permanen dari daftar lokal Anda.",
            confirmLabel = "Hapus",
            onConfirm = {
                habitPendingDelete = null
                onDeleteHabit(habit.id)
            },
            onDismiss = { habitPendingDelete = null },
        )
    }
}

@Composable
private fun ThemeOptionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        label = "themeBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "themeFg",
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable { onClick() }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun EditorialConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = JejakThemeTokens.colors.danger,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Batal",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}
