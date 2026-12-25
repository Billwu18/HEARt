package com.tingke.listening

import com.tingke.listening.data.DayRecord
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.MINUTE_MS
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.Statistics
import com.tingke.listening.data.TingkeTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class StatisticsTest {

    private val zone = ZoneOffset.UTC

    private fun ts(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).toInstant(zone).toEpochMilli()

    private val now = ts(2026, 12, 18, 15, 0) // Friday

    private fun session(
        start: Long,
        minutes: Long,
        correctedMinutes: Long = 0,
        id: String = "s-${start}",
        open: Boolean = false,
    ) = ListeningSession(
        id = id,
        startMs = start,
        endMs = if (open) null else start + minutes * MINUTE_MS,
        countedMs = minutes * MINUTE_MS,
        kind = HeadphoneKind.BLUETOOTH,
        correctedMs = correctedMinutes * MINUTE_MS,
    )

    @Test
    fun todayOnlyCountsTodaysEffectiveSessions() {
        val state = PersistedState(
            sessions = listOf(
                session(ts(2026, 12, 18, 10), 30, correctedMinutes = 10, id = "a"),
                session(ts(2026, 12, 18, 12), 5, id = "b"),
                session(ts(2026, 12, 17, 22), 40, id = "yesterday"),
            ),
            days = mapOf(
                "2026-12-18" to DayRecord(
                    coverageStartMs = ts(2026, 12, 18, 9, 10),
                    coverageLastMs = ts(2026, 12, 18, 14, 50),
                    coveredMs = 20 * MINUTE_MS,
                    unconfirmedMs = 8 * MINUTE_MS,
                ),
                "2026-12-17" to DayRecord(coverageStartMs = ts(2026, 12, 17, 9), coveredMs = 10 * MINUTE_MS, unconfirmedMs = 99 * MINUTE_MS),
            ),
        )

        val today = Statistics.todayStats(state, now, zone)
        assertEquals(25 * MINUTE_MS, today.effectiveMs) // 30-10 + 5
        assertEquals(8 * MINUTE_MS, today.unconfirmedMs)
        assertEquals(ts(2026, 12, 18, 9, 10), today.coverageStartMs)
        assertEquals(ts(2026, 12, 18, 14, 50), today.coverageLastMs)
        assertTrue(today.hasCoverage)
    }

    @Test
    fun weekWindowIsSevenLocalDaysIncludingToday() {
        val state = PersistedState(
            sessions = listOf(
                session(ts(2026, 12, 18, 10), 30, correctedMinutes = 5, id = "today1"),
                session(ts(2026, 12, 18, 12), 25, id = "today2"),
                session(ts(2026, 12, 17, 20), 20, id = "yesterday"),
                session(ts(2026, 12, 12, 8), 15, id = "oldestInWindow"), // 6 days ago
                session(ts(2026, 12, 11, 8), 99, id = "outsideWindow"),  // 7 days ago
            ),
            days = mapOf(
                "2026-12-18" to DayRecord(coverageStartMs = ts(2026, 12, 18, 9), unconfirmedMs = 8 * MINUTE_MS),
                "2026-12-17" to DayRecord(coverageStartMs = ts(2026, 12, 17, 9), unconfirmedMs = 2 * MINUTE_MS),
                "2026-12-11" to DayRecord(coverageStartMs = ts(2026, 12, 11, 9), unconfirmedMs = 99 * MINUTE_MS),
            ),
        )

        val week = Statistics.weekStats(state, now, zone)
        assertEquals((25 + 25 + 20 + 15) * MINUTE_MS, week.totalMs)
        assertEquals(2, week.coveredDays)
        assertEquals(5, week.missingDays)
        assertEquals(10 * MINUTE_MS, week.unconfirmedMs)
        assertNotNull(week.longest)
        assertEquals(25 * MINUTE_MS, week.longest!!.effectiveMs)
        assertEquals(ts(2026, 12, 18, 9), week.todayCoverageStartMs)
    }

    @Test
    fun correctionsReduceEffectiveTotalAndLongest() {
        val state = PersistedState(
            sessions = listOf(
                session(ts(2026, 12, 18, 10), 30, correctedMinutes = 30, id = "fullyCorrected"),
                session(ts(2026, 12, 18, 12), 20, id = "normal"),
            ),
            days = mapOf("2026-12-18" to DayRecord(coverageStartMs = ts(2026, 12, 18, 9))),
        )
        val week = Statistics.weekStats(state, now, zone)
        assertEquals(20 * MINUTE_MS, week.totalMs)
        assertEquals(20 * MINUTE_MS, week.longest!!.effectiveMs)
    }

    @Test
    fun noCoverageIsRememberedSeparatelyFromZeroMinutes() {
        val empty = Statistics.weekStats(PersistedState(), now, zone)
        assertEquals(0L, empty.totalMs)
        assertEquals(0, empty.coveredDays)
        assertEquals(7, empty.missingDays)
        assertFalse(empty.hasCoverage)
        assertTrue(empty.longest == null)

        val coveredButSilent = Statistics.weekStats(
            PersistedState(days = mapOf("2026-12-18" to DayRecord(coverageStartMs = ts(2026, 12, 18, 9), coveredMs = 5 * MINUTE_MS))),
            now, zone,
        )
        assertEquals(1, coveredButSilent.coveredDays)
        assertEquals(0L, coveredButSilent.totalMs)
        assertTrue(coveredButSilent.hasCoverage)
    }

    @Test
    fun anchorAndOptOutAreScopedToTheCurrentWeek() {
        val thisWeek = TingkeTime.weekStartKey(now, zone)
        val lastWeek = TingkeTime.weekStartKey(now - 7L * 24 * 60 * MINUTE_MS, zone)
        val state = PersistedState(weeklyAnchor = "午休前", weeklyAnchorWeek = thisWeek, weeklyOptOutWeek = lastWeek)
        assertTrue(Statistics.anchorAppliesToThisWeek(state, now, zone))
        assertFalse(Statistics.optOutAppliesToThisWeek(state, now, zone))

        val old = state.copy(weeklyAnchorWeek = lastWeek)
        assertFalse(Statistics.anchorAppliesToThisWeek(old, now, zone))
    }

    @Test
    fun openSessionIsStillIncludedInTodayAndWeek() {
        val state = PersistedState(
            sessions = listOf(session(ts(2026, 12, 18, 14), 37, id = "open", open = true)),
            days = mapOf("2026-12-18" to DayRecord(coverageStartMs = ts(2026, 12, 18, 14))),
        )
        assertEquals(37 * MINUTE_MS, Statistics.todayStats(state, now, zone).effectiveMs)
        assertEquals(37 * MINUTE_MS, Statistics.weekStats(state, now, zone).totalMs)
        assertTrue(Statistics.weekStats(state, now, zone).longest!!.label.contains("现在"))
    }

    @Test
    fun daySummaryIsTheCalendarProjectionForOneDay() {
        val state = PersistedState(
            sessions = listOf(
                session(ts(2026, 12, 18, 10), 30, id = "a"),
                session(ts(2026, 12, 18, 12), 5, correctedMinutes = 2, id = "b"),
                session(ts(2026, 12, 17, 22), 40, id = "yesterday"),
            ),
            days = mapOf(
                "2026-12-18" to DayRecord(
                    coverageStartMs = ts(2026, 12, 18, 9, 10),
                    coverageLastMs = ts(2026, 12, 18, 14, 50),
                    coveredMs = 20 * MINUTE_MS,
                    unconfirmedMs = 8 * MINUTE_MS,
                ),
            ),
        )
        val day = Statistics.daySummary(state, "2026-12-18", zone)
        assertEquals(33 * MINUTE_MS, day.effectiveMs)
        assertEquals(2, day.sessions.size)
        assertEquals("a", day.sessions[0].id)
        assertEquals(8 * MINUTE_MS, day.unconfirmedMs)
        assertEquals(ts(2026, 12, 18, 9, 10), day.coverageStartMs)
        assertEquals(ts(2026, 12, 18, 14, 50), day.coverageLastMs)
        assertTrue(day.hasCoverage)

        val empty = Statistics.daySummary(state, "2026-12-16", zone)
        assertEquals(0L, empty.effectiveMs)
        assertTrue(empty.sessions.isEmpty())
        assertFalse(empty.hasCoverage)
    }
}
