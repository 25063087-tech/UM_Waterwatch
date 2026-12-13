package my.edu.um.waterwatch.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.core.model.Coordinates
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * [LocationProvider] backed by the platform [LocationManager].
 *
 * It uses no Play services dependency. It asks for a fresh fix and falls back
 * to a recent last-known fix. It never invents a position: without permission,
 * with location turned off, or without a fix it returns null.
 */
@Singleton
class PlatformLocationProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : LocationProvider {
    override suspend fun currentLocation(): Coordinates? {
        val hasFine = isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
        val hasCoarse = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!hasFine && !hasCoarse) return null

        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        if (!LocationManagerCompat.isLocationEnabled(manager)) return null

        val providers = candidateProviders(manager, hasFine)
        if (providers.isEmpty()) return null

        val fresh = withTimeoutOrNull(FIX_TIMEOUT_MS) { freshFix(manager, providers.first()) }
        val fix = fresh ?: recentLastKnown(manager, providers)
        return fix?.let { Coordinates(it.latitude, it.longitude) }
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun candidateProviders(
        manager: LocationManager,
        hasFine: Boolean,
    ): List<String> = buildList {
        if (hasFine) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { provider ->
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission") // Checked in currentLocation().
    private suspend fun freshFix(
        manager: LocationManager,
        provider: String,
    ): Location? = suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(
                manager,
                provider,
                signal,
                ContextCompat.getMainExecutor(context),
            ) { location -> if (continuation.isActive) continuation.resume(location) }
        } catch (_: SecurityException) {
            continuation.resume(null)
        }
    }

    @SuppressLint("MissingPermission") // Checked in currentLocation().
    private fun recentLastKnown(
        manager: LocationManager,
        providers: List<String>,
    ): Location? {
        val now = SystemClock.elapsedRealtimeNanos()
        return providers
            .mapNotNull { provider ->
                try {
                    manager.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                }
            }
            .filter { now - it.elapsedRealtimeNanos <= MAX_LAST_KNOWN_AGE_NANOS }
            .maxByOrNull { it.elapsedRealtimeNanos }
    }

    private companion object {
        const val FIX_TIMEOUT_MS = 15_000L
        const val MAX_LAST_KNOWN_AGE_NANOS = 2L * 60 * 1_000_000_000
    }
}
