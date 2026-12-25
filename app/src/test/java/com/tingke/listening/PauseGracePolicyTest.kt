package com.tingke.listening

import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.PauseGracePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseGracePolicyTest {

    @Test
    fun holdStartsOnlyOnCountedToMediaPausedBoundary() {
        assertEquals(10_000L, PauseGracePolicy.GRACE_MS)
        assertTrue(PauseGracePolicy.startsHold(EstimateStatus.COUNTING, EstimateStatus.MEDIA_PAUSED))
        assertFalse(PauseGracePolicy.startsHold(EstimateStatus.IDLE_HEADPHONES, EstimateStatus.MEDIA_PAUSED))
        assertFalse(PauseGracePolicy.startsHold(EstimateStatus.MEDIA_PAUSED, EstimateStatus.MEDIA_PAUSED))
        assertFalse(PauseGracePolicy.startsHold(EstimateStatus.COUNTING, EstimateStatus.WAITING_FOR_HEADPHONES))
        assertFalse(PauseGracePolicy.startsHold(EstimateStatus.COUNTING, EstimateStatus.AMBIGUOUS))
        assertFalse(PauseGracePolicy.startsHold(null, EstimateStatus.MEDIA_PAUSED))
    }

    @Test
    fun heldSessionStaysOpenForPausedAndResumeConfirmationWithinTenSeconds() {
        val start = 1_000L
        for (elapsed in listOf(0L, 1_000L, 5_000L, 9_999L)) {
            assertTrue(
                "MEDIA_PAUSED at ${elapsed}ms should stay in the same round",
                PauseGracePolicy.shouldHoldSession(
                    holdActive = true,
                    startedMono = start,
                    nowMono = start + elapsed,
                    previous = EstimateStatus.MEDIA_PAUSED,
                    newStatus = EstimateStatus.MEDIA_PAUSED,
                ),
            )
            assertTrue(
                "one-sample IDLE resume confirmation at ${elapsed}ms should stay in the same round",
                PauseGracePolicy.shouldHoldSession(
                    holdActive = true,
                    startedMono = start,
                    nowMono = start + elapsed,
                    previous = EstimateStatus.MEDIA_PAUSED,
                    newStatus = EstimateStatus.IDLE_HEADPHONES,
                ),
            )
        }
    }

    @Test
    fun heldSessionClosesAtTenSecondsAndOnNonPauseStatusChanges() {
        val start = 1_000L
        for (elapsed in listOf(10_000L, 10_001L, 12_000L)) {
            assertFalse(
                PauseGracePolicy.shouldHoldSession(
                    holdActive = true,
                    startedMono = start,
                    nowMono = start + elapsed,
                    previous = EstimateStatus.MEDIA_PAUSED,
                    newStatus = EstimateStatus.MEDIA_PAUSED,
                ),
            )
            assertFalse(
                PauseGracePolicy.shouldHoldSession(
                    holdActive = true,
                    startedMono = start,
                    nowMono = start + elapsed,
                    previous = EstimateStatus.IDLE_HEADPHONES,
                    newStatus = EstimateStatus.IDLE_HEADPHONES,
                ),
            )
        }
        for (status in listOf(EstimateStatus.WAITING_FOR_HEADPHONES, EstimateStatus.AMBIGUOUS)) {
            assertFalse(
                "$status should close the held round immediately",
                PauseGracePolicy.shouldHoldSession(
                    holdActive = true,
                    startedMono = start,
                    nowMono = start + 1_000L,
                    previous = EstimateStatus.MEDIA_PAUSED,
                    newStatus = status,
                ),
            )
        }
    }

    @Test
    fun countedResumeKeepsTheSameRoundEvenAfterConfirmationTakesAnExtraTick() {
        val start = 1_000L
        assertTrue(
            PauseGracePolicy.shouldHoldSession(
                holdActive = true,
                startedMono = start,
                nowMono = start + 10_900L,
                previous = EstimateStatus.IDLE_HEADPHONES,
                newStatus = EstimateStatus.COUNTING,
            ),
        )
        assertFalse(
            PauseGracePolicy.shouldHoldSession(
                holdActive = false,
                startedMono = 0L,
                nowMono = start + 1_000L,
                previous = EstimateStatus.MEDIA_PAUSED,
                newStatus = EstimateStatus.MEDIA_PAUSED,
            ),
        )
    }
}
