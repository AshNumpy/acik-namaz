package com.aciknamaz.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.AppSettings
import com.aciknamaz.app.domain.ThemeMode
import com.aciknamaz.app.ui.AcikNamazApp
import com.aciknamaz.app.ui.theme.AcikNamazTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as App).container
        setContent {
            val settingsFlow = remember {
                container.settingsRepository.settings.map<AppSettings, AppSettings?> { it }
            }
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val systemDark = isSystemInDarkTheme()
            val current = settings
            if (current == null) {
                AcikNamazTheme(darkTheme = systemDark) {
                    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                }
            } else {
                val darkTheme = when (current.theme) {
                    ThemeMode.SYSTEM -> systemDark
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
                AcikNamazTheme(darkTheme = darkTheme) {
                    AcikNamazApp(startOnboarding = !current.onboardingDone)
                }
            }
        }
    }
}
