package com.aciknamaz.app.ui.settings

import android.media.Ringtone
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.ErrorOutline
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.notifications.NotificationTester
import com.aciknamaz.app.ui.components.InfoBanner
import com.aciknamaz.app.ui.components.NamazCard
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Radius
import com.aciknamaz.app.ui.theme.Sizes
import com.aciknamaz.app.ui.theme.Spacing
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
    var showSoundDialog by remember { mutableStateOf(false) }
    var previewRingtone by remember { mutableStateOf<Ringtone?>(null) }
    DisposableEffect(Unit) {
        onDispose { previewRingtone?.stop() }
    }
    var minutesText by remember(timeKey) { mutableStateOf(config.beforeMinutes.toString()) }
    LaunchedEffect(config.beforeMinutes) {
        if (minutesText.toIntOrNull() != config.beforeMinutes) minutesText = config.beforeMinutes.toString()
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
                NamazCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Açık", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { checked -> viewModel.update { it.copy(enabled = checked) } },
                        )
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
                            soundLabel(context, config.soundUri),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showSoundDialog = true }) {
                            Text("Değiştir", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (config.soundUri != "silent") {
                        Spacer(Modifier.height(Spacing.sm))
                        FilledTonalButton(
                            onClick = {
                                previewRingtone?.stop()
                                previewRingtone = playPreview(context, config.soundUri)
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

                NamazCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg)) {
                    SwitchRow(
                        title = "Titreşim",
                        checked = config.vibration,
                        onCheckedChange = { checked -> viewModel.update { it.copy(vibration = checked) } },
                    )
                }

                PrimaryActionButton(
                    text = "Test bildirimi gönder",
                    onClick = {
                        val shown = NotificationTester.showTest(context, config)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                if (shown) "Test bildirimi gönderildi" else "Bildirim izni gerekli.",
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
            onSelect = { uri ->
                viewModel.update { it.copy(soundUri = uri) }
                showSoundDialog = false
            },
            onDismiss = { showSoundDialog = false },
            onPreview = { uri ->
                previewRingtone?.stop()
                previewRingtone = playPreview(context, uri)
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
    onSelect: (String?) -> Unit,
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
        title = { Text("Bildirim sesi", style = MaterialTheme.typography.titleLarge) },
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
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(list, key = { it.title + "|" + it.uri }) { option ->
                        SoundOptionRow(
                            option = option,
                            selected = option.uri == currentUri,
                            onSelect = { onSelect(option.uri) },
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
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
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
