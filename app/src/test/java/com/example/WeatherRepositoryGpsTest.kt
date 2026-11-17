package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserPreferencesDataStore
import com.example.data.location.GpsLocationResult
import com.example.data.location.LocationResolver
import com.example.data.remote.CurrentWeatherDto
import com.example.data.remote.DailyWeatherDto
import com.example.data.remote.HourlyWeatherDto
import com.example.data.remote.OpenMeteoForecastResponse
import com.example.data.remote.OpenMeteoGeoResponse
import com.example.data.remote.OpenMeteoGeoService
import com.example.data.remote.OpenMeteoWeatherService
import com.example.data.remote.ZipLookupResponse
import com.example.data.remote.ZipPlace
import com.example.data.remote.ZippopotamService
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherRepositoryGpsTest {

    @Test
    fun `fetchWeatherForGps resolves zip code, fetches forecast, and saves recent location`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesDataStore(context)

        val fakeResolver = object : LocationResolver {
            override fun hasLocationPermission(): Boolean = true
            override suspend fun resolveCurrentLocation(): Result<GpsLocationResult> {
                return Result.success(
                    GpsLocationResult(
                        zipCode = "94107",
                        cityName = "San Francisco",
                        regionLabel = "CA",
                        latitude = 37.76,
                        longitude = -122.40
                    )
                )
            }
        }

        val fakeZipService = object : ZippopotamService {
            override suspend fun lookupUsZip(zip: String): ZipLookupResponse {
                return ZipLookupResponse(
                    postCode = "94107",
                    country = "United States",
                    countryAbbreviation = "US",
                    places = listOf(
                        ZipPlace(
                            placeName = "San Francisco",
                            longitude = "-122.40",
                            state = "California",
                            stateAbbreviation = "CA",
                            latitude = "37.76"
                        )
                    )
                )
            }
        }

        val fakeGeoService = object : OpenMeteoGeoService {
            override suspend fun searchLocation(
                query: String,
                count: Int,
                language: String,
                format: String
            ): OpenMeteoGeoResponse = OpenMeteoGeoResponse(results = emptyList())
        }

        val fakeWeatherService = object : OpenMeteoWeatherService {
            override suspend fun getForecast(
                latitude: Double,
                longitude: Double,
                current: String,
                hourly: String,
                daily: String,
                temperatureUnit: String,
                windSpeedUnit: String,
                precipitationUnit: String,
                timezone: String,
                forecastDays: Int
            ): OpenMeteoForecastResponse {
                return OpenMeteoForecastResponse(
                    latitude = latitude,
                    longitude = longitude,
                    current = CurrentWeatherDto(
                        temperature2m = 63.0,
                        relativeHumidity2m = 68,
                        apparentTemperature = 61.0,
                        isDay = 1,
                        weatherCode = 2,
                        windSpeed10m = 12.0,
                        windGusts10m = 19.0
                    ),
                    hourly = HourlyWeatherDto(
                        time = listOf("2026-11-15T08:00", "2026-11-15T13:00", "2026-11-15T19:00"),
                        temperature2m = listOf(55.0, 65.0, 57.0),
                        apparentTemperature = listOf(53.0, 64.0, 55.0),
                        precipitationProbability = listOf(10, 15, 20),
                        precipitation = listOf(0.0, 0.0, 0.0),
                        weatherCode = listOf(2, 1, 2),
                        windSpeed10m = listOf(9.0, 13.0, 11.0),
                        uvIndex = listOf(1.0, 4.0, 0.0)
                    ),
                    daily = DailyWeatherDto(
                        time = listOf("2026-11-15"),
                        weatherCode = listOf(2),
                        temperature2mMax = listOf(65.0),
                        temperature2mMin = listOf(54.0),
                        uvIndexMax = listOf(4.0),
                        precipitationSum = listOf(0.0),
                        precipitationProbabilityMax = listOf(20),
                        windSpeed10mMax = listOf(13.0)
                    )
                )
            }
        }

        val repository = WeatherRepository(
            zippopotamService = fakeZipService,
            geoService = fakeGeoService,
            weatherService = fakeWeatherService,
            preferencesStore = prefs,
            locationResolver = fakeResolver
        )

        val result = repository.fetchWeatherForGps()
        assertTrue(result.isSuccess)

        val day = result.getOrThrow().first()
        assertEquals("94107", day.zipCode)
        assertEquals("San Francisco", day.locationName)
        assertEquals("CA", day.regionLabel)

        val savedPrefs = repository.preferencesFlow.first()
        assertEquals("94107", savedPrefs.lastZipCode)
    }
}
