package app.mizzle.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

object Locator {
    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun current(ctx: Context): Location? {
        if (!hasPermission(ctx)) return null
        val client = LocationServices.getFusedLocationProviderClient(ctx)
        val fresh = runCatching {
            withTimeoutOrNull(10_000) {
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
            }
        }.getOrNull()
        return fresh ?: lastKnown(ctx)
    }

    @SuppressLint("MissingPermission")
    suspend fun lastKnown(ctx: Context): Location? {
        if (!hasPermission(ctx)) return null
        return runCatching { LocationServices.getFusedLocationProviderClient(ctx).lastLocation.await() }.getOrNull()
    }

    /** Returns (place name, wider area such as the county) or nulls. */
    suspend fun placeName(ctx: Context, lat: Double, lon: Double): Pair<String?, String?> = withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            val a = Geocoder(ctx, Locale.UK).getFromLocation(lat, lon, 1)?.firstOrNull()
            val place = a?.locality ?: a?.subLocality ?: a?.subAdminArea ?: a?.adminArea
            val area = listOfNotNull(a?.subAdminArea, a?.adminArea).joinToString(", ").ifBlank { null }
            place to area
        }.getOrDefault(null to null)
    }
}
