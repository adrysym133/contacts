package phone.alidrisi.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AccentPalette { EMERALD, SAPPHIRE, PLUM, AMBER }

private fun lightScheme(accent: AccentPalette): ColorScheme {
    val primary = when (accent) {
        AccentPalette.EMERALD -> EmeraldPrimary
        AccentPalette.SAPPHIRE -> SapphirePrimary
        AccentPalette.PLUM -> PlumPrimary
        AccentPalette.AMBER -> AmberPrimary
    }
    val primaryContainer = when (accent) {
        AccentPalette.EMERALD -> EmeraldPrimaryContainer
        AccentPalette.SAPPHIRE -> Color(0xFFD2E4F8)
        AccentPalette.PLUM -> Color(0xFFF3D9EA)
        AccentPalette.AMBER -> Color(0xFFFCE2C6)
    }
    val onPrimaryContainer = when (accent) {
        AccentPalette.EMERALD -> EmeraldOnPrimaryContainer
        AccentPalette.SAPPHIRE -> Color(0xFF062344)
        AccentPalette.PLUM -> Color(0xFF330F28)
        AccentPalette.AMBER -> Color(0xFF3A1E00)
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = EmeraldOnPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = BrassSecondary,
        onSecondary = BrassOnSecondary,
        secondaryContainer = BrassSecondaryContainer,
        onSecondaryContainer = BrassOnSecondaryContainer,
        tertiary = SlateTealTertiary,
        onTertiary = SlateTealOnTertiary,
        tertiaryContainer = SlateTealContainer,
        onTertiaryContainer = SlateTealOnTertiaryContainer,
        error = MissedCallRed,
        onError = Color.White,
        background = IvoryBackground,
        onBackground = IvoryOnBackground,
        surface = IvorySurface,
        onSurface = IvoryOnBackground,
        surfaceVariant = IvorySurfaceContainer,
        onSurfaceVariant = IvoryOnSurfaceVariant,
        surfaceContainerLowest = IvorySurfaceContainerLowest,
        surfaceContainerLow = IvorySurfaceContainerLow,
        surfaceContainer = IvorySurfaceContainer,
        surfaceContainerHigh = IvorySurfaceContainerHigh,
        surfaceContainerHighest = IvorySurfaceContainerHighest,
        outline = IvoryOutline,
        outlineVariant = IvoryOutlineVariant
    )
}

private fun darkScheme(accent: AccentPalette): ColorScheme {
    val primary = when (accent) {
        AccentPalette.EMERALD -> EmeraldDarkPrimary
        AccentPalette.SAPPHIRE -> SapphireDarkPrimary
        AccentPalette.PLUM -> PlumDarkPrimary
        AccentPalette.AMBER -> AmberDarkPrimary
    }
    val primaryContainer = when (accent) {
        AccentPalette.EMERALD -> EmeraldDarkPrimaryContainer
        AccentPalette.SAPPHIRE -> Color(0xFF0B3768)
        AccentPalette.PLUM -> Color(0xFF512443)
        AccentPalette.AMBER -> Color(0xFF673A0B)
    }
    val onPrimaryContainer = when (accent) {
        AccentPalette.EMERALD -> EmeraldDarkOnPrimaryContainer
        AccentPalette.SAPPHIRE -> Color(0xFFD2E4F8)
        AccentPalette.PLUM -> Color(0xFFF6D9EB)
        AccentPalette.AMBER -> Color(0xFFFCE3C7)
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = EmeraldDarkOnPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = BrassDarkSecondary,
        onSecondary = BrassDarkOnSecondary,
        secondaryContainer = BrassDarkSecondaryContainer,
        onSecondaryContainer = BrassDarkOnSecondaryContainer,
        tertiary = SlateTealDarkTertiary,
        onTertiary = SlateTealDarkOnTertiary,
        tertiaryContainer = SlateTealDarkContainer,
        onTertiaryContainer = SlateTealDarkOnTertiaryContainer,
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        background = ObsidianBackground,
        onBackground = ObsidianOnBackground,
        surface = ObsidianSurface,
        onSurface = ObsidianOnBackground,
        surfaceVariant = ObsidianSurfaceContainerHigh,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = ObsidianSurfaceContainerLowest,
        surfaceContainerLow = ObsidianSurfaceContainerLow,
        surfaceContainer = ObsidianSurfaceContainer,
        surfaceContainerHigh = ObsidianSurfaceContainerHigh,
        surfaceContainerHighest = ObsidianSurfaceContainerHighest,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant
    )
}

@Composable
fun DaftarTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.EMERALD,
    dynamicColor: Boolean = false,
    fontScale: Float = 1.0f,
    isArabic: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkScheme(accentPalette)
        else -> lightScheme(accentPalette)
    }
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildDaftarTypography(fontScale),
            shapes = DaftarShapes,
            content = content
        )
    }
}
