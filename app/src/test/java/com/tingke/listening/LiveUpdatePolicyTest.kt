package com.tingke.listening

import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.LiveUpdatePolicy
import com.tingke.listening.data.MAX_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.MINUTE_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUpdatePolicyTest {

    @Test
    fun promotionIsRequestedOnlyAfterTheContinuousThresholdIsReached() {
        val threshold = 60
        assertFalse(LiveUpdatePolicy.shouldRequestPromotion(true, EstimateStatus.COUNTING, 0L, threshold))
        assertFalse(LiveUpdatePolicy.shouldRequestPromotion(true, EstimateStatus.COUNTING, 59 * MINUTE_MS + 59_999L, threshold))
        assertTrue(LiveUpdatePolicy.shouldRequestPromotion(true, EstimateStatus.COUNTING, 60 * MINUTE_MS, threshold))
        assertTrue(LiveUpdatePolicy.shouldRequestPromotion(true, EstimateStatus.COUNTING, 75 * MINUTE_MS, threshold))
    }

    @Test
    fun disabledOrNonCountingStatesNeverRequestPromotion() {
        assertFalse(LiveUpdatePolicy.shouldRequestPromotion(false, EstimateStatus.COUNTING, 180 * MINUTE_MS, 60))
        val nonCounting = EstimateStatus.entries.filter { it != EstimateStatus.COUNTING }
        for (status in nonCounting) {
            assertFalse(
                "status $status must not request promotion",
                LiveUpdatePolicy.shouldRequestPromotion(true, status, 180 * MINUTE_MS, 60),
            )
        }
        assertFalse(LiveUpdatePolicy.shouldRequestPromotion(true, null, 180 * MINUTE_MS, 60))
    }

    @Test
    fun thresholdMinutesAreClampedToTheSupportedRange() {
        assertEquals(MINUTE_MS * 5, LiveUpdatePolicy.thresholdMs(0))
        assertEquals(MINUTE_MS * 60, LiveUpdatePolicy.thresholdMs(60))
        assertEquals(MINUTE_MS * MAX_LIVE_UPDATE_THRESHOLD_MINUTES, LiveUpdatePolicy.thresholdMs(10_000))
    }

    @Test
    fun publicLiveUpdateApiStartsAtAndroid16() {
        assertFalse(LiveUpdatePolicy.isSupportedApi(35))
        assertTrue(LiveUpdatePolicy.isSupportedApi(36))
        assertTrue(LiveUpdatePolicy.isSupportedApi(37))
    }

    @Test
    fun breakCountdownRoundsUpAndStopsAtZero() {
        assertEquals(null, LiveUpdatePolicy.breakRemainingSeconds(10_000L, null))
        assertEquals(30, LiveUpdatePolicy.breakRemainingSeconds(10_000L, 10_000L))
        assertEquals(30, LiveUpdatePolicy.breakRemainingSeconds(10_500L, 10_000L))
        assertEquals(29, LiveUpdatePolicy.breakRemainingSeconds(11_000L, 10_000L))
        assertEquals(1, LiveUpdatePolicy.breakRemainingSeconds(39_999L, 10_000L))
        assertEquals(0, LiveUpdatePolicy.breakRemainingSeconds(40_000L, 10_000L))
        assertEquals(0, LiveUpdatePolicy.breakRemainingSeconds(99_000L, 10_000L))
    }

    @Test
    fun prewarningOnlyInsideLastFiveMinutesAndRoundsUp() {
        val threshold = 60
        assertEquals(null, LiveUpdatePolicy.prewarningMinutesRemaining(0L, threshold))
        assertEquals(null, LiveUpdatePolicy.prewarningMinutesRemaining(54 * MINUTE_MS + 59_999L, threshold))
        assertEquals(5, LiveUpdatePolicy.prewarningMinutesRemaining(55 * MINUTE_MS, threshold))
        assertEquals(1, LiveUpdatePolicy.prewarningMinutesRemaining(59 * MINUTE_MS + 1L, threshold))
        assertEquals(null, LiveUpdatePolicy.prewarningMinutesRemaining(60 * MINUTE_MS, threshold))
        assertEquals(null, LiveUpdatePolicy.prewarningMinutesRemaining(75 * MINUTE_MS, threshold))
    }
}
