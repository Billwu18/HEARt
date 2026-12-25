package com.tingke.listening

import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.WeekStats
import com.tingke.listening.data.WeeklyExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class WeeklyExtrasTest {

    private val zone = ZoneOffset.UTC

    private fun ts(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).toInstant(zone).toEpochMilli()

    private val now = ts(2026, 12, 18, 15, 0) // Friday

    private fun session(id: String, start: Long, minutes: Long, name: String? = null, correctedMinutes: Long = 0) =
        ListeningSession(
            id = id,
            startMs = start,
            endMs = start + minutes * 60_000L,
            countedMs = minutes * 60_000L,
            kind = HeadphoneKind.BLUETOOTH,
            correctedMs = correctedMinutes * 60_000L,
            deviceName = name,
        )

    private fun week(totalMinutes: Long = 0L) = WeekStats(
        totalMs = totalMinutes * 60_000L,
        coveredDays = 1,
        missingDays = 6,
        longest = null,
        unconfirmedMs = 0L,
        todayCoverageStartMs = null,
        todayCoverageLastMs = null,
        hasCoverage = totalMinutes > 0,
    )

    @Test
    fun insightNamesTheLongestEffectiveDayOnlyWhenTwoDaysExist() {
        val state = PersistedState(
            sessions = listOf(
                session("a", ts(2026, 12, 18, 10), 2),
                session("b", ts(2026, 12, 17, 20), 5),
            ),
        )
        assertEquals(
            "最近 7 天中，软件记录时长最长的一天是周四（5 分钟）。",
            WeeklyExtras.insightFor(state, now, zone),
        )
    }

    @Test
    fun insightAbstainsWithLessThanTwoEffectiveDaysOrNoData() {
        assertEquals("最近 7 天暂无记录，暂不作结论。", WeeklyExtras.insightFor(PersistedState(), now, zone))
        val oneDay = PersistedState(sessions = listOf(session("a", ts(2026, 12, 18, 10), 2)))
        assertEquals("最近 7 天仅 1 天有有效记录，建议积累数日后再回看。", WeeklyExtras.insightFor(oneDay, now, zone))
        val fullyCorrected = PersistedState(
            sessions = listOf(session("a", ts(2026, 12, 18, 10), 2, correctedMinutes = 2)),
        )
        assertEquals("最近 7 天有记录，但无可计入的估算时长，暂不作结论。", WeeklyExtras.insightFor(fullyCorrected, now, zone))
    }

    @Test
    fun insightIgnoresSessionsOutsideTheSevenDayWindow() {
        val state = PersistedState(
            sessions = listOf(
                session("a", ts(2026, 12, 18, 10), 2),
                session("b", ts(2026, 12, 17, 10), 5),
                session("old", ts(2026, 12, 10, 10), 99),
            ),
        )
        assertTrue(WeeklyExtras.insightFor(state, now, zone).contains("5 分钟"))
    }

    @Test
    fun deviceLineUsesTheMostUsedNamedHeadsetAndIgnoresUnnamedSessions() {
        val state = PersistedState(
            sessions = listOf(
                session("a1", ts(2026, 12, 18, 10), 2, "Moondrop Golden Ages 2"),
                session("a2", ts(2026, 12, 17, 10), 2, "Moondrop Golden Ages 2"),
                session("b", ts(2026, 12, 16, 10), 3, "LinkBuds Open"),
                session("unnamed", ts(2026, 12, 15, 10), 99, null),
                session("old", ts(2026, 12, 10, 10), 99, "Old Headset"),
            ),
        )
        assertEquals(
            "最近 7 天累计记录时长最长的耳机：Moondrop Golden Ages 2（2 段 · 4 分钟）。",
            WeeklyExtras.deviceLineFor(state, now, zone),
        )
        assertNull(WeeklyExtras.deviceLineFor(PersistedState(), now, zone))
        assertNull(WeeklyExtras.deviceLineFor(PersistedState(sessions = listOf(session("x", now, 2))), now, zone))
    }

    @Test
    fun budgetIsOptionalAndProgressIsRelativeTimeOnly() {
        assertNull(WeeklyExtras.budgetPercentFor(PersistedState(weeklyBudgetMinutes = 0), week(60)))
        assertNull(WeeklyExtras.budgetLineFor(PersistedState(weeklyBudgetMinutes = 0), week(60)))

        val state = PersistedState(weeklyBudgetMinutes = 420)
        assertEquals(2, WeeklyExtras.budgetPercentFor(state, week(7)))
        val line = WeeklyExtras.budgetLineFor(state, week(7))!!
        assertTrue(line.contains("7 小时"))
        assertTrue(line.contains("2%"))
        assertTrue(!line.contains("超过"))

        val over = WeeklyExtras.budgetLineFor(state, week(480))!!
        assertEquals(114, WeeklyExtras.budgetPercentFor(state, week(480)))
        assertTrue(over.contains("超过自设预算"))
    }
}
