package com.tingke.listening

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.ui.calendarDayPalette
import com.tingke.listening.ui.contrastRatio
import com.tingke.listening.ui.heroPaletteTarget
import com.tingke.listening.ui.theme.TingkeColors
import com.tingke.listening.ui.theme.TingkeDarkColors
import com.tingke.listening.ui.theme.customDarkColorScheme
import com.tingke.listening.ui.theme.customLightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroAndCalendarContrastTest {

    /**
     * A dynamic-dark Monet palette sampled from the OPPO screenshot that exposed the bug:
     * a light primaryContainer (#A7C4FC) with dark onPrimaryContainer (#1E3E6F), while the
     * page surface is dark. The old hero used primary (#BCD2FF) on that container, and the
     * old Calendar heat cell used onSurface (#DBE6FF) on it — both far below 4.5:1.
     */
    private val oppoDynamicDark: ColorScheme = TingkeColors.copy(
        primary = Color(0xFFBCD2FF),
        onPrimary = Color(0xFF284778),
        primaryContainer = Color(0xFFA7C4FC),
        onPrimaryContainer = Color(0xFF1E3E6F),
        secondary = Color(0xFFC4D6FF),
        onSecondary = Color(0xFF25324F),
        secondaryContainer = Color(0xFF3C4A6B),
        onSecondaryContainer = Color(0xFFD9E2FF),
        tertiary = Color(0xFFFFD18C),
        onTertiary = Color(0xFF422C00),
        tertiaryContainer = Color(0xFF5E4200),
        onTertiaryContainer = Color(0xFFFFDEA6),
        surface = Color(0xFF070E1B),
        background = Color(0xFF070E1B),
        onSurface = Color(0xFFDBE6FF),
        onSurfaceVariant = Color(0xFFC6D4EE),
        surfaceContainerHigh = Color(0xFF1A2230),
        outline = Color(0xFF8F9BB3),
        outlineVariant = Color(0xFF444C5E),
    )

    private val schemes: List<Pair<String, ColorScheme>> = listOf(
        "fixed-light" to TingkeColors,
        "fixed-dark" to TingkeDarkColors,
        "custom-light" to customLightColorScheme("#006A60"),
        "custom-dark" to customDarkColorScheme("#006A60"),
        "oppo-dynamic-dark" to oppoDynamicDark,
    )

    @Test
    fun oldDynamicDarkPairsWereActuallyLowContrast() {
        assertTrue(contrastRatio(oppoDynamicDark.primary, oppoDynamicDark.primaryContainer) < 3f)
        assertTrue(contrastRatio(oppoDynamicDark.onSurface, oppoDynamicDark.primaryContainer) < 3f)
        assertTrue(contrastRatio(oppoDynamicDark.onPrimaryContainer, oppoDynamicDark.primaryContainer) >= 4.5f)
    }

    @Test
    fun heroColoredStatesUseReadableOnContainerLinksAndDots() {
        val colored = listOf(
            EstimateStatus.COUNTING,
            EstimateStatus.IDLE_HEADPHONES,
            EstimateStatus.MEDIA_PAUSED,
            EstimateStatus.AMBIGUOUS,
        )
        val neutral = listOf(
            EstimateStatus.USER_PAUSED,
            EstimateStatus.INTERRUPTED,
            EstimateStatus.WAITING_FOR_HEADPHONES,
        )
        for ((schemeName, scheme) in schemes) {
            for (status in colored) {
                val palette = heroPaletteTarget(status, scheme)
                assertEquals("$schemeName/$status link should use paired on-container", palette.content, palette.link)
                assertEquals("$schemeName/$status dot should use paired on-container", palette.content, palette.dot)
                assertTrue(
                    "$schemeName/$status hero link contrast ${contrastRatio(palette.link, palette.container)}",
                    contrastRatio(palette.link, palette.container) >= 4.5f,
                )
                assertTrue(
                    "$schemeName/$status hero content contrast ${contrastRatio(palette.content, palette.container)}",
                    contrastRatio(palette.content, palette.container) >= 4.5f,
                )
            }
            for (status in neutral) {
                val palette = heroPaletteTarget(status, scheme)
                assertTrue(
                    "$schemeName/$status hero link contrast ${contrastRatio(palette.link, palette.container)}",
                    contrastRatio(palette.link, palette.container) >= 4.5f,
                )
                assertTrue(
                    "$schemeName/$status hero content contrast ${contrastRatio(palette.content, palette.container)}",
                    contrastRatio(palette.content, palette.container) >= 4.5f,
                )
            }
        }
    }

    @Test
    fun calendarHeatLevelsKeepReadableTextIncludingDynamicDark() {
        for ((schemeName, scheme) in schemes) {
            for (level in 1..3) {
                val palette = calendarDayPalette(scheme, selected = false, level = level, isToday = false)
                assertTrue("$schemeName level $level container must be opaque", palette.container.alpha == 1f)
                assertEquals("$schemeName level $level sub uses main content", palette.content, palette.sub)
                assertTrue(
                    "$schemeName level $level number contrast ${contrastRatio(palette.content, palette.container)}",
                    contrastRatio(palette.content, palette.container) >= 4.5f,
                )
                assertTrue(
                    "$schemeName level $level duration contrast ${contrastRatio(palette.sub, palette.container)}",
                    contrastRatio(palette.sub, palette.container) >= 4.5f,
                )
            }
            for (selected in listOf(false, true)) {
                val palette = calendarDayPalette(scheme, selected = selected, level = 0, isToday = true)
                assertTrue(
                    "$schemeName selected=$selected contrast ${contrastRatio(palette.content, palette.container)}",
                    contrastRatio(palette.content, palette.container) >= 4.5f,
                )
            }
            val selectedPalette = calendarDayPalette(scheme, selected = true, level = 3, isToday = true)
            assertEquals(scheme.primary, selectedPalette.container)
            assertEquals(scheme.onPrimary, selectedPalette.content)
            assertTrue(
                "$schemeName selected heat contrast ${contrastRatio(selectedPalette.content, selectedPalette.container)}",
                contrastRatio(selectedPalette.content, selectedPalette.container) >= 4.5f,
            )
        }
    }
}
