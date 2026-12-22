package com.example.focus

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.focusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jejak_focus_prefs",
)

data class FocusSessionConfig(
    val isActive: Boolean = false,
    val endEpochMillis: Long = 0L,
    val durationMinutes: Int = 25,
    val blockedPackages: Set<String> = FocusPreferences.DEFAULT_BLOCKED_PACKAGES,
)

class FocusPreferences(private val context: Context) {
    private val keyActive = booleanPreferencesKey("focus_active")
    private val keyEndEpoch = longPreferencesKey("focus_end_epoch")
    private val keyDuration = intPreferencesKey("focus_duration_minutes")
    private val keyBlocked = stringSetPreferencesKey("blocked_packages")

    val config: Flow<FocusSessionConfig> = context.focusDataStore.data.map { prefs ->
        val endEpoch = prefs[keyEndEpoch] ?: 0L
        val rawActive = prefs[keyActive] ?: false
        val stillRunning = rawActive && endEpoch > System.currentTimeMillis()
        FocusSessionConfig(
            isActive = stillRunning,
            endEpochMillis = if (stillRunning) endEpoch else 0L,
            durationMinutes = prefs[keyDuration] ?: 25,
            blockedPackages = prefs[keyBlocked] ?: DEFAULT_BLOCKED_PACKAGES,
        )
    }

    suspend fun setDurationMinutes(minutes: Int) {
        context.focusDataStore.edit { prefs ->
            prefs[keyDuration] = minutes.coerceIn(5, 240)
        }
    }

    suspend fun toggleBlockedPackage(packageName: String) {
        val clean = packageName.trim()
        if (clean.isEmpty()) return
        context.focusDataStore.edit { prefs ->
            val current = (prefs[keyBlocked] ?: DEFAULT_BLOCKED_PACKAGES).toMutableSet()
            if (!current.add(clean)) {
                current.remove(clean)
            }
            prefs[keyBlocked] = current
        }
    }

    suspend fun addBlockedPackage(packageName: String) {
        val clean = packageName.trim()
        if (clean.isEmpty()) return
        context.focusDataStore.edit { prefs ->
            val current = (prefs[keyBlocked] ?: DEFAULT_BLOCKED_PACKAGES).toMutableSet()
            current.add(clean)
            prefs[keyBlocked] = current
        }
    }

    suspend fun startSession(durationMinutes: Int): Long {
        val endEpoch = System.currentTimeMillis() + durationMinutes * 60_000L
        context.focusDataStore.edit { prefs ->
            prefs[keyDuration] = durationMinutes
            prefs[keyActive] = true
            prefs[keyEndEpoch] = endEpoch
        }
        return endEpoch
    }

    suspend fun stopSession() {
        context.focusDataStore.edit { prefs ->
            prefs[keyActive] = false
            prefs[keyEndEpoch] = 0L
        }
    }

    companion object {
        val DEFAULT_BLOCKED_PACKAGES = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.instagram.android",
            "com.google.android.youtube",
        )
    }
}
