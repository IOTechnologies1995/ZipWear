package com.example.data.repository

import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesDataStore
import com.example.data.location.LocationResolver
import com.example.data.remote.OpenMeteoForecastResponse
import com.example.data.remote.OpenMeteoGeoService
import com.example.data.remote.OpenMeteoWeatherService
import com.example.data.remote.ZippopotamService
import com.example.domain.model.DayWeatherAnalysis
import com.example.domain.model.HourlySlice
import com.example.domain.model.OutfitStyle
import com.example.domain.model.ThermalSensitivity
import com.example.domain.model.WeatherCondition
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException

sealed class WeatherLookupError(message: String) : Exception(message) {
    class InvalidInput(message: String) : WeatherLookupError(message)
    class ZipNotFound(message: String) : WeatherLookupError(message)
    class NetworkFailure(message: String) : WeatherLookupError(message)
}

private data class ResolvedLocation(
    val zipQuery: String,
    val cityName: String,
    val regionLabel: String,
    val latitude: Double,
    val longitude: Double
)

class WeatherRepository(
    private val zippopotamService: ZippopotamService,
    private val geoService: OpenMeteoGeoService,
    private val weatherService: OpenMeteoWeatherService,
    private val preferencesStore: UserPreferencesDataStore,
    private val locationResolver: LocationResolver? = null
) {

    val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow

    suspend fun setUseCelsius(useCelsius: Boolean) = preferencesStore.setUseCelsius(useCelsius)

    suspend fun setStylePreference(style: OutfitStyle) = preferencesStore.setStylePreference(style)

    suspend fun setThermalSensitivity(sensitivity: ThermalSensitivity) =
        preferencesStore.setThermalSensitivity(sensitivity)

    suspend fun fetchWeatherForZip(rawInput: String): Result<List<DayWeatherAnalysis>> {
        val normalized = normalizeZipQuery(rawInput)
        if (normalized == null) {
            return Result.failure(
                WeatherLookupError.InvalidInput(
                    "Enter a valid 5-digit US zip code or postal code."
                )
            )
        }

        return try {
            val location = resolveZipToLocation(normalized)
            val forecast = weatherService.getForecast(
                latitude = location.latitude,
                longitude = location.longitude
            )
            val days = mapForecastToDays(location, forecast)
            if (days.isEmpty()) {
                Result.failure(WeatherLookupError.NetworkFailure("Forecast data was unavailable for this area."))
            } else {
                preferencesStore.saveRecentLocation(
                    zipCode = location.zipQuery,
                    displayName = "${location.cityName}, ${location.regionLabel}".trimEnd(',', ' ')
                )
                Result.success(days)
            }
        } catch (e: WeatherLookupError) {
            Result.failure(e)
        } catch (e: HttpException) {
            if (e.code() == 404) {
                Result.failure(
                    WeatherLookupError.ZipNotFound(
                        "No location matched \"$normalized\". Check the zip code and try again."
                    )
                )
            } else {
                Result.failure(
                    WeatherLookupError.NetworkFailure("Weather service returned HTTP ${e.code()}.")
                )
            }
        } catch (_: IOException) {
            Result.failure(
                WeatherLookupError.NetworkFailure(
                    "Unable to reach the weather service. Check your internet connection."
                )
            )
        } catch (e: Exception) {
            Result.failure(
                WeatherLookupError.NetworkFailure(
                    e.message ?: "Unexpected error analyzing weather."
                )
            )
        }
    }

    suspend fun fetchWeatherForGps(): Result<List<DayWeatherAnalysis>> {
        val resolver = locationResolver
            ?: return Result.failure(
                WeatherLookupError.NetworkFailure("GPS location resolver is unavailable.")
            )

        val gpsResult = resolver.resolveCurrentLocation().getOrElse { err ->
            return Result.failure(
                WeatherLookupError.NetworkFailure(
                    err.message ?: "Unable to read GPS location."
                )
            )
        }

        return try {
            val resolvedZip = gpsResult.zipCode?.takeIf { it.isNotBlank() }
            val usZipLookup = if (resolvedZip != null && Regex("""^\d{5}$""").matches(resolvedZip)) {
                runCatching { zippopotamService.lookupUsZip(resolvedZip) }.getOrNull()
            } else {
                null
            }
            val zipPlace = usZipLookup?.places?.firstOrNull()

            val cityName = zipPlace?.placeName
                ?: gpsResult.cityName?.takeIf { it.isNotBlank() }
                ?: "Current Location"
            val regionLabel = zipPlace?.stateAbbreviation
                ?: zipPlace?.state
                ?: gpsResult.regionLabel?.takeIf { it.isNotBlank() }
                ?: ""

            val resolvedLocation = ResolvedLocation(
                zipQuery = resolvedZip ?: "GPS",
                cityName = cityName,
                regionLabel = regionLabel,
                latitude = gpsResult.latitude,
                longitude = gpsResult.longitude
            )

            val forecast = weatherService.getForecast(
                latitude = resolvedLocation.latitude,
                longitude = resolvedLocation.longitude
            )
            val days = mapForecastToDays(resolvedLocation, forecast)
            if (days.isEmpty()) {
                Result.failure(
                    WeatherLookupError.NetworkFailure("Forecast data was unavailable for your GPS area.")
                )
            } else {
                if (resolvedZip != null) {
                    preferencesStore.saveRecentLocation(
                        zipCode = resolvedZip,
                        displayName = "${resolvedLocation.cityName}, ${resolvedLocation.regionLabel}"
                            .trimEnd(',', ' ')
                    )
                }
                Result.success(days)
            }
        } catch (_: IOException) {
            Result.failure(
                WeatherLookupError.NetworkFailure(
                    "Unable to reach the weather service. Check your internet connection."
                )
            )
        } catch (e: Exception) {
            Result.failure(
                WeatherLookupError.NetworkFailure(
                    e.message ?: "Unexpected error analyzing GPS weather."
                )
            )
        }
    }

    private fun normalizeZipQuery(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val usZipPlus4 = Regex("""^(\d{5})-\d{4}$""").matchEntire(trimmed)
        if (usZipPlus4 != null) return usZipPlus4.groupValues[1]
        if (Regex("""^\d{5}$""").matches(trimmed)) return trimmed
        if (trimmed.length >= 3 && trimmed.any { it.isLetterOrDigit() }) return trimmed
        return null
    }

    private suspend fun resolveZipToLocation(query: String): ResolvedLocation {
        val isFiveDigitUsZip = Regex("""^\d{5}$""").matches(query)
        if (isFiveDigitUsZip) {
            try {
                val zipResp = zippopotamService.lookupUsZip(query)
                val place = zipResp.places?.firstOrNull()
                val lat = place?.latitude?.toDoubleOrNull()
                val lon = place?.longitude?.toDoubleOrNull()
                if (place != null && lat != null && lon != null) {
                    val city = place.placeName ?: query
                    val state = place.stateAbbreviation ?: place.state ?: "US"
                    return ResolvedLocation(
                        zipQuery = query,
                        cityName = city,
                        regionLabel = state,
                        latitude = lat,
                        longitude = lon
                    )
                }
            } catch (http: HttpException) {
                if (http.code() != 404) {
                    // Fallback to Open-Meteo geo search before failing
                } else {
                    throw WeatherLookupError.ZipNotFound(
                        "Zip code $query wasn't found. Double-check the 5 digits."
                    )
                }
            } catch (_: IOException) {
                throw WeatherLookupError.NetworkFailure(
                    "Unable to look up zip code $query. Check your internet connection."
                )
            }
        }

        val geoResp = geoService.searchLocation(query = query)
        val match = geoResp.results?.firstOrNull()
            ?: throw WeatherLookupError.ZipNotFound(
                "No location matched \"$query\". Try a 5-digit US zip code or city name."
            )

        val region = listOfNotNull(
            match.admin1?.takeIf { it.isNotBlank() },
            match.countryCode?.takeIf { it.isNotBlank() }
        ).joinToString(", ")

        return ResolvedLocation(
            zipQuery = query,
            cityName = match.name,
            regionLabel = region,
            latitude = match.latitude,
            longitude = match.longitude
        )
    }

    private fun mapForecastToDays(
        location: ResolvedLocation,
        forecast: OpenMeteoForecastResponse
    ): List<DayWeatherAnalysis> {
        val daily = forecast.daily ?: return emptyList()
        val hourly = forecast.hourly
        val current = forecast.current

        val allHours = if (hourly != null) {
            hourly.time.indices.mapNotNull { idx ->
                val iso = hourly.time.getOrNull(idx) ?: return@mapNotNull null
                val datePart = iso.substringBefore("T")
                val hour24 = iso.substringAfter("T", "00:00").substringBefore(":").toIntOrNull() ?: 0
                val temp = hourly.temperature2m.getOrNull(idx) ?: return@mapNotNull null
                val feels = hourly.apparentTemperature.getOrNull(idx) ?: temp
                val precipProb = hourly.precipitationProbability.getOrNull(idx) ?: 0
                val precipIn = hourly.precipitation.getOrNull(idx) ?: 0.0
                val wind = hourly.windSpeed10m.getOrNull(idx) ?: 0.0
                val uv = hourly.uvIndex.getOrNull(idx) ?: 0.0
                val code = hourly.weatherCode.getOrNull(idx) ?: 1

                datePart to HourlySlice(
                    hour24 = hour24,
                    timeLabel = formatHourLabel(hour24),
                    tempF = temp,
                    feelsLikeF = feels,
                    precipProbability = precipProb,
                    precipInches = precipIn,
                    windMph = wind,
                    uvIndex = uv,
                    condition = WeatherCondition.fromWmoCode(code)
                )
            }
        } else {
            emptyList()
        }

        val hoursByDate = allHours.groupBy({ it.first }, { it.second })

        return daily.time.indices.take(2).map { dayIdx ->
            val dateStr = daily.time[dayIdx]
            val dayHours = hoursByDate[dateStr].orEmpty()
            val isToday = dayIdx == 0

            val highTemp = daily.temperature2mMax.getOrNull(dayIdx)
                ?: dayHours.maxOfOrNull { it.tempF } ?: 68.0
            val lowTemp = daily.temperature2mMin.getOrNull(dayIdx)
                ?: dayHours.minOfOrNull { it.tempF } ?: 52.0

            val currentTemp = if (isToday && current?.temperature2m != null) {
                current.temperature2m
            } else {
                dayHours.firstOrNull { it.hour24 == 13 }?.tempF ?: highTemp
            }

            val currentFeelsLike = if (isToday && current?.apparentTemperature != null) {
                current.apparentTemperature
            } else {
                dayHours.firstOrNull { it.hour24 == 13 }?.feelsLikeF ?: currentTemp
            }

            val wmoCode = if (isToday && current?.weatherCode != null) {
                current.weatherCode
            } else {
                daily.weatherCode.getOrNull(dayIdx) ?: 1
            }

            val condition = WeatherCondition.fromWmoCode(wmoCode)
            val windMph = if (isToday && current?.windSpeed10m != null) {
                current.windSpeed10m
            } else {
                daily.windSpeed10mMax.getOrNull(dayIdx) ?: 8.0
            }

            val windGusts = if (isToday && current?.windGusts10m != null) {
                maxOf(current.windGusts10m, windMph)
            } else {
                windMph * 1.4
            }

            val humidity = if (isToday && current?.relativeHumidity2m != null) {
                current.relativeHumidity2m
            } else {
                55
            }

            val uvMax = daily.uvIndexMax.getOrNull(dayIdx)
                ?: dayHours.maxOfOrNull { it.uvIndex } ?: 3.0
            val precipProbMax = daily.precipitationProbabilityMax.getOrNull(dayIdx)
                ?: dayHours.maxOfOrNull { it.precipProbability } ?: 0
            val precipSum = daily.precipitationSum.getOrNull(dayIdx) ?: 0.0

            val swing = (highTemp - lowTemp).coerceAtLeast(0.0)
            val badges = buildList {
                if (swing >= 15.0) add("${swing.roundToInt()}°F Day Swing")
                if (precipProbMax >= 35) add("$precipProbMax% Rain Chance")
                if (windGusts >= 22.0) add("Gusts ${windGusts.roundToInt()} mph")
                if (uvMax >= 6.0) add("High UV ${uvMax.roundToInt()}")
                if (humidity >= 72 && highTemp >= 72.0) add("Humid ${humidity}%")
                if (isEmpty()) add("Steady Conditions")
            }

            DayWeatherAnalysis(
                zipCode = location.zipQuery,
                locationName = location.cityName,
                regionLabel = location.regionLabel,
                dateLabel = if (isToday) "Today • $dateStr" else "Tomorrow • $dateStr",
                isToday = isToday,
                currentTempF = currentTemp,
                currentFeelsLikeF = currentFeelsLike,
                highTempF = highTemp,
                lowTempF = lowTemp,
                tempSwingF = swing,
                humidityPercent = humidity,
                windMph = windMph,
                windGustsMph = windGusts,
                uvIndexMax = uvMax,
                precipProbMax = precipProbMax,
                precipSumInches = precipSum,
                condition = condition,
                isDaylight = if (isToday) (current?.isDay ?: 1) == 1 else true,
                sunriseTime = daily.sunrise.getOrNull(dayIdx)?.substringAfter("T").orEmpty(),
                sunsetTime = daily.sunset.getOrNull(dayIdx)?.substringAfter("T").orEmpty(),
                hourlySlices = dayHours,
                analysisBadges = badges
            )
        }
    }

    private fun formatHourLabel(hour24: Int): String = when {
        hour24 == 0 -> "12 AM"
        hour24 < 12 -> "$hour24 AM"
        hour24 == 12 -> "12 PM"
        else -> "${hour24 - 12} PM"
    }
}
