package com.tingke.listening

import com.tingke.listening.data.ArmedBreakPolicy
import com.tingke.listening.data.ArmedBreakPolicy.TickAction
import com.tingke.listening.data.EstimateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmedBreakPolicyTest {

    @Test
    fun armedBreakWaitsForRealPauseInsteadOfStartingWhileCounting() {
        val since = 10_000L
        assertEquals(TickAction.KEEP, ArmedBreakPolicy.onTick(since, 10_000L, EstimateStatus.COUNTING, false))
        assertEquals(TickAction.KEEP, ArmedBreakPolicy.onTick(since, 129_999L, EstimateStatus.COUNTING, false))
        // A real media pause starts the 30-second break immediately, without waiting for the invite.
        assertEquals(TickAction.START_BREAK, ArmedBreakPolicy.onTick(since, 45_000L, EstimateStatus.MEDIA_PAUSED, false))
        // Already in a break: don't start a second one.
        assertEquals(TickAction.KEEP, ArmedBreakPolicy.onTick(since, 46_000L, EstimateStatus.MEDIA_PAUSED, true))
    }

    @Test
    fun neverPausedWithinTwoMinutesDisarmsAndAcknowledgesSilently() {
        assertEquals(TickAction.DISARM_ACK, ArmedBreakPolicy.onTick(10_000L, 130_000L, EstimateStatus.COUNTING, false))
        // Headphones lost / waiting / ambiguous: disarm without consuming the reminder.
        assertEquals(TickAction.DISARM, ArmedBreakPolicy.onTick(10_000L, 20_000L, EstimateStatus.WAITING_FOR_HEADPHONES, false))
        assertEquals(TickAction.DISARM, ArmedBreakPolicy.onTick(10_000L, 20_000L, EstimateStatus.AMBIGUOUS, false))
        assertEquals(TickAction.KEEP, ArmedBreakPolicy.onTick(null, 20_000L, EstimateStatus.COUNTING, false))
    }

    @Test
    fun canArmOnlyAtTheActiveThresholdWithoutDuplicatingOrOverridingDismissal() {
        assertTrue(ArmedBreakPolicy.canArm(EstimateStatus.COUNTING, true, 60 * 60_000L, 60, false, false, false))
        assertFalse(ArmedBreakPolicy.canArm(EstimateStatus.COUNTING, false, 60 * 60_000L, 60, false, false, false))
        assertFalse(ArmedBreakPolicy.canArm(EstimateStatus.COUNTING, true, 59 * 60_000L + 59_999L, 60, false, false, false))
        assertFalse(ArmedBreakPolicy.canArm(EstimateStatus.COUNTING, true, 70 * 60_000L, 60, true, false, false))
        assertFalse(ArmedBreakPolicy.canArm(EstimateStatus.COUNTING, true, 70 * 60_000L, 60, false, true, false))
        assertFalse(ArmedBreakPolicy.canArm(EstimateStatus.COUNTING, true, 70 * 60_000L, 60, false, false, true))
        assertFalse(ArmedBreakPolicy.canArm(EstimateStatus.MEDIA_PAUSED, true, 70 * 60_000L, 60, false, false, false))
    }
}
