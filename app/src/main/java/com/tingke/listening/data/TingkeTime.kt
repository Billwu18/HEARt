package com.tingke.listening.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max

/** Pure time/format helpers shared by the estimator and the Compose UI. */
object TingkeTime {

    private val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun dayKey(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()

    fun localDate(dayKey: String): LocalDate? = try {
        LocalDate.parse(dayKey)
    } catch (_: Exception) {
        null
    }

    /** Key for the local calendar week (Monday date). */
    fun weekStartKey(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    }

    fun hhmm(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        HHMM.format(Instant.ofEpochMilli(ms).atZone(zone).toLocalTime())

    fun minutesOf(ms: Long): Long = max(0L, ms) / MINUTE_MS

    /** Rounded-down, never overstated; "不足 1 分钟" below a minute. */
    fun fmtShort(ms: Long): String {
        val mins = minutesOf(ms)
        if (mins < 1) return "不足 1 分钟"
        val hours = mins / 60
        val rem = mins % 60
        return if (hours > 0) "$hours 小时 $rem 分" else "$mins 分钟"
    }

    fun fmtApprox(ms: Long): String {
        val mins = minutesOf(ms)
        if (mins < 1) return "不足 1 分钟"
        val hours = mins / 60
        val rem = mins % 60
        return if (hours > 0) "约 $hours 小时 $rem 分" else "约 $mins 分钟"
    }

    /** "1 小时 12 分" for the hero headline; "不足 1 分钟" below a minute. */
    fun fmtHero(ms: Long): String = fmtShort(ms)

    fun weekdayShort(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val dow = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().dayOfWeek
        return when (dow) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }
    }

    /** "12月18日 · 周五" */
    fun dateLine(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return "${date.monthValue}月${date.dayOfMonth}日 · ${weekdayShort(nowMs, zone)}"
    }

    /** Local-day boundaries used by tests and the week window; keeps zone explicit. */
    fun lastNDates(nowMs: Long, n: Int, zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return (n - 1 downTo 0).map { today.minusDays(it.toLong()) }
    }

    fun localeWeekday(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.SIMPLIFIED_CHINESE)
}
