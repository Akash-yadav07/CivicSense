package com.civicsense.app.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

class LocationHelper(private val context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun current(): Location? = try {
        val token = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token).await()
            ?: client.lastLocation.await()
    } catch (e: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    suspend fun address(lat: Double, lng: Double): String = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) "" else
                Geocoder(context, Locale.getDefault()).getFromLocation(lat, lng, 1)
                    ?.firstOrNull()?.getAddressLine(0).orEmpty()
        } catch (e: Exception) {
            ""
        }
    }
}
