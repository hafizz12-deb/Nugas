package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.TaskAssistantEngine
import com.example.ai.configureAppCheck
import com.example.data.JejakRepository
import com.example.data.ThemePreferences
import com.example.data.local.JejakDatabase
import com.example.focus.FocusPreferences
import com.example.notifications.TaskReminderScheduler
import com.example.ui.JejakApp
import com.example.ui.JejakViewModel
import com.example.ui.theme.JejakTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        TaskReminderScheduler.ensureChannel(this)

        val database = JejakDatabase.getInstance(applicationContext)
        val repository = JejakRepository(database.jejakDao())
        val themePreferences = ThemePreferences(applicationContext)
        val focusPreferences = FocusPreferences(applicationContext)
        val assistantEngine = TaskAssistantEngine()

        val viewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return JejakViewModel(
                        appContext = applicationContext,
                        repository = repository,
                        themePreferences = themePreferences,
                        focusPreferences = focusPreferences,
                        assistantEngine = assistantEngine,
                    ) as T
                }
            },
        )[JejakViewModel::class.java]

        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            JejakTheme(darkTheme = isDarkMode) {
                JejakApp(viewModel = viewModel)
            }
        }
    }
}
