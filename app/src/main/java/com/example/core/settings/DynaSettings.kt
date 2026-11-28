package com.example.core.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Dual-gender natural language conversational & TTS persona for MEBOARD:
 * - [AETHER]: Male conversational persona (deeper pitch, crisp technical cadence)
 * - [AETHRA]: Female conversational persona (brighter pitch, agile cadence)
 */
enum class VoicePersona(
    val displayName: String,
    val roleTag: String,
    val pitch: Float,
    val rate: Float
) {
    AETHER("Aether", "Male Voice", 0.86f, 0.98f),
    AETHRA("Aethra", "Female Voice", 1.14f, 1.03f)
}

/**
 * Operator-selectable field palettes, defaulting to [MEBOARD_TAN]
 * (Brown · Tan · Black · Gray · Signal Red loaded actions · Tactical Lime look-out).
 */
enum class DynaPalettePreset(val label: String, val tag: String) {
    MEBOARD_TAN("MEBOARD Tan", "Brown · Tan · Red · Lime"),
    OBSIDIAN_SLATE("Obsidian Slate", "Mint · Amber · Cobalt"),
    WORKSITE_TIMBER("Jobsite Flatbed", "Red · Yellow · Lime · Brown"),
    CRIMSON_FORGE("Crimson Forge", "Red · Gold · Iron"),
    ACID_LIME("Acid Lime & Loam", "Lime · Ochre · Brown"),
    SIGNAL_HAZARD("High-Vis Hazard", "Yellow · Red · Asphalt")
}

/**
 * Performance tier controlling scroll typography & Forged Ring particle/canvas complexity.
 */
enum class AnimationTier(val label: String, val summary: String) {
    FULL_POOF("Full Poof Machine", "Left-to-right velocity lock-in + hand-to-AI glass morph"),
    LOW_RESOURCE("Low-Resource Turbo", "Lightweight stepped reveal, minimal overdraw"),
    OFF("Static Instant", "Zero animation overhead for ultra-low RAM phones")
}

/**
 * User-configured self-hosted open-source voice inference endpoints (STT / TTS / Voice Clone / S2S).
 * Empty URLs fall back cleanly to on-device Android SpeechRecognizer + TextToSpeech.
 */
data class OpenSourceSpeechConfig(
    val sttEndpointUrl: String = "",
    val ttsEndpointUrl: String = "",
    val s2sEndpointUrl: String = "",
    val voiceCloneRefLabel: String = "",
    val bearerToken: String = ""
) {
    fun hasAnyCustomEndpoint(): Boolean =
        sttEndpointUrl.isNotBlank() || ttsEndpointUrl.isNotBlank() || s2sEndpointUrl.isNotBlank()
}

/**
 * Tucked-away safety PIN configuration inside the Options submenu.
 * Entering [pin] backwards (`entered == pin.reversed()`) dispatches a standard Android
 * share/email alert draft via ACTION_SEND / ACTION_SENDTO.
 */
data class DuressPinConfig(
    val enabled: Boolean = false,
    val pin: String = "",
    val recipient: String = "",
    val alertMessage: String = "URGENT CHECK-IN: Please reach out to confirm I am safe right now."
)

/**
 * Dynamic hero backsplash mode:
 * - [LIVE_TELEMETRY]: Real-time sensor/palette reactive canvas driven by compass & swarm state
 * - [CUSTOM_PHOTO]: User's own backsplash image imported via zero-permission Android Photo Picker
 * - [MINIMAL_SURFACE]: Clean zero-distraction flat surface
 */
enum class BacksplashMode(val label: String) {
    LIVE_TELEMETRY("Live Telemetry"),
    CUSTOM_PHOTO("My Photo"),
    MINIMAL_SURFACE("Minimal")
}

/**
 * Toggleable CLI flags for the verbose Rclone deck.
 */
data class RcloneCliOptions(
    val verbose: Boolean = true,
    val dryRun: Boolean = true,
    val resilient: Boolean = true,
    val checkFirst: Boolean = true,
    val checksum: Boolean = false,
    val transfers: Int = 4
)

/**
 * Persisted visual, persona, speech endpoint, safety PIN, and Forged Ring spatial preferences.
 */
data class DynaVisualSettings(
    val palettePreset: DynaPalettePreset = DynaPalettePreset.MEBOARD_TAN,
    val voicePersona: VoicePersona = VoicePersona.AETHER,
    val backsplashMode: BacksplashMode = BacksplashMode.LIVE_TELEMETRY,
    val customBacksplashPath: String = "",
    val animationTier: AnimationTier = AnimationTier.FULL_POOF,
    val poofSpeedMultiplier: Float = 0.78f,
    val autoCalmOnFrustration: Boolean = true,
    val handsFreeRingArmed: Boolean = false,
    val ringLastXFraction: Float = 0.86f,
    val ringLastYFraction: Float = 0.18f,
    val speechConfig: OpenSourceSpeechConfig = OpenSourceSpeechConfig(),
    val duressPinConfig: DuressPinConfig = DuressPinConfig(),
    val rcloneOptions: RcloneCliOptions = RcloneCliOptions()
)

/**
 * Zero-bloat SharedPreferences store preserving operator palette, Aether/Aethra persona,
 * open-source speech endpoints, safety PIN, animation speed, and Forged Glass Ring spot.
 */
class DynaPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("dyna_visual_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<DynaVisualSettings> = _settings.asStateFlow()

    private fun load(): DynaVisualSettings {
        val paletteName = prefs.getString(KEY_PALETTE, DynaPalettePreset.MEBOARD_TAN.name)
        val personaName = prefs.getString(KEY_PERSONA, VoicePersona.AETHER.name)
        val backsplashName = prefs.getString(KEY_BACKSPLASH_MODE, BacksplashMode.LIVE_TELEMETRY.name)
        val tierName = prefs.getString(KEY_ANIM_TIER, AnimationTier.FULL_POOF.name)
        val palette = DynaPalettePreset.entries.firstOrNull { it.name == paletteName }
            ?: DynaPalettePreset.MEBOARD_TAN
        val persona = VoicePersona.entries.firstOrNull { it.name == personaName }
            ?: VoicePersona.AETHER
        val backsplashMode = BacksplashMode.entries.firstOrNull { it.name == backsplashName }
            ?: BacksplashMode.LIVE_TELEMETRY
        val tier = AnimationTier.entries.firstOrNull { it.name == tierName }
            ?: AnimationTier.FULL_POOF

        return DynaVisualSettings(
            palettePreset = palette,
            voicePersona = persona,
            backsplashMode = backsplashMode,
            customBacksplashPath = prefs.getString(KEY_BACKSPLASH_PATH, "").orEmpty(),
            animationTier = tier,
            poofSpeedMultiplier = prefs.getFloat(KEY_POOF_SPEED, 0.78f).coerceIn(0.35f, 2.0f),
            autoCalmOnFrustration = prefs.getBoolean(KEY_AUTO_CALM_FRUSTRATION, true),
            handsFreeRingArmed = prefs.getBoolean(KEY_HANDS_FREE_ARMED, false),
            ringLastXFraction = prefs.getFloat(KEY_RING_X, 0.86f).coerceIn(0.08f, 0.92f),
            ringLastYFraction = prefs.getFloat(KEY_RING_Y, 0.18f).coerceIn(0.12f, 0.86f),
            speechConfig = OpenSourceSpeechConfig(
                sttEndpointUrl = prefs.getString(KEY_STT_URL, "").orEmpty(),
                ttsEndpointUrl = prefs.getString(KEY_TTS_URL, "").orEmpty(),
                s2sEndpointUrl = prefs.getString(KEY_S2S_URL, "").orEmpty(),
                voiceCloneRefLabel = prefs.getString(KEY_CLONE_REF, "").orEmpty(),
                bearerToken = prefs.getString(KEY_SPEECH_TOKEN, "").orEmpty()
            ),
            duressPinConfig = DuressPinConfig(
                enabled = prefs.getBoolean(KEY_DURESS_ENABLED, false),
                pin = prefs.getString(KEY_DURESS_PIN, "").orEmpty(),
                recipient = prefs.getString(KEY_DURESS_RECIPIENT, "").orEmpty(),
                alertMessage = prefs.getString(
                    KEY_DURESS_MSG,
                    "URGENT CHECK-IN: Please reach out to confirm I am safe right now."
                ).orEmpty()
            ),
            rcloneOptions = RcloneCliOptions(
                verbose = prefs.getBoolean(KEY_RCLONE_VERBOSE, true),
                dryRun = prefs.getBoolean(KEY_RCLONE_DRYRUN, true),
                resilient = prefs.getBoolean(KEY_RCLONE_RESILIENT, true),
                checkFirst = prefs.getBoolean(KEY_RCLONE_CHECK_FIRST, true),
                checksum = prefs.getBoolean(KEY_RCLONE_CHECKSUM, false),
                transfers = prefs.getInt(KEY_RCLONE_TRANSFERS, 4).coerceIn(1, 16)
            )
        )
    }

    fun setPalette(preset: DynaPalettePreset) {
        prefs.edit().putString(KEY_PALETTE, preset.name).apply()
        _settings.update { it.copy(palettePreset = preset) }
    }

    fun setVoicePersona(persona: VoicePersona) {
        prefs.edit().putString(KEY_PERSONA, persona.name).apply()
        _settings.update { it.copy(voicePersona = persona) }
    }

    fun setBacksplash(mode: BacksplashMode, customPath: String? = null) {
        val nextPath = customPath ?: _settings.value.customBacksplashPath
        prefs.edit()
            .putString(KEY_BACKSPLASH_MODE, mode.name)
            .putString(KEY_BACKSPLASH_PATH, nextPath)
            .apply()
        _settings.update { it.copy(backsplashMode = mode, customBacksplashPath = nextPath) }
    }

    fun setAnimationTier(tier: AnimationTier) {
        prefs.edit().putString(KEY_ANIM_TIER, tier.name).apply()
        _settings.update { it.copy(animationTier = tier) }
    }

    fun setPoofSpeed(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.35f, 2.0f)
        prefs.edit().putFloat(KEY_POOF_SPEED, clamped).apply()
        _settings.update { it.copy(poofSpeedMultiplier = clamped) }
    }

    fun setAutoCalmOnFrustration(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CALM_FRUSTRATION, enabled).apply()
        _settings.update { it.copy(autoCalmOnFrustration = enabled) }
    }

    fun setHandsFreeArmed(armed: Boolean) {
        prefs.edit().putBoolean(KEY_HANDS_FREE_ARMED, armed).apply()
        _settings.update { it.copy(handsFreeRingArmed = armed) }
    }

    fun saveSpeechConfig(config: OpenSourceSpeechConfig) {
        val sanitized = OpenSourceSpeechConfig(
            sttEndpointUrl = config.sttEndpointUrl.trim(),
            ttsEndpointUrl = config.ttsEndpointUrl.trim(),
            s2sEndpointUrl = config.s2sEndpointUrl.trim(),
            voiceCloneRefLabel = config.voiceCloneRefLabel.trim(),
            bearerToken = config.bearerToken.trim()
        )
        prefs.edit()
            .putString(KEY_STT_URL, sanitized.sttEndpointUrl)
            .putString(KEY_TTS_URL, sanitized.ttsEndpointUrl)
            .putString(KEY_S2S_URL, sanitized.s2sEndpointUrl)
            .putString(KEY_CLONE_REF, sanitized.voiceCloneRefLabel)
            .putString(KEY_SPEECH_TOKEN, sanitized.bearerToken)
            .apply()
        _settings.update { it.copy(speechConfig = sanitized) }
    }

    fun saveDuressPinConfig(config: DuressPinConfig) {
        val cleanPin = config.pin.filter { it.isDigit() }.take(8)
        val sanitized = DuressPinConfig(
            enabled = config.enabled && cleanPin.length >= 4,
            pin = cleanPin,
            recipient = config.recipient.trim(),
            alertMessage = config.alertMessage.trim().ifBlank {
                "URGENT CHECK-IN: Please reach out to confirm I am safe right now."
            }
        )
        prefs.edit()
            .putBoolean(KEY_DURESS_ENABLED, sanitized.enabled)
            .putString(KEY_DURESS_PIN, sanitized.pin)
            .putString(KEY_DURESS_RECIPIENT, sanitized.recipient)
            .putString(KEY_DURESS_MSG, sanitized.alertMessage)
            .apply()
        _settings.update { it.copy(duressPinConfig = sanitized) }
    }

    fun saveRcloneOptions(opts: RcloneCliOptions) {
        val clamped = opts.copy(transfers = opts.transfers.coerceIn(1, 16))
        prefs.edit()
            .putBoolean(KEY_RCLONE_VERBOSE, clamped.verbose)
            .putBoolean(KEY_RCLONE_DRYRUN, clamped.dryRun)
            .putBoolean(KEY_RCLONE_RESILIENT, clamped.resilient)
            .putBoolean(KEY_RCLONE_CHECK_FIRST, clamped.checkFirst)
            .putBoolean(KEY_RCLONE_CHECKSUM, clamped.checksum)
            .putInt(KEY_RCLONE_TRANSFERS, clamped.transfers)
            .apply()
        _settings.update { it.copy(rcloneOptions = clamped) }
    }

    fun saveRingPosition(xFraction: Float, yFraction: Float) {
        val cx = xFraction.coerceIn(0.08f, 0.92f)
        val cy = yFraction.coerceIn(0.12f, 0.86f)
        prefs.edit()
            .putFloat(KEY_RING_X, cx)
            .putFloat(KEY_RING_Y, cy)
            .apply()
        _settings.update { it.copy(ringLastXFraction = cx, ringLastYFraction = cy) }
    }

    companion object {
        private const val KEY_PALETTE = "palette_preset"
        private const val KEY_PERSONA = "voice_persona"
        private const val KEY_BACKSPLASH_MODE = "backsplash_mode"
        private const val KEY_BACKSPLASH_PATH = "backsplash_custom_path"
        private const val KEY_ANIM_TIER = "animation_tier"
        private const val KEY_POOF_SPEED = "poof_speed_mult"
        private const val KEY_AUTO_CALM_FRUSTRATION = "auto_calm_frustration"
        private const val KEY_HANDS_FREE_ARMED = "hands_free_ring_armed"
        private const val KEY_RING_X = "ring_last_x"
        private const val KEY_RING_Y = "ring_last_y"
        private const val KEY_STT_URL = "speech_stt_url"
        private const val KEY_TTS_URL = "speech_tts_url"
        private const val KEY_S2S_URL = "speech_s2s_url"
        private const val KEY_CLONE_REF = "speech_clone_ref"
        private const val KEY_SPEECH_TOKEN = "speech_bearer_token"
        private const val KEY_DURESS_ENABLED = "duress_enabled"
        private const val KEY_DURESS_PIN = "duress_pin"
        private const val KEY_DURESS_RECIPIENT = "duress_recipient"
        private const val KEY_DURESS_MSG = "duress_msg"
        private const val KEY_RCLONE_VERBOSE = "rclone_verbose"
        private const val KEY_RCLONE_DRYRUN = "rclone_dryrun"
        private const val KEY_RCLONE_RESILIENT = "rclone_resilient"
        private const val KEY_RCLONE_CHECK_FIRST = "rclone_check_first"
        private const val KEY_RCLONE_CHECKSUM = "rclone_checksum"
        private const val KEY_RCLONE_TRANSFERS = "rclone_transfers"

        /**
         * Pure helper evaluating whether an entered PIN matches normal unlock or reversed duress.
         * Guards against palindromes (`1221.reversed() == 1221`) so normal unlock takes precedence.
         */
        fun evaluatePinEntry(configured: DuressPinConfig, entered: String): PinMatchResult {
            val clean = entered.filter { it.isDigit() }
            if (!configured.enabled || configured.pin.length < 4 || clean.isEmpty()) {
                return PinMatchResult.NOT_ARMED
            }
            return when {
                clean == configured.pin -> PinMatchResult.NORMAL_MATCH
                clean == configured.pin.reversed() && clean != configured.pin -> PinMatchResult.REVERSED_DURESS
                else -> PinMatchResult.MISMATCH
            }
        }
    }
}

enum class PinMatchResult {
    NOT_ARMED,
    NORMAL_MATCH,
    REVERSED_DURESS,
    MISMATCH
}
