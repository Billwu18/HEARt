package com.tingke.listening

import com.tingke.listening.data.LiveUpdateArbiter
import com.tingke.listening.data.LiveUpdateKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUpdateArbiterTest {

    @Test
    fun oneKindIsChosenWithFixedPriority() {
        assertEquals(
            LiveUpdateKind.BREAK_ACTIVE,
            LiveUpdateArbiter.resolve(breakActive = true, armedActive = true, continuousActive = true, inviteActive = true),
        )
        assertEquals(
            LiveUpdateKind.BREAK_ARMED,
            LiveUpdateArbiter.resolve(breakActive = false, armedActive = true, continuousActive = true, inviteActive = true),
        )
        assertEquals(
            LiveUpdateKind.CONTINUOUS_THRESHOLD,
            LiveUpdateArbiter.resolve(breakActive = false, armedActive = false, continuousActive = true, inviteActive = true),
        )
        assertEquals(
            LiveUpdateKind.PAUSE_BREAK_INVITE,
            LiveUpdateArbiter.resolve(breakActive = false, armedActive = false, continuousActive = false, inviteActive = true),
        )
        assertEquals(
            LiveUpdateKind.NONE,
            LiveUpdateArbiter.resolve(breakActive = false, armedActive = false, continuousActive = false, inviteActive = false),
        )
    }

    @Test
    fun promotionNeedsApiAndUserAllowanceAndIsSuppressedWhenDismissed() {
        assertTrue(LiveUpdateArbiter.shouldRequestPromotion(LiveUpdateKind.CONTINUOUS_THRESHOLD, true, true))
        assertFalse(LiveUpdateArbiter.shouldRequestPromotion(LiveUpdateKind.CONTINUOUS_THRESHOLD, false, true))
        assertFalse(LiveUpdateArbiter.shouldRequestPromotion(LiveUpdateKind.CONTINUOUS_THRESHOLD, true, false))
        assertFalse(LiveUpdateArbiter.shouldRequestPromotion(LiveUpdateKind.BREAK_ACTIVE, true, true, promotionSuppressed = true))
        assertFalse(LiveUpdateArbiter.shouldRequestPromotion(LiveUpdateKind.NONE, true, true))
        // After dismissal the content is still usable on the ordinary notification; only the
        // promotion request is withheld.
        assertTrue(LiveUpdateArbiter.shouldRequestPromotion(LiveUpdateKind.PAUSE_BREAK_INVITE, true, true))
    }

    @Test
    fun headsetPromptNeverCompetesWithTheTrackingLiveUpdate() {
        assertTrue(LiveUpdateArbiter.shouldPromoteHeadsetPrompt(trackingRunning = false, supportedApi = true, allowedByUser = true))
        assertFalse(LiveUpdateArbiter.shouldPromoteHeadsetPrompt(trackingRunning = true, supportedApi = true, allowedByUser = true))
        assertFalse(LiveUpdateArbiter.shouldPromoteHeadsetPrompt(trackingRunning = false, supportedApi = false, allowedByUser = true))
        assertFalse(LiveUpdateArbiter.shouldPromoteHeadsetPrompt(trackingRunning = false, supportedApi = true, allowedByUser = false))
    }
}
