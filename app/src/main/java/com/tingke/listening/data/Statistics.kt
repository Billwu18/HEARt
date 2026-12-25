package com.tingke.listening.data

import java.time.LocalDate
import java.time.ZoneId

data class TodayStats(
    val effectiveMs: Long,
    val unconfirmedMs: Long,
    val coverageStartMs: Long?,
    val coverageLastMs: Long?,
    val hasCoverage: Boolean,
)

data class LongestSession(val effectiveMs: Long, val label: String)

data class WeekStats(
    val totalMs: Long,
    val coveredDays: Int,
    val missingDays: Int,
    val longest: LongestSession?,
    val unconfirmedMs: Long,
    val todayCoverageStartMs: Long?,
    val todayCoverageLastMs: Long?,
    val hasCoverage: Boolean,
)

/** Everything the Calendar needs for one local day (sessions are the non-empty, visible ones). */
data class DaySummary(
    val dayKey: String,
    val effectiveMs: Long,
    val unconfirmedMs: Long,
    val coverageStartMs: Long?,
    val coverageLastMs: Long?,
    val sessions: List<ListeningSession>,
) {
    val hasCoverage: Boolean get() = coverageStartMs != null
}

/** All values are derived from the session ledger; there is no second source of truth. */
object Statistics {

    fun todayStats(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): TodayStats {
        val todayKey = TingkeTime.dayKey(nowMs, zone)
        val todaySessions = state.sessions.filter { TingkeTime.dayKey(it.startMs, zone) == todayKey }
        val day = state.days[todayKey]
        return TodayStats(
            effectiveMs = todaySessions.sumOf { it.effectiveMs },
            unconfirmedMs = day?.unconfirmedMs ?: 0L,
            coverageStartMs = day?.coverageStartMs,
            coverageLastMs = day?.coverageLastMs,
            hasCoverage = day?.coverageStartMs != null,
        )
    }

    fun weekStats(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): WeekStats {
        val dates = TingkeTime.lastNDates(nowMs, 7, zone)
        val keys = dates.map { it.toString() }.toSet()
        val sessions = state.sessions.filter { TingkeTime.dayKey(it.startMs, zone) in keys }
        val coveredDays = keys.count { state.days[it]?.coverageStartMs != null }
        val unconfirmed = keys.sumOf { state.days[it]?.unconfirmedMs ?: 0L }

        var longest: LongestSession? = null
        for (session in sessions) {
            if (session.effectiveMs <= 0) continue
            if (longest == null || session.effectiveMs > longest.effectiveMs) {
                val start = I18n.translate(TingkeTime.weekdayShort(session.startMs, zone)) + " " + TingkeTime.hhmm(session.startMs, zone)
                val end = session.endMs?.let { TingkeTime.hhmm(it, zone) } ?: I18n.translate("现在")
                longest = LongestSession(session.effectiveMs, "$start–$end")
            }
        }

        val todayKey = TingkeTime.dayKey(nowMs, zone)
        val todayDay = state.days[todayKey]
        return WeekStats(
            totalMs = sessions.sumOf { it.effectiveMs },
            coveredDays = coveredDays,
            missingDays = (7 - coveredDays).coerceAtLeast(0),
            longest = longest,
            unconfirmedMs = unconfirmed,
            todayCoverageStartMs = todayDay?.coverageStartMs,
            todayCoverageLastMs = todayDay?.coverageLastMs,
            hasCoverage = coveredDays > 0,
        )
    }

    /**
     * Calendar/day-detail projection. Calendar always shows the software-recorded estimate
     * (not the experimental feeling-assisted range).
     */
    fun daySummary(state: PersistedState, dayKey: String, zone: ZoneId = ZoneId.systemDefault()): DaySummary {
        val day = state.days[dayKey]
        val sessions = state.sessions
            .filter { TingkeTime.dayKey(it.startMs, zone) == dayKey && (it.endMs == null || it.countedMs > 0L) }
            .sortedBy { it.startMs }
        return DaySummary(
            dayKey = dayKey,
            effectiveMs = sessions.sumOf { it.effectiveMs },
            unconfirmedMs = day?.unconfirmedMs ?: 0L,
            coverageStartMs = day?.coverageStartMs,
            coverageLastMs = day?.coverageLastMs,
            sessions = sessions,
        )
    }

    /** Week anchor storage is keyed by the Monday date so the letter can ask again next week. */
    fun anchorAppliesToThisWeek(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        state.weeklyAnchorWeek == TingkeTime.weekStartKey(nowMs, zone)

    fun optOutAppliesToThisWeek(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        state.weeklyOptOutWeek == TingkeTime.weekStartKey(nowMs, zone)

    /** Days kept in the 12-month summary window (including today). */
    fun summaryCutoffDate(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().minusMonths(12)

    /** Days kept in the 90-day detail window (today + previous 89). */
    fun detailCutoffDate(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().minusDays(89)
}
