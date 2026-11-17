package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.repository.WeatherRepository
import com.example.domain.WeatherOutfitAnalyzer
import com.example.domain.model.DayWeatherAnalysis
import com.example.domain.model.OutfitRecommendation
import com.example.domain.model.OutfitStyle
import com.example.domain.model.ThermalSensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ForecastContentState {
    data object Welcome : ForecastContentState
    data class Loading(val zipQuery: String, val isGpsLookup: Boolean = false) : ForecastContentState
    data class Success(
        val days: List<DayWeatherAnalysis>,
        val selectedDayIndex: Int,
        val activeDay: DayWeatherAnalysis,
        val recommendation: OutfitRecommendation
    ) : ForecastContentState
    data class Error(val zipQuery: String, val message: String) : ForecastContentState
}

data class ZipWearUiState(
    val zipInput: String = "",
    val preferences: UserPreferences = UserPreferences(),
    val contentState: ForecastContentState = ForecastContentState.Welcome,
    val checkedChecklistItems: Set<String> = emptySet(),
    val isPreferencesSheetOpen: Boolean = false
)

class WeatherViewModel(
    private val repository: WeatherRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZipWearUiState())
    val uiState: StateFlow<ZipWearUiState> = _uiState.asStateFlow()

    private var cachedDays: List<DayWeatherAnalysis> = emptyList()
    private var selectedDayIndex: Int = 0

    init {
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                _uiState.update { current ->
                    val updatedContent = if (cachedDays.isNotEmpty()) {
                        buildSuccessState(
                            days = cachedDays,
                            dayIndex = selectedDayIndex,
                            prefs = prefs
                        )
                    } else {
                        current.contentState
                    }
                    current.copy(
                        preferences = prefs,
                        contentState = updatedContent
                    )
                }
            }
        }

        viewModelScope.launch {
            val initialPrefs = repository.preferencesFlow.first()
            if (initialPrefs.lastZipCode.isNotBlank()) {
                _uiState.update { it.copy(zipInput = initialPrefs.lastZipCode) }
                analyzeZipCode(initialPrefs.lastZipCode)
            }
        }
    }

    fun onZipInputChange(newValue: String) {
        if (newValue.length <= 16) {
            _uiState.update { it.copy(zipInput = newValue) }
        }
    }

    fun clearZipInput() {
        _uiState.update { it.copy(zipInput = "") }
    }

    fun analyzeZipCode(rawZip: String = _uiState.value.zipInput) {
        val query = rawZip.trim()
        if (query.isEmpty()) {
            _uiState.update {
                it.copy(
                    contentState = ForecastContentState.Error(
                        zipQuery = "",
                        message = "Please enter a 5-digit US zip code or postal code."
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                zipInput = query,
                contentState = ForecastContentState.Loading(query)
            )
        }

        viewModelScope.launch {
            val result = repository.fetchWeatherForZip(query)
            result.fold(
                onSuccess = { days ->
                    cachedDays = days
                    selectedDayIndex = 0
                    val prefs = _uiState.value.preferences
                    _uiState.update {
                        it.copy(
                            checkedChecklistItems = emptySet(),
                            contentState = buildSuccessState(days, 0, prefs)
                        )
                    }
                },
                onFailure = { error ->
                    cachedDays = emptyList()
                    _uiState.update {
                        it.copy(
                            contentState = ForecastContentState.Error(
                                zipQuery = query,
                                message = error.message ?: "Unable to analyze weather for $query."
                            )
                        )
                    }
                }
            )
        }
    }

    fun analyzeCurrentGpsLocation() {
        _uiState.update {
            it.copy(
                contentState = ForecastContentState.Loading(
                    zipQuery = "GPS",
                    isGpsLookup = true
                )
            )
        }

        viewModelScope.launch {
            val result = repository.fetchWeatherForGps()
            result.fold(
                onSuccess = { days ->
                    cachedDays = days
                    selectedDayIndex = 0
                    val prefs = _uiState.value.preferences
                    val detectedZip = days.firstOrNull()?.zipCode.orEmpty()
                    _uiState.update {
                        it.copy(
                            zipInput = if (detectedZip == "GPS") it.zipInput else detectedZip,
                            checkedChecklistItems = emptySet(),
                            contentState = buildSuccessState(days, 0, prefs)
                        )
                    }
                },
                onFailure = { error ->
                    cachedDays = emptyList()
                    _uiState.update {
                        it.copy(
                            contentState = ForecastContentState.Error(
                                zipQuery = "",
                                message = error.message
                                    ?: "Unable to determine your zip code from GPS."
                            )
                        )
                    }
                }
            )
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                contentState = ForecastContentState.Error(
                    zipQuery = it.zipInput,
                    message = "Location permission was denied. Grant location access in Settings or enter any zip code manually."
                )
            )
        }
    }

    fun selectDay(index: Int) {
        if (cachedDays.isEmpty() || index !in cachedDays.indices) return
        selectedDayIndex = index
        val prefs = _uiState.value.preferences
        _uiState.update {
            it.copy(
                checkedChecklistItems = emptySet(),
                contentState = buildSuccessState(cachedDays, index, prefs)
            )
        }
    }

    fun selectStyle(style: OutfitStyle) {
        viewModelScope.launch {
            repository.setStylePreference(style)
        }
    }

    fun selectSensitivity(sensitivity: ThermalSensitivity) {
        viewModelScope.launch {
            repository.setThermalSensitivity(sensitivity)
        }
    }

    fun toggleTemperatureUnit() {
        val next = !_uiState.value.preferences.useCelsius
        viewModelScope.launch {
            repository.setUseCelsius(next)
        }
    }

    fun setTemperatureUnit(useCelsius: Boolean) {
        viewModelScope.launch {
            repository.setUseCelsius(useCelsius)
        }
    }

    fun toggleChecklistItem(item: String) {
        _uiState.update { state ->
            val updated = if (item in state.checkedChecklistItems) {
                state.checkedChecklistItems - item
            } else {
                state.checkedChecklistItems + item
            }
            state.copy(checkedChecklistItems = updated)
        }
    }

    fun openPreferencesSheet() {
        _uiState.update { it.copy(isPreferencesSheetOpen = true) }
    }

    fun closePreferencesSheet() {
        _uiState.update { it.copy(isPreferencesSheetOpen = false) }
    }

    private fun buildSuccessState(
        days: List<DayWeatherAnalysis>,
        dayIndex: Int,
        prefs: UserPreferences
    ): ForecastContentState.Success {
        val safeIndex = dayIndex.coerceIn(0, days.lastIndex)
        val activeDay = days[safeIndex]
        val recommendation = WeatherOutfitAnalyzer.analyze(
            weather = activeDay,
            style = prefs.stylePreference,
            sensitivity = prefs.thermalSensitivity,
            useCelsius = prefs.useCelsius
        )
        return ForecastContentState.Success(
            days = days,
            selectedDayIndex = safeIndex,
            activeDay = activeDay,
            recommendation = recommendation
        )
    }

    class Factory(private val repository: WeatherRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WeatherViewModel(repository) as T
        }
    }
}
