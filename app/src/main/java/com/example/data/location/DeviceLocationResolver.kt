package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.remote.BigDataCloudReverseGeoService
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class GpsLocationResult(
    val zipCode: String?,
    val cityName: String?,
    val regionLabel: String?,
    val latitude: Double,
    val longitude: Double
)

interface LocationResolver {
    fun hasLocationPermission(): Boolean
    suspend fun resolveCurrentLocation(): Result<GpsLocationResult>
}

class DeviceLocationResolver(
    private val context: Context,
    private val reverseGeoService: BigDataCloudReverseGeoService
) : LocationResolver {

    override fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    @SuppressLint("MissingPermission")
    override suspend fun resolveCurrentLocation(): Result<GpsLocationResult> {
        if (!hasLocationPermission()) {
            return Result.failure(
                SecurityException("Location permission is required to detect your zip code.")
            )
        }

        val location = fetchBestAvailableLocation()
            ?: return Result.failure(
                IllegalStateException(
                    "Couldn't read a GPS fix right now. Ensure device Location is enabled or enter a zip code manually."
                )
            )

        val lat = location.latitude
        val lon = location.longitude

        val androidAddress = reverseGeocodeWithAndroid(lat, lon)
        var zipCode = cleanPostalCode(androidAddress?.postalCode)
        var cityName = androidAddress?.locality
            ?: androidAddress?.subAdminArea
            ?: androidAddress?.featureName
        var regionLabel = androidAddress?.adminArea ?: androidAddress?.countryCode

        if (zipCode.isNullOrBlank() || cityName.isNullOrBlank()) {
            val remoteGeo = runCatching {
                reverseGeoService.reverseGeocode(latitude = lat, longitude = lon)
            }.getOrNull()

            if (remoteGeo != null) {
                if (zipCode.isNullOrBlank()) {
                    zipCode = cleanPostalCode(remoteGeo.postcode)
                }
                if (cityName.isNullOrBlank()) {
                    cityName = remoteGeo.city?.takeIf { it.isNotBlank() }
                        ?: remoteGeo.locality?.takeIf { it.isNotBlank() }
                }
                if (regionLabel.isNullOrBlank()) {
                    regionLabel = remoteGeo.principalSubdivisionCode
                        ?.substringAfter("-")
                        ?.takeIf { it.isNotBlank() }
                        ?: remoteGeo.principalSubdivision?.takeIf { it.isNotBlank() }
                        ?: remoteGeo.countryCode
                }
            }
        }

        return Result.success(
            GpsLocationResult(
                zipCode = zipCode,
                cityName = cityName,
                regionLabel = regionLabel,
                latitude = lat,
                longitude = lon
            )
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchBestAvailableLocation(): Location? {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        val currentFix = withTimeoutOrNull(10_000L) {
            val cts = CancellationTokenSource()
            try {
                fusedClient
                    .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .awaitNullable()
            } catch (_: Exception) {
                null
            } finally {
                cts.cancel()
            }
        }
        if (currentFix != null) return currentFix

        val lastFused = withTimeoutOrNull(3_000L) {
            try {
                fusedClient.lastLocation.awaitNullable()
            } catch (_: Exception) {
                null
            }
        }
        if (lastFused != null) return lastFused

        return getLastKnownFromSystemManager()
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownFromSystemManager(): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
            .maxByOrNull { it.time }
    }

    private suspend fun reverseGeocodeWithAndroid(lat: Double, lon: Double): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(4_000L) {
                suspendCancellableCoroutine { continuation ->
                    runCatching {
                        geocoder.getFromLocation(lat, lon, 1) { addresses ->
                            if (continuation.isActive) {
                                continuation.resume(addresses.firstOrNull())
                            }
                        }
                    }.onFailure {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }.getOrNull()
            }
        }
    }

    private fun cleanPostalCode(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val usZipMatch = Regex("""^(\d{5})(?:-\d{4})?$""").matchEntire(trimmed)
        return usZipMatch?.groupValues?.get(1) ?: trimmed
    }

    private suspend fun <T> Task<T>.awaitNullable(): T? =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result ->
                if (continuation.isActive) continuation.resume(result)
            }
            addOnFailureListener {
                if (continuation.isActive) continuation.resume(null)
            }
            addOnCanceledListener {
                if (continuation.isActive) continuation.resume(null)
            }
        }
}
