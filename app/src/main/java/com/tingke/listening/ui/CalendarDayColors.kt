package com.tingke.listening.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/** Colours for one Calendar day cell. `container` is always opaque when it carries text. */
internal data class CalendarDayPalette(
    val container: Color,
    val content: Color,
    val sub: Color,
)

/**
 * Material's paired on-container roles are contrast-safe, but Android's dynamic dark scheme on
 * some OEM builds can return a *light* primaryContainer. Using onSurface (also light in dark
 * mode) on that container made recorded-day numbers and durations nearly invisible.
 *
 * Heat tints stay low for levels 1/2 (readable with the page's normal light/dark onSurface),
 * while the full primaryContainer at level 3 uses its paired onPrimaryContainer. We still pick
 * the highest-contrast candidate for the actual composited container so custom seeds and
 * dynamic Monet palettes remain readable, and fall back to the full container if a mid tint
 * cannot reach 4.5:1.
 */
internal fun calendarDayPalette(
    colors: ColorScheme,
    selected: Boolean,
    level: Int,
    isToday: Boolean,
): CalendarDayPalette {
    if (selected) return CalendarDayPalette(colors.primary, colors.onPrimary, colors.onPrimary)
    if (level <= 0) {
        return CalendarDayPalette(
            container = if (isToday) colors.surface else Color.Transparent,
            content = colors.onSurface,
            sub = colors.onSurfaceVariant,
        )
    }

    val fraction = when (level) {
        1 -> 0.22f
        2 -> 0.42f
        else -> 1f
    }
    var container = lerp(colors.surface, colors.primaryContainer, fraction)
    var content = bestCalendarTextColor(colors, container)
    if (contrastRatio(content, container) < 4.5f) {
        container = colors.primaryContainer
        content = bestCalendarTextColor(colors, container)
    }
    return CalendarDayPalette(container, content, content)
}

private fun bestCalendarTextColor(colors: ColorScheme, background: Color): Color {
    val candidates = listOf(colors.onSurface, colors.onPrimaryContainer, colors.onPrimary)
    return candidates.maxByOrNull { contrastRatio(it, background) } ?: colors.onSurface
}

/** WCAG 2.x relative-luminance contrast ratio for two opaque Compose colours. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}
