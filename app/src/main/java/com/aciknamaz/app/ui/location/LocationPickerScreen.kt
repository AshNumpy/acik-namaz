package com.aciknamaz.app.ui.location

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.displayName
import com.aciknamaz.app.ui.components.ErrorCard
import com.aciknamaz.app.ui.components.LoadingBox
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerScreen(
    onDone: () -> Unit,
    onBack: () -> Unit,
    title: String = "Konum seç",
) {
    val viewModel = containerViewModel { LocationPickerViewModel(it) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.done) {
        if (state.done) onDone()
    }

    BackHandler(enabled = state.selectedState != null) {
        viewModel.backToStates()
    }

    val backAction = {
        if (state.selectedState != null) viewModel.backToStates() else onBack()
    }

    androidx.compose.material3.Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
                title = {
                    Text(
                        state.selectedState?.let { displayName(it.name) } ?: title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = backAction) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.lg),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(if (state.selectedState == null) "İl ara" else "İlçe ara")
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(Spacing.md),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
            )
            Spacer(Modifier.height(Spacing.md))
            when {
                state.selectedState == null -> {
                    if (state.loadingStates) {
                        LoadingBox(label = "İller yükleniyor…")
                    } else if (state.statesError != null) {
                        ErrorCard(
                            title = "İller yüklenemedi",
                            message = state.statesError ?: "İnternet bağlantını kontrol et.",
                            onRetry = viewModel::retry,
                        )
                    } else {
                        val filtered = remember(state.states, state.query) {
                            filterNames(state.states.map { NamedItem(it.id, it.name) }, state.query)
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = Spacing.xxl),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                PickerRow(
                                    name = displayName(item.name),
                                    onClick = {
                                        val selected = state.states.first { it.id == item.id }
                                        viewModel.selectState(selected)
                                    },
                                )
                            }
                        }
                    }
                }
                else -> {
                    when {
                        state.loadingDistricts -> LoadingBox(label = "İlçeler yükleniyor…")
                        state.districtsError != null -> ErrorCard(
                            title = "İlçeler yüklenemedi",
                            message = state.districtsError ?: "İnternet bağlantını kontrol et.",
                            onRetry = viewModel::retry,
                        )
                        else -> {
                            val filtered = remember(state.districts, state.query) {
                                filterNames(state.districts.map { NamedItem(it.id, it.name) }, state.query)
                            }
                            if (state.saveError != null) {
                                Text(
                                    state.saveError ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(bottom = Spacing.sm),
                                )
                            }
                            if (state.saving) {
                                Row(
                                    modifier = Modifier.padding(vertical = Spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.width(Spacing.sm))
                                    Text("Konum kaydediliyor…", style = MaterialTheme.typography.bodyMedium)
                                }
                                Spacer(Modifier.height(Spacing.sm))
                            }
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = Spacing.xxl),
                                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    PickerRow(
                                        name = displayName(item.name),
                                        enabled = !state.saving,
                                        onClick = {
                                            val selected = state.districts.first { it.id == item.id }
                                            viewModel.selectDistrict(selected)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NamedItem(val id: String, val name: String)

private fun filterNames(items: List<NamedItem>, query: String): List<NamedItem> {
    val q = query.trim()
    if (q.isEmpty()) return items
    val lower = q.lowercase(com.aciknamaz.app.domain.TR_LOCALE)
    return items.filter { it.name.lowercase(com.aciknamaz.app.domain.TR_LOCALE).contains(lower) }
}

@Composable
private fun PickerRow(
    name: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(Spacing.md + Spacing.xs),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = NamazTheme.colors.mutedForeground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(Spacing.md))
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = NamazTheme.colors.mutedForeground,
            )
        }
    }
}
