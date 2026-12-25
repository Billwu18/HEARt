package com.tingke.listening

import com.tingke.listening.data.FeelingEstimate
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeelingEstimateTest {

    private fun feeling(id: String = "f1", session: String = "s1", ringing: Int = 0, muffled: Int = 0, fullness: Int = 0) =
        HearingFeeling(id, session, 1000L, ringing, muffled, fullness)

    private fun session(id: String, minutes: Long) = ListeningSession(
        id = id,
        startMs = 1000L,
        endMs = 1000L + minutes * 60_000L,
        countedMs = minutes * 60_000L,
        kind = HeadphoneKind.BLUETOOTH,
    )

    @Test
    fun upperIncreaseIsTenPercentPerPointAndCappedAtFifty() {
        assertEquals(0, FeelingEstimate.upperIncreasePercent(0))
        assertEquals(10, FeelingEstimate.upperIncreasePercent(1))
        assertEquals(20, FeelingEstimate.upperIncreasePercent(2))
        assertEquals(30, FeelingEstimate.upperIncreasePercent(3))
        assertEquals(40, FeelingEstimate.upperIncreasePercent(4))
        assertEquals(50, FeelingEstimate.upperIncreasePercent(5))
        assertEquals(50, FeelingEstimate.upperIncreasePercent(6))
        assertEquals(50, FeelingEstimate.upperIncreasePercent(99))
        assertEquals(0, FeelingEstimate.upperIncreasePercent(-3))
    }

    @Test
    fun highBoundIsRoundedUpAndNeverBelowBaseline() {
        assertEquals(60_000L, FeelingEstimate.highBoundMs(60_000L, 0))
        assertEquals(66_000L, FeelingEstimate.highBoundMs(60_000L, 1))
        assertEquals(90_000L, FeelingEstimate.highBoundMs(60_000L, 5))
        assertEquals(90_000L, FeelingEstimate.highBoundMs(60_000L, 6))
        assertEquals(0L, FeelingEstimate.highBoundMs(0L, 6))
        // 60123 * 1.30 = 78159.9 -> ceil to 78160
        assertEquals(78_160L, FeelingEstimate.highBoundMs(60_123L, 3))
    }

    @Test
    fun missingFeelingLeavesRangeUnchanged() {
        val r = FeelingEstimate.forSession(600_000L, null)
        assertEquals(600_000L, r.lowMs)
        assertEquals(600_000L, r.highMs)
        assertFalse(r.hasFeeling)
        assertFalse(r.widened)
        assertEquals(0, r.maxScore)
    }

    @Test
    fun zeroSymptomsDoNotWidenButAreStillRecorded() {
        val r = FeelingEstimate.forSession(600_000L, feeling())
        assertEquals(600_000L, r.lowMs)
        assertEquals(600_000L, r.highMs)
        assertTrue(r.hasFeeling)
        assertFalse(r.widened)
    }

    @Test
    fun symptomsOnlyRaiseTheUpperBound() {
        val r = FeelingEstimate.forSession(600_000L, feeling(ringing = 1, muffled = 1, fullness = 1))
        assertEquals(600_000L, r.lowMs)
        assertEquals(780_000L, r.highMs) // +30 %
        assertTrue(r.widened)
        assertEquals(3, r.maxScore)
    }

    @Test
    fun aggregateUsesOnlyFeelingsLinkedToThoseSessions() {
        val sessions = listOf(session("a", 1), session("b", 2))
        val feelings = listOf(
            feeling("fa", "a", 1, 1, 1), // score 3 -> +30% of 1 min
            feeling("orphan", "ghost", 2, 2, 2),
        )
        val r = FeelingEstimate.forSessions(sessions, feelings)
        assertEquals(180_000L, r.lowMs)
        assertEquals(198_000L, r.highMs) // 78s + 120s
        assertTrue(r.hasFeeling)
        assertEquals(3, r.maxScore)
    }

    @Test
    fun aggregateWithNoFeelingsIsExactlyRaw() {
        val r = FeelingEstimate.forSessions(listOf(session("a", 1), session("b", 2)), emptyList())
        assertEquals(180_000L, r.lowMs)
        assertEquals(180_000L, r.highMs)
        assertFalse(r.hasFeeling)
        assertFalse(r.widened)
    }

    @Test
    fun displayMinutesRoundLowerDownAndUpperUp() {
        assertEquals(0L, FeelingEstimate.lowerDisplayMinutes(59_999L))
        assertEquals(1L, FeelingEstimate.lowerDisplayMinutes(60_000L))
        assertEquals(1L, FeelingEstimate.upperDisplayMinutesCeil(1L))
        assertEquals(1L, FeelingEstimate.upperDisplayMinutesCeil(60_000L))
        assertEquals(2L, FeelingEstimate.upperDisplayMinutesCeil(60_001L))
        assertEquals(0L, FeelingEstimate.upperDisplayMinutesCeil(0L))
    }
}
