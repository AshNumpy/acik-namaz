package com.aciknamaz.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.LocationSelection
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.Verse
import com.aciknamaz.app.domain.dailyVerseIndex
import com.aciknamaz.app.domain.nextVerseIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

data class HomeUiState(
    val location: LocationSelection? = null,
    val loading: Boolean = true,
    val day: DayTimes? = null,
    val tomorrow: DayTimes? = null,
    val now: LocalDateTime = LocalDateTime.now(TR_ZONE),
    val error: String? = null,
    val offline: Boolean = false,
    val lastRefreshedAt: Long? = null,
    val records: Set<Prayer> = emptySet(),
    val verse: Verse? = null,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var verseList: List<Verse> = emptyList()

    init {
        viewModelScope.launch {
            runCatching { container.verseRepository.verses() }.getOrNull()?.let { list ->
                if (list.isNotEmpty()) {
                    verseList = list
                    showDailyVerse(LocalDate.now(TR_ZONE))
                }
            }
        }
        viewModelScope.launch {
            container.settingsRepository.settings.map { it.location }.distinctUntilChanged().collect { location ->
                val lastRefreshed = container.settingsRepository.current().lastRefreshedAt
                _uiState.update {
                    it.copy(
                        location = location,
                        lastRefreshedAt = lastRefreshed,
                        loading = location != null,
                        day = null,
                        tomorrow = null,
                        error = null,
                    )
                }
                if (location == null) {
                    _uiState.update { it.copy(loading = false) }
                } else {
                    load(location)
                }
            }
        }
        viewModelScope.launch {
            _uiState.map { it.day?.date ?: LocalDate.now(TR_ZONE) }
                .distinctUntilChanged()
                .flatMapLatest { date -> container.prayerRecordRepository.observeByDate(date) }
                .collect { records -> _uiState.update { it.copy(records = records) } }
        }
        viewModelScope.launch {
            while (isActive) {
                val previousDate = _uiState.value.now.toLocalDate()
                val now = LocalDateTime.now(TR_ZONE)
                _uiState.update { it.copy(now = now) }
                if (now.toLocalDate() != previousDate) {
                    showDailyVerse(now.toLocalDate())
                    _uiState.value.location?.let { location -> load(location, now.toLocalDate()) }
                }
                delay(1000L - System.currentTimeMillis() % 1000L)
            }
        }
    }

    fun retry() {
        val location = _uiState.value.location ?: return
        load(location, LocalDate.now(TR_ZONE), forceRefresh = true)
    }

    fun setPrayerCompleted(prayer: Prayer, completed: Boolean) {
        val date = _uiState.value.day?.date ?: return
        viewModelScope.launch {
            container.prayerRecordRepository.setCompleted(date, prayer, completed)
        }
    }

    fun nextVerse() {
        val list = verseList
        if (list.size <= 1) return
        val current = _uiState.value.verse ?: return
        val currentIndex = list.indexOfFirst { it == current }.coerceAtLeast(0)
        val nextIndex = nextVerseIndex(currentIndex, list.size) { bound -> Random.nextInt(bound) }
        _uiState.update { it.copy(verse = list[nextIndex]) }
    }

    private fun showDailyVerse(date: LocalDate) {
        if (verseList.isEmpty()) return
        val index = dailyVerseIndex(date.toEpochDay(), verseList.size)
        _uiState.update { it.copy(verse = verseList[index]) }
    }

    private fun load(location: LocationSelection, date: LocalDate = LocalDate.now(TR_ZONE), forceRefresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = it.day == null, error = null) }
            val result = container.prayerTimesRepository.loadForHome(location, date, forceRefresh)
            result.fold(
                onSuccess = { home ->
                    val lastRefreshed = container.settingsRepository.current().lastRefreshedAt
                    _uiState.update {
                        it.copy(
                            loading = false,
                            day = home.today,
                            tomorrow = home.tomorrow,
                            offline = home.offline,
                            error = null,
                            lastRefreshedAt = lastRefreshed,
                        )
                    }
                    launch { container.prayerTimesRepository.prefetchNextMonth(location, date) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            error = error.message ?: "Vakitler alınamadı",
                            day = null,
                            tomorrow = null,
                        )
                    }
                },
            )
        }
    }
}
