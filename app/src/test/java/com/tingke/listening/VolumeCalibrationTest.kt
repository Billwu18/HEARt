package com.tingke.listening

import com.tingke.listening.data.CalibrationToneWave
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.VolumeCalibrationMath
import com.tingke.listening.data.VolumeCalibrationProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

class VolumeCalibrationTest {

    private fun validCurve(): List<Double?> =
        List(16) { i -> if (i == 0) null else (-2.0 * (15 - i)) }

    private fun profile(
        curve: List<Double?> = validCurve(),
        anchorIndex: Int = 8,
        anchorDb: Double = -30.0,
    ): VolumeCalibrationProfile = VolumeCalibrationProfile(
        deviceKey = "v1|8|test headphones",
        label = "Test Headphones",
        kind = HeadphoneKind.BLUETOOTH,
        deviceType = 8,
        maxIndex = 15,
        anchorIndex = anchorIndex,
        anchorSplDb = 65.0,
        anchorDigitalDbfs = anchorDb,
        gainDb = curve,
        createdAtMs = 1_700_000_000_000L,
    )

    @Test
    fun acceptsMonotonicCurveAndRejectsBadShapes() {
        val ok = VolumeCalibrationMath.validateGainCurve(validCurve(), 15)
        assertNotNull(ok)
        assertNull(ok!![0])
        assertEquals(0.0, ok[15]!!, 0.0001)

        val allZero = List(16) { i -> if (i == 0) null else 0.0 }
        assertNull(VolumeCalibrationMath.validateGainCurve(allZero, 15))

        val tooFlat = List(16) { i -> if (i == 0) null else -5.0 + i * 0.3 }
        assertNull(VolumeCalibrationMath.validateGainCurve(tooFlat, 15))

        assertNull(VolumeCalibrationMath.validateGainCurve(validCurve().dropLast(1), 15))
        assertNull(VolumeCalibrationMath.validateGainCurve(validCurve(), 1))

        val nonFinite = validCurve().toMutableList().apply { this[7] = Double.NaN }
        assertNull(VolumeCalibrationMath.validateGainCurve(nonFinite, 15))
        val missing = validCurve().toMutableList().apply { this[7] = null }
        assertNull(VolumeCalibrationMath.validateGainCurve(missing, 15))

        val dip = validCurve().toMutableList().apply { this[10] = this[9]!! - 0.2 }
        assertNull(VolumeCalibrationMath.validateGainCurve(dip, 15))
        val roundDownWithinTol = validCurve().toMutableList().apply { this[10] = this[9]!! - 0.05 }
        assertNotNull(VolumeCalibrationMath.validateGainCurve(roundDownWithinTol, 15))
    }

    @Test
    fun anchorWindowIsThirtyToEightyPercentOfSteps() {
        assertEquals(5..12, VolumeCalibrationMath.anchorIndexRange(15))
        assertEquals(1..1, VolumeCalibrationMath.anchorIndexRange(2))
        assertNotNull(VolumeCalibrationMath.anchorIndexRange(30))
        assertNull(VolumeCalibrationMath.anchorIndexRange(1))
        assertNull(VolumeCalibrationMath.anchorIndexRange(0))
    }

    @Test
    fun deviceKeyUsesNameOnlyWhenCaptureIsAllowed() {
        val off = VolumeCalibrationMath.deviceKey(8, "  Test   Headphones ", allowName = false)
        assertEquals("v1|8|unnamed", off)
        assertEquals("v1|8|unnamed", VolumeCalibrationMath.deviceKey(8, "   ", allowName = true))
        val on = VolumeCalibrationMath.deviceKey(8, "  Test   Headphones ", allowName = true)
        assertEquals("v1|8|test headphones", on)
        assertEquals("Test Headphones", VolumeCalibrationMath.labelFor("  Test   Headphones ", true, HeadphoneKind.BLUETOOTH))
        assertEquals("蓝牙耳机", VolumeCalibrationMath.labelFor("Test Headphones", false, HeadphoneKind.BLUETOOTH))
        assertFalse(on.contains(":")) // no MAC / address in key
    }

    @Test
    fun estimatedLevelEqualsAnchorAndFollowsGainAndDigitalTerms() {
        val p = profile()
        assertEquals(65.0, VolumeCalibrationMath.estimateSplDb(p, 8)!!, 0.0001)
        // step 10 is +4 dB relative to step 8
        assertEquals(69.0, VolumeCalibrationMath.estimateSplDb(p, 10)!!, 0.0001)
        // raising the app test tone by 6.02 dB raises the estimate by 6.02 dB
        assertEquals(71.02, VolumeCalibrationMath.estimateSplDb(p, 8, p.anchorDigitalDbfs + 6.02)!!, 0.0001)
        // mute index 0 is never assigned a dB value
        assertNull(VolumeCalibrationMath.estimateSplDb(p, 0))
        assertNull(VolumeCalibrationMath.estimateSplDb(p, 16))
        assertNull(VolumeCalibrationMath.estimateSplDb(p, 8, Double.NaN))
    }

    @Test
    fun relativeWeightIsOneAtAnchorZeroAtMuteAndExponentialInGain() {
        val p = profile()
        assertEquals(1.0, VolumeCalibrationMath.relativeWeight(p, 8)!!, 0.0001)
        assertEquals(0.0, VolumeCalibrationMath.relativeWeight(p, 0)!!, 0.0001)
        assertNull(VolumeCalibrationMath.relativeWeight(p, 16))
        val w10 = VolumeCalibrationMath.relativeWeight(p, 10)!!
        assertEquals(10.0.pow(4.0 / 10.0), w10, 0.0001)
        assertEquals(10.0.pow(4.0 / 10.0), w10 / VolumeCalibrationMath.relativeWeight(p, 8)!!, 0.0001)
    }

    @Test
    fun validationRejectsAnchorOutsideStepsBadCurveOrUncertainty() {
        assertTrue(VolumeCalibrationMath.profileIsValid(profile()))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(anchorIndex = 0)))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(anchorIndex = 16)))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(curve = validCurve().toMutableList().apply { this[0] = 0.0 })))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(curve = validCurve().dropLast(1))))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(anchorDb = 0.0)))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile().copy(anchorSplDb = Double.NaN)))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile().copy(toneHz = 4000)))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile().copy(createdAtMs = 0L)))
    }

    @Test
    fun curveComparisonUsesToleranceAndRejectsSizeOrMuteMismatch() {
        val a = validCurve()
        val b = validCurve().toMutableList().apply { this[5] = this[5]!! + 0.05 }
        assertTrue(VolumeCalibrationMath.curvesMatch(a, b))
        val c = validCurve().toMutableList().apply { this[5] = this[5]!! + 0.2 }
        assertFalse(VolumeCalibrationMath.curvesMatch(a, c))
        assertFalse(VolumeCalibrationMath.curvesMatch(a, a.dropLast(1)))
        assertFalse(VolumeCalibrationMath.curvesMatch(a, a.toMutableList().apply { this[0] = 0.0 }))
    }

    @Test
    fun digitalLevelIsClampedAndToneWaveHasFadeAndBoundedPeak() {
        assertEquals(-60, VolumeCalibrationMath.clampDigitalDbfs(-100))
        assertEquals(-6, VolumeCalibrationMath.clampDigitalDbfs(0))
        assertEquals(-48, VolumeCalibrationMath.clampDigitalDbfs(-48))

        val samples = CalibrationToneWave.samples(-6)
        assertEquals(48000 * 1500 / 1000, samples.size)
        assertEquals(0, samples.first().toInt())
        assertEquals(0, samples.last().toInt())
        val peak = samples.maxOf { abs(it.toInt()) }
        val expected = VolumeCalibrationMath.peakAmplitudeForDbfs(-6) * Short.MAX_VALUE
        assertEquals(expected, peak.toDouble(), 2.0)
        // start/end are quiet due to the 50 ms fade
        val earlyPeak = samples.take(600).maxOf { abs(it.toInt()) }
        assertTrue(earlyPeak < peak / 2)
        val same = CalibrationToneWave.samples(-6)
        assertTrue(samples.contentEquals(same))
    }

    @Test
    fun percentMappingIsRoundedAndClamped() {
        assertEquals(0, VolumeCalibrationMath.percentForIndex(0, 15))
        assertEquals(100, VolumeCalibrationMath.percentForIndex(15, 15))
        assertEquals(47, VolumeCalibrationMath.percentForIndex(7, 15))
        assertEquals(0, VolumeCalibrationMath.percentForIndex(5, 0))
    }
}
