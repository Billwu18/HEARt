package com.tingke.listening

import com.tingke.listening.data.CalibrationReference
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.StateJson
import com.tingke.listening.data.VolumeCalibrationMath
import com.tingke.listening.data.VolumeCalibrationProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationReferenceTest {

    private val curve = listOf(null, -30.0, -24.0, -18.0, -10.0, 0.0)

    private fun profile(method: String, deviceKey: String = "v1|8|unnamed") = VolumeCalibrationProfile(
        deviceKey = deviceKey,
        label = "Test headphones",
        kind = HeadphoneKind.BLUETOOTH,
        deviceType = 8,
        maxIndex = 5,
        anchorIndex = 3,
        anchorSplDb = 65.0,
        anchorDigitalDbfs = if (method == VolumeCalibrationProfile.METHOD_VOICE_REF) CalibrationReference.RMS_DBFS else -30.0,
        gainDb = curve,
        createdAtMs = 1_790_000_000_000L,
        method = method,
    )

    @Test
    fun voiceAnchorRangeCoversLowToFullAndRejectsInvalidMax() {
        assertEquals(16..160, CalibrationReference.anchorRange(160))
        assertTrue(CalibrationReference.isAnchorAllowed(160, 16))
        assertTrue(CalibrationReference.isAnchorAllowed(160, 160))
        assertFalse(CalibrationReference.isAnchorAllowed(160, 15))
        assertFalse(CalibrationReference.isAnchorAllowed(160, 161))
        assertEquals(10..100, CalibrationReference.anchorRange(100))
        assertNull(CalibrationReference.anchorRange(1))
        assertTrue(CalibrationReference.RMS_DBFS >= VolumeCalibrationMath.MIN_DBFS)
        assertTrue(CalibrationReference.RMS_DBFS <= VolumeCalibrationMath.MAX_DBFS)
    }

    @Test
    fun voiceProfileIsValidAndSupportsSameRelativeGainEstimate() {
        val voice = profile(VolumeCalibrationProfile.METHOD_VOICE_REF, "v1|8|voice")
        val tone = profile(VolumeCalibrationProfile.METHOD_TONE_1K, "v1|8|tone")
        assertTrue(voice.isVoiceReference)
        assertTrue(tone.isVoiceReference.not())
        assertTrue(VolumeCalibrationMath.profileIsValid(voice))
        assertTrue(VolumeCalibrationMath.profileIsValid(tone))
        assertEquals(65.0, VolumeCalibrationMath.estimateSplDb(voice, 3)!!, 1e-9)
        // Relative step gain is still taken from the platform curve: step 5 is +18 dB vs anchor.
        assertEquals(83.0, VolumeCalibrationMath.estimateSplDb(voice, 5)!!, 1e-9)
    }

    @Test
    fun voiceMethodSurvivesStateJsonRoundtripAndOldProfilesStayTone() {
        val voice = profile(VolumeCalibrationProfile.METHOD_VOICE_REF, "v1|8|voice")
        val tone = profile(VolumeCalibrationProfile.METHOD_TONE_1K, "v1|8|tone")
        val decoded = StateJson.decodeVolumeCalibrations(StateJson.encodeVolumeCalibrations(listOf(voice, tone)))
        assertEquals(2, decoded.size)
        assertEquals(VolumeCalibrationProfile.METHOD_VOICE_REF, decoded[0].method)
        assertEquals(CalibrationReference.RMS_DBFS, decoded[0].anchorDigitalDbfs, 0.0)
        assertEquals(VolumeCalibrationProfile.METHOD_TONE_1K, decoded[1].method)
        // An invalid method is rejected by validation, not silently trusted.
        assertFalse(VolumeCalibrationMath.profileIsValid(voice.copy(method = "unknown")))
    }
}
