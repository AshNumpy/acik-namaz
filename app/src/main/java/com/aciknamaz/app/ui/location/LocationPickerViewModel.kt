package com.aciknamaz.app.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.domain.DistrictItem
import com.aciknamaz.app.domain.StateItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LocationPickerUiState(
    val loadingStates: Boolean = true,
    val statesError: String? = null,
    val states: List<StateItem> = emptyList(),
    val selectedState: StateItem? = null,
    val loadingDistricts: Boolean = false,
    val districtsError: String? = null,
    val districts: List<DistrictItem> = emptyList(),
    val query: String = "",
    val saving: Boolean = false,
    val saveError: String? = null,
    val done: Boolean = false,
)

class LocationPickerViewModel(private val container: AppContainer) : ViewModel() {
    private val _uiState = MutableStateFlow(LocationPickerUiState())
    val uiState: StateFlow<LocationPickerUiState> = _uiState.asStateFlow()

    init {
        loadStates()
    }

    fun loadStates() {
        viewModelScope.launch {
            _uiState.update { it.copy(loadingStates = true, statesError = null) }
            container.locationRepository.states().fold(
                onSuccess = { list -> _uiState.update { it.copy(loadingStates = false, states = list) } },
                onFailure = { error -> _uiState.update { it.copy(loadingStates = false, statesError = error.message ?: "İller yüklenemedi") } },
            )
        }
    }

    fun selectState(state: StateItem) {
        _uiState.update { it.copy(selectedState = state, query = "", districts = emptyList(), districtsError = null, saveError = null) }
        loadDistricts(state.id)
    }

    fun loadDistricts(stateId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(loadingDistricts = true, districtsError = null) }
            container.locationRepository.districts(stateId).fold(
                onSuccess = { list -> _uiState.update { it.copy(loadingDistricts = false, districts = list) } },
                onFailure = { error -> _uiState.update { it.copy(loadingDistricts = false, districtsError = error.message ?: "İlçeler yüklenemedi") } },
            )
        }
    }

    fun backToStates() {
        _uiState.update { it.copy(selectedState = null, query = "", districts = emptyList(), districtsError = null, saveError = null) }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun selectDistrict(district: DistrictItem) {
        val state = _uiState.value.selectedState ?: return
        if (_uiState.value.saving) return
        viewModelScope.launch {
            _uiState.update { it.copy(saving = true, saveError = null) }
            runCatching { container.locationRepository.saveLocation(state, district) }.fold(
                onSuccess = {
                    container.applicationScope.launch { runCatching { container.alarmScheduler.rescheduleAll() } }
                    _uiState.update { it.copy(saving = false, done = true) }
                },
                onFailure = { error -> _uiState.update { it.copy(saving = false, saveError = error.message ?: "Konum kaydedilemedi") } },
            )
        }
    }

    fun retry() {
        val state = _uiState.value.selectedState
        if (state == null) loadStates() else loadDistricts(state.id)
    }
}
