package com.fajr.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.fajr.app.data.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * One-shot coarse location. Prayer times only need the city, so network/coarse location is
 * enough and keeps battery use and the permission request light.
 */
class LocationProvider(private val context: Context) {

    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission") // callers check the permission first
    suspend fun currentPlace(): Place? {
        val location = withTimeoutOrNull(15_000) { fresh() } ?: lastKnown() ?: return null
        val name = placeName(location.latitude, location.longitude)
        return Place(location.latitude, location.longitude, name)
    }

    /** Asks every enabled provider at once and takes the first fix: whichever one the device can serve. */
    @SuppressLint("MissingPermission")
    private suspend fun fresh(): Location? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
        val providers = candidates.filter { p ->
            runCatching { manager.allProviders.contains(p) && manager.isProviderEnabled(p) }.getOrDefault(false)
        }
        if (providers.isEmpty()) return null

        return suspendCancellableCoroutine { cont ->
            val signals = providers.map { CancellationSignal() }
            val cancelAll = { signals.forEach { it.cancel() } }
            cont.invokeOnCancellation { cancelAll() }
            var pending = providers.size
            providers.forEachIndexed { i, provider ->
                LocationManagerCompat.getCurrentLocation(
                    manager, provider, signals[i], ContextCompat.getMainExecutor(context)
                ) { loc ->
                    // Callbacks arrive on the main thread, so this bookkeeping needs no lock.
                    pending--
                    if (!cont.isActive) return@getCurrentLocation
                    if (loc != null) {
                        cancelAll()
                        cont.resume(loc)
                    } else if (pending == 0) {
                        cont.resume(null)
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Location? =
        manager.getProviders(true)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

    /** Best-effort city name; the app works without it. */
    suspend fun placeName(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return withTimeoutOrNull(8_000) {
            if (Build.VERSION.SDK_INT >= 33) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull()?.let(::label))
                        }
                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    })
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.let(::label) }.getOrNull()
                }
            }
        }
    }

    private fun label(a: android.location.Address): String? =
        a.locality ?: a.subAdminArea ?: a.adminArea ?: a.countryName
}
