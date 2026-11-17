package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.OutfitStyle
import com.example.domain.model.SavedLocation
import com.example.domain.model.ThermalSensitivity
import com.example.ui.components.HourlyForecastCurveCard
import com.example.ui.components.OutfitBlueprintSection
import com.example.ui.components.WeatherHeroCard

private val POPULAR_ZIPS = listOf(
    "10001" to "NYC",
    "94107" to "SF",
    "60611" to "Chicago",
    "33139" to "Miami",
    "98101" to "Seattle",
    "80202" to "Denver"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkyWearScreen(
    uiState: ZipWearUiState,
    onZipInputChange: (String) -> Unit,
    onClearZipInput: () -> Unit,
    onAnalyzeZip: (String) -> Unit,
    onUseGpsLocation: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onSelectStyle: (OutfitStyle) -> Unit,
    onSelectSensitivity: (ThermalSensitivity) -> Unit,
    onToggleUnit: () -> Unit,
    onSetUnit: (Boolean) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onOpenPreferences: () -> Unit,
    onClosePreferences: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onUseGpsLocation()
        } else {
            onLocationPermissionDenied()
        }
    }

    val requestGpsLookup: () -> Unit = {
        focusManager.clearFocus()
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            onUseGpsLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpandedLayout = maxWidth >= 840.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("skywear_main_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = if (isExpandedLayout) 1140.dp else 640.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TopHeaderBar(
                            useCelsius = uiState.preferences.useCelsius,
                            onToggleUnit = onToggleUnit,
                            onOpenPreferences = onOpenPreferences
                        )

                        ZipCodeSearchCard(
                            zipInput = uiState.zipInput,
                            recentLocations = uiState.preferences.recentLocations,
                            isLoadingGps = (uiState.contentState as? ForecastContentState.Loading)?.isGpsLookup == true,
                            onZipInputChange = onZipInputChange,
                            onClearZipInput = onClearZipInput,
                            onSubmit = {
                                focusManager.clearFocus()
                                onAnalyzeZip(uiState.zipInput)
                            },
                            onUseGps = requestGpsLookup,
                            onSelectQuickZip = { zip ->
                                focusManager.clearFocus()
                                onAnalyzeZip(zip)
                            }
                        )
                    }
                }

                item {
                    AnimatedContent(
                        targetState = uiState.contentState,
                        label = "forecast_state_transition",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = if (isExpandedLayout) 1140.dp else 640.dp)
                    ) { state ->
                        when (state) {
                            is ForecastContentState.Welcome -> {
                                WelcomeHeroSection(
                                    onSelectSampleZip = onAnalyzeZip,
                                    onUseGps = requestGpsLookup
                                )
                            }

                            is ForecastContentState.Loading -> {
                                LoadingForecastCard(
                                    zipQuery = state.zipQuery,
                                    isGpsLookup = state.isGpsLookup
                                )
                            }

                            is ForecastContentState.Error -> {
                                ErrorForecastCard(
                                    message = state.message,
                                    onRetry = {
                                        val targetZip = state.zipQuery.ifBlank { uiState.zipInput }
                                        if (targetZip.isBlank()) {
                                            requestGpsLookup()
                                        } else {
                                            onAnalyzeZip(targetZip)
                                        }
                                    }
                                )
                            }

                            is ForecastContentState.Success -> {
                                ForecastResultsContent(
                                    state = state,
                                    uiState = uiState,
                                    isExpandedLayout = isExpandedLayout,
                                    onSelectDay = onSelectDay,
                                    onSelectStyle = onSelectStyle,
                                    onRefresh = { onAnalyzeZip(state.activeDay.zipCode) },
                                    onToggleChecklistItem = onToggleChecklistItem,
                                    onOpenPreferences = onOpenPreferences
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (uiState.isPreferencesSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onClosePreferences,
            sheetState = sheetState
        ) {
            PreferencesBottomSheetContent(
                selectedStyle = uiState.preferences.stylePreference,
                selectedSensitivity = uiState.preferences.thermalSensitivity,
                useCelsius = uiState.preferences.useCelsius,
                onSelectStyle = onSelectStyle,
                onSelectSensitivity = onSelectSensitivity,
                onSetUnit = onSetUnit,
                onDone = onClosePreferences
            )
        }
    }
}

@Composable
private fun TopHeaderBar(
    useCelsius: Boolean,
    onToggleUnit: () -> Unit,
    onOpenPreferences: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Checkroom,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onToggleUnit,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("unit_toggle_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = if (useCelsius) "°C" else "°F",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            IconButton(
                onClick = onOpenPreferences,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("open_preferences_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.settings_cd),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun ZipCodeSearchCard(
    zipInput: String,
    recentLocations: List<SavedLocation>,
    isLoadingGps: Boolean,
    onZipInputChange: (String) -> Unit,
    onClearZipInput: () -> Unit,
    onSubmit: () -> Unit,
    onUseGps: () -> Unit,
    onSelectQuickZip: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zip_search_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = zipInput,
                    onValueChange = onZipInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("zip_code_input"),
                    singleLine = true,
                    label = { Text(stringResource(R.string.zip_input_label)) },
                    placeholder = { Text(stringResource(R.string.zip_input_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search_zip_cd)
                        )
                    },
                    trailingIcon = {
                        if (zipInput.isNotEmpty()) {
                            IconButton(
                                onClick = onClearZipInput,
                                modifier = Modifier.testTag("clear_zip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.clear_input_cd)
                                )
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() })
                )

                FilledTonalIconButton(
                    onClick = onUseGps,
                    enabled = !isLoadingGps,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("gps_location_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    if (isLoadingGps) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = stringResource(R.string.use_gps_cd)
                        )
                    }
                }

                Button(
                    onClick = onSubmit,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("analyze_zip_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = stringResource(R.string.analyze_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (recentLocations.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.recent_zips_label),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    recentLocations.forEach { loc ->
                        AssistChip(
                            onClick = { onSelectQuickZip(loc.zipCode) },
                            label = {
                                Text(
                                    text = "${loc.zipCode} • ${loc.displayName}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("recent_zip_chip_${loc.zipCode}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroSection(
    onSelectSampleZip: (String) -> Unit,
    onUseGps: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("welcome_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Image(
                painter = painterResource(id = R.drawable.img_zipwear_welcome),
                contentDescription = stringResource(R.string.welcome_banner_cd),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                contentScale = ContentScale.Crop
            )

            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onUseGps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("welcome_gps_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.use_gps_chip),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.try_popular_zips),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    POPULAR_ZIPS.forEach { (zip, label) ->
                        AssistChip(
                            onClick = { onSelectSampleZip(zip) },
                            label = { Text("$zip $label") },
                            modifier = Modifier.testTag("sample_zip_$zip")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingForecastCard(
    zipQuery: String,
    isGpsLookup: Boolean = false
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loading_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
                text = if (isGpsLookup) "Locating via GPS" else "Checking $zipQuery",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isGpsLookup) {
                    stringResource(R.string.detecting_gps_location)
                } else {
                    stringResource(R.string.loading_weather)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ErrorForecastCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("error_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("retry_button")
            ) {
                Text(stringResource(R.string.retry_button))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForecastResultsContent(
    state: ForecastContentState.Success,
    uiState: ZipWearUiState,
    isExpandedLayout: Boolean,
    onSelectDay: (Int) -> Unit,
    onSelectStyle: (OutfitStyle) -> Unit,
    onRefresh: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onOpenPreferences: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Controls strip: Today / Tomorrow + Occasion Style chips + Comfort pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.days.size > 1) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.testTag("day_selector_row")
                ) {
                    state.days.forEachIndexed { index, _ ->
                        SegmentedButton(
                            selected = state.selectedDayIndex == index,
                            onClick = { onSelectDay(index) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = state.days.size
                            ),
                            modifier = Modifier.testTag("day_tab_$index")
                        ) {
                            Text(
                                text = if (index == 0) {
                                    stringResource(R.string.today_tab)
                                } else {
                                    stringResource(R.string.tomorrow_tab)
                                }
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = onOpenPreferences,
                modifier = Modifier.testTag("sensitivity_pill_button")
            ) {
                Text(
                    text = uiState.preferences.thermalSensitivity.label,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Style Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutfitStyle.entries.forEach { style ->
                val selected = uiState.preferences.stylePreference == style
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStyle(style) },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("style_chip_${style.name}")
                )
            }
        }

        if (isExpandedLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(0.46f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    WeatherHeroCard(
                        weather = state.activeDay,
                        useCelsius = uiState.preferences.useCelsius,
                        onRefresh = onRefresh
                    )
                    HourlyForecastCurveCard(
                        slices = state.activeDay.hourlySlices,
                        useCelsius = uiState.preferences.useCelsius
                    )
                }

                OutfitBlueprintSection(
                    recommendation = state.recommendation,
                    useCelsius = uiState.preferences.useCelsius,
                    checkedItems = uiState.checkedChecklistItems,
                    onToggleChecklistItem = onToggleChecklistItem,
                    modifier = Modifier.weight(0.54f)
                )
            }
        } else {
            WeatherHeroCard(
                weather = state.activeDay,
                useCelsius = uiState.preferences.useCelsius,
                onRefresh = onRefresh
            )
            HourlyForecastCurveCard(
                slices = state.activeDay.hourlySlices,
                useCelsius = uiState.preferences.useCelsius
            )
            OutfitBlueprintSection(
                recommendation = state.recommendation,
                useCelsius = uiState.preferences.useCelsius,
                checkedItems = uiState.checkedChecklistItems,
                onToggleChecklistItem = onToggleChecklistItem
            )
        }
    }
}

@Composable
private fun PreferencesBottomSheetContent(
    selectedStyle: OutfitStyle,
    selectedSensitivity: ThermalSensitivity,
    useCelsius: Boolean,
    onSelectStyle: (OutfitStyle) -> Unit,
    onSelectSensitivity: (ThermalSensitivity) -> Unit,
    onSetUnit: (Boolean) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = stringResource(R.string.preferences_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.preferences_style_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutfitStyle.entries.forEach { style ->
                val isSelected = selectedStyle == style
                Surface(
                    onClick = { onSelectStyle(style) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pref_style_${style.name}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = style.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.preferences_thermal_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThermalSensitivity.entries.forEach { sensitivity ->
                    FilterChip(
                        selected = selectedSensitivity == sensitivity,
                        onClick = { onSelectSensitivity(sensitivity) },
                        label = { Text(sensitivity.label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pref_thermal_${sensitivity.name}")
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.preferences_unit_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = !useCelsius,
                    onClick = { onSetUnit(false) },
                    label = { Text("Fahrenheit (°F)") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = useCelsius,
                    onClick = { onSetUnit(true) },
                    label = { Text("Celsius (°C)") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("preferences_done_button")
        ) {
            Text(stringResource(R.string.done_button))
        }
    }
}
