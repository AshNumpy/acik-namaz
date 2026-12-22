package com.aciknamaz.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.media.Ringtone
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.notifications.NotificationTester
import com.aciknamaz.app.ui.components.InfoBanner
import com.aciknamaz.app.ui.components.NamazCard
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.permissions.openFullScreenIntentSettings
import com.aciknamaz.app.ui.permissions.rememberNotificationPermissionHandle
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Radius
import com.aciknamaz.app.ui.theme.Sizes
import com.aciknamaz.app.ui.theme.Spacing
import com.aciknamaz.app.util.CustomSoundStore
import com.aciknamaz.app.util.SoundOption
import com.aciknamaz.app.util.loadSoundOptions
import com.aciknamaz.app.util.playPreview
import com.aciknamaz.app.util.soundLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationDetailScreen(
    timeKey: TimeKey,
    onBack: () -> Unit,
) {
    val viewModel = containerViewModel(key = "notification-${timeKey.name}") {
        NotificationDetailViewModel(it, timeKey)
    }
    val config by viewModel.config.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val permissionHandle = rememberNotificationPermissionHandle()
    val snapshot = permissionHandle.snapshot
    var showSoundDialog by remember { mutableStateOf(false) }
    var importingSound by remember { mutableStateOf(false) }
    var previewRingtone by remember { mutableStateOf<Ringtone?>(null) }
    DisposableEffect(Unit) {
        onDispose { previewRingtone?.stop() }
    }
    var minutesText by remember(timeKey) { mutableStateOf(config.beforeMinutes.toString()) }
    LaunchedEffect(config.beforeMinutes) {
        if (minutesText.toIntOrNull() != config.beforeMinutes) minutesText = config.beforeMinutes.toString()
    }

    val pickSoundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importingSound = true
                val result = withContext(Dispatchers.IO) {
                    CustomSoundStore.importSound(context, uri)
                }
                importingSound = false
                result.fold(
                    onSuccess = { sound ->
                        previewRingtone?.stop()
                        viewModel.setCustomSound(sound.uri, sound.name)
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Ses seçildi: ${sound.name}")
                    },
                    onFailure = { error ->
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Ses yüklenemedi: ${error.message ?: "bilinmeyen hata"}")
                    },
                )
            }
        }
    }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            pickSoundLauncher.launch(arrayOf("audio/*"))
        } else {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Ses seçmek için depolama izni gerekli.")
            }
        }
    }
    val launchSoundPicker: () -> Unit = {
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            pickSoundLauncher.launch(arrayOf("audio/*"))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text("${timeKey.label} bildirimi", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.xxxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                NamazCard(contentPadding = PaddingValues(Spacing.lg)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Açık", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { checked -> viewModel.update { it.copy(enabled = checked) } },
                        )
                    }
                }

                NamazCard {
                    Text("Tür", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.sm))
                    val styles = listOf(
                        AlertStyle.NOTIFICATION to "Bildirim",
                        AlertStyle.ALARM to "Alarm",
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        styles.forEachIndexed { index, (style, label) ->
                            SegmentedButton(
                                selected = config.alertStyle == style,
                                onClick = { viewModel.update { it.copy(alertStyle = style) } },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = styles.size),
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
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        if (config.alertStyle == AlertStyle.ALARM) {
                            "Ekranı açar, kilit ekranında gösterir ve alarm sesiyle kesilene kadar çalar."
                        } else {
                            "Ses ve titreşimle normal bildirim gönderir."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (config.alertStyle == AlertStyle.ALARM && !snapshot.fullScreenAllowed) {
                        Spacer(Modifier.height(Spacing.md))
                        InfoBanner(
                            text = "Tam ekran alarm için izin gerekli. İzin verilmezse yalnızca bildirim görünür.",
                            icon = Icons.Outlined.ErrorOutline,
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            contentColor = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        OutlinedButton(
                            onClick = { openFullScreenIntentSettings(context) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touch),
                            shape = Radius.inner,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text("İzin ver", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                NamazCard {
                    Text("Zamanlama", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.sm))
                    SwitchRow(
                        title = "Vakit girdiğinde",
                        checked = config.atTime,
                        onCheckedChange = { checked -> viewModel.update { it.copy(atTime = checked) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    SwitchRow(
                        title = "Vakitten önce",
                        checked = config.beforeEnabled,
                        onCheckedChange = { checked -> viewModel.update { it.copy(beforeEnabled = checked) } },
                    )
                    if (config.beforeEnabled) {
                        Spacer(Modifier.height(Spacing.md))
                        Text(
                            "Kaç dakika önce?",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = minutesText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    minutesText = digits
                                    digits.toIntOrNull()?.let { value ->
                                        if (value in 1..180) {
                                            viewModel.update { it.copy(beforeMinutes = value) }
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(104.dp),
                                suffix = { Text("dk") },
                                shape = RoundedCornerShape(Spacing.md),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                ),
                            )
                            Spacer(Modifier.width(Spacing.sm))
                            Text(
                                "1–180 dakika arası",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(Spacing.sm))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            listOf(5, 10, 15, 20, 30, 45, 60).forEach { option ->
                                FilterChip(
                                    selected = config.beforeMinutes == option,
                                    onClick = {
                                        minutesText = option.toString()
                                        viewModel.update { it.copy(beforeMinutes = option) }
                                    },
                                    label = { Text("$option dk") },
                                )
                            }
                        }
                    }
                    if (config.enabled && !config.atTime && !config.beforeEnabled) {
                        Spacer(Modifier.height(Spacing.md))
                        InfoBanner(
                            text = "İki zamanlama da kapalı; bildirim kurulmayacak.",
                            icon = Icons.Outlined.ErrorOutline,
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            contentColor = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                NamazCard {
                    Text("Ses", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.xs))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (config.soundUri == null && config.alertStyle == AlertStyle.ALARM) {
                                "Sistem alarm sesi"
                            } else {
                                soundLabel(context, config.soundUri, config.soundName)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showSoundDialog = true }, enabled = !importingSound) {
                            Text("Değiştir", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (importingSound) {
                        Spacer(Modifier.height(Spacing.sm))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(Spacing.sm))
                            Text(
                                "Ses yükleniyor…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (config.soundUri != "silent") {
                        Spacer(Modifier.height(Spacing.sm))
                        FilledTonalButton(
                            onClick = {
                                previewRingtone?.stop()
                                previewRingtone = playPreview(
                                    context,
                                    config.soundUri,
                                    alarm = config.alertStyle == AlertStyle.ALARM,
                                )
                            },
                            shape = Radius.pill,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = NamazTheme.colors.accentContainer,
                                contentColor = NamazTheme.colors.accent,
                            ),
                            modifier = Modifier.heightIn(min = Sizes.touch),
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(Spacing.xs))
                            Text("Sesi dinle", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                NamazCard(contentPadding = PaddingValues(Spacing.lg)) {
                    SwitchRow(
                        title = "Titreşim",
                        checked = config.vibration,
                        onCheckedChange = { checked -> viewModel.update { it.copy(vibration = checked) } },
                    )
                }

                PrimaryActionButton(
                    text = "Test bildirimi gönder",
                    onClick = {
                        previewRingtone?.stop()
                        previewRingtone = null
                        scope.launch {
                            val shown = NotificationTester.showTest(context, config)
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                when {
                                    !shown -> "Bildirim izni gerekli."
                                    config.alertStyle == AlertStyle.ALARM -> "Test alarmı açıldı"
                                    else -> "Test bildirimi gönderildi"
                                },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }

    if (showSoundDialog) {
        SoundPickerDialog(
            currentUri = config.soundUri,
            customName = config.soundName,
            alarm = config.alertStyle == AlertStyle.ALARM,
            importing = importingSound,
            onSelect = { uri, name ->
                previewRingtone?.stop()
                previewRingtone = null
                viewModel.update { it.copy(soundUri = uri, soundName = name) }
                showSoundDialog = false
            },
            onPickFile = {
                showSoundDialog = false
                launchSoundPicker()
            },
            onDismiss = { showSoundDialog = false },
            onPreview = { uri ->
                previewRingtone?.stop()
                previewRingtone = playPreview(context, uri, alarm = config.alertStyle == AlertStyle.ALARM)
            },
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touch)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SoundPickerDialog(
    currentUri: String?,
    customName: String?,
    alarm: Boolean,
    importing: Boolean,
    onSelect: (String?, String?) -> Unit,
    onPickFile: () -> Unit,
    onDismiss: () -> Unit,
    onPreview: (String?) -> Unit,
) {
    val context = LocalContext.current
    var options by remember { mutableStateOf<List<SoundOption>?>(null) }
    LaunchedEffect(Unit) {
        options = withContext(Dispatchers.IO) {
            runCatching { loadSoundOptions(context) }.getOrDefault(emptyList())
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (alarm) "Alarm sesi" else "Bildirim sesi", style = MaterialTheme.typography.titleLarge) },
        text = {
            val list = options
            if (list == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    item(key = "pick_file") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.touch)
                                .clickable(enabled = !importing) { onPickFile() }
                                .padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = NamazTheme.colors.accent,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(Spacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dosyadan ses seç…", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Cihazındaki bir ses dosyasını kullan",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (importing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    }
                    if (customName != null && currentUri != null && currentUri != "silent") {
                        item(key = "custom_$currentUri") {
                            SoundOptionRow(
                                option = SoundOption(currentUri, customName),
                                selected = true,
                                onSelect = { onSelect(currentUri, customName) },
                                onPreview = { onPreview(currentUri) },
                            )
                        }
                    }
                    items(list, key = { it.uri ?: "default" }) { option ->
                        val displayed = if (alarm && option.uri == null) {
                            option.copy(title = "Sistem alarm sesi")
                        } else {
                            option
                        }
                        SoundOptionRow(
                            option = displayed,
                            selected = option.uri == currentUri,
                            onSelect = { onSelect(option.uri, null) },
                            onPreview = { onPreview(option.uri) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        },
    )
}

@Composable
private fun SoundOptionRow(
    option: SoundOption,
    selected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touch)
            .clickable { onSelect() }
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(
            option.title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (option.uri != "silent") {
            Spacer(Modifier.width(Spacing.sm))
            FilledTonalButton(
                onClick = onPreview,
                shape = Radius.pill,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = NamazTheme.colors.accentContainer,
                    contentColor = NamazTheme.colors.accent,
                ),
                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "${option.title} sesini dinle",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Dinle", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
