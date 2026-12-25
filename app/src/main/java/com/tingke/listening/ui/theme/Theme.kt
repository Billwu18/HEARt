package com.tingke.listening.ui.theme

import android.app.Activity
import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeTonalSpot
import com.tingke.listening.data.DEFAULT_THEME_SEED_HEX
import com.tingke.listening.data.I18n
import com.tingke.listening.data.ThemeMode
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.normalizeThemeSeedHex

/** Material 3 colour roles copied 1:1 from the delivered prototype's light scheme. */
val TingkeColors = lightColorScheme(
    primary = Color(0xFF006A60),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF9FF2E5),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E2),
    onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF7C5800),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDEA6),
    onTertiaryContainer = Color(0xFF271900),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FBF8),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF5FBF8),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDAE5E1),
    onSurfaceVariant = Color(0xFF3F4946),
    outline = Color(0xFF6F7975),
    outlineVariant = Color(0xFFBEC9C5),
    surfaceBright = Color(0xFFF5FBF8),
    surfaceDim = Color(0xFFD5DBD8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF5F2),
    surfaceContainer = Color(0xFFE9EFED),
    surfaceContainerHigh = Color(0xFFE3EAE7),
    surfaceContainerHighest = Color(0xFFDEE4E1),
    inverseSurface = Color(0xFF2B3230),
    inverseOnSurface = Color(0xFFECF2EF),
    inversePrimary = Color(0xFF82D5C7),
    scrim = Color(0xFF000000),
)

/**
 * Material 3 dark scheme for the same brand teal. These are the dark tonal counterparts of
 * [TingkeColors] from the same HCT palettes (primary #006A60, secondary #4A635F, tertiary
 * #7C5800 and the green-tinted neutrals): the primary role becomes a readable light teal
 * (tone 80) on a dark green-black surface (tone 6), containers move to tones 30/90, and the
 * surface container family steps up in tone instead of down. It is not a simple inversion.
 */
val TingkeDarkColors = darkColorScheme(
    primary = Color(0xFF84D5C8),
    onPrimary = Color(0xFF003732),
    primaryContainer = Color(0xFF005048),
    onPrimaryContainer = Color(0xFF9FF2E4),
    secondary = Color(0xFFB1CCC7),
    onSecondary = Color(0xFF1C3531),
    secondaryContainer = Color(0xFF334B48),
    onSecondaryContainer = Color(0xFFCDE8E3),
    tertiary = Color(0xFFEFBF65),
    onTertiary = Color(0xFF412D00),
    tertiaryContainer = Color(0xFF5E4200),
    onTertiaryContainer = Color(0xFFFFDEA6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1513),
    onBackground = Color(0xFFDEE4E1),
    surface = Color(0xFF0E1513),
    onSurface = Color(0xFFDEE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3F4946),
    surfaceBright = Color(0xFF343A39),
    surfaceDim = Color(0xFF0E1513),
    surfaceContainerLowest = Color(0xFF090F0E),
    surfaceContainerLow = Color(0xFF161D1C),
    surfaceContainer = Color(0xFF1A2120),
    surfaceContainerHigh = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF303635),
    inverseSurface = Color(0xFFDEE4E1),
    inverseOnSurface = Color(0xFF2B3230),
    inversePrimary = Color(0xFF006A60),
    scrim = Color(0xFF000000),
)

/** Parses #RRGGBB to an opaque ARGB int; malformed input falls back to the brand seed. */
fun parseThemeSeedArgb(seedHex: String): Int {
    val clean = (normalizeThemeSeedHex(seedHex) ?: DEFAULT_THEME_SEED_HEX).substring(1)
    return (0xFF000000L or clean.toLong(16)).toInt()
}

/**
 * Generates a complete Material 3 scheme from one seed colour using Material Color Utilities
 * (`SchemeTonalSpot`, the same tonal-spot family used by Material You dynamic colour).
 * [dark] selects the dark-lightness scheme; the same seed gives matching light and dark pairs.
 * This is only a colour scheme generator: it does not use the Material View library's widgets.
 */
@SuppressLint("RestrictedApi")
fun customColorScheme(seedHex: String, dark: Boolean): ColorScheme {
    val seed = Hct.fromInt(parseThemeSeedArgb(seedHex))
    val scheme = SchemeTonalSpot(seed, dark, 0.0)
    val m = MaterialDynamicColors()
    fun c(role: DynamicColor): Color = Color(role.getArgb(scheme))
    // Every role below is supplied from the generated scheme, so the light/dark builder is only
    // the base container (and carries the matching default surface tones for any future role).
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(m.primary()),
        onPrimary = c(m.onPrimary()),
        primaryContainer = c(m.primaryContainer()),
        onPrimaryContainer = c(m.onPrimaryContainer()),
        inversePrimary = c(m.inversePrimary()),
        secondary = c(m.secondary()),
        onSecondary = c(m.onSecondary()),
        secondaryContainer = c(m.secondaryContainer()),
        onSecondaryContainer = c(m.onSecondaryContainer()),
        tertiary = c(m.tertiary()),
        onTertiary = c(m.onTertiary()),
        tertiaryContainer = c(m.tertiaryContainer()),
        onTertiaryContainer = c(m.onTertiaryContainer()),
        background = c(m.background()),
        onBackground = c(m.onBackground()),
        surface = c(m.surface()),
        onSurface = c(m.onSurface()),
        surfaceVariant = c(m.surfaceVariant()),
        onSurfaceVariant = c(m.onSurfaceVariant()),
        surfaceTint = c(m.surfaceTint()),
        inverseSurface = c(m.inverseSurface()),
        inverseOnSurface = c(m.inverseOnSurface()),
        error = c(m.error()),
        onError = c(m.onError()),
        errorContainer = c(m.errorContainer()),
        onErrorContainer = c(m.onErrorContainer()),
        outline = c(m.outline()),
        outlineVariant = c(m.outlineVariant()),
        scrim = c(m.scrim()),
        surfaceBright = c(m.surfaceBright()),
        surfaceDim = c(m.surfaceDim()),
        surfaceContainer = c(m.surfaceContainer()),
        surfaceContainerHigh = c(m.surfaceContainerHigh()),
        surfaceContainerHighest = c(m.surfaceContainerHighest()),
        surfaceContainerLow = c(m.surfaceContainerLow()),
        surfaceContainerLowest = c(m.surfaceContainerLowest()),
    )
}

/** Light scheme for a custom seed; kept as the original public entry point for callers and tests. */
fun customLightColorScheme(seedHex: String): ColorScheme = customColorScheme(seedHex, dark = false)

/** Dark scheme for a custom seed (the dark counterpart of [customLightColorScheme]). */
fun customDarkColorScheme(seedHex: String): ColorScheme = customColorScheme(seedHex, dark = true)

private val AppFont = FontFamily.SansSerif

internal val TingkeTypography = Typography(
    headlineMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    // v0.16.3: the smallest Material label role is raised to the 12sp readable floor so no
    // auxiliary/status text can fall below it through the shared typography.
    labelSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

internal val TingkeShapes = Shapes(
    small = RoundedCornerShape(TingkeDimens.ChipCorner),
    medium = RoundedCornerShape(TingkeDimens.CardCorner),
    large = RoundedCornerShape(TingkeDimens.HeroCorner),
)

@Composable
fun TingkeTheme(content: @Composable () -> Unit) {
    val state by TingkeStore.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    I18n.setLanguageFromConfiguration(LocalConfiguration.current)
    // SYSTEM (default) follows Android's dark theme; LIGHT / DARK override it for the whole app.
    val dark = state.darkMode.resolvesToDark(isSystemInDarkTheme())
    val colorScheme: ColorScheme = when (state.themeMode) {
        ThemeMode.FIXED -> if (dark) TingkeDarkColors else TingkeColors
        ThemeMode.MONET -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        ThemeMode.CUSTOM -> remember(state.themeSeedHex, dark) { customColorScheme(state.themeSeedHex, dark) }
    }
    SyncSystemBars(dark = dark, colorScheme = colorScheme)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TingkeTypography,
        shapes = TingkeShapes,
        content = content,
    )
}

/**
 * Keeps the window background and the status/navigation bar icon contrast in step with the
 * *resolved* scheme. `enableEdgeToEdge()` only knows the system night mode, so without this a
 * manual light/dark override would leave dark icons on a dark surface (or the reverse).
 */
@Composable
private fun SyncSystemBars(dark: Boolean, colorScheme: ColorScheme) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.setBackgroundDrawable(ColorDrawable(colorScheme.surface.toArgb()))
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
