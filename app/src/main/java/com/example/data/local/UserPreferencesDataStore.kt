package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.OutfitStyle
import com.example.domain.model.SavedLocation
import com.example.domain.model.ThermalSensitivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "skywear_prefs")

data class UserPreferences(
    val lastZipCode: String = "",
    val recentLocations: List<SavedLocation> = emptyList(),
    val useCelsius: Boolean = false,
    val stylePreference: OutfitStyle = OutfitStyle.CASUAL,
    val thermalSensitivity: ThermalSensitivity = ThermalSensitivity.BALANCED
)

class UserPreferencesDataStore(private val context: Context) {

    private object Keys {
        val LAST_ZIP = stringPreferencesKey("last_zip_code")
        val RECENT_LOCATIONS = stringPreferencesKey("recent_locations")
        val USE_CELSIUS = booleanPreferencesKey("use_celsius")
        val STYLE_PREFERENCE = stringPreferencesKey("style_preference")
        val THERMAL_SENSITIVITY = stringPreferencesKey("thermal_sensitivity")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val recentRaw = prefs[Keys.RECENT_LOCATIONS].orEmpty()
        val recents = if (recentRaw.isBlank()) {
            emptyList()
        } else {
            recentRaw.split(";;").mapNotNull { entry ->
                val parts = entry.split("::")
                if (parts.size == 2 && parts[0].isNotBlank()) {
                    SavedLocation(zipCode = parts[0], displayName = parts[1])
                } else {
                    null
                }
            }
        }

        val style = runCatching {
            OutfitStyle.valueOf(prefs[Keys.STYLE_PREFERENCE] ?: OutfitStyle.CASUAL.name)
        }.getOrDefault(OutfitStyle.CASUAL)

        val sensitivity = runCatching {
            ThermalSensitivity.valueOf(
                prefs[Keys.THERMAL_SENSITIVITY] ?: ThermalSensitivity.BALANCED.name
            )
        }.getOrDefault(ThermalSensitivity.BALANCED)

        UserPreferences(
            lastZipCode = prefs[Keys.LAST_ZIP].orEmpty(),
            recentLocations = recents,
            useCelsius = prefs[Keys.USE_CELSIUS] ?: false,
            stylePreference = style,
            thermalSensitivity = sensitivity
        )
    }

    suspend fun saveRecentLocation(zipCode: String, displayName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_ZIP] = zipCode
            val currentRaw = prefs[Keys.RECENT_LOCATIONS].orEmpty()
            val existing = if (currentRaw.isBlank()) {
                emptyList()
            } else {
                currentRaw.split(";;").mapNotNull { entry ->
                    val parts = entry.split("::")
                    if (parts.size == 2) SavedLocation(parts[0], parts[1]) else null
                }
            }

            val updated = (listOf(SavedLocation(zipCode, displayName)) +
                existing.filterNot { it.zipCode.equals(zipCode, ignoreCase = true) })
                .take(6)

            prefs[Keys.RECENT_LOCATIONS] = updated.joinToString(";;") {
                "${it.zipCode}::${it.displayName}"
            }
        }
    }

    suspend fun setUseCelsius(useCelsius: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_CELSIUS] = useCelsius
        }
    }

    suspend fun setStylePreference(style: OutfitStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STYLE_PREFERENCE] = style.name
        }
    }

    suspend fun setThermalSensitivity(sensitivity: ThermalSensitivity) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THERMAL_SENSITIVITY] = sensitivity.name
        }
    }
}
