package com.example.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.DocumentsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.settings.VoicePersona
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.sin

/**
 * Bridges Dyna's SystemEventBus with Android OS Notifications.
 * Strictly obeys Android 13+ POST_NOTIFICATIONS runtime permission rules.
 */
class NotificationBridge(private val context: Context) {
    companion object {
        const val CHANNEL_ID = "dyna_swarm_squawk"
    }

    init {
        createChannelIfNeeded()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    fun hasPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postSquawkOrSyncNotification(title: String, body: String, notificationId: Int = 2027) {
        if (!hasPermission()) return
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_pet_rock)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (se: SecurityException) {
            Log.w("NotificationBridge", "Notification permission missing: ${se.message}")
        }
    }
}

/**
 * Launches Android's native Share Sheet (`Intent.ACTION_SEND`) so any snapshot, squawk,
 * doc, or Pet Rock drafted message reply can be sent directly to Contacts / SMS / Email / Apps.
 */
object ShareSheetBridge {
    fun shareText(context: Context, title: String, body: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(intent, "Share via MEBOARD").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.w("ShareSheetBridge", "Share chooser failed: ${e.message}")
            false
        }
    }

    /**
     * Dispatches a compliant OS alert draft (`mailto:` when recipient is an email address,
     * otherwise `ACTION_SEND` chooser). Never invokes `CALL_PHONE` or `SEND_SMS`.
     */
    fun dispatchDuressDraft(context: Context, recipient: String, message: String): Boolean {
        return try {
            val cleanRecipient = recipient.trim()
            val intent = if (cleanRecipient.contains("@")) {
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(cleanRecipient)}")).apply {
                    putExtra(Intent.EXTRA_SUBJECT, "Urgent Check-In")
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Urgent Check-In")
                    putExtra(Intent.EXTRA_TEXT, if (cleanRecipient.isNotBlank()) "To $cleanRecipient: $message" else message)
                }
            }
            val chooser = Intent.createChooser(intent, "Send Urgent Check-In").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.w("ShareSheetBridge", "Duress draft dispatch failed: ${e.message}")
            false
        }
    }
}

/**
 * Structured result from reading the OS clipboard, distinguishing an empty clipboard from
 * Android 10+ background-focus blocks.
 */
data class ClipboardReadResult(
    val text: String?,
    val isEmpty: Boolean,
    val note: String
)

/**
 * Integrates Dyna & Pet Rock 2027 directly with the Android OS System Clipboard.
 */
class ClipboardBridge(private val context: Context) {
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    fun copyText(label: String, text: String): Boolean {
        val cm = clipboard ?: return false
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        return true
    }

    fun readDetailed(): ClipboardReadResult {
        val cm = clipboard ?: return ClipboardReadResult(null, true, "Clipboard service unavailable")
        val hasClip = cm.hasPrimaryClip()
        val clip = cm.primaryClip
        if (clip == null) {
            return if (hasClip) {
                ClipboardReadResult(null, false, "OS holds clipboard data — tap Ingest with app focused to read.")
            } else {
                ClipboardReadResult(null, true, "OS Clipboard is empty")
            }
        }
        val parts = mutableListOf<String>()
        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i)
            val resolved = item.text?.toString()
                ?: item.coerceToText(context)?.toString()
                ?: item.uri?.toString()
                ?: item.htmlText
            if (!resolved.isNullOrBlank()) {
                parts += resolved.trim()
            }
        }
        val combined = parts.joinToString("\n").takeIf { it.isNotBlank() }
        return if (combined != null) {
            ClipboardReadResult(combined, false, "Read ${combined.length} chars from clipboard")
        } else {
            ClipboardReadResult(null, !hasClip, if (hasClip) "Clipboard item has non-text URI/MIME" else "OS Clipboard is empty")
        }
    }

    fun readText(): String? = readDetailed().text
}

/**
 * Lightweight network connectivity observer so Dyna automatically switches between
 * live rclone sync readiness and offline Room delta queuing.
 */
class ConnectivityObserver(context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _isOnline = MutableStateFlow(checkCurrentOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentOnline()
        }
    }

    init {
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            Log.w("ConnectivityObserver", "Failed to register network callback: ${e.message}")
        }
    }

    fun unregister() {
        try {
            cm?.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }

    private fun checkCurrentOnline(): Boolean {
        val manager = cm ?: return false
        val active = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/**
 * Metadata + snippet read from a real Android SAF folder during Sherpa Mode directory scouting.
 */
data class SherpaScannedFile(
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val textSnippet: String
)

/**
 * Zero-permission Storage Access Framework (SAF) directory bridge.
 * Complies 100% with Google Play policy (never requests READ_EXTERNAL_STORAGE or MANAGE_EXTERNAL_STORAGE).
 * Allows Sherpa Mode to drop into any unfamiliar folder / SD card directory selected by the user
 * and also writes real synced markdown/runbook files to that tree when connected.
 */
class SafDirectoryBridge(private val context: Context) {

    fun scanTree(treeUri: Uri, maxFiles: Int = 32): List<SherpaScannedFile> {
        val results = mutableListOf<SherpaScannedFile>()
        try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext() && results.size < maxFiles) {
                    val childId = cursor.getString(idIdx)
                    val name = cursor.getString(nameIdx) ?: "unnamed"
                    val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                    val size = cursor.getLong(sizeIdx)

                    val isTextLike = mime.startsWith("text/") ||
                        name.endsWith(".md", true) ||
                        name.endsWith(".txt", true) ||
                        name.endsWith(".whr", true) ||
                        name.endsWith(".kt", true) ||
                        name.endsWith(".py", true) ||
                        name.endsWith(".json", true)

                    val snippet = if (isTextLike && mime != DocumentsContract.Document.MIME_TYPE_DIR) {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        readSnippet(fileUri)
                    } else {
                        "$mime ($size bytes)"
                    }
                    results += SherpaScannedFile(name, mime, size, snippet)
                }
            }
        } catch (e: Exception) {
            Log.w("SafDirectoryBridge", "SAF scan failed: ${e.message}")
        }
        return results
    }

    /**
     * Writes or updates a real text/markdown document inside a user-picked SAF directory.
     */
    fun exportTextToTree(treeUri: Uri, fileName: String, content: String): Boolean {
        return try {
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                "text/plain",
                fileName
            ) ?: return false
            context.contentResolver.openOutputStream(createdUri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (e: Exception) {
            Log.w("SafDirectoryBridge", "SAF export failed for $fileName: ${e.message}")
            false
        }
    }

    private fun readSnippet(fileUri: Uri): String {
        return try {
            context.contentResolver.openInputStream(fileUri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).use { reader ->
                    val chars = CharArray(512)
                    val read = reader.read(chars)
                    if (read > 0) String(chars, 0, read) else ""
                }
            }.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}

/**
 * Pure Kotlin synthesized Digital Whoopie Cushion easter egg!
 * Generates a compact 8kHz mono low-frequency sputter waveform in memory (~4KB)
 * using zero bundled audio files. Guards against stuck/overlapping AudioTracks with
 * both a playback marker AND a hard main-handler stop+release timeout.
 */
object WhoopieCushionSynth {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTrack: AudioTrack? = null
    private var activeCleanup: Runnable? = null

    @Synchronized
    fun stopAll() {
        activeCleanup?.let { mainHandler.removeCallbacks(it) }
        activeCleanup = null
        activeTrack?.let { track ->
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            } catch (_: Exception) {
            }
            try {
                track.release()
            } catch (_: Exception) {
            }
        }
        activeTrack = null
    }

    fun trigger(context: Context, triggerHaptic: () -> Unit) {
        triggerHaptic()
        stopAll()
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am?.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return
        }
        try {
            val sampleRate = 8000
            val durationMs = 340
            val numSamples = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(numSamples)

            var phase = 0.0
            for (i in 0 until numSamples) {
                val progress = i.toDouble() / numSamples.toDouble()
                // Sputtering pitch drop from ~115Hz down to ~52Hz with 24Hz flutter modulation
                val flutter = 1.0 + 0.35 * sin(2.0 * Math.PI * 24.0 * progress)
                val freq = (115.0 - 63.0 * progress) * flutter
                phase += (2.0 * Math.PI * freq) / sampleRate
                val raw = 0.65 * sin(phase) + 0.45 * sin(phase * 2.0) + 0.3 * sin(phase * 3.0)
                val shaped = raw.coerceIn(-0.85, 0.85)
                val envelope = if (progress > 0.82) (1.0 - progress) / 0.18 else 1.0
                pcm[i] = (shaped * envelope * 20000.0).toInt().toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            synchronized(this) {
                activeTrack = track
                val cleanup = Runnable { stopAll() }
                activeCleanup = cleanup
                mainHandler.postDelayed(cleanup, durationMs + 60L)
            }
            track.play()
        } catch (e: Exception) {
            Log.w("WhoopieCushionSynth", "AudioTrack skipped: ${e.message}")
            stopAll()
        }
    }
}

/**
 * Native Android Voice & Sound Settings controller for Pet Rock 2027 & Cartographer Walkie-Talkie.
 * Uses Android's built-in `SpeechRecognizer`, `TextToSpeech`, `AudioManager`, and `ToneGenerator`
 * with strict handle cleanup so audio channels can never get stuck open.
 */
class VoiceWalkieController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeToneGenerator: ToneGenerator? = null
    private var toneCleanup: Runnable? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = (status == TextToSpeech.SUCCESS)
                if (ttsReady) {
                    tts?.language = Locale.US
                }
            }
        } catch (e: Exception) {
            Log.w("VoiceWalkie", "TTS unavailable: ${e.message}")
        }
    }

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Reads the current Android OS Sound / Ringer profile so Pet Rock respects Mute/Vibrate.
     */
    fun getOsAudioProfileLabel(): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "UNKNOWN"
        return when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "SILENT"
            AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
            AudioManager.RINGER_MODE_NORMAL -> {
                val vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                "SOUND ${(vol * 100) / max}%"
            }
            else -> "NORMAL"
        }
    }

    /**
     * Plays a crisp, bounded walkie-talkie roger-beep and releases the native `ToneGenerator`
     * handle cleanly after 120ms so tones can never stick on.
     */
    fun playRogerBeep(enabled: Boolean) {
        if (!enabled) return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am?.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            triggerSubtleHaptic()
            return
        }
        releaseActiveTone()
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 50)
            activeToneGenerator = tg
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 85)
            val cleanup = Runnable { releaseActiveTone() }
            toneCleanup = cleanup
            mainHandler.postDelayed(cleanup, 120L)
        } catch (e: Exception) {
            Log.w("VoiceWalkie", "ToneGenerator skipped: ${e.message}")
            releaseActiveTone()
        }
    }

    private fun releaseActiveTone() {
        toneCleanup?.let { mainHandler.removeCallbacks(it) }
        toneCleanup = null
        activeToneGenerator?.let { tg ->
            try {
                tg.stopTone()
            } catch (_: Exception) {
            }
            try {
                tg.release()
            } catch (_: Exception) {
            }
        }
        activeToneGenerator = null
    }

    fun playWhoopieCushion() {
        WhoopieCushionSynth.trigger(context) {
            triggerDoubleBuzzHaptic()
        }
    }

    /**
     * Emergency hard stop for every audio generator / synth / TTS / recognizer in the app.
     */
    fun stopAllAudio() {
        WhoopieCushionSynth.stopAll()
        releaseActiveTone()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        stopListening()
    }

    fun triggerSubtleHaptic() {
        vibrateMs(22)
    }

    fun triggerDoubleBuzzHaptic() {
        vibrateMs(85)
    }

    private fun vibrateMs(durationMs: Long) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        } catch (_: Exception) {
        }
    }

    fun speakIfAllowed(
        text: String,
        ttsEnabled: Boolean,
        persona: VoicePersona = VoicePersona.AETHER
    ) {
        if (!ttsEnabled || !ttsReady) return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am?.ringerMode == AudioManager.RINGER_MODE_SILENT) return
        val engine = tts ?: return
        runCatching {
            engine.setPitch(persona.pitch)
            engine.setSpeechRate(persona.rate)
            val available = engine.voices?.filter { it.locale.language == Locale.US.language }.orEmpty()
            val targetHint = if (persona == VoicePersona.AETHER) {
                listOf("male", "en-us-x-iol", "en-us-x-iom", "en-us-x-tpd", "man")
            } else {
                listOf("female", "en-us-x-iob", "en-us-x-sfg", "en-us-x-tpc", "woman")
            }
            val matchedVoice = available.firstOrNull { v ->
                val lower = v.name.lowercase(Locale.US)
                targetHint.any { hint -> lower.contains(hint) }
            }
            if (matchedVoice != null) {
                engine.voice = matchedVoice
            }
        }
        engine.speak(text.take(240), TextToSpeech.QUEUE_FLUSH, null, "meboard_${persona.name}")
    }

    fun startListening(onTranscript: (String) -> Unit) {
        _voiceError.value = null
        if (!hasRecordPermission()) {
            _voiceError.value = "Microphone permission needed for live voice PTT."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "On-device SpeechRecognizer service not installed on this device; use text switchboard."
            return
        }

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }
                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceError.value = "Voice capture code $error — tap mic to retry or type command."
                }
                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) {
                        onTranscript(text)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _isListening.value = true
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _voiceError.value = "Voice startup error: ${e.localizedMessage}"
        }
    }

    fun stopListening() {
        _isListening.value = false
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            speechRecognizer?.destroy()
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }
}
