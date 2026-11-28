package com.example.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.roundToInt

data class SpatialGeoSnapshot(
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val azimuthDeg: Int,
    val pitchDeg: Int,
    val provider: String,
    val capturedAtMs: Long = System.currentTimeMillis()
) {
    fun formatCoordTag(): String {
        return if (latitude != null && longitude != null) {
            String.format(
                Locale.US,
                "geo:%.5f,%.5f | hdg=%d° pitch=%d° (%s)",
                latitude,
                longitude,
                azimuthDeg,
                pitchDeg,
                provider
            )
        } else {
            "hdg=${azimuthDeg}° pitch=${pitchDeg}° (GPS locked off / compass ready)"
        }
    }
}

/**
 * Foreground-only Geo-Tagging, Offline Spatial Cache & AR Graffiti Anchor sensor bridge.
 * Combines Android `LocationManager` (with runtime permission checks, zero background tracking)
 * and `SensorManager` compass/pitch telemetry, plus Google Maps `geo:` Intent deep-linking.
 */
class GeoTagAnchorEngine(private val context: Context) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val _azimuthDeg = MutableStateFlow(0)
    val azimuthDeg: StateFlow<Int> = _azimuthDeg.asStateFlow()

    private val _pitchDeg = MutableStateFlow(0)
    val pitchDeg: StateFlow<Int> = _pitchDeg.asStateFlow()

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasMag = false
    private var listeningSensors = false

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, gravity, 0, 3)
                    hasGravity = true
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                    hasMag = true
                }
            }
            if (hasGravity && hasMag) {
                val r = FloatArray(9)
                val i = FloatArray(9)
                if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                    val orientation = FloatArray(3)
                    SensorManager.getOrientation(r, orientation)
                    val az = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).roundToInt()
                    val pitch = Math.toDegrees(orientation[1].toDouble()).roundToInt()
                    _azimuthDeg.value = az
                    _pitchDeg.value = pitch
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun startOrientationSensors() {
        if (listeningSensors) return
        try {
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val mag = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (accel != null && mag != null) {
                sensorManager?.registerListener(sensorListener, accel, SensorManager.SENSOR_DELAY_UI)
                sensorManager?.registerListener(sensorListener, mag, SensorManager.SENSOR_DELAY_UI)
                listeningSensors = true
            }
        } catch (e: Exception) {
            Log.w("GeoTagAnchor", "Sensors unavailable: ${e.message}")
        }
    }

    fun stopOrientationSensors() {
        if (!listeningSensors) return
        try {
            sensorManager?.unregisterListener(sensorListener)
        } catch (_: Exception) {
        }
        listeningSensors = false
    }

    @SuppressLint("MissingPermission")
    fun captureCurrentSpatialAnchor(): SpatialGeoSnapshot {
        var best: Location? = null
        var providerLabel = "COMPASS_ONLY"
        if (hasLocationPermission() && locationManager != null) {
            try {
                val providers = locationManager.getProviders(true)
                for (p in providers) {
                    val loc = locationManager.getLastKnownLocation(p) ?: continue
                    if (best == null || loc.accuracy < best.accuracy) {
                        best = loc
                        providerLabel = p.uppercase(Locale.US)
                    }
                }
            } catch (e: Exception) {
                Log.w("GeoTagAnchor", "LastKnownLocation error: ${e.message}")
            }
        }
        return SpatialGeoSnapshot(
            latitude = best?.latitude,
            longitude = best?.longitude,
            accuracyMeters = best?.accuracy,
            azimuthDeg = _azimuthDeg.value,
            pitchDeg = _pitchDeg.value,
            provider = providerLabel
        )
    }

    fun openInGoogleMaps(lat: Double, lng: Double, label: String): Boolean {
        return try {
            val encoded = Uri.encode(label.take(64))
            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encoded)")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w("GeoTagAnchor", "Maps intent failed: ${e.message}")
            false
        }
    }
}
