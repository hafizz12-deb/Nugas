package com.example.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.ThemePreferences
import com.example.ui.components.EditorialBackdrop
import com.example.ui.components.HairlineRule
import com.example.ui.components.MonoEyebrow
import com.example.ui.theme.JejakTheme
import com.example.ui.theme.JejakThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FocusShieldActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPkg = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        val endEpoch = intent.getLongExtra(EXTRA_END_EPOCH, System.currentTimeMillis())
        val appLabel = FocusHelper.resolveAppLabel(this, blockedPkg)
        val themePrefs = ThemePreferences(applicationContext)
        val focusPrefs = FocusPreferences(applicationContext)

        setContent {
            val isDark by themePrefs.isDarkMode.collectAsStateWithLifecycle(initialValue = false)
            val scope = rememberCoroutineScope()
            var remainingMs by remember { mutableLongStateOf((endEpoch - System.currentTimeMillis()).coerceAtLeast(0L)) }

            BackHandler {
                // Keep user focused rather than dropping back into the blocked app
                returnToJejak()
            }

            LaunchedEffect(endEpoch) {
                while (remainingMs > 0L) {
                    delay(1_000L)
                    remainingMs = (endEpoch - System.currentTimeMillis()).coerceAtLeast(0L)
                }
                finish()
            }

            val totalSec = remainingMs / 1000L
            val timerText = String.format(java.util.Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)

            JejakTheme(darkTheme = isDark) {
                EditorialBackdrop {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 480.dp)
                                .padding(horizontal = 28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Aplikasi diblokir sementara",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        MonoEyebrow(
                            text = "Mode fokus belajar aktif",
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "$appLabel sedang dijeda",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Kembali ke satu hal yang penting. Kamu bisa membukanya lagi setelah sesi belajar berakhir.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        HairlineRule()
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = timerText,
                            style = MaterialTheme.typography.displayLarge,
                            color = JejakThemeTokens.colors.brass,
                        )
                        Text(
                            text = "SISA WAKTU BELAJAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = { returnToJejak() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text("Kembali ke Nugas", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    focusPrefs.stopSession()
                                    FocusMonitorService.stop(this@FocusShieldActivity)
                                    finish()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("Akhiri sesi fokus", style = MaterialTheme.typography.labelLarge)
                        }
                        }
                    }
                }
            }
        }
    }

    private fun returnToJejak() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_END_EPOCH = "extra_end_epoch"
    }
}
