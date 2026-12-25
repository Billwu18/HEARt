package com.tingke.listening

import androidx.compose.ui.graphics.Color
import com.tingke.listening.data.DEFAULT_THEME_SEED_HEX
import com.tingke.listening.data.ThemeDarkMode
import com.tingke.listening.data.ThemeMode
import com.tingke.listening.data.normalizeThemeSeedHex
import com.tingke.listening.ui.theme.TingkeColors
import com.tingke.listening.ui.theme.TingkeDarkColors
import com.tingke.listening.ui.theme.customColorScheme
import com.tingke.listening.ui.theme.customDarkColorScheme
import com.tingke.listening.ui.theme.customLightColorScheme
import com.tingke.listening.ui.theme.parseThemeSeedArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemePaletteTest {

    private fun linearChannel(component: Float): Double {
        val c = component.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** WCAG relative luminance of an opaque sRGB Compose colour. */
    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearChannel(color.red) + 0.7152 * linearChannel(color.green) + 0.0722 * linearChannel(color.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertContrastAtLeast(minimum: Double, a: Color, b: Color, label: String) {
        val ratio = contrast(a, b)
        assertTrue("$label contrast $ratio is below $minimum", ratio >= minimum)
    }

    @Test
    fun themeModeStorageFallsBackToFixed() {
        assertEquals(ThemeMode.FIXED, ThemeMode.fromStorage(null))
        assertEquals(ThemeMode.FIXED, ThemeMode.fromStorage("unknown"))
        assertEquals(ThemeMode.MONET, ThemeMode.fromStorage("monet"))
        assertEquals(ThemeMode.CUSTOM, ThemeMode.fromStorage("custom"))
    }

    @Test
    fun seedHexValidationNormalisesAndRejectsMalformedValues() {
        assertEquals("#006A60", normalizeThemeSeedHex("  #006a60 "))
        assertNull(normalizeThemeSeedHex("006A60"))
        assertNull(normalizeThemeSeedHex("#006A6"))
        assertNull(normalizeThemeSeedHex("#00GG60"))
        assertNull(normalizeThemeSeedHex(null))
    }

    @Test
    fun seedParsesToOpaqueArgbAndFallsBackOnMalformedInput() {
        assertEquals(0xFF006A60.toInt(), parseThemeSeedArgb("#006A60"))
        assertEquals(parseThemeSeedArgb(DEFAULT_THEME_SEED_HEX), parseThemeSeedArgb("not-a-color"))
    }

    @Test
    fun customSeedGeneratesDeterministicDistinctLightSchemes() {
        val teal = customLightColorScheme("#006A60")
        val blue = customLightColorScheme("#0061A4")
        val tealAgain = customLightColorScheme("#006a60")
        assertEquals(teal.primary, tealAgain.primary)
        assertEquals(teal.primaryContainer, tealAgain.primaryContainer)
        assertEquals(teal.surfaceContainerLow, tealAgain.surfaceContainerLow)
        assertNotEquals(teal.primary, blue.primary)
        assertNotEquals(teal.primaryContainer, blue.primaryContainer)
        assertNotEquals(teal.secondary, blue.secondary)
        assertNotEquals(teal.tertiary, blue.tertiary)
        // Different surface families are populated (not the builder's default purple fallback).
        assertNotEquals(teal.surface, teal.surfaceContainerLow)
        assertNotEquals(teal.onSurface, teal.surface)
    }

    @Test
    fun darkModeStorageDefaultsToSystemAndResolvesOverrides() {
        assertEquals(ThemeDarkMode.SYSTEM, ThemeDarkMode.fromStorage(null))
        assertEquals(ThemeDarkMode.SYSTEM, ThemeDarkMode.fromStorage(""))
        assertEquals(ThemeDarkMode.SYSTEM, ThemeDarkMode.fromStorage("unknown"))
        assertEquals(ThemeDarkMode.SYSTEM, ThemeDarkMode.fromStorage("system"))
        assertEquals(ThemeDarkMode.LIGHT, ThemeDarkMode.fromStorage("light"))
        assertEquals(ThemeDarkMode.DARK, ThemeDarkMode.fromStorage("dark"))

        assertFalse(ThemeDarkMode.SYSTEM.resolvesToDark(false))
        assertTrue(ThemeDarkMode.SYSTEM.resolvesToDark(true))
        assertFalse(ThemeDarkMode.LIGHT.resolvesToDark(false))
        assertFalse(ThemeDarkMode.LIGHT.resolvesToDark(true))
        assertTrue(ThemeDarkMode.DARK.resolvesToDark(false))
        assertTrue(ThemeDarkMode.DARK.resolvesToDark(true))
    }

    @Test
    fun fixedDarkSchemeIsCompleteDarkAndDistinctFromLight() {
        val light = TingkeColors
        val dark = TingkeDarkColors

        // Dark, but neither pure black nor a copy of the light palette.
        assertTrue(relativeLuminance(dark.surface) < 0.02)
        assertTrue(relativeLuminance(light.surface) > 0.8)
        assertNotEquals(Color(0xFF000000), dark.surface)
        assertNotEquals(Color(0xFF000000), dark.background)
        assertNotEquals(light.primary, dark.primary)
        assertNotEquals(light.surface, dark.surface)
        assertNotEquals(light.onSurface, dark.onSurface)
        assertNotEquals(light.primaryContainer, dark.primaryContainer)
        assertEquals(dark.surface, dark.background)

        val roles = listOf(
            "primary" to dark.primary, "onPrimary" to dark.onPrimary,
            "primaryContainer" to dark.primaryContainer, "onPrimaryContainer" to dark.onPrimaryContainer,
            "secondary" to dark.secondary, "onSecondary" to dark.onSecondary,
            "secondaryContainer" to dark.secondaryContainer, "onSecondaryContainer" to dark.onSecondaryContainer,
            "tertiary" to dark.tertiary, "onTertiary" to dark.onTertiary,
            "tertiaryContainer" to dark.tertiaryContainer, "onTertiaryContainer" to dark.onTertiaryContainer,
            "error" to dark.error, "onError" to dark.onError,
            "errorContainer" to dark.errorContainer, "onErrorContainer" to dark.onErrorContainer,
            "surface" to dark.surface, "onSurface" to dark.onSurface, "background" to dark.background,
            "onBackground" to dark.onBackground, "surfaceVariant" to dark.surfaceVariant,
            "onSurfaceVariant" to dark.onSurfaceVariant, "outline" to dark.outline,
            "outlineVariant" to dark.outlineVariant, "surfaceContainerLowest" to dark.surfaceContainerLowest,
            "surfaceContainerLow" to dark.surfaceContainerLow, "surfaceContainer" to dark.surfaceContainer,
            "surfaceContainerHigh" to dark.surfaceContainerHigh,
            "surfaceContainerHighest" to dark.surfaceContainerHighest, "surfaceBright" to dark.surfaceBright,
            "surfaceDim" to dark.surfaceDim, "inverseSurface" to dark.inverseSurface,
            "inverseOnSurface" to dark.inverseOnSurface, "inversePrimary" to dark.inversePrimary,
            "scrim" to dark.scrim,
        )
        roles.forEach { (name, color) ->
            assertNotEquals("$name should be set", Color.Unspecified, color)
            assertTrue("$name should be opaque", color.alpha == 1f)
        }

        // The surface container family is a tonal ramp, not one copied colour.
        val ramp = setOf(
            dark.surfaceContainerLow,
            dark.surfaceContainer,
            dark.surfaceContainerHigh,
            dark.surfaceContainerHighest,
        )
        assertEquals(4, ramp.size)
        assertTrue(relativeLuminance(dark.surfaceContainerHighest) > relativeLuminance(dark.surfaceContainerLow))
    }

    @Test
    fun fixedDarkSchemeKeyRolePairsMeetContrastTargets() {
        val d = TingkeDarkColors
        assertContrastAtLeast(7.0, d.onSurface, d.surface, "onSurface/surface")
        assertContrastAtLeast(7.0, d.onBackground, d.background, "onBackground/background")
        assertContrastAtLeast(4.5, d.onSurfaceVariant, d.surface, "onSurfaceVariant/surface")
        assertContrastAtLeast(4.5, d.primary, d.surface, "primary/surface")
        assertContrastAtLeast(4.5, d.onPrimary, d.primary, "onPrimary/primary")
        assertContrastAtLeast(4.5, d.onPrimaryContainer, d.primaryContainer, "onPrimaryContainer/primaryContainer")
        assertContrastAtLeast(4.5, d.onSecondary, d.secondary, "onSecondary/secondary")
        assertContrastAtLeast(4.5, d.onSecondaryContainer, d.secondaryContainer, "onSecondaryContainer/secondaryContainer")
        assertContrastAtLeast(4.5, d.onTertiary, d.tertiary, "onTertiary/tertiary")
        assertContrastAtLeast(4.5, d.onTertiaryContainer, d.tertiaryContainer, "onTertiaryContainer/tertiaryContainer")
        assertContrastAtLeast(4.5, d.onError, d.error, "onError/error")
        assertContrastAtLeast(4.5, d.error, d.surface, "error/surface")
        assertContrastAtLeast(4.5, d.onErrorContainer, d.errorContainer, "onErrorContainer/errorContainer")
        assertContrastAtLeast(4.5, d.inverseOnSurface, d.inverseSurface, "inverseOnSurface/inverseSurface")
        assertContrastAtLeast(4.5, d.inversePrimary, d.inverseSurface, "inversePrimary/inverseSurface")
        assertContrastAtLeast(3.0, d.outline, d.surface, "outline/surface")
        // Cards and hero surfaces use the container tones; text, links and hero accents stay readable.
        assertContrastAtLeast(4.5, d.onSurface, d.surfaceContainerLow, "onSurface/surfaceContainerLow")
        assertContrastAtLeast(4.5, d.onSurfaceVariant, d.surfaceContainerLow, "onSurfaceVariant/surfaceContainerLow")
        assertContrastAtLeast(4.5, d.primary, d.surfaceContainerLow, "primary/surfaceContainerLow")
        assertContrastAtLeast(4.5, d.onSurfaceVariant, d.surfaceContainerHigh, "onSurfaceVariant/surfaceContainerHigh")
        assertContrastAtLeast(4.5, d.primary, d.surfaceContainerHigh, "primary/surfaceContainerHigh")
        assertContrastAtLeast(4.5, d.primary, d.primaryContainer, "primary/primaryContainer")
        assertContrastAtLeast(4.5, d.secondary, d.secondaryContainer, "secondary/secondaryContainer")
        assertContrastAtLeast(4.5, d.tertiary, d.tertiaryContainer, "tertiary/tertiaryContainer")
    }

    @Test
    fun customDarkSchemeIsGeneratedFromTheSeedAndKeepsLightApiCompatible() {
        val light = customLightColorScheme("#006A60")
        val lightViaGeneral = customColorScheme("#006A60", dark = false)
        assertEquals(light.primary, lightViaGeneral.primary)
        assertEquals(light.surfaceContainer, lightViaGeneral.surfaceContainer)

        val dark = customDarkColorScheme("#006A60")
        val darkViaGeneral = customColorScheme("#006A60", dark = true)
        assertEquals(dark.primary, darkViaGeneral.primary)
        assertEquals(dark.surfaceContainer, darkViaGeneral.surfaceContainer)
        assertEquals(dark.primary, customDarkColorScheme("#006a60").primary)

        assertNotEquals(light.primary, dark.primary)
        assertNotEquals(light.surface, dark.surface)
        assertTrue(relativeLuminance(dark.surface) < 0.03)
        assertTrue(relativeLuminance(light.surface) > 0.8)
        assertNotEquals(Color.Unspecified, dark.surfaceContainerHighest)
        assertNotEquals(Color.Unspecified, dark.inversePrimary)
        assertTrue(dark.surfaceContainerHighest.alpha == 1f)

        assertContrastAtLeast(4.5, dark.onSurface, dark.surface, "custom dark onSurface/surface")
        assertContrastAtLeast(4.5, dark.primary, dark.surface, "custom dark primary/surface")
        assertContrastAtLeast(4.5, dark.onPrimary, dark.primary, "custom dark onPrimary/primary")
        assertContrastAtLeast(4.5, dark.onPrimaryContainer, dark.primaryContainer, "custom dark onPrimaryContainer/primaryContainer")
        assertContrastAtLeast(4.5, dark.onSecondaryContainer, dark.secondaryContainer, "custom dark onSecondaryContainer/secondaryContainer")
        assertContrastAtLeast(4.5, dark.error, dark.surface, "custom dark error/surface")
    }

    @Test
    fun customDarkSchemesAreDeterministicAndSeededDistinct() {
        val teal = customDarkColorScheme("#006A60")
        val blue = customDarkColorScheme("#0061A4")
        val tealAgain = customDarkColorScheme("#006a60")
        assertEquals(teal.primary, tealAgain.primary)
        assertEquals(teal.surfaceContainerLow, tealAgain.surfaceContainerLow)
        assertNotEquals(teal.primary, blue.primary)
        assertNotEquals(teal.surfaceContainer, blue.surfaceContainer)
        assertNotEquals(teal.secondary, blue.secondary)
    }
}
