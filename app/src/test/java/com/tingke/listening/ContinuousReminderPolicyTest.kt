package com.tingke.listening

import com.tingke.listening.data.ContinuousReminderPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class ContinuousReminderPolicyTest {

    @Test
    fun showsForTwoMinutesThenRetires() {
        val start = 100_000L
        assertTrue(ContinuousReminderPolicy.shouldShow(true, start, false, start))
        assertTrue(ContinuousReminderPolicy.shouldShow(true, start, false, start + 119_999L))
        assertFalse(ContinuousReminderPolicy.shouldShow(true, start, false, start + 120_000L))
        assertFalse(ContinuousReminderPolicy.shouldShow(true, start, false, start + 600_000L))
    }

    @Test
    fun onlyShowsWhenThresholdReachedAndNotAcknowledged() {
        val start = 1_000L
        assertFalse(ContinuousReminderPolicy.shouldShow(false, start, false, start + 1_000L))
        assertFalse(ContinuousReminderPolicy.shouldShow(true, null, false, start))
        assertFalse(ContinuousReminderPolicy.shouldShow(true, start, true, start + 1_000L))
        assertFalse(ContinuousReminderPolicy.shouldShow(true, start, false, start - 1L))
    }

    @Test
    fun thresholdReminderIsOneShotPerHeldRoundEvenAfterShortPause() {
        val start = 100_000L
        // First tick at/after the threshold starts the one-shot window.
        val opened = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = true,
            thresholdReachedForRound = true,
            countingNow = true,
            startedAtMono = null,
            acknowledged = false,
            nowMono = start,
        )
        assertEquals(start, opened.startedAtMono)
        assertFalse(opened.acknowledged)
        assertTrue(ContinuousReminderPolicy.shouldShow(true, opened.startedAtMono, opened.acknowledged, start + 1_000L))

        // A short pause inside the same grace-held round marks it handled (not a new round).
        val paused = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = true,
            thresholdReachedForRound = true,
            countingNow = false,
            startedAtMono = opened.startedAtMono,
            acknowledged = opened.acknowledged,
            nowMono = start + 5_000L,
        )
        assertEquals(start, paused.startedAtMono)
        assertTrue(paused.acknowledged)

        // Resuming playback before the grace expires must NOT re-promote the same reminder.
        val resumed = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = true,
            thresholdReachedForRound = true,
            countingNow = true,
            startedAtMono = paused.startedAtMono,
            acknowledged = paused.acknowledged,
            nowMono = start + 8_000L,
        )
        assertTrue(resumed.acknowledged)
        assertFalse(ContinuousReminderPolicy.shouldShow(true, resumed.startedAtMono, resumed.acknowledged, start + 8_000L))
    }

    @Test
    fun reminderMemoryResetsOnlyWhenTheRoundCloses() {
        val start = 100_000L
        val acked = ContinuousReminderPolicy.RoundMemory(startedAtMono = start, acknowledged = true)
        // Round closes (pause grace expired): next round starts clean and may remind again.
        val closed = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = false,
            thresholdReachedForRound = true,
            countingNow = false,
            startedAtMono = acked.startedAtMono,
            acknowledged = acked.acknowledged,
            nowMono = start + 600_000L,
        )
        assertEquals(null, closed.startedAtMono)
        assertFalse(closed.acknowledged)
        val next = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = true,
            thresholdReachedForRound = true,
            countingNow = true,
            startedAtMono = closed.startedAtMono,
            acknowledged = closed.acknowledged,
            nowMono = start + 700_000L,
        )
        assertEquals(start + 700_000L, next.startedAtMono)
        assertFalse(next.acknowledged)
        // Below threshold also clears stale acknowledgement/start state.
        val below = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = true,
            thresholdReachedForRound = false,
            countingNow = true,
            startedAtMono = next.startedAtMono,
            acknowledged = true,
            nowMono = start + 800_000L,
        )
        assertEquals(null, below.startedAtMono)
        assertFalse(below.acknowledged)
    }

    @Test
    fun acknowledgedRoundStaysQuietWhenStillAboveThreshold() {
        val start = 100_000L
        val acked = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = true,
            thresholdReachedForRound = true,
            countingNow = true,
            startedAtMono = start,
            acknowledged = true,
            nowMono = start + 10_000L,
        )
        assertEquals(start, acked.startedAtMono)
        assertTrue(acked.acknowledged)
        assertFalse(ContinuousReminderPolicy.shouldShow(true, acked.startedAtMono, acked.acknowledged, start + 10_000L))
    }
}
