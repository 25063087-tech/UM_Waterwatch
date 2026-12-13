package my.edu.um.waterwatch.sites.map

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import org.maplibre.android.location.engine.LocationEngine
import org.maplibre.android.location.engine.LocationEngineCallback
import org.maplibre.android.location.engine.LocationEngineRequest
import org.maplibre.android.location.engine.LocationEngineResult

/**
 * Location source for the map's user-location dot.
 *
 * MapLibre's built-in engine registers through the legacy LocationManager API,
 * which always asks for BALANCED quality whatever priority is requested. On a
 * device without network location, such as the emulator, that never turns GPS
 * on, so the dot keeps showing an old cached position. This engine asks for
 * HIGH_ACCURACY through [LocationManagerCompat], so GPS runs while the map is
 * visible. MapLibre stops the updates when the map stops.
 *
 * It reads the platform location service, like
 * [my.edu.um.waterwatch.core.location.PlatformLocationProvider]. No Play services.
 */
class HighAccuracyLocationEngine(context: Context) : LocationEngine {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(LocationManager::class.java)
    private val listeners = mutableMapOf<LocationEngineCallback<LocationEngineResult>, LocationListenerCompat>()

    @SuppressLint("MissingPermission") // The caller only activates this when permission is granted.
    override fun getLastLocation(callback: LocationEngineCallback<LocationEngineResult>) {
        val newest = manager?.let { lm ->
            candidateProviders(lm)
                .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
                .maxByOrNull { it.elapsedRealtimeNanos }
        }
        if (newest != null) {
            callback.onSuccess(LocationEngineResult.create(newest))
        } else {
            callback.onFailure(IllegalStateException("No last known location"))
        }
    }

    @SuppressLint("MissingPermission") // Checked by hasLocationPermission(); SecurityException is handled.
    override fun requestLocationUpdates(
        request: LocationEngineRequest,
        callback: LocationEngineCallback<LocationEngineResult>,
        looper: Looper?,
    ) {
        val lm = manager ?: return callback.onFailure(IllegalStateException("No location service"))
        if (!hasLocationPermission()) return callback.onFailure(SecurityException("Location permission not granted"))
        val provider = candidateProviders(lm).firstOrNull()
            ?: return callback.onFailure(IllegalStateException("No enabled location provider"))

        removeLocationUpdates(callback)
        val listener = LocationListenerCompat { location: Location ->
            callback.onSuccess(LocationEngineResult.create(location))
        }
        val compatRequest = LocationRequestCompat.Builder(request.interval)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(request.fastestInterval)
            .setMinUpdateDistanceMeters(request.displacement)
            .build()
        try {
            LocationManagerCompat.requestLocationUpdates(
                lm,
                provider,
                compatRequest,
                listener,
                looper ?: Looper.getMainLooper(),
            )
            listeners[callback] = listener
        } catch (e: SecurityException) {
            // Permission was revoked after the check: the map simply shows no location.
            callback.onFailure(e)
        }
    }

    @SuppressLint("MissingPermission") // Removing updates needs no permission; SecurityException is handled.
    override fun removeLocationUpdates(callback: LocationEngineCallback<LocationEngineResult>) {
        val listener = listeners.remove(callback) ?: return
        val lm = manager ?: return
        try {
            LocationManagerCompat.removeUpdates(lm, listener)
        } catch (_: SecurityException) {
            // Nothing to clean up if the platform already dropped the registration.
        }
    }

    private fun hasLocationPermission(): Boolean =
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
        }

    // MapLibre's location layer only uses the callback variants above.
    override fun requestLocationUpdates(request: LocationEngineRequest, pendingIntent: PendingIntent?) = Unit

    override fun removeLocationUpdates(pendingIntent: PendingIntent?) = Unit

    /** Best provider first. Fused (API 31+) drives GPS when asked for high accuracy. */
    private fun candidateProviders(lm: LocationManager): List<String> {
        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            if (fine) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { provider -> runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false) }
    }
}
