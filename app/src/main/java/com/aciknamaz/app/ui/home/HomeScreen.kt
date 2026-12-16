package com.aciknamaz.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.Verse
import com.aciknamaz.app.domain.countdownSeconds
import com.aciknamaz.app.domain.displayName
import com.aciknamaz.app.domain.findNextTime
import com.aciknamaz.app.domain.formatCountdown
import com.aciknamaz.app.domain.formatDayHeader
import com.aciknamaz.app.domain.formatTurkishDateTime
import com.aciknamaz.app.domain.prayer
import com.aciknamaz.app.ui.components.ErrorCard
import com.aciknamaz.app.ui.components.InfoBanner
import com.aciknamaz.app.ui.components.LoadingBox
import com.aciknamaz.app.ui.components.NamazCard
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.permissions.rememberNotificationPermissionHandle
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Radius
import com.aciknamaz.app.ui.theme.Sizes
import com.aciknamaz.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDateTime

@Composable
fun HomeScreen(
    onOpenLocation: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val viewModel = containerViewModel { HomeViewModel(it) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val permissionHandle = rememberNotificationPermissionHandle()
    val notificationsAllowed = permissionHandle.snapshot.notificationsAllowed
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val onTogglePrayer: (Prayer) -> Unit = { prayer ->
        val wasPrayed = prayer in state.records
        viewModel.setPrayerCompleted(prayer, !wasPrayed)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = if (!wasPrayed) "${prayer.label} namazı kılındı" else "${prayer.label} işareti kaldırıldı",
                actionLabel = if (!wasPrayed) "Geri al" else null,
                duration = androidx.compose.material3.SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && !wasPrayed) {
                viewModel.setPrayerCompleted(prayer, false)
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        HomeContent(
            state = state,
            onOpenLocation = onOpenLocation,
            onRetry = viewModel::retry,
            onTogglePrayer = onTogglePrayer,
            onNextVerse = viewModel::nextVerse,
            notificationsAllowed = notificationsAllowed,
            onOpenSettings = onOpenSettings,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onOpenLocation: () -> Unit,
    onRetry: () -> Unit,
    onTogglePrayer: ((Prayer) -> Unit)?,
    onNextVerse: () -> Unit,
    notificationsAllowed: Boolean,
    onOpenSettings: () -> Unit,
) {
    val today = state.day?.date ?: state.now.toLocalDate()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item(key = "header") {
            HomeHeader(
                locationText = state.location?.let { "${displayName(it.stateName)}, ${displayName(it.districtName)}" },
                dateText = formatDayHeader(today),
                onOpenLocation = onOpenLocation,
            )
        }
        if (!notificationsAllowed) {
            item(key = "notif-permission") {
                NamazCard(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text(
                            "Bildirimler kapalı.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                            modifier = Modifier.heightIn(min = Sizes.touch),
                        ) {
                            Text("Ayarlar", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        if (state.location == null) {
            item(key = "no-location") {
                NamazCard {
                    Text("Konum seç", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        "Vakitleri görmek için il ve ilçe seç.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.lg))
                    PrimaryActionButton(
                        text = "İl ve ilçe seç",
                        onClick = onOpenLocation,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else if (state.loading && state.day == null) {
            item(key = "loading") { LoadingBox(label = "Vakitler yükleniyor…") }
        } else if (state.error != null && state.day == null) {
            item(key = "error") {
                ErrorCard(
                    title = "Vakitler alınamadı",
                    message = "İnternet bağlantını kontrol edip tekrar dene.",
                    onRetry = onRetry,
                )
            }
        } else if (state.day != null) {
            if (state.offline) {
                item(key = "offline") {
                    val note = state.lastRefreshedAt?.let {
                        "Çevrimdışı — son güncelleme ${formatTurkishDateTime(it)}"
                    } ?: "Çevrimdışı — kayıtlı vakitler"
                    InfoBanner(text = note, icon = Icons.Outlined.CloudOff)
                }
            }
            item(key = "hero") {
                HeroCard(state = state)
            }
            item(key = "prayers") {
                PrayerCheckCard(
                    day = state.day,
                    tomorrow = state.tomorrow,
                    now = state.now,
                    records = state.records,
                    onTogglePrayer = onTogglePrayer,
                )
            }
            state.verse?.let { verse ->
                item(key = "verse") {
                    VerseCard(verse = verse, onNextVerse = onNextVerse)
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    locationText: String?,
    dateText: String,
    onOpenLocation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column {
            Text(
                "Açık Namaz",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            onClick = onOpenLocation,
            shape = Radius.pill,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.heightIn(min = Sizes.touch),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    locationText ?: "Konum seç",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeroCard(state: HomeUiState) {
    val day = state.day ?: return
    val next = remember(state.now, day, state.tomorrow) {
        findNextTime(state.now, day, state.tomorrow)
    }
    NamazCard {
        if (next == null) {
            Text(
                "Sıradaki vakit",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.sm))
            Text("Yarının vakitleri hazır değil.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@NamazCard
        }
        val remaining = countdownSeconds(state.now, next)
        val isTomorrow = next.date != day.date
        Text(
            "Sıradaki vakit",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                next.timeKey.label,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (isTomorrow) {
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    "Yarın",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Spacing.md))
        Text(
            formatCountdown(remaining),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 44.sp,
                lineHeight = 50.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.primary,
        )
        val prayer = next.timeKey.prayer
        if (prayer != null && prayer in state.records) {
            Spacer(Modifier.height(Spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = NamazTheme.colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    "Kılındı",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PrayerCheckCard(
    day: DayTimes,
    tomorrow: DayTimes?,
    now: LocalDateTime,
    records: Set<Prayer>,
    onTogglePrayer: ((Prayer) -> Unit)?,
) {
    val next = remember(now, day, tomorrow) { findNextTime(now, day, tomorrow) }
    NamazCard(contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.lg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Bugünün namazları",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${records.size} / 5",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = NamazTheme.colors.accent,
            )
        }
        Spacer(Modifier.height(Spacing.lg))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Prayer.entries.forEach { prayer ->
                val prayed = prayer in records
                val isNext = !prayed && next?.date == day.date && next.timeKey == prayer.timeKey
                PrayerCheckItem(
                    prayer = prayer,
                    prayed = prayed,
                    isNext = isNext,
                    enabled = onTogglePrayer != null,
                    onClick = { onTogglePrayer?.invoke(prayer) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PrayerCheckItem(
    prayer: Prayer,
    prayed: Boolean,
    isNext: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NamazTheme.colors
    Column(
        modifier = modifier
            .toggleable(
                value = prayed,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            prayed -> colors.accent
                            isNext -> colors.accentContainer
                            else -> colors.surfaceVariant
                        }
                    )
                    .border(
                        BorderStroke(
                            width = if (isNext && !prayed) 1.5.dp else 1.dp,
                            color = when {
                                prayed -> colors.accent
                                isNext -> colors.accent
                                else -> colors.outline
                            },
                        ),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = prayerIcon(prayer),
                    contentDescription = null,
                    tint = when {
                        prayed -> colors.onAccent
                        isNext -> colors.accent
                        else -> colors.foreground
                    },
                    modifier = Modifier.size(24.dp),
                )
            }
            if (prayed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .border(1.5.dp, colors.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            prayer.label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                isNext -> colors.accent
                prayed -> colors.foreground
                else -> colors.mutedForeground
            },
            maxLines = 1,
        )
    }
}

private fun prayerIcon(prayer: Prayer): ImageVector = when (prayer) {
    Prayer.SABAH -> Icons.Outlined.WbTwilight
    Prayer.OGLE -> Icons.Outlined.WbSunny
    Prayer.IKINDI -> Icons.Outlined.LightMode
    Prayer.AKSAM -> Icons.Outlined.NightsStay
    Prayer.YATSI -> Icons.Outlined.Bedtime
}

@Composable
private fun VerseCard(verse: Verse, onNextVerse: () -> Unit) {
    NamazCard(contentPadding = PaddingValues(Spacing.xl)) {
        Text(
            "Günün ayeti",
            style = MaterialTheme.typography.labelMedium,
            color = NamazTheme.colors.accent,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = verse.reference,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = verse.translation,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "Meal: ${verse.translator} • Kaynak: Açık Kuran (acikkuran.com)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xs))
        TextButton(
            onClick = onNextVerse,
            colors = ButtonDefaults.textButtonColors(contentColor = NamazTheme.colors.accent),
            contentPadding = PaddingValues(horizontal = Spacing.xs, vertical = Spacing.xs),
            modifier = Modifier.heightIn(min = Sizes.touch),
        ) {
            Text("Başka ayet", style = MaterialTheme.typography.labelLarge)
        }
    }
}
