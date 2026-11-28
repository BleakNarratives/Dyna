package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.settings.DynaPalettePreset

/**
 * MEBOARD Aether / Aethra Flagship Scheme:
 * Warm Brown & Desert Tan paired with Deep Black/Gray surfaces,
 * Signal Red (#E5483B) for loaded clickable actions/links, and
 * Tactical Lime (#A4E635) for "look out" cautions and status beacons.
 */
private val MeboardTanScheme = darkColorScheme(
    primary = MeboardSignalRed,
    onPrimary = Color(0xFFFFF8F6),
    primaryContainer = MeboardSignalRedDeep,
    onPrimaryContainer = MeboardSignalRedSoft,
    secondary = MeboardTacticalLime,
    onSecondary = MeboardObsidianBlack,
    secondaryContainer = MeboardTacticalLimeDeep,
    onSecondaryContainer = MeboardTacticalLimeSoft,
    tertiary = MeboardKhakiTan,
    onTertiary = MeboardObsidianBlack,
    tertiaryContainer = MeboardSteelGrayDeep,
    onTertiaryContainer = MeboardDesertTan,
    background = MeboardObsidianBlack,
    onBackground = MeboardDesertTan,
    surface = MeboardEspressoBrown,
    onSurface = MeboardDesertTan,
    surfaceVariant = MeboardWalnutSurface,
    onSurfaceVariant = MeboardMutedTan,
    outline = MeboardGrayBrownBorder,
    error = MeboardSignalRed,
    onError = Color(0xFFFFF8F6),
    errorContainer = MeboardSignalRedDeep,
    onErrorContainer = MeboardSignalRedSoft
)

private val ObsidianDarkScheme = darkColorScheme(
    primary = PhosphorMint,
    onPrimary = ObsidianVoid,
    primaryContainer = PhosphorMintDeep,
    onPrimaryContainer = PhosphorMintSoft,
    secondary = SignalAmber,
    onSecondary = ObsidianVoid,
    secondaryContainer = SignalAmberDeep,
    onSecondaryContainer = SignalAmber,
    tertiary = TelemetryCobalt,
    onTertiary = ObsidianVoid,
    tertiaryContainer = TelemetryCobaltDeep,
    onTertiaryContainer = TelemetryCobalt,
    background = ObsidianVoid,
    onBackground = AlabasterInk,
    surface = SlateBasalt,
    onSurface = AlabasterInk,
    surfaceVariant = SlateMonolith,
    onSurfaceVariant = MistMuted,
    outline = SlateBorder,
    error = AlertCoral,
    onError = ObsidianVoid,
    errorContainer = AlertCoralDeep,
    onErrorContainer = AlertCoral
)

private val WorksiteTimberScheme = darkColorScheme(
    primary = AcidLime,
    onPrimary = TimberVoid,
    primaryContainer = AcidLimeDeep,
    onPrimaryContainer = AcidLime,
    secondary = JobsiteYellow,
    onSecondary = TimberVoid,
    secondaryContainer = JobsiteYellowDeep,
    onSecondaryContainer = JobsiteYellow,
    tertiary = SignalRed,
    onTertiary = SawdustInk,
    tertiaryContainer = SignalRedDeep,
    onTertiaryContainer = SignalRed,
    background = TimberVoid,
    onBackground = SawdustInk,
    surface = WalnutSurface,
    onSurface = SawdustInk,
    surfaceVariant = CedarVariant,
    onSurfaceVariant = ClayMuted,
    outline = SaddleBorder,
    error = SignalRed,
    onError = SawdustInk,
    errorContainer = SignalRedDeep,
    onErrorContainer = SignalRed
)

private val CrimsonForgeScheme = darkColorScheme(
    primary = SignalRed,
    onPrimary = SawdustInk,
    primaryContainer = SignalRedDeep,
    onPrimaryContainer = Color(0xFFFCA5A5),
    secondary = JobsiteYellow,
    onSecondary = IronVoid,
    secondaryContainer = JobsiteYellowDeep,
    onSecondaryContainer = JobsiteYellow,
    tertiary = AcidLime,
    onTertiary = IronVoid,
    tertiaryContainer = AcidLimeDeep,
    onTertiaryContainer = AcidLime,
    background = IronVoid,
    onBackground = SawdustInk,
    surface = IronSurface,
    onSurface = SawdustInk,
    surfaceVariant = IronVariant,
    onSurfaceVariant = ClayMuted,
    outline = IronBorder,
    error = AlertCoral,
    onError = IronVoid,
    errorContainer = AlertCoralDeep,
    onErrorContainer = AlertCoral
)

private val AcidLimeScheme = darkColorScheme(
    primary = AcidLime,
    onPrimary = TimberVoid,
    primaryContainer = AcidLimeDeep,
    onPrimaryContainer = AcidLime,
    secondary = ClayMuted,
    onSecondary = TimberVoid,
    secondaryContainer = CedarVariant,
    onSecondaryContainer = JobsiteYellow,
    tertiary = JobsiteYellow,
    onTertiary = TimberVoid,
    tertiaryContainer = JobsiteYellowDeep,
    onTertiaryContainer = JobsiteYellow,
    background = Color(0xFF10120C),
    onBackground = SawdustInk,
    surface = Color(0xFF191C13),
    onSurface = SawdustInk,
    surfaceVariant = Color(0xFF25291C),
    onSurfaceVariant = ClayMuted,
    outline = Color(0xFF424B2E),
    error = SignalRed,
    onError = SawdustInk,
    errorContainer = SignalRedDeep,
    onErrorContainer = SignalRed
)

private val SignalHazardScheme = darkColorScheme(
    primary = JobsiteYellow,
    onPrimary = ObsidianVoid,
    primaryContainer = JobsiteYellowDeep,
    onPrimaryContainer = JobsiteYellow,
    secondary = SignalRed,
    onSecondary = SawdustInk,
    secondaryContainer = SignalRedDeep,
    onSecondaryContainer = SignalRed,
    tertiary = AcidLime,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AcidLimeDeep,
    onTertiaryContainer = AcidLime,
    background = Color(0xFF11110E),
    onBackground = AlabasterInk,
    surface = Color(0xFF1A1914),
    onSurface = AlabasterInk,
    surfaceVariant = Color(0xFF27251D),
    onSurfaceVariant = ClayMuted,
    outline = Color(0xFF4A4329),
    error = SignalRed,
    onError = SawdustInk,
    errorContainer = SignalRedDeep,
    onErrorContainer = SignalRed
)

private val DynaLightColorScheme = lightColorScheme(
    primary = MintForest,
    onPrimary = StoneCard,
    primaryContainer = PhosphorMintSoft,
    onPrimaryContainer = PhosphorMintDeep,
    secondary = AmberRust,
    onSecondary = StoneCard,
    tertiary = CobaltInk,
    onTertiary = StoneCard,
    background = StonePaper,
    onBackground = InkDark,
    surface = StoneCard,
    onSurface = InkDark,
    surfaceVariant = StoneSurfaceVar,
    onSurfaceVariant = InkMuted,
    outline = Color(0xFFCBD5E1),
    error = AlertCoral,
    onError = StoneCard
)

val DynaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

fun resolveColorScheme(preset: DynaPalettePreset): ColorScheme = when (preset) {
    DynaPalettePreset.MEBOARD_TAN -> MeboardTanScheme
    DynaPalettePreset.OBSIDIAN_SLATE -> ObsidianDarkScheme
    DynaPalettePreset.WORKSITE_TIMBER -> WorksiteTimberScheme
    DynaPalettePreset.CRIMSON_FORGE -> CrimsonForgeScheme
    DynaPalettePreset.ACID_LIME -> AcidLimeScheme
    DynaPalettePreset.SIGNAL_HAZARD -> SignalHazardScheme
}

/**
 * Centralized Material 3 Theme for MEBOARD Aether / Aethra.
 */
@Composable
fun DynaPetRockTheme(
    palettePreset: DynaPalettePreset = DynaPalettePreset.MEBOARD_TAN,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        palettePreset != DynaPalettePreset.OBSIDIAN_SLATE || darkTheme -> resolveColorScheme(palettePreset)
        else -> DynaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DynaTypography,
        shapes = DynaShapes,
        content = content
    )
}
