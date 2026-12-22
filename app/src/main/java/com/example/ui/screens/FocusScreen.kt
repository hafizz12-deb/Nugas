package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.focus.BlockableApp
import com.example.focus.FocusHelper
import com.example.focus.FocusSessionConfig
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.HairlineRule
import com.example.ui.components.MonoEyebrow
import com.example.ui.theme.JejakThemeTokens
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    config: FocusSessionConfig,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onSetDuration: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onToggleBlockedApp: (String) -> Unit,
    onAddCustomPackage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = JejakThemeTokens.colors

    var hasUsageAccess by remember { mutableStateOf(FocusHelper.hasUsageAccess(context)) }
    var hasOverlay by remember { mutableStateOf(FocusHelper.hasOverlayPermission(context)) }
    var hasNotif by remember { mutableStateOf(TaskReminderScheduler.hasNotificationPermission(context)) }

    var searchQuery by remember { mutableStateOf("") }
    var customPkgInput by remember { mutableStateOf("") }
    var remainingMs by remember { mutableLongStateOf(0L) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotif = granted
    }

    // Re-check permissions when user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsageAccess = FocusHelper.hasUsageAccess(context)
                hasOverlay = FocusHelper.hasOverlayPermission(context)
                hasNotif = TaskReminderScheduler.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(config.isActive, config.endEpochMillis, config.durationMinutes) {
        if (config.isActive) {
            while (true) {
                val left = (config.endEpochMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                remainingMs = left
                if (left <= 0L) {
                    onStopFocus()
                    break
                }
                delay(1_000L)
            }
        } else {
            remainingMs = config.durationMinutes * 60_000L
        }
    }

    val availableApps = remember(config.blockedPackages) {
        FocusHelper.loadBlockableApps(context, config.blockedPackages)
    }
    val filteredApps = remember(availableApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) availableApps else availableApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    val totalDurationMs = (config.durationMinutes * 60_000L).coerceAtLeast(1L)
    val sweepFraction = if (config.isActive) {
        (remainingMs.toFloat() / totalDurationMs).coerceIn(0f, 1f)
    } else 1f
    val displaySec = (remainingMs.coerceAtLeast(0L) / 1000L)
    val timerText = String.format(java.util.Locale.US, "%02d:%02d", displaySec / 60L, displaySec % 60L)

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val arcColor = if (config.isActive) MaterialTheme.colorScheme.primary else ext.brass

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
                MonoEyebrow(text = "Ruang belajar tenang", color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("focus_theme_toggle")) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.action_toggle_theme),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Text(
                text = "Fokus",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(16.dp))
            HairlineRule()
        }

        // Countdown Dial & Start/Stop
        item {
            Spacer(modifier = Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(212.dp)) {
                    val strokeW = 7.dp.toPx()
                    val inset = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW),
                    )
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * sweepFraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (config.isActive) "SEDANG FOKUS" else "DURASI BELAJAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (config.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = timerText,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${config.blockedPackages.size} aplikasi dijaga",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!config.isActive) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    listOf(25, 45, 60, 90).forEach { mins ->
                        val selected = config.durationMinutes == mins
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            label = "durBg",
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { onSetDuration(mins) }
                                .padding(horizontal = 16.dp)
                                .testTag("focus_duration_$mins"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$mins mnt",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = { if (config.isActive) onStopFocus() else onStartFocus() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (config.isActive) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary,
                    contentColor = if (config.isActive) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("focus_start_stop_button"),
            ) {
                Icon(
                    imageVector = if (config.isActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (config.isActive) "Hentikan mode fokus" else "Mulai mode fokus",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // Required Permissions Setup Cards
        if (!hasUsageAccess || !hasOverlay || !hasNotif) {
            item {
                Spacer(modifier = Modifier.height(24.dp))
                MonoEyebrow(text = "Izin pemblokir aplikasi")
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasUsageAccess) {
                        PermissionCard(
                            icon = Icons.Outlined.Visibility,
                            title = "Akses Penggunaan Aplikasi",
                            subtitle = "Diperlukan untuk mendeteksi saat TikTok, Instagram, atau aplikasi pilihan dibuka.",
                            buttonLabel = "Aktifkan",
                            onClick = { FocusHelper.openUsageAccessSettings(context) },
                            testTag = "perm_usage_access_button",
                        )
                    }
                    if (!hasOverlay) {
                        PermissionCard(
                            icon = Icons.Outlined.Layers,
                            title = "Tampil di Atas Aplikasi Lain",
                            subtitle = "Agar layar jeda fokus dapat muncul segera saat aplikasi pengganggu dibuka.",
                            buttonLabel = "Izinkan",
                            onClick = { FocusHelper.openOverlaySettings(context) },
                            testTag = "perm_overlay_button",
                        )
                    }
                    if (!hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionCard(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Notifikasi Pengingat",
                            subtitle = "Untuk hitung mundur sesi fokus dan pengingat tenggat tugas.",
                            buttonLabel = "Izinkan",
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            testTag = "perm_notif_button",
                        )
                    }
                }
            }
        }

        // Customizable Blocked Apps Section
        item {
            Spacer(modifier = Modifier.height(26.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoEyebrow(text = "Daftar aplikasi diblokir")
                Text(
                    text = "${config.blockedPackages.size} aktif",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.hairline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari aplikasi (mis. TikTok, Instagram)...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("focus_app_search"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = customPkgInput,
                    onValueChange = { customPkgInput = it },
                    placeholder = { Text("Atau tambah package name (com.xxx)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_custom_pkg_input"),
                )
                Button(
                    onClick = {
                        val cleaned = customPkgInput.trim()
                        if (cleaned.isNotEmpty()) {
                            onAddCustomPackage(cleaned)
                            customPkgInput = ""
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("focus_add_pkg_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah aplikasi", modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            HairlineRule()
        }

        items(filteredApps, key = { it.packageName }) { app ->
            BlockedAppRow(
                app = app,
                isBlocked = app.packageName in config.blockedPackages,
                onToggle = { onToggleBlockedApp(app.packageName) },
            )
            HairlineRule()
        }
    }
}

@Composable
private fun PermissionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val ext = JejakThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ext.brassContainer.copy(alpha = 0.55f))
            .border(1.dp, ext.brass.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = ext.brass, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag(testTag),
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun BlockedAppRow(
    app: BlockableApp,
    isBlocked: Boolean,
    onToggle: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 10.dp)
            .testTag("blocked_app_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isBlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (isBlocked) MaterialTheme.colorScheme.primary else ext.inkSubtle,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (app.isInstalled) "Terpasang" else "Preset populer · ${app.packageName}",
                style = MaterialTheme.typography.labelSmall,
                color = if (app.isInstalled) ext.sage else ext.inkSubtle,
            )
        }
        Switch(
            checked = isBlocked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}
