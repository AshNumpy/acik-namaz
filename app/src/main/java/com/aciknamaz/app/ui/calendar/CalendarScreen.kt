package com.aciknamaz.app.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.activeTimeKey
import com.aciknamaz.app.domain.allPrayersCompleted
import com.aciknamaz.app.domain.formatDayHeader
import com.aciknamaz.app.domain.formatMonthTitle
import com.aciknamaz.app.domain.formatTime
import com.aciknamaz.app.domain.formatTurkishDate
import com.aciknamaz.app.domain.formatWeekdayShort
import com.aciknamaz.app.domain.prayer
import com.aciknamaz.app.ui.components.NamazCard
import com.aciknamaz.app.ui.components.ScreenTitle
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Radius
import com.aciknamaz.app.ui.theme.Sizes
import com.aciknamaz.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen() {
    val viewModel = containerViewModel { CalendarViewModel(it) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentMonth = YearMonth.from(state.today)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            item(key = "title") { ScreenTitle("Takvim") }
            item(key = "calendar") {
                NamazCard(contentPadding = PaddingValues(Spacing.md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { viewModel.changeMonth(-1) }, modifier = Modifier.size(Sizes.touch)) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Önceki ay")
                        }
                        Text(
                            formatMonthTitle(state.month),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { viewModel.changeMonth(1) }, modifier = Modifier.size(Sizes.touch)) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Sonraki ay")
                        }
                    }
                    if (state.month != currentMonth) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = viewModel::goToToday) {
                                Text("Bugüne dön", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    } else {
                        Spacer(Modifier.height(Spacing.xs))
                    }
                    WeekdayHeader()
                    Spacer(Modifier.height(Spacing.xs))
                    MonthGrid(
                        month = state.month,
                        today = state.today,
                        selectedDate = state.selectedDate,
                        recordsByDate = state.recordsByDate,
                        onSelectDate = viewModel::selectDay,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Sizes.dot)
                                .clip(CircleShape)
                                .background(NamazTheme.colors.accent),
                        )
                        Text(
                            "Kılınan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .size(Sizes.dot)
                                .clip(CircleShape)
                                .background(NamazTheme.colors.mutedForeground.copy(alpha = 0.35f)),
                        )
                        Text(
                            "Kılınmayan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = NamazTheme.colors.star,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(Spacing.xs))
                            Text(
                                "Tüm vakitler",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item(key = "week") {
                WeeklyTimesCard(
                    weekDays = state.weekDays,
                    today = state.today,
                    now = state.now,
                    loading = state.weekLoading,
                    error = state.weekError,
                    onRetry = viewModel::retryWeek,
                )
            }
        }

        val selectedDate = state.selectedDate
        if (selectedDate != null) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeDay,
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                DayDetailContent(
                    date = selectedDate,
                    records = state.recordsByDate[selectedDate].orEmpty(),
                    onToggle = { prayer, completed -> viewModel.setCompleted(selectedDate, prayer, completed) },
                )
            }
        }
    }
}

@Composable
private fun WeeklyTimesCard(
    weekDays: List<DayTimes>,
    today: LocalDate,
    now: java.time.LocalDateTime,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
) {
    val dayColumnWidth = 54.dp
    val timeColumnWidth = 46.dp
    val tableWidth = dayColumnWidth + timeColumnWidth * TimeKey.entries.size
    NamazCard(contentPadding = PaddingValues(vertical = Spacing.lg)) {
        Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
            Text("Haftalık vakitler", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(Spacing.sm))
        when {
            loading && weekDays.isEmpty() -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        "Vakitler yükleniyor…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            error != null && weekDays.isEmpty() -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm, bottom = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetry) {
                        Text("Tekrar dene", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            weekDays.isEmpty() -> {
                Text(
                    "Konum seçilince vakitler görünür.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                )
            }
            else -> {
                val todayTimes = weekDays.firstOrNull { it.date == today } ?: weekDays.first()
                val activeKey = activeTimeKey(todayTimes, now.toLocalTime())
                Column(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.lg),
                ) {
                    Row(modifier = Modifier.width(tableWidth), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(dayColumnWidth))
                        TimeKey.entries.forEach { key ->
                            WeekCell(
                                text = key.label,
                                width = timeColumnWidth,
                                color = if (key == activeKey) NamazTheme.colors.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                bold = key == activeKey,
                                isHeader = true,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    weekDays.forEachIndexed { index, day ->
                        val isToday = day.date == today
                        Row(
                            modifier = Modifier.width(tableWidth).heightIn(min = 40.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isToday) "Bugün" else formatWeekdayShort(day.date),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(dayColumnWidth),
                            )
                            TimeKey.entries.forEach { key ->
                                WeekCell(
                                    text = formatTime(day.timeOf(key)),
                                    width = timeColumnWidth,
                                    highlighted = isToday && key == activeKey,
                                    color = if (isToday && key == activeKey) NamazTheme.colors.accent else MaterialTheme.colorScheme.onSurface,
                                    bold = isToday && key == activeKey,
                                )
                            }
                        }
                        if (index < weekDays.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekCell(
    text: String,
    width: Dp,
    color: Color,
    highlighted: Boolean = false,
    bold: Boolean = false,
    isHeader: Boolean = false,
) {
    Box(
        modifier = Modifier.width(width).padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (highlighted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Radius.inner)
                    .background(NamazTheme.colors.accentContainer)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = color,
                    maxLines = 1,
                )
            }
        } else {
            Text(
                text,
                style = (if (isHeader) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium).copy(
                    fontFeatureSettings = if (text.contains(":")) "tnum" else null,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = color,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WeekdayHeader() {
    val labels = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sm)) {
        labels.forEach { label ->
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate?,
    recordsByDate: Map<LocalDate, Set<Prayer>>,
    onSelectDate: (LocalDate) -> Unit,
) {
    val cells = remember(month) {
        val list = mutableListOf<LocalDate?>()
        val first = month.atDay(1)
        repeat(first.dayOfWeek.value - 1) { list.add(null) }
        for (day in 1..month.lengthOfMonth()) list.add(month.atDay(day))
        while (list.size % 7 != 0) list.add(null)
        list
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(modifier = Modifier.weight(1f).height(58.dp))
                    } else {
                        CalendarDayCell(
                            date = date,
                            today = today,
                            selected = date == selectedDate,
                            records = recordsByDate[date].orEmpty(),
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    today: LocalDate,
    selected: Boolean,
    records: Set<Prayer>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NamazTheme.colors
    val star = colors.star
    val completed = allPrayersCompleted(records)
    val isFuture = date.isAfter(today)
    val isToday = date == today
    val prayedCount = records.size
    val dayDescription = buildString {
        append("${formatTurkishDate(date)}, $prayedCount/5 vakit kılındı")
        if (completed) append(", tüm vakitler tamamlandı")
        if (isFuture) append(", gelecek gün")
    }
    val shape = RoundedCornerShape(10.dp)
    val glowAlpha = if (completed) 0.23f else 0f
    val glowBorderAlpha = if (completed) 0.55f else 0f

    Column(
        modifier = modifier
            .padding(2.dp)
            .height(58.dp)
            .clip(shape)
            .background(if (selected) colors.accentContainer else Color.Transparent)
            .then(
                if (completed) Modifier.drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                star.copy(alpha = glowAlpha),
                                star.copy(alpha = glowAlpha * 0.35f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height * 0.45f),
                            radius = size.maxDimension * 0.78f,
                        ),
                    )
                } else Modifier
            )
            .then(
                when {
                    isToday -> Modifier.border(BorderStroke(Sizes.todayBorder, MaterialTheme.colorScheme.primary), shape)
                    completed -> Modifier.border(BorderStroke(1.dp, star.copy(alpha = glowBorderAlpha)), shape)
                    else -> Modifier
                }
            )
            .clickable(
                enabled = !isFuture,
                role = Role.Button,
                onClickLabel = if (isFuture) null else "Gün detayını aç",
                onClick = onClick,
            )
            .semantics { contentDescription = dayDescription },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum",
                fontWeight = if (isToday || completed) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isFuture) colors.mutedForeground.copy(alpha = 0.45f) else colors.foreground,
        )
        Spacer(Modifier.height(5.dp))
        if (completed) {
            CompletedDayStar()
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                Prayer.entries.forEach { prayer ->
                    val prayed = prayer in records
                    Box(
                        modifier = Modifier
                            .size(Sizes.dot)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isFuture -> colors.mutedForeground.copy(alpha = 0.15f)
                                    prayed -> colors.accent
                                    else -> colors.mutedForeground.copy(alpha = 0.35f)
                                }
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedDayStar() {
    val star = NamazTheme.colors.star
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(star.copy(alpha = 0.75f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Icon(
            Icons.Filled.Star,
            contentDescription = null,
            tint = star,
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun DayDetailContent(
    date: LocalDate,
    records: Set<Prayer>,
    onToggle: (Prayer, Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xl)
            .padding(bottom = Spacing.xxxl),
    ) {
        Text(formatDayHeader(date), style = MaterialTheme.typography.titleLarge)
        if (allPrayersCompleted(records)) {
            Spacer(Modifier.height(Spacing.sm))
            Row(
                modifier = Modifier
                    .clip(Radius.pill)
                    .background(NamazTheme.colors.star.copy(alpha = 0.14f))
                    .padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = NamazTheme.colors.star,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text("Tüm vakitler tamamlandı", style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Prayer.entries.forEach { prayer ->
            val prayed = prayer in records
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.settingsRow)
                    .clip(Radius.inner)
                    .clickable(role = Role.Button) { onToggle(prayer, !prayed) }
                    .padding(horizontal = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (prayed) {
                    Box(
                        modifier = Modifier.size(26.dp).clip(CircleShape).background(NamazTheme.colors.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Kılındı",
                            tint = NamazTheme.colors.onAccent,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline), CircleShape),
                    )
                }
                Spacer(Modifier.width(Spacing.md))
                Text(prayer.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(checked = prayed, onCheckedChange = { onToggle(prayer, it) })
            }
        }
    }
}
