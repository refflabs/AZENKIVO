package com.example.azenkivo.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

// Helper lokasi live (FusedLocationProviderClient + fallback LocationManager)
object LiveLocationHelper {

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isLocationEnabled
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnown(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        return providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    fun requestSingleLocation(context: Context, onResult: (Location?) -> Unit) {
        if (!hasLocationPermission(context)) {
            onResult(null)
            return
        }
        val appCtx = context.applicationContext
        val client = LocationServices.getFusedLocationProviderClient(appCtx)
        val cts = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onResult(loc)
                } else {
                    client.lastLocation
                        .addOnSuccessListener { last -> onResult(last ?: getBestLastKnown(appCtx)) }
                        .addOnFailureListener { onResult(getBestLastKnown(appCtx)) }
                }
            }
            .addOnFailureListener {
                onResult(getBestLastKnown(appCtx))
            }
    }

    // Mulai streaming lokasi live setiap ~2 detik (Fused GPS + Wi-Fi + Cell) dan kembalikan fungsi stop
    @SuppressLint("MissingPermission")
    fun startLiveUpdates(context: Context, onLocation: (Location) -> Unit): () -> Unit {
        if (!hasLocationPermission(context)) return {}
        val appCtx = context.applicationContext
        val client = LocationServices.getFusedLocationProviderClient(appCtx)
        val cts = CancellationTokenSource()

        // Kirim posisi terakhir secepat mungkin sambil menunggu fix baru
        getBestLastKnown(appCtx)?.let(onLocation)
        client.lastLocation.addOnSuccessListener { it?.let(onLocation) }
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { it?.let(onLocation) }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(1f)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let(onLocation)
            }
        }

        val fusedStarted = runCatching {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            true
        }.getOrDefault(false)

        // Cadangan LocationManager bila perangkat tanpa Google Play Services
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val lmListener = LocationListener { loc -> onLocation(loc) }
        if (!fusedStarted) {
            listOfNotNull(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) LocationManager.FUSED_PROVIDER else null,
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER
            ).forEach { provider ->
                runCatching {
                    if (lm.isProviderEnabled(provider)) {
                        lm.requestLocationUpdates(provider, 2500L, 1f, lmListener, Looper.getMainLooper())
                    }
                }
            }
        }

        return {
            runCatching { cts.cancel() }
            runCatching { client.removeLocationUpdates(callback) }
            runCatching { lm.removeUpdates(lmListener) }
        }
    }
}
