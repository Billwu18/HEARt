package com.tingke.listening

import com.tingke.listening.audio.CalibrationToneGate
import com.tingke.listening.data.AudioObservation
import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.HeadphoneKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationToneGateTest {

    private fun activePlaybackObservation() = AudioObservation(
        headphoneKinds = listOf(HeadphoneKind.BLUETOOTH),
        hasCompetingExternalOutput = false,
        musicActive = true,
        mediaUsageConfirmed = true,
        anyPlaybackConfig = true,
    )

    @Test
    fun whileToneGateIsActivePlaybackObservationIsSuppressed() {
        CalibrationToneGate.active = true
        try {
            val raw = activePlaybackObservation()
            val effective = CalibrationToneGate.effective(raw)
            assertFalse(effective.musicActive)
            assertEquals(raw.headphoneKinds, effective.headphoneKinds)
            assertTrue(effective.hasUniqueHeadphoneRoute)

            // The tracker sees a pause, so a previously counted session is frozen and a fresh
            // non-counted state cannot open a calibration-tone session.
            assertEquals(EstimateStatus.MEDIA_PAUSED, CalibrationToneGate.effectiveStatus(raw, EstimateStatus.COUNTING))
            assertEquals(EstimateStatus.IDLE_HEADPHONES, CalibrationToneGate.effectiveStatus(raw, EstimateStatus.IDLE_HEADPHONES))
        } finally {
            CalibrationToneGate.active = false
        }
    }

    @Test
    fun afterGateClearsPlaybackObservationIsUnchanged() {
        CalibrationToneGate.active = false
        val raw = activePlaybackObservation()
        val effective = CalibrationToneGate.effective(raw)
        assertTrue(effective.musicActive)
        assertEquals(raw, effective)
        assertEquals(EstimateStatus.COUNTING, CalibrationToneGate.effectiveStatus(raw, EstimateStatus.COUNTING))
    }
}
