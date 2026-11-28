package com.example.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Type of hands-free acoustic trigger recognized for summoning the Forged Glass Ring.
 */
enum class RingTriggerKind(val label: String) {
    CLAP_OR_SNAP("Clap / Finger Snap"),
    WHISTLE("Whistle Tone")
}

/**
 * Monitors Android's non-privileged `Sensor.TYPE_PROXIMITY` sensor to feed real hardware approach
 * signals into the Forged Glass Ring and Terminal Cursor Pulse Bar.
 * Gracefully degrades to `isNear = false` on devices/emulators without a proximity sensor.
 */
class HardwareProximityMonitor(context: Context) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val maxRange = proximitySensor?.maximumRange ?: 5f

    private val _isNear = MutableStateFlow(false)
    val isNear: StateFlow<Boolean> = _isNear.asStateFlow()

    private val _distanceCm = MutableStateFlow(maxRange)
    val distanceCm: StateFlow<Float> = _distanceCm.asStateFlow()

    val hasSensor: Boolean = proximitySensor != null

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val d = event?.values?.firstOrNull() ?: return
            _distanceCm.value = d
            _isNear.value = d < maxRange && d < 3.5f
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        val sensor = proximitySensor ?: return
        try {
            sensorManager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        } catch (e: Exception) {
            Log.w("HardwareProximity", "Proximity listener skipped: ${e.message}")
        }
    }

    fun stop() {
        try {
            sensorManager?.unregisterListener(listener)
        } catch (_: Exception) {
        }
    }
}

/**
 * Ultra-lightweight pure-Kotlin PCM acoustic detector (`AudioRecord` @ 8kHz mono, 512-sample frames)
 * that summons the Forged Glass Ring hands-free on a sharp **clap/snap** or sustained **whistle**.
 *
 * Zero ML runtime bloat: inspects moving RMS noise floor + crest factor for impulsive claps/snaps
 * and narrowband zero-crossing density (~1.1kHz–3.6kHz) for sustained whistles.
 * Runs ONLY when the user arms Hands-Free mode AND `RECORD_AUDIO` permission is granted.
 */
class AcousticRingTrigger(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var captureJob: Job? = null

    private val _triggers = MutableSharedFlow<RingTriggerKind>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val triggers: SharedFlow<RingTriggerKind> = _triggers.asSharedFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    companion object {
        private const val SAMPLE_RATE = 8000
        private const val FRAME_SIZE = 512
        private const val COOLDOWN_MS = 1100L

        /**
         * Pure function classifying a 512-sample PCM frame against the running noise floor.
         * Exposed internally for deterministic JVM unit testing without hardware mic access.
         */
        fun analyzePcmFrame(
            samples: ShortArray,
            noiseFloorRms: Double,
            consecutiveWhistleFrames: Int
        ): Pair<RingTriggerKind?, Int> {
            if (samples.isEmpty()) return null to 0

            var sumSq = 0.0
            var peak = 0
            var zeroCrossings = 0
            var prev = samples[0].toInt()

            for (i in samples.indices) {
                val s = samples[i].toInt()
                val absS = abs(s)
                if (absS > peak) peak = absS
                sumSq += s.toDouble() * s.toDouble()
                if ((s >= 0 && prev < 0) || (s < 0 && prev >= 0)) {
                    zeroCrossings++
                }
                prev = s
            }

            val rms = sqrt(sumSq / samples.size.toDouble())
            val crest = if (rms > 1.0) peak.toDouble() / rms else 0.0
            // 512 samples @ 8kHz = 64ms window -> ZCR 140..460 ~= 1.1kHz..3.6kHz whistle tone
            val isWhistleBand = zeroCrossings in 140..460 && rms > (noiseFloorRms * 2.2).coerceAtLeast(520.0) && crest < 2.8

            if (isWhistleBand) {
                val streak = consecutiveWhistleFrames + 1
                if (streak >= 3) {
                    return RingTriggerKind.WHISTLE to 0
                }
                return null to streak
            }

            // Clap / finger snap: sudden high crest factor impulse well above ambient noise floor
            val isImpulse = peak >= 5200 && crest >= 3.6 && rms > (noiseFloorRms * 2.6).coerceAtLeast(650.0)
            if (isImpulse) {
                return RingTriggerKind.CLAP_OR_SNAP to 0
            }

            return null to 0
        }
    }

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start() {
        if (captureJob?.isActive == true || !hasRecordPermission()) return
        captureJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(FRAME_SIZE * 4)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (e: Exception) {
                Log.w("AcousticRingTrigger", "AudioRecord unavailable: ${e.message}")
                null
            }

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                _isListening.value = false
                return@launch
            }

            val buf = ShortArray(FRAME_SIZE)
            var noiseFloor = 240.0
            var whistleFrames = 0
            var lastTriggerAt = 0L

            try {
                recorder.startRecording()
                _isListening.value = true
                while (isActive) {
                    val read = recorder.read(buf, 0, FRAME_SIZE)
                    if (read <= 0) continue

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = buf[i].toDouble()
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / read.toDouble())
                    // Slowly adapt ambient noise floor when no loud transient is active
                    if (rms < noiseFloor * 2.2) {
                        noiseFloor = noiseFloor * 0.92 + rms * 0.08
                    }

                    val (hit, nextStreak) = analyzePcmFrame(buf, noiseFloor, whistleFrames)
                    whistleFrames = nextStreak
                    val now = System.currentTimeMillis()
                    if (hit != null && now - lastTriggerAt > COOLDOWN_MS) {
                        lastTriggerAt = now
                        _triggers.tryEmit(hit)
                    }
                }
            } catch (e: Exception) {
                Log.w("AcousticRingTrigger", "Audio capture stopped: ${e.message}")
            } finally {
                _isListening.value = false
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        _isListening.value = false
    }
}
