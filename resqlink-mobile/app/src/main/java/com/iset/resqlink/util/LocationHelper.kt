package com.iset.resqlink.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Bonus (native feature): finds the phone position with the Android LocationManager
 * and turns it into a readable address with Geocoder.
 */
object LocationHelper {

    @SuppressLint("MissingPermission") // The caller asks for the permission first.
    suspend fun currentLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        // 1. A recent known position (fast)
        providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.let { return it }

        // 2. Ask for a fresh position (Android 11+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
            return withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { cont ->
                    lm.getCurrentLocation(providers.first(), null, ContextCompat.getMainExecutor(context)) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                }
            }
        }
        return null
    }

    /** "Bizerte, Tunisia" — or the coordinates if no address is found. */
    @Suppress("DEPRECATION")
    suspend fun address(context: Context, location: Location): String = withContext(Dispatchers.IO) {
        val fallback = "%.5f, %.5f".format(Locale.US, location.latitude, location.longitude)
        if (!Geocoder.isPresent()) return@withContext fallback
        runCatching {
            Geocoder(context, Locale.ENGLISH).getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
                ?.let { a -> listOfNotNull(a.thoroughfare, a.locality ?: a.subAdminArea, a.countryName).joinToString(", ") }
                ?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: fallback
    }
}
