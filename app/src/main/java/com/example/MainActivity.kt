package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.UserPreferencesDataStore
import com.example.data.location.DeviceLocationResolver
import com.example.data.remote.WeatherNetworkClient
import com.example.data.repository.WeatherRepository
import com.example.ui.SkyWearScreen
import com.example.ui.WeatherViewModel
import com.example.ui.theme.ZipWearTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferencesStore = UserPreferencesDataStore(applicationContext)
        val locationResolver = DeviceLocationResolver(
            context = applicationContext,
            reverseGeoService = WeatherNetworkClient.reverseGeoService
        )
        val repository = WeatherRepository(
            zippopotamService = WeatherNetworkClient.zippopotamService,
            geoService = WeatherNetworkClient.geoService,
            weatherService = WeatherNetworkClient.weatherService,
            preferencesStore = preferencesStore,
            locationResolver = locationResolver
        )

        setContent {
            ZipWearTheme {
                val viewModel: WeatherViewModel = viewModel(
                    factory = WeatherViewModel.Factory(repository)
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                SkyWearScreen(
                    uiState = uiState,
                    onZipInputChange = viewModel::onZipInputChange,
                    onClearZipInput = viewModel::clearZipInput,
                    onAnalyzeZip = viewModel::analyzeZipCode,
                    onUseGpsLocation = viewModel::analyzeCurrentGpsLocation,
                    onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                    onSelectDay = viewModel::selectDay,
                    onSelectStyle = viewModel::selectStyle,
                    onSelectSensitivity = viewModel::selectSensitivity,
                    onToggleUnit = viewModel::toggleTemperatureUnit,
                    onSetUnit = viewModel::setTemperatureUnit,
                    onToggleChecklistItem = viewModel::toggleChecklistItem,
                    onOpenPreferences = viewModel::openPreferencesSheet,
                    onClosePreferences = viewModel::closePreferencesSheet
                )
            }
        }
    }
}
