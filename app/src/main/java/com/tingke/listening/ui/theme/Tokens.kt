package com.tingke.listening.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 听刻 Design Tokens (v0.16.3 UI/UX pass).
 *
 * Centralises the product-semantic dimensions, type scale and motion durations that used to be
 * repeated as inline `dp` / `sp` / `tween(…)` numbers across the UI files. Only values with a
 * real hierarchy or accessibility meaning live here; purely local micro-spacing stays inline.
 *
 * Rules these tokens encode (see docs/HANDOFF_UI_UX.md §4–5):
 *  - every interactive target is at least 48dp × 48dp; icon artwork may stay smaller;
 *  - readable auxiliary/status text never drops below 12sp; the Hero number stays 46–52sp;
 *  - page/card radii and paddings form a small, predictable scale;
 *  - motion is short and light (170–260ms), never springy or decorative.
 *
 * Colours intentionally stay in [TingkeColors] / [TingkeDarkColors] / Material 3 schemes so
 * FIXED, MONET and CUSTOM themes keep generating complete light and dark palettes.
 */
object TingkeDimens {
    // Page & top bar
    val PageHorizontal = 16.dp
    val TitleInset = 4.dp
    val TopBarHeight = 56.dp
    val BrandIconSize = 32.dp
    val PageBottomGap = 20.dp
    val SectionGap = 12.dp
    val SectionGapLarge = 16.dp

    // Cards
    val HeroCorner = 24.dp
    val HeroPadding = 20.dp
    val HeroActionCorner = 22.dp
    val HeroActionMinHeight = 48.dp
    val CardCorner = 16.dp
    val CardPadding = 16.dp
    val InviteCorner = 20.dp
    val InvitePadding = 14.dp
    val SheetCorner = 28.dp
    val SheetHorizontal = 24.dp

    // Touch, icons & chips
    val TouchTarget = 48.dp
    val TouchTargetLarge = 52.dp
    val IconBadge = 40.dp
    val IconBadgeGlyph = 22.dp
    val IconInline = 20.dp
    val IconChevron = 18.dp
    val ChipCorner = 8.dp
    val ChipMinHeight = 28.dp

    // Calendar day grid
    val CalendarCellMinHeight = 58.dp
    val CalendarCellCorner = 14.dp
    val CalendarCellInset = 2.dp
}

/** Type scale for the visible hierarchy. Global Material roles stay in [TingkeTypography]. */
object TingkeType {
    const val MIN_READABLE_SP = 12f

    val HeroNumberSp = 52.sp
    val HeroHourSp = 46.sp
    val HeroRangeSp = 42.sp
    val HeroUnitSp = 16.sp
    val HeroLineHeightSp = 58.sp

    val PageTitleSp = 28.sp
    val PageTitleLineSp = 36.sp
    val SubPageTitleSp = 26.sp
    val SubPageTitleLineSp = 34.sp
    val OnboardingTitleSp = 32.sp
    val OnboardingTitleLineSp = 40.sp

    val CardTitleSp = 15.sp
    val CardTitleLineSp = 22.sp
    val BodySp = 14.sp
    val BodyLineSp = 20.sp
    val LabelSp = 13.sp
    val LabelLineSp = 18.sp
    val LabelLineRelaxedSp = 19.sp
    val CaptionSp = 12.sp
    val CaptionLineSp = 16.sp
    val CaptionLineRelaxedSp = 18.sp
}

/**
 * Motion tokens. All transitions are deliberately short, linear easing-free tweens; Compose
 * already scales/skips them when the system reduces motion, so there is no in-app switch.
 */
object TingkeMotion {
    const val TAB_SLIDE_MS = 250
    const val TAB_ENTER_FADE_MS = 190
    const val TAB_EXIT_FADE_MS = 170

    const val SETTINGS_ENTER_SLIDE_MS = 260
    const val SETTINGS_ENTER_FADE_MS = 180
    const val SETTINGS_EXIT_SLIDE_MS = 200
    const val SETTINGS_EXIT_FADE_MS = 120
    const val SETTINGS_SIZE_MS = 200

    const val HERO_CONTAINER_MS = 260
    const val HERO_CONTENT_MS = 240
    const val HERO_ACCENT_MS = 220

    const val EXPAND_MS = 220
    const val EXPAND_FADE_MS = 160
    const val COLLAPSE_MS = 180
    const val COLLAPSE_FADE_MS = 120
    const val CHEVRON_MS = 220
}
