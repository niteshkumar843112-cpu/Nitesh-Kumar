package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocalAppPreferences
import com.example.data.PreferencesRepository
import com.example.ui.WhatsAppIndianApp
import com.example.ui.theme.WhatsAppIndianTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefsRepository = PreferencesRepository(applicationContext)

        setContent {
            val preferences by prefsRepository.preferences.collectAsStateWithLifecycle(
                initialValue = LocalAppPreferences()
            )
            val scope = rememberCoroutineScope()
            val memoRepo = remember { prefsRepository }

            WhatsAppIndianTheme(themeMode = preferences.themeMode) {
                WhatsAppIndianApp(
                    preferences = preferences,
                    onSetThemeMode = { mode ->
                        scope.launch { memoRepo.setThemeMode(mode) }
                    },
                    onSetNotificationTone = { enabled ->
                        scope.launch { memoRepo.setNotificationToneEnabled(enabled) }
                    },
                )
            }
        }
    }
}
