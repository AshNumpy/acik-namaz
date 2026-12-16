package com.aciknamaz.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.LocationSelection
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.TR_ZONE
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
import java.time.YearMonth

data class CalendarUiState(
    val today: LocalDate = LocalDate.now(TR_ZONE),
    val now: LocalDateTime = LocalDateTime.now(TR_ZONE),
    val month: YearMonth = YearMonth.from(LocalDate.now(TR_ZONE)),
    val recordsByDate: Map<LocalDate, Set<Prayer>> = emptyMap(),
    val selectedDate: LocalDate? = null,
    val weekDays: List<DayTimes> = emptyList(),
    val weekLoading: Boolean = false,
    val weekError: String? = null,
)

class CalendarViewModel(private val container: AppContainer) : ViewModel() {
    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()
    private var currentLocation: LocationSelection? = null
    private var weekJob: Job? = null

    init {
        viewModelScope.launch {
            _uiState.map { it.month }
                .distinctUntilChanged()
                .flatMapLatest { month ->
                    container.prayerRecordRepository.observeRange(month.atDay(1), month.atEndOfMonth())
                        .map { records -> month to records }
                }
                .collect { (month, records) ->
                    _uiState.update { state ->
                        if (state.month == month) state.copy(recordsByDate = records) else state
                    }
                }
        }
        viewModelScope.launch {
            container.settingsRepository.settings.map { it.location }.distinctUntilChanged().collect { location ->
                currentLocation = location
                loadWeek(location)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val previousDate = _uiState.value.today
                val now = LocalDateTime.now(TR_ZONE)
                val newToday = now.toLocalDate()
                _uiState.update { state ->
                    if (newToday != state.today) {
                        val newMonth = if (state.month == YearMonth.from(state.today)) YearMonth.from(newToday) else state.month
                        state.copy(
                            now = now,
                            today = newToday,
                            month = newMonth,
                            selectedDate = state.selectedDate?.takeIf { !it.isAfter(newToday) },
                        )
                    } else {
                        state.copy(now = now)
                    }
                }
                if (newToday != previousDate) loadWeek(currentLocation)
                delay(30_000L - System.currentTimeMillis() % 30_000L)
            }
        }
    }

    private fun loadWeek(location: LocationSelection?) {
        weekJob?.cancel()
        if (location == null) {
            _uiState.update { it.copy(weekDays = emptyList(), weekLoading = false, weekError = null) }
            return
        }
        weekJob = viewModelScope.launch {
            _uiState.update { it.copy(weekLoading = true, weekError = null) }
            val result = container.prayerTimesRepository.loadDays(location, LocalDate.now(TR_ZONE), 7)
            result.fold(
                onSuccess = { days ->
                    _uiState.update { it.copy(weekDays = days, weekLoading = false, weekError = null) }
                },
                onFailure = {
                    _uiState.update { it.copy(weekDays = emptyList(), weekLoading = false, weekError = "Vakitler alınamadı") }
                },
            )
        }
    }

    fun retryWeek() {
        loadWeek(currentLocation)
    }

    fun changeMonth(delta: Long) {
        _uiState.update { state ->
            val newMonth = state.month.plusMonths(delta)
            state.copy(month = newMonth, recordsByDate = emptyMap(), selectedDate = null)
        }
    }

    fun goToToday() {
        val today = LocalDate.now(TR_ZONE)
        _uiState.update { state ->
            state.copy(today = today, month = YearMonth.from(today), recordsByDate = emptyMap(), selectedDate = null)
        }
    }

    fun selectDay(date: LocalDate) {
        if (date.isAfter(LocalDate.now(TR_ZONE))) return
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun closeDay() {
        _uiState.update { it.copy(selectedDate = null) }
    }

    fun setCompleted(date: LocalDate, prayer: Prayer, completed: Boolean) {
        viewModelScope.launch {
            container.prayerRecordRepository.setCompleted(date, prayer, completed)
        }
    }
}
