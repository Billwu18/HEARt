package com.tingke.listening.ui

import com.tingke.listening.data.I18n
import com.tingke.listening.data.TingkeTime

/**
 * Pure display formatting for Calendar day cells (kept Compose-free so JVM tests can assert it).
 * Duration labels are short enough for a 7-column grid at 320dp and still meet the 12sp floor;
 * the accessibility label spells out empty days instead of showing "0 min".
 */
internal object CalendarDayFormat {

    fun durationLabel(usageMs: Long): String {
        if (usageMs <= 0L) return ""
        val mins = TingkeTime.minutesOf(usageMs)
        return when {
            mins < 1L -> "<1分"
            mins < 60L -> "${mins}分"
            else -> "${mins / 60}时${mins % 60}分"
        }
    }

    fun accessibilityLabel(
        month: Int,
        day: Int,
        usageMs: Long,
        isToday: Boolean,
        selected: Boolean,
    ): String {
        val parts = mutableListOf(I18n.translate("${month}月${day}日"))
        if (isToday) parts += I18n.translate("今天")
        parts += if (usageMs <= 0L) {
            I18n.translate("无记录")
        } else {
            I18n.translate("软件记录") + " " + I18n.translate(durationLabel(usageMs))
        }
        if (selected) parts += I18n.translate("已选中")
        return parts.joinToString(", ")
    }
}
