package com.aciknamaz.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.location.LocationPickerScreen
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Spacing
import kotlinx.coroutines.launch

class OnboardingViewModel(private val container: AppContainer) : ViewModel() {
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(onboardingDone = true) }
            onDone()
        }
    }
}

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val viewModel = containerViewModel { OnboardingViewModel(it) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.finish(onFinished)
    }

    when (step) {
        0 -> WelcomeStep(
            onStart = { step = 1 },
            modifier = Modifier.fillMaxSize(),
        )
        1 -> LocationPickerScreen(
            title = "İl ve ilçe seç",
            onDone = { step = 2 },
            onBack = { step = 0 },
        )
        else -> NotificationStep(
            onAllow = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.finish(onFinished)
                }
            },
            onSkip = { viewModel.finish(onFinished) },
        )
    }
}

@Composable
private fun WelcomeStep(onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl, vertical = Spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Spacer(Modifier.height(Spacing.xxxl))
        Text(
            "Açık Namaz",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            "Reklamsız, hesapsız, takipsiz kişisel namaz arkadaşın.",
            style = MaterialTheme.typography.titleMedium,
            color = NamazTheme.colors.mutedForeground,
        )
        Spacer(Modifier.height(Spacing.md))
        FeatureLine(
            icon = Icons.Outlined.Schedule,
            title = "Vakitler ve geri sayım",
            description = "Diyanet uyumlu günlük vakitler",
        )
        FeatureLine(
            icon = Icons.Outlined.NotificationsActive,
            title = "Bildirimler",
            description = "Vakit girdiğinde ya da öncesinde",
        )
        FeatureLine(
            icon = Icons.Outlined.CalendarMonth,
            title = "Namaz takibi",
            description = "Kıldım işaretle, takvimde gör",
        )
        FeatureLine(
            icon = Icons.Outlined.Explore,
            title = "Kıble ve günün ayeti",
            description = "Kâbe yönü ve günlük meal",
        )
        Spacer(Modifier.height(Spacing.lg))
        PrimaryActionButton(
            text = "Başla",
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Veriler cihazda kalır.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun FeatureLine(icon: ImageVector, title: String, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = NamazTheme.colors.accent, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(Spacing.md))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NotificationStep(onAllow: () -> Unit, onSkip: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl, vertical = Spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Spacer(Modifier.height(Spacing.xxl))
        Icon(
            Icons.Outlined.NotificationsActive,
            contentDescription = null,
            tint = NamazTheme.colors.accent,
            modifier = Modifier.size(40.dp),
        )
        Text("Bildirim izni", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Vakit hatırlatmaları için bildirim izni gerekir. İstersen sonra Ayarlar'dan da verebilirsin.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        PrimaryActionButton(
            text = "İzin ver",
            onClick = onAllow,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Şimdilik atla", style = MaterialTheme.typography.labelLarge)
        }
    }
}
