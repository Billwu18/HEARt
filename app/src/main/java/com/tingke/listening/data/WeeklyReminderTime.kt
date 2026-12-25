package com.tingke.listening.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Pure scheduling arithmetic for the optional local weekly-letter reminder. */
object WeeklyReminderTime {

    /**
     * Next local occurrence of [dayOfWeek] (1 = Monday … 7 = Sunday) at [hour]:00 strictly after
     * [nowMs]. If today is that weekday and the time is still ahead, today is chosen.
     */
    fun nextTriggerMs(
        nowMs: Long,
        dayOfWeek: Int,
        hour: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        val targetDow = DayOfWeek.of(dayOfWeek.coerceIn(1, 7))
        val h = hour.coerceIn(0, 23)
        val date = now.toLocalDate().with(TemporalAdjusters.nextOrSame(targetDow))
        var candidate = date.atTime(h, 0)
        if (!candidate.isAfter(now.toLocalDateTime())) {
            candidate = date.plusDays(7).atTime(h, 0)
        }
        return candidate.atZone(zone).toInstant().toEpochMilli()
    }

    fun dayLabel(dayOfWeek: Int): String = when (dayOfWeek.coerceIn(1, 7)) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }

    fun hourLabel(hour: Int): String {
        val h = hour.coerceIn(0, 23)
        return if (h < 10) "0$h:00" else "$h:00"
    }

    fun describe(dayOfWeek: Int, hour: Int): String = "${I18n.translate(dayLabel(dayOfWeek))} ${hourLabel(hour)}"
}
