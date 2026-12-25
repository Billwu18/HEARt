package com.tingke.listening

import com.tingke.listening.data.BreakRecord
import com.tingke.listening.data.DayRecord
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.Retention
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class RetentionTest {

    private val zone = ZoneOffset.UTC
    private fun ts(y: Int, m: Int, d: Int, h: Int = 12): Long =
        LocalDateTime.of(y, m, d, h, 0).toInstant(zone).toEpochMilli()

    @Test
    fun keepsNinetyDaysOfDetailAndTwelveMonthsOfDays() {
        val now = ts(2026, 12, 18, 15)
        val keepEdge = ts(2026, 9, 20) // today minus 89 days
        val dropEdge = ts(2026, 9, 19) // today minus 90 days
        val keepDay = "2025-12-18"
        val dropDay = "2025-12-17"

        val state = PersistedState(
            sessions = listOf(
                ListeningSession("keep", keepEdge, keepEdge + 60_000L, 60_000L, HeadphoneKind.BLUETOOTH),
                ListeningSession("drop", dropEdge, dropEdge + 60_000L, 60_000L, HeadphoneKind.WIRED),
            ),
            days = mapOf(keepDay to DayRecord(1L, 2L, 3L, 4L), dropDay to DayRecord(1L, 2L, 3L, 4L)),
            breaks = listOf(BreakRecord("keep", keepEdge), BreakRecord("drop", dropEdge)),
        )

        val pruned = Retention.prune(state, now, zone)
        assertEquals(listOf("keep"), pruned.sessions.map { it.id })
        assertEquals(setOf(keepDay), pruned.days.keys)
        assertEquals(listOf("keep"), pruned.breaks.map { it.id })
        assertFalse(pruned.sessions.any { it.id == "drop" })
        assertTrue(pruned.days.containsKey("2025-12-18"))
    }

    @Test
    fun openSessionsAreNeverDeletedByRetention() {
        val now = ts(2026, 12, 18)
        val ancientOpen = ListeningSession("open", ts(2020, 1, 1), null, 60_000L, HeadphoneKind.BLUETOOTH)
        val pruned = Retention.prune(PersistedState(sessions = listOf(ancientOpen)), now, zone)
        assertTrue(pruned.sessions.any { it.id == "open" })
    }

    @Test
    fun pruneIsIdempotent() {
        val now = ts(2026, 12, 18)
        val state = PersistedState(sessions = listOf(ListeningSession("a", ts(2020, 1, 1), ts(2020, 1, 1) + 60_000L, 60_000L, HeadphoneKind.BLUETOOTH)))
        val once = Retention.prune(state, now, zone)
        val twice = Retention.prune(once, now, zone)
        assertEquals(once, twice)
        assertTrue(once.sessions.isEmpty())
    }

    @Test
    fun feelingsAreKeptOnlyForKeptSessionsInsideDetailWindow() {
        val now = ts(2026, 12, 18, 15)
        val keepEdge = ts(2026, 9, 20)
        val dropEdge = ts(2026, 9, 19)
        val state = PersistedState(
            sessions = listOf(
                ListeningSession("keep", keepEdge, keepEdge + 60_000L, 60_000L, HeadphoneKind.BLUETOOTH),
                ListeningSession("drop", dropEdge, dropEdge + 60_000L, 60_000L, HeadphoneKind.WIRED),
            ),
            feelings = listOf(
                HearingFeeling("f1", "keep", keepEdge + 1_000L, 1, 0, 0),
                HearingFeeling("f2", "drop", dropEdge + 1_000L, 1, 0, 0),
                HearingFeeling("f3", "keep", dropEdge, 2, 0, 0),
            ),
        )
        val pruned = Retention.prune(state, now, zone)
        assertEquals(listOf("f1"), pruned.feelings.map { it.id })
        assertEquals(pruned, Retention.prune(pruned, now, zone))
    }
}
