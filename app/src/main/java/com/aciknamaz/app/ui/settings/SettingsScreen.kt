package com.aciknamaz.app.ui.settings

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.BuildConfig
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.ThemeMode
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.displayName
import com.aciknamaz.app.ui.components.InfoBanner
import com.aciknamaz.app.ui.components.NamazCard
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.components.ScreenTitle
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.permissions.openAppNotificationSettings
import com.aciknamaz.app.ui.permissions.openBatteryOptimizationSettings
import com.aciknamaz.app.ui.permissions.openExactAlarmSettings
import com.aciknamaz.app.ui.permissions.openFullScreenIntentSettings
import com.aciknamaz.app.ui.permissions.rememberNotificationPermissionHandle
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Radius
import com.aciknamaz.app.ui.theme.Sizes
import com.aciknamaz.app.ui.theme.Spacing
import com.aciknamaz.app.update.ApkInstaller
import com.aciknamaz.app.update.AvailableUpdate
import com.aciknamaz.app.update.UpdateEvents
import com.aciknamaz.app.update.UpdateUiState
import com.aciknamaz.app.update.formatSize
import com.aciknamaz.app.util.soundLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenLocation: () -> Unit,
    onOpenNotification: (TimeKey) -> Unit,
) {
    val viewModel = containerViewModel { SettingsViewModel(it) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val updateAvailable = updateState is UpdateUiState.Available
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val permissionHandle = rememberNotificationPermissionHandle()
    val snapshot = permissionHandle.snapshot
    var requestedNotificationOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        requestedNotificationOnce = true
        permissionHandle.refresh()
    }
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    var showUpdateNotes by remember { mutableStateOf(false) }
    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = pendingExportText
        pendingExportText = null
        if (uri != null && text != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(text.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Dosya açılamadı")
                    }
                }
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    result.fold(
                        onSuccess = { "Yedek dışa aktarıldı" },
                        onFailure = { "Dışa aktarılamadı: ${it.message ?: "bilinmeyen hata"}" },
                    ),
                )
            }
        }
    }
    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importFromUri(uri)
    }
    var pendingUpdateAfterPermission by remember { mutableStateOf(false) }
    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (pendingUpdateAfterPermission) {
            pendingUpdateAfterPermission = false
            if (ApkInstaller.canInstall(context)) {
                viewModel.startUpdateDownload()
            } else {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Güncelleme için bilinmeyen uygulamalardan yükleme izni gerekli")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        UpdateEvents.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(updateAvailable) {
        if (updateAvailable) {
            withFrameNanos { }
            listState.animateScrollToItem(SETTINGS_BOTTOM_INDEX)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            item(key = "title") { ScreenTitle("Ayarlar") }

            item(key = "location") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionLabel("Konum")
                    NamazCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = NamazTheme.colors.mutedForeground)
                            Spacer(Modifier.width(Spacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    settings.location?.let { "${displayName(it.stateName)}, ${displayName(it.districtName)}" } ?: "Henüz seçilmedi",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (settings.location == null) {
                                    Text(
                                        "Vakitler için il ve ilçe seç",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.width(Spacing.sm))
                            PrimaryActionButton(
                                text = if (settings.location == null) "Seç" else "Değiştir",
                                onClick = onOpenLocation,
                            )
                        }
                    }
                }
            }

            item(key = "appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionLabel("Görünüm")
                    NamazCard {
                        Text("Tema", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(Spacing.md))
                        val options = listOf(
                            ThemeMode.SYSTEM to "Sistem",
                            ThemeMode.LIGHT to "Açık",
                            ThemeMode.DARK to "Koyu",
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            options.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = settings.theme == mode,
                                    onClick = { viewModel.setTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                                    modifier = Modifier.heightIn(min = Sizes.touch),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = NamazTheme.colors.accentContainer,
                                        activeContentColor = NamazTheme.colors.accent,
                                        activeBorderColor = NamazTheme.colors.accent,
                                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                                        inactiveBorderColor = MaterialTheme.colorScheme.outline,
                                    ),
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "reliability") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionLabel("Bildirim güvenilirliği")
                    val alarmNeedsFullScreen = settings.notifications.values.any {
                        it.enabled && it.alertStyle == AlertStyle.ALARM
                    } && !snapshot.fullScreenAllowed
                    if (snapshot.allGood && !alarmNeedsFullScreen) {
                        InfoBanner(
                            text = "Bildirim izinleri tamam.",
                            icon = Icons.Outlined.NotificationsActive,
                        )
                    } else {
                        if (!snapshot.notificationsAllowed) {
                            PermissionStatusCard(
                                icon = Icons.Outlined.NotificationsOff,
                                title = "Bildirim izni gerekli",
                                description = "Vakit bildirimlerini almak için izin ver.",
                                actionLabel = "Aç",
                                onAction = {
                                    val needsRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotificationOnce
                                    if (needsRuntime) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        openAppNotificationSettings(context)
                                    }
                                },
                            )
                        }
                        if (!snapshot.exactAlarmAllowed) {
                            PermissionStatusCard(
                                icon = Icons.Outlined.Schedule,
                                title = "Kesin alarm izni gerekli",
                                description = "Bildirimlerin tam zamanında gelmesi için izin ver.",
                                actionLabel = "Aç",
                                onAction = { openExactAlarmSettings(context) },
                            )
                        }
                        if (!snapshot.batteryUnrestricted) {
                            PermissionStatusCard(
                                icon = Icons.Outlined.BatteryAlert,
                                title = "Pil optimizasyonu açık",
                                description = "Bildirimlerin gecikmemesi için pil optimizasyonundan muaf tut.",
                                actionLabel = "Ayarlar",
                                onAction = { openBatteryOptimizationSettings(context) },
                            )
                        }
                        if (alarmNeedsFullScreen) {
                            PermissionStatusCard(
                                icon = Icons.Outlined.Alarm,
                                title = "Tam ekran alarm izni gerekli",
                                description = "Alarm seçili vakitlerde ekranın açılması için izin ver.",
                                actionLabel = "Aç",
                                onAction = { openFullScreenIntentSettings(context) },
                            )
                        }
                    }
                    Text(
                        "Zorla durdurulan uygulamada alarmlar sıfırlanabilir.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.xs),
                    )
                }
            }

            item(key = "notifications") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionLabel("Bildirimler")
                    NamazCard(contentPadding = PaddingValues(vertical = Spacing.xs)) {
                        TimeKey.entries.forEachIndexed { index, key ->
                            val config = settings.notifications[key] ?: return@forEachIndexed
                            NotificationSettingRow(
                                key = key,
                                config = config,
                                onClick = { onOpenNotification(key) },
                            )
                            if (index < TimeKey.entries.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = Spacing.md),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "backup") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionLabel("Yedekleme")
                    NamazCard {
                        Text(
                            "Ayarlar ve namaz kayıtları JSON olarak dışa/içe aktarılır.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Spacing.md))
                        PrimaryActionButton(
                            text = "Ayarları ve kayıtları dışa aktar",
                            onClick = {
                                scope.launch {
                                    val result = viewModel.buildBackupText()
                                    result.fold(
                                        onSuccess = { text ->
                                            pendingExportText = text
                                            val fileName = "acik-namaz-yedek-${LocalDate.now(com.aciknamaz.app.domain.TR_ZONE)}.json"
                                            createDocumentLauncher.launch(fileName)
                                        },
                                        onFailure = {
                                            snackbarHostState.showSnackbar("Dışa aktarılamadı: ${it.message ?: "bilinmeyen hata"}")
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        OutlinedButton(
                            onClick = { openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touch),
                            shape = Radius.inner,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text("İçe aktar", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionLabel("Hakkında")
                    NamazCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = NamazTheme.colors.accent)
                            Spacer(Modifier.width(Spacing.md))
                            Column {
                                Text("Açık Namaz", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Sürüm ${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(Spacing.md))
                        UpdateActionArea(
                            updateState = updateState,
                            onCheck = viewModel::checkForUpdate,
                            onShowNotes = { showUpdateNotes = true },
                            onDownload = {
                                if (ApkInstaller.canInstall(context)) {
                                    viewModel.startUpdateDownload()
                                } else {
                                    pendingUpdateAfterPermission = true
                                    installPermissionLauncher.launch(ApkInstaller.permissionSettingsIntent(context))
                                }
                            },
                            onCancel = viewModel::cancelUpdate,
                        )
                        Spacer(Modifier.height(Spacing.md))
                        Text(
                            "Veriler yalnızca bu cihazda; hesap, reklam, takip yok.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Spacing.md))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        Spacer(Modifier.height(Spacing.md))
                        Text(
                            "Vakitler: Ezan Vakti İmsakiyem / mtopal (topluluk servisleri, Diyanet verisi).",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            "Ayet: Erhan Aktaş meali, Açık Kuran (acikkuran.com) — CC BY-NC-SA 4.0.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            "Yazı tipi: Noto Naskh Arabic (OFL 1.1) • Kod: MIT",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "footer-space") { Spacer(Modifier.height(Spacing.xxl)) }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }

    val importData = pendingImport
    if (importData != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelImport,
            title = { Text("Yedeği içe aktar", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Mevcut ayarların ve namaz kayıtların yedekteki verilerle tamamen değiştirilecek (${importData.records.size} namaz kaydı). Bu işlem geri alınamaz.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmImport) {
                    Text("Değiştir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelImport) { Text("İptal") }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    val availableUpdate = (updateState as? UpdateUiState.Available)?.update
    if (showUpdateNotes && availableUpdate != null) {
        UpdateNotesSheet(
            update = availableUpdate,
            onDismiss = { showUpdateNotes = false },
        )
    }
}

@Composable
private fun UpdateActionArea(
    updateState: UpdateUiState,
    onCheck: () -> Unit,
    onShowNotes: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    when (updateState) {
        UpdateUiState.Idle -> {
            OutlinedButton(
                onClick = onCheck,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touch),
                shape = Radius.inner,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text("Güncelleme kontrol et", style = MaterialTheme.typography.labelLarge)
            }
        }
        UpdateUiState.Checking -> {
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touch),
                shape = Radius.inner,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(Spacing.sm))
                Text("Kontrol ediliyor…", style = MaterialTheme.typography.labelLarge)
            }
        }
        is UpdateUiState.Available -> {
            val update = updateState.update
            val size = formatSize(update.sizeBytes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Radius.inner)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Yeni sürümdeki değişiklikleri gör",
                        onClick = onShowNotes,
                    )
                    .padding(vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NamazTheme.colors.accent),
                )
                Spacer(Modifier.width(Spacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Yeni sürüm hazır: v${update.versionName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = NamazTheme.colors.accent,
                    )
                    Text(
                        buildString {
                            if (size.isNotEmpty()) append("$size • ")
                            append("Yenilikleri görmek için dokun")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            UpdateNowButton(
                text = "Yeni güncellemeleri al",
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        is UpdateUiState.Downloading -> {
            val update = updateState.update
            val percent = (updateState.progress * 100).toInt().coerceIn(0, 100)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "v${update.versionName} indiriliyor",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "%$percent",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = NamazTheme.colors.accent,
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            LinearProgressIndicator(
                progress = { updateState.progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(Radius.pill),
                color = NamazTheme.colors.accent,
                trackColor = NamazTheme.colors.accentContainer,
            )
            Spacer(Modifier.height(Spacing.xs))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                ) {
                    Text("İndirmeyi iptal et", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun UpdateNowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(Sizes.touch),
        shape = Radius.inner,
        colors = ButtonDefaults.buttonColors(
            containerColor = NamazTheme.colors.accent,
            contentColor = NamazTheme.colors.onAccent,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
        ),
    ) {
        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateNotesSheet(
    update: AvailableUpdate,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val closeSheet: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xxxl),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Yeni sürümde neler var?", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(Spacing.xs))
                    val size = formatSize(update.sizeBytes)
                    Text(
                        buildString {
                            append("Açık Namaz v${update.versionName}")
                            if (size.isNotEmpty()) append(" • $size")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = closeSheet) {
                    Icon(Icons.Outlined.Close, contentDescription = "Kapat")
                }
            }
            Spacer(Modifier.height(Spacing.lg))
            ReleaseNotes(notes = update.notes)
            Spacer(Modifier.height(Spacing.lg))
            Text(
                "Güncelleme mevcut verilerini silmez.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReleaseNotes(notes: String) {
    val lines = notes.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) {
        Text(
            "Bu sürüm için ayrıntılı değişiklik notu paylaşılmadı.",
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        lines.forEach { raw ->
            val isBullet = raw.startsWith("- ") || raw.startsWith("• ")
            val line = raw.removePrefix("- ").removePrefix("• ").trim()
            if (isBullet) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(NamazTheme.colors.accent),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        line,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private const val SETTINGS_BOTTOM_INDEX = 7

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.xs),
    )
}

@Composable
private fun PermissionStatusCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    NamazCard(contentPadding = PaddingValues(Spacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = NamazTheme.colors.accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Spacing.xs))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(Spacing.md))
        Button(
            onClick = onAction,
            shape = Radius.inner,
            modifier = Modifier.fillMaxWidth().height(Sizes.touch),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NotificationSettingRow(
    key: TimeKey,
    config: NotificationConfig,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val summary = remember(config, key) { notificationSummary(context, config) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (config.enabled) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
            contentDescription = null,
            tint = if (config.enabled) NamazTheme.colors.foreground else NamazTheme.colors.mutedForeground,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(key.label, style = MaterialTheme.typography.titleMedium)
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = NamazTheme.colors.mutedForeground,
        )
    }
}

private fun notificationSummary(context: Context, config: NotificationConfig): String {
    if (!config.enabled) return "Kapalı"
    val timings = buildList {
        if (config.atTime) add("Vakitte")
        if (config.beforeEnabled) add("${config.beforeMinutes} dk önce")
    }
    val timingText = if (timings.isEmpty()) "Zamanlama yok" else timings.joinToString(" + ")
    val sound = if (config.soundUri == null && config.alertStyle == AlertStyle.ALARM) {
        "Sistem alarm sesi"
    } else {
        soundLabel(context, config.soundUri, config.soundName)
    }
    val vibration = if (config.vibration) "Titreşim" else "Titreşimsiz"
    val style = if (config.alertStyle == AlertStyle.ALARM) "Alarm" else "Bildirim"
    return "$style • $timingText • $sound • $vibration"
}
