package com.tingke.listening

import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeMotion
import com.tingke.listening.ui.theme.TingkeTypography
import com.tingke.listening.ui.theme.TingkeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the v0.16.3 UI tokens against accidental regressions below the documented floors. */
class TokensTest {

    @Test
    fun interactiveTargetsAreAtLeast48Dp() {
        assertTrue(TingkeDimens.TouchTarget.value >= 48f)
        assertTrue(TingkeDimens.TouchTargetLarge.value >= 48f)
        assertTrue(TingkeDimens.HeroActionMinHeight.value >= 48f)
        assertTrue(TingkeDimens.CalendarCellMinHeight.value >= 48f)
        assertEquals(48f, TingkeDimens.TouchTarget.value, 0f)
        assertEquals(32f, TingkeDimens.BrandIconSize.value, 0f)
    }

    @Test
    fun typographyStaysAtOrAboveThe12SpReadableFloor() {
        val sizes = listOf(
            TingkeTypography.labelSmall.fontSize.value,
            TingkeTypography.labelMedium.fontSize.value,
            TingkeTypography.bodySmall.fontSize.value,
            TingkeType.MIN_READABLE_SP,
            TingkeType.CaptionSp.value,
            TingkeType.LabelSp.value,
        )
        assertTrue("min readable size = ${sizes.min()}", sizes.all { it >= 12f })
    }

    @Test
    fun heroScaleStaysWithinTheMaterialThreeRange() {
        val number = TingkeType.HeroNumberSp.value
        assertTrue(number in 46f..60f)
        assertTrue(TingkeType.HeroHourSp.value in 46f..60f)
        assertEquals(16f, TingkeType.HeroUnitSp.value, 0f)
        assertTrue(TingkeType.HeroLineHeightSp.value >= number)
        assertTrue(TingkeType.PageTitleSp.value in 22f..32f)
    }

    @Test
    fun motionTokensAreShortAndNonSpringy() {
        val durations = listOf(
            TingkeMotion.TAB_SLIDE_MS,
            TingkeMotion.TAB_ENTER_FADE_MS,
            TingkeMotion.TAB_EXIT_FADE_MS,
            TingkeMotion.SETTINGS_ENTER_SLIDE_MS,
            TingkeMotion.SETTINGS_ENTER_FADE_MS,
            TingkeMotion.SETTINGS_EXIT_SLIDE_MS,
            TingkeMotion.SETTINGS_EXIT_FADE_MS,
            TingkeMotion.SETTINGS_SIZE_MS,
            TingkeMotion.HERO_CONTAINER_MS,
            TingkeMotion.HERO_CONTENT_MS,
            TingkeMotion.HERO_ACCENT_MS,
            TingkeMotion.EXPAND_MS,
            TingkeMotion.EXPAND_FADE_MS,
            TingkeMotion.COLLAPSE_MS,
            TingkeMotion.COLLAPSE_FADE_MS,
            TingkeMotion.CHEVRON_MS,
        )
        assertTrue(durations.all { it in 100..300 })
        assertTrue(TingkeMotion.EXPAND_FADE_MS <= TingkeMotion.EXPAND_MS)
        assertTrue(TingkeMotion.COLLAPSE_FADE_MS <= TingkeMotion.COLLAPSE_MS)
        assertTrue(TingkeMotion.HERO_CONTAINER_MS in 220..260)
    }
}
