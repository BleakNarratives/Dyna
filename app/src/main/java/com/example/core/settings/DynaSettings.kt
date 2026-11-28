package com.example.core.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Operator-selectable visual palettes, including the Jobsite Red / Yellow / Lime Green / Brown
 * palette requested for high-visibility field work alongside Obsidian Slate.
 */
enum class DynaPalettePreset(val label: String, val tag: String) {
    OBSIDIAN_SLATE("Obsidian Slate", "Mint · Amber · Cobalt"),
    WORKSITE_TIMBER("Jobsite Flatbed", "Red · Yellow · Lime · Brown"),
    CRIMSON_FORGE("Crimson Forge", "Red · Gold · Iron"),
    ACID_LIME("Acid Lime & Loam", "Lime · Ochre · Brown"),
    SIGNAL_HAZARD("High-Vis Hazard", "Yellow · Red · Asphalt")
}

/**
 * Performance tier controlling scroll typography & Forged Ring particle/canvas complexity
 * so legacy/low-resource devices stay smooth without frame drops.
 */
enum class AnimationTier(val label: String, val summary: String) {
    FULL_POOF("Full Poof Machine", "Left-to-right velocity lock-in + hand-to-AI glass morph"),
    LOW_RESOURCE("Low-Resource Turbo", "Lightweight stepped reveal, minimal overdraw"),
    OFF("Static Instant", "Zero animation overhead for ultra-low RAM phones")
}

/**
 * Persisted visual, animation, and Forged Ring spatial preferences.
 */
data class DynaVisualSettings(
    val palettePreset: DynaPalettePreset = DynaPalettePreset.OBSIDIAN_SLATE,
    val animationTier: AnimationTier = AnimationTier.FULL_POOF,
    val poofSpeedMultiplier: Float = 0.78f,
    val autoCalmOnFrustration: Boolean = true,
    val handsFreeRingArmed: Boolean = false,
    val ringLastXFraction: Float = 0.86f,
    val ringLastYFraction: Float = 0.18f
)

/**
 * Zero-bloat SharedPreferences store preserving operator theme, animation speed, and the
 * Forged Glass Ring's last known screen coordinates across dismiss/summon cycles and restarts.
 */
class DynaPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("dyna_visual_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<DynaVisualSettings> = _settings.asStateFlow()

    private fun load(): DynaVisualSettings {
        val paletteName = prefs.getString(KEY_PALETTE, DynaPalettePreset.OBSIDIAN_SLATE.name)
        val tierName = prefs.getString(KEY_ANIM_TIER, AnimationTier.FULL_POOF.name)
        val palette = DynaPalettePreset.entries.firstOrNull { it.name == paletteName }
            ?: DynaPalettePreset.OBSIDIAN_SLATE
        val tier = AnimationTier.entries.firstOrNull { it.name == tierName }
            ?: AnimationTier.FULL_POOF
        return DynaVisualSettings(
            palettePreset = palette,
            animationTier = tier,
            poofSpeedMultiplier = prefs.getFloat(KEY_POOF_SPEED, 0.78f).coerceIn(0.35f, 2.0f),
            autoCalmOnFrustration = prefs.getBoolean(KEY_AUTO_CALM_FRUSTRATION, true),
            handsFreeRingArmed = prefs.getBoolean(KEY_HANDS_FREE_ARMED, false),
            ringLastXFraction = prefs.getFloat(KEY_RING_X, 0.86f).coerceIn(0.08f, 0.92f),
            ringLastYFraction = prefs.getFloat(KEY_RING_Y, 0.18f).coerceIn(0.12f, 0.86f)
        )
    }

    fun setPalette(preset: DynaPalettePreset) {
        prefs.edit().putString(KEY_PALETTE, preset.name).apply()
        _settings.update { it.copy(palettePreset = preset) }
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

    /**
     * Persists the Forged Glass Ring's last known normalized `(x, y)` coordinates before dismissal
     * so clapping/whistling/snapping summons it right back to where the operator left it.
     */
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
        private const val KEY_ANIM_TIER = "animation_tier"
        private const val KEY_POOF_SPEED = "poof_speed_mult"
        private const val KEY_AUTO_CALM_FRUSTRATION = "auto_calm_frustration"
        private const val KEY_HANDS_FREE_ARMED = "hands_free_ring_armed"
        private const val KEY_RING_X = "ring_last_x"
        private const val KEY_RING_Y = "ring_last_y"
    }
}
