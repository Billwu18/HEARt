package com.tingke.listening

import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.VolumeCalibrationMath
import com.tingke.listening.data.VolumeCalibrationProfile
import com.tingke.listening.data.VolumeEstimate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

class VolumeEstimateTest {

    /** Valid 6-step curve: gains -30 / -24 / -18 / -10 / 0 dB at steps 1..5. */
    private val curve5: List<Double?> = listOf(null, -30.0, -24.0, -18.0, -10.0, 0.0)
    private val key5 = VolumeEstimate.GainCurveKey(deviceType = 8, maxIndex = 5)
    private val curves: Map<VolumeEstimate.GainCurveKey, List<Double?>> = mapOf(key5 to curve5)

    private fun session(
        id: String,
        countedMs: Long,
        volumePctMs: Long = 0L,
        volumeMs: Long = 0L,
        correctedMs: Long = 0L,
    ) = ListeningSession(
        id = id,
        startMs = 1000L,
        endMs = 1000L + countedMs,
        countedMs = countedMs,
        kind = HeadphoneKind.BLUETOOTH,
        correctedMs = correctedMs,
        volumePctMs = volumePctMs,
        volumeMs = volumeMs,
    )

    private fun histogramSession(
        id: String,
        steps: List<Long>,
        countedMs: Long = steps.sum(),
        correctedMs: Long = 0L,
        maxIndex: Int = 5,
        deviceType: Int = 8,
        deviceName: String? = null,
        volumePctMs: Long = 0L,
        volumeMs: Long = 0L,
    ) = ListeningSession(
        id = id,
        startMs = 1000L,
        endMs = 1000L + countedMs,
        countedMs = countedMs,
        kind = HeadphoneKind.BLUETOOTH,
        correctedMs = correctedMs,
        deviceName = deviceName,
        volumePctMs = volumePctMs,
        volumeMs = volumeMs,
        volumeStepMs = steps,
        volumeMaxIndex = maxIndex,
        volumeDeviceType = deviceType,
    )

    private fun profile(
        curve: List<Double?> = curve5,
        deviceKey: String = VolumeCalibrationMath.deviceKey(8, null, allowName = false),
        deviceType: Int = 8,
        maxIndex: Int = 5,
        anchorIndex: Int = 3,
        anchorSplDb: Double = 65.0,
        createdAtMs: Long = 1_700_000_000_000L,
    ) = VolumeCalibrationProfile(
        deviceKey = deviceKey,
        label = "Test Headphones",
        kind = HeadphoneKind.BLUETOOTH,
        deviceType = deviceType,
        maxIndex = maxIndex,
        anchorIndex = anchorIndex,
        anchorSplDb = anchorSplDb,
        anchorDigitalDbfs = -30.0,
        gainDb = curve,
        createdAtMs = createdAtMs,
    )

    // ----- legacy linear behavior (v1) -----

    @Test
    fun missingSampleIsTreatedAsFullVolumeNotZero() {
        assertEquals(100, VolumeEstimate.weightPercent(null))
        assertEquals(100, VolumeEstimate.weightPercent(150))
        assertEquals(0, VolumeEstimate.weightPercent(-5))
        assertEquals(60, VolumeEstimate.weightPercent(60))
        assertEquals(600_000L, VolumeEstimate.weightedMs(600_000L, null))
    }

    @Test
    fun weightedMsUsesAverageVolumeAndRoundsToNearestMillisecond() {
        assertEquals(300_000L, VolumeEstimate.weightedMs(600_000L, 50))
        assertEquals(0L, VolumeEstimate.weightedMs(0L, 50))
        assertEquals(51L, VolumeEstimate.weightedMs(101L, 50))
        assertEquals(0L, VolumeEstimate.weightedMs(60_000L, 0))
        assertEquals(60_000L, VolumeEstimate.weightedMs(60_000L, 100))
    }

    @Test
    fun averageVolumeComesFromCountedSampleMilliseconds() {
        val sampled = session("a", 60_000L, volumePctMs = 1_500_000L, volumeMs = 30_000L)
        assertEquals(50, sampled.avgVolumePercent)
        assertNull(session("b", 60_000L).avgVolumePercent)
        // volumeMs is clamped to countedMs on import, so the derived average stays within 0..100.
        assertNull(session("c", 0L).avgVolumePercent)
    }

    @Test
    fun aggregateKeepsSoftwareRecordAndWeightsSampledSessionsOnly() {
        val sessions = listOf(
            session("sampled", 60_000L, volumePctMs = 3_000_000L, volumeMs = 60_000L), // avg 50 % -> 30 s
            session("legacy", 120_000L), // no sample -> 100 % -> 120 s
            session("zero", 60_000L, correctedMs = 60_000L, volumePctMs = 60_000L * 100, volumeMs = 60_000L),
        )
        val result = VolumeEstimate.forSessions(sessions)
        assertEquals(180_000L, result.softwareMs)
        assertEquals(150_000L, result.weightedMs)
        assertEquals(1, result.sampledSessions)
        assertEquals(2, result.totalSessions)
        assertTrue(result.hasSample)
        assertTrue(result.weightedMs <= result.softwareMs)
        // Old records never use energy or calibration.
        assertEquals(0, result.energySessions)
        assertEquals(1, result.legacySessions)
        assertEquals(0, result.calibratedSessions)
        assertEquals(0L, result.calibratedMs)
        assertEquals(0L, result.anchorEquivalentMs)
        assertNull(result.estimatedAverageSplDb)
        assertFalse(result.hasCalibratedExposure)
    }

    @Test
    fun noSessionsHasNoSampleAndZeroTotals() {
        val result = VolumeEstimate.forSessions(emptyList())
        assertEquals(0L, result.softwareMs)
        assertEquals(0L, result.weightedMs)
        assertFalse(result.hasSample)
        assertEquals(0, result.totalSessions)
        assertEquals(0, result.energySessions)
        assertEquals(0, result.legacySessions)
        assertEquals(0, result.calibratedSessions)
        assertEquals(0L, result.calibratedMs)
        assertNull(result.estimatedAverageSplDb)
        assertFalse(result.hasCalibratedExposure)
    }

    @Test
    fun modelVersionIsTwoAndWeightedMsForSessionMatchesLegacyWithoutCurves() {
        assertEquals(2, VolumeEstimate.MODEL_VERSION)
        val s = session("a", 60_000L, volumePctMs = 3_000_000L, volumeMs = 60_000L)
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, emptyMap()))
        assertNull(VolumeEstimate.weightedMsForSession(session("z", 60_000L, correctedMs = 60_000L), emptyMap()))
    }

    // ----- energy weighting (v2) -----

    @Test
    fun energyWeightingUsesGainRelativeToMaxStep() {
        // 60 s all at step 3 (-18 dB vs max step 5 = 0 dB) -> 10^(-18/10) of the energy.
        val atStep3 = histogramSession("s3", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        assertEquals(951L, VolumeEstimate.weightedMsForSession(atStep3, curves))
        assertEquals(
            (60_000.0 * 10.0.pow((-18.0 - 0.0) / 10.0)).roundToLong(),
            VolumeEstimate.weightedMsForSession(atStep3, curves),
        )
        assertTrue(VolumeEstimate.isEnergyUsable(atStep3, curves))

        // At the reference (max) step the weight is exactly 1.
        val atStep5 = histogramSession("s5", listOf(0L, 0L, 0L, 0L, 0L, 60_000L))
        assertEquals(60_000L, VolumeEstimate.weightedMsForSession(atStep5, curves))

        // Step 2 (-24 dB vs max) -> 10^(-24/10) of the energy.
        val atStep2 = histogramSession("s2", listOf(0L, 0L, 60_000L, 0L, 0L, 0L))
        assertEquals(
            (60_000.0 * 10.0.pow((-24.0 - 0.0) / 10.0)).roundToLong(),
            VolumeEstimate.weightedMsForSession(atStep2, curves),
        )

        // Nonlinear: the legacy 50 % average would be 30 000 ms, energy is far lower.
        assertEquals(30_000L, VolumeEstimate.weightedMs(60_000L, 50))
        assertTrue(VolumeEstimate.weightedMsForSession(atStep3, curves)!! < 30_000L / 10)
    }

    @Test
    fun energyWeightingAveragesMixedStepsAndTreatsMuteAsZero() {
        // 30 s muted (step 0) + 30 s at step 3 (-18 dB vs max).
        val mixed = histogramSession("m", listOf(30_000L, 0L, 0L, 30_000L, 0L, 0L))
        assertEquals(
            (30_000.0 * 10.0.pow(-18.0 / 10.0)).roundToLong(),
            VolumeEstimate.weightedMsForSession(mixed, curves),
        )
        assertEquals(475L, VolumeEstimate.weightedMsForSession(mixed, curves))
        assertTrue(VolumeEstimate.isEnergyUsable(mixed, curves))

        val muted = histogramSession("mute", listOf(60_000L, 0L, 0L, 0L, 0L, 0L))
        assertEquals(0L, VolumeEstimate.weightedMsForSession(muted, curves))
        assertTrue(VolumeEstimate.isEnergyUsable(muted, curves))
        val result = VolumeEstimate.forSessions(listOf(muted), curves)
        assertEquals(1, result.energySessions)
        assertEquals(1, result.sampledSessions)
        assertEquals(0L, result.weightedMs)
    }

    @Test
    fun energyWeightingScalesByEffectiveTimeAfterCorrection() {
        val corrected = histogramSession(
            "c",
            listOf(0L, 0L, 0L, 60_000L, 0L, 0L),
            correctedMs = 20_000L,
        )
        assertEquals(40_000L, corrected.effectiveMs)
        // 60 000 ms at step 3 -> energy 60 000 * 10^-1.8; scaled to effective 40 000 ms.
        assertEquals(634L, VolumeEstimate.weightedMsForSession(corrected, curves))
        assertEquals(
            (60_000.0 * 10.0.pow(-18.0 / 10.0) * 40_000.0 / 60_000.0).roundToLong(),
            VolumeEstimate.weightedMsForSession(corrected, curves),
        )
        val result = VolumeEstimate.forSessions(listOf(corrected), curves)
        assertEquals(40_000L, result.softwareMs)
        assertEquals(634L, result.weightedMs)
        assertEquals(1, result.energySessions)

        val noEffective = histogramSession(
            "z",
            listOf(0L, 0L, 0L, 60_000L, 0L, 0L),
            correctedMs = 60_000L,
        )
        assertNull(VolumeEstimate.weightedMsForSession(noEffective, curves))
        assertFalse(VolumeEstimate.isEnergyUsable(noEffective, curves))
        val skipped = VolumeEstimate.forSessions(listOf(noEffective), curves)
        assertEquals(0, skipped.totalSessions)
        assertEquals(0L, skipped.weightedMs)
        assertFalse(skipped.hasSample)
    }

    @Test
    fun missingOrInvalidCurveFallsBackToLegacyLinearWeight() {
        // Valid histogram but legacy average is 50 %: fallback must give 30 000 ms.
        val s = histogramSession(
            "a",
            listOf(0L, 0L, 0L, 60_000L, 0L, 0L),
            volumePctMs = 60_000L * 50,
            volumeMs = 60_000L,
        )
        assertEquals(50, s.avgVolumePercent)

        val noCurve = VolumeEstimate.forSessions(listOf(s))
        assertEquals(30_000L, noCurve.weightedMs)
        assertEquals(0, noCurve.energySessions)
        assertEquals(1, noCurve.legacySessions)
        assertEquals(1, noCurve.sampledSessions)
        assertEquals(0, noCurve.calibratedSessions)
        assertFalse(noCurve.hasCalibratedExposure)
        assertNull(noCurve.estimatedAverageSplDb)
        assertFalse(VolumeEstimate.isEnergyUsable(s, emptyMap()))
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, emptyMap()))

        // Curve is registered under another device type: not found.
        val wrongDevice = mapOf(VolumeEstimate.GainCurveKey(7, 5) to curve5)
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, wrongDevice))
        assertFalse(VolumeEstimate.isEnergyUsable(s, wrongDevice))

        // Curve registered under another max index: validation rejects the size.
        val wrongMaxKey = mapOf(VolumeEstimate.GainCurveKey(8, 4) to curve5)
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, wrongMaxKey))

        // Curve shorter than the histogram.
        val wrongSize = mapOf(key5 to curve5.dropLast(1))
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, wrongSize))
        assertFalse(VolumeEstimate.isEnergyUsable(s, wrongSize))

        // Non-monotonic curve (-18 -> -19 dB dip).
        val dip = curve5.toMutableList().apply { this[4] = -19.0 }
        val invalidDip = mapOf(key5 to dip)
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, invalidDip))
        assertFalse(VolumeEstimate.isEnergyUsable(s, invalidDip))

        // Non-finite gain.
        val nan = curve5.toMutableList().apply { this[2] = Double.NaN }
        val invalidNan = mapOf(key5 to nan)
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, invalidNan))
        assertFalse(VolumeEstimate.isEnergyUsable(s, invalidNan))

        // curve[0] must be null; validateGainCurve alone does not check index 0.
        val badMute = curve5.toMutableList().apply { this[0] = 0.0 }
        val invalidMute = mapOf(key5 to badMute)
        assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, invalidMute))
        assertFalse(VolumeEstimate.isEnergyUsable(s, invalidMute))
    }

    @Test
    fun histogramStructureProblemsFallBackToLegacy() {
        val curve2 = listOf<Double?>(null, -20.0, 0.0)
        val extendedCurves = curves + mapOf(
            VolumeEstimate.GainCurveKey(8, 1) to listOf<Double?>(null, 0.0),
            VolumeEstimate.GainCurveKey(0, 5) to curve5,
        )

        // sum(steps) = 50 000 != countedMs = 60 000.
        val sumMismatch = histogramSession(
            "sum", listOf(0L, 0L, 0L, 50_000L, 0L, 0L), countedMs = 60_000L,
            volumePctMs = 60_000L * 50, volumeMs = 60_000L,
        )
        // No histogram at all (old record shape).
        val emptySteps = histogramSession(
            "empty", emptyList(), countedMs = 60_000L, correctedMs = 0L,
            volumePctMs = 60_000L * 50, volumeMs = 60_000L,
        )
        // maxIndex below 2 is never an energy histogram.
        val badMax = histogramSession(
            "max1", listOf(0L, 60_000L), countedMs = 60_000L, maxIndex = 1,
            volumePctMs = 60_000L * 50, volumeMs = 60_000L,
        )
        // Unknown device type 0.
        val badDevice = histogramSession(
            "dev0", listOf(0L, 0L, 0L, 60_000L, 0L, 0L), deviceType = 0,
            volumePctMs = 60_000L * 50, volumeMs = 60_000L,
        )
        // Histogram longer than maxIndex + 1.
        val wrongLength = histogramSession(
            "len", listOf(0L, 0L, 0L, 60_000L, 0L, 0L, 0L),
            volumePctMs = 60_000L * 50, volumeMs = 60_000L,
        )
        // Negative entry: rejected even though the arithmetic sum matches countedMs.
        val negative = histogramSession(
            "neg", listOf(-1_000L, 0L, 0L, 0L, 61_000L, 0L), countedMs = 60_000L,
            volumePctMs = 60_000L * 50, volumeMs = 60_000L,
        )

        val all = listOf(sumMismatch, emptySteps, badMax, badDevice, wrongLength, negative)
        for (s in all) {
            assertEquals(30_000L, VolumeEstimate.weightedMsForSession(s, extendedCurves))
            assertFalse(VolumeEstimate.isEnergyUsable(s, extendedCurves))
        }
        assertNotNull(VolumeCalibrationMath.validateGainCurve(curve2, 2))

        val result = VolumeEstimate.forSessions(all, extendedCurves)
        assertEquals(360_000L, result.softwareMs)
        assertEquals(180_000L, result.weightedMs)
        assertEquals(6, result.totalSessions)
        assertEquals(6, result.sampledSessions)
        assertEquals(0, result.energySessions)
        assertEquals(6, result.legacySessions)
        assertEquals(0, result.calibratedSessions)
    }

    @Test
    fun aggregateCountsEnergyLegacyAndUnsampledSessions() {
        val energy = histogramSession("e", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        val mutedEnergy = histogramSession("m", listOf(30_000L, 0L, 0L, 0L, 0L, 0L))
        val legacySampled = session("l", 120_000L, volumePctMs = 120_000L * 50, volumeMs = 120_000L)
        val legacyUnsampled = session("u", 60_000L)
        val zero = session("z", 60_000L, correctedMs = 60_000L)

        val result = VolumeEstimate.forSessions(
            listOf(energy, mutedEnergy, legacySampled, legacyUnsampled, zero),
            curves,
        )
        assertEquals(270_000L, result.softwareMs) // 60k + 30k + 120k + 60k
        assertEquals(951L + 0L + 60_000L + 60_000L, result.weightedMs)
        assertEquals(4, result.totalSessions)
        assertEquals(3, result.sampledSessions) // 2 energy + 1 legacy with an average
        assertTrue(result.hasSample)
        assertEquals(2, result.energySessions)
        assertEquals(1, result.legacySessions)
        assertEquals(0, result.calibratedSessions)
        assertEquals(0L, result.calibratedMs)
        assertEquals(0L, result.anchorEquivalentMs)
        assertNull(result.estimatedAverageSplDb)
        assertFalse(result.hasCalibratedExposure)
    }

    @Test
    fun energyHistogramAloneCountsAsASampleWithoutLegacyVolume() {
        val s = histogramSession("a", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        assertNull(s.avgVolumePercent)
        val result = VolumeEstimate.forSessions(listOf(s), curves)
        assertEquals(951L, result.weightedMs)
        assertEquals(1, result.sampledSessions)
        assertEquals(1, result.energySessions)
        assertEquals(0, result.legacySessions)
        assertTrue(result.hasSample)
    }

    // ----- calibrated absolute estimate -----

    @Test
    fun calibratedSessionAtAnchorStepYieldsAnchorEquivalentMsAndSpl() {
        assertEquals(65.0, VolumeCalibrationProfile.ANCHOR_CONVERSATION_SPL_DB, 1e-9)
        assertTrue(VolumeCalibrationMath.profileIsValid(profile()))
        val s = histogramSession("a", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        val result = VolumeEstimate.forSessions(listOf(s), curves, listOf(profile()))
        assertEquals(951L, result.weightedMs) // energy still relative to the max step
        assertEquals(1, result.energySessions)
        assertEquals(1, result.calibratedSessions)
        assertEquals(1, result.sampledSessions)
        assertEquals(60_000L, result.calibratedMs)
        assertEquals(60_000L, result.anchorEquivalentMs)
        assertEquals(65.0, result.estimatedAverageSplDb!!, 1e-9)
        assertTrue(result.hasCalibratedExposure)
    }

    @Test
    fun calibratedEstimateUsesAnchorWeightsAndScalesAnchorEnergyByEffectiveTime() {
        // Counted: 30 s at step 4 (-10 dB) + 30 s at step 5 (0 dB); corrected 6 s -> effective 54 s.
        val s = histogramSession(
            "a",
            listOf(0L, 0L, 0L, 0L, 30_000L, 30_000L),
            correctedMs = 6_000L,
        )
        val anchorWeighted = 30_000.0 * 10.0.pow((-10.0 - (-18.0)) / 10.0) +
            30_000.0 * 10.0.pow((0.0 - (-18.0)) / 10.0)
        val expectedAnchorMs = (anchorWeighted * 54_000.0 / 60_000.0).roundToLong()
        val expectedEqSpl = 65.0 + 10.0 * log10(anchorWeighted / 60_000.0)

        val result = VolumeEstimate.forSessions(listOf(s), curves, listOf(profile()))
        assertEquals(expectedAnchorMs, result.anchorEquivalentMs)
        assertEquals(expectedEqSpl, result.estimatedAverageSplDb!!, 1e-9)
        assertEquals(1, result.calibratedSessions)
        assertEquals(54_000L, result.calibratedMs)
        // Energy relative to max: 30 000 * (0.1 + 1.0) = 33 000; scaled by 54/60 = 29 700.
        assertEquals(29_700L, result.weightedMs)
    }

    @Test
    fun calibrationRequiresMatchingProfileCurveDeviceAndLimits() {
        val s = histogramSession("a", listOf(0L, 0L, 0L, 60_000L, 0L, 0L), deviceName = "Test Headphones")
        val namedKey = VolumeCalibrationMath.deviceKey(8, "Test Headphones", allowName = true)
        val unnamedKey = VolumeCalibrationMath.deviceKey(8, "Test Headphones", allowName = false)
        assertEquals("v1|8|test headphones", namedKey)
        assertEquals("v1|8|unnamed", unnamedKey)

        // Either candidate key (name captured or unnamed) matches the same session.
        assertTrue(VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(deviceKey = namedKey))).hasCalibratedExposure)
        assertTrue(VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(deviceKey = unnamedKey))).hasCalibratedExposure)

        // A session without a device name matches the unnamed key with the same route/limits.
        val unnamedSession = histogramSession("b", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        assertTrue(
            VolumeEstimate.forSessions(listOf(unnamedSession), curves, listOf(profile(deviceKey = unnamedKey)))
                .hasCalibratedExposure,
        )

        fun assertNotCalibrated(result: VolumeEstimate.Result) {
            assertEquals(1, result.energySessions)
            assertEquals(951L, result.weightedMs) // energy weighting itself is unaffected
            assertEquals(0, result.calibratedSessions)
            assertEquals(0L, result.calibratedMs)
            assertEquals(0L, result.anchorEquivalentMs)
            assertNull(result.estimatedAverageSplDb)
            assertFalse(result.hasCalibratedExposure)
        }

        // Wrong device key.
        assertNotCalibrated(
            VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(deviceKey = "v1|8|other headphones"))),
        )

        // Wrong curve: 0.3 dB off at step 2 is outside the 0.15 dB tolerance, yet still valid.
        val shifted = curve5.toMutableList().apply { this[2] = -23.7 }
        assertNotNull(VolumeCalibrationMath.validateGainCurve(shifted, 5))
        assertTrue(VolumeCalibrationMath.profileIsValid(profile(curve = shifted)))
        assertNotCalibrated(VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(curve = shifted))))

        // Profile deviceType differs even though the deviceKey carries the session's type.
        assertTrue(VolumeCalibrationMath.profileIsValid(profile(deviceType = 9)))
        assertNotCalibrated(VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(deviceType = 9))))

        // Profile maxIndex differs (valid 2-step profile with its own anchorIndex).
        val curve2 = listOf<Double?>(null, -20.0, 0.0)
        assertTrue(VolumeCalibrationMath.profileIsValid(profile(curve = curve2, maxIndex = 2, anchorIndex = 1)))
        assertNotCalibrated(
            VolumeEstimate.forSessions(
                listOf(s),
                curves,
                listOf(profile(curve = curve2, maxIndex = 2, anchorIndex = 1, deviceKey = unnamedKey)),
            ),
        )

        // Structurally invalid profiles never calibrate.
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(createdAtMs = 0L)))
        assertNotCalibrated(VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(createdAtMs = 0L))))
        assertFalse(VolumeCalibrationMath.profileIsValid(profile(anchorIndex = 0)))
        assertNotCalibrated(VolumeEstimate.forSessions(listOf(s), curves, listOf(profile(anchorIndex = 0))))
    }

    @Test
    fun legacySessionsDoNotContributeToCalibratedEstimateOrWeightedEnergy() {
        val calibrated = histogramSession("e", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        val legacySampled = session("l", 120_000L, volumePctMs = 120_000L * 50, volumeMs = 120_000L)
        val legacyUnsampled = session("u", 30_000L)
        val zero = session("z", 60_000L, correctedMs = 60_000L)

        val result = VolumeEstimate.forSessions(
            listOf(calibrated, legacySampled, legacyUnsampled, zero),
            curves,
            listOf(profile()),
        )
        assertEquals(210_000L, result.softwareMs) // 60k + 120k + 30k
        assertEquals(951L + 60_000L + 30_000L, result.weightedMs)
        assertEquals(3, result.totalSessions)
        assertEquals(2, result.sampledSessions) // energy + legacy with an average
        assertEquals(1, result.energySessions)
        assertEquals(1, result.legacySessions)
        // Only the energy session is calibrated; the legacy 120 s at 50 % is ignored here.
        assertEquals(1, result.calibratedSessions)
        assertEquals(60_000L, result.calibratedMs)
        assertEquals(60_000L, result.anchorEquivalentMs)
        assertEquals(65.0, result.estimatedAverageSplDb!!, 1e-9)
        assertTrue(result.hasCalibratedExposure)
    }

    @Test
    fun multipleCalibratedSessionsAggregateByAcousticPower() {
        val a = histogramSession("a", listOf(0L, 0L, 0L, 60_000L, 0L, 0L)) // anchor step: eq 65 dB
        val b = histogramSession("b", listOf(0L, 0L, 0L, 0L, 0L, 120_000L)) // max step: eq 83 dB

        val result = VolumeEstimate.forSessions(listOf(a, b), curves, listOf(profile()))
        val power = 60_000.0 * 10.0.pow(65.0 / 10.0) + 120_000.0 * 10.0.pow(83.0 / 10.0)
        val expected = 10.0 * log10(power / 180_000.0)

        assertEquals(2, result.calibratedSessions)
        assertEquals(180_000L, result.calibratedMs)
        assertEquals(expected, result.estimatedAverageSplDb!!, 1e-9)
        assertEquals(60_000L + (120_000.0 * 10.0.pow(18.0 / 10.0)).roundToLong(), result.anchorEquivalentMs)
        // Energy relative to max: 951 for the anchor-step session + 120 000 for the max-step session.
        assertEquals(951L + 120_000L, result.weightedMs)
        // Not a plain average of 65 and 83 dB.
        assertTrue(result.estimatedAverageSplDb!! > (65.0 + 83.0) / 2.0)
    }

    @Test
    fun energySessionsWithoutMatchingProfileHaveNoCalibratedExposure() {
        val s = histogramSession("a", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        val noProfile = VolumeEstimate.forSessions(listOf(s), curves)
        assertEquals(1, noProfile.energySessions)
        assertEquals(0, noProfile.calibratedSessions)
        assertEquals(0L, noProfile.calibratedMs)
        assertEquals(0L, noProfile.anchorEquivalentMs)
        assertNull(noProfile.estimatedAverageSplDb)
        assertFalse(noProfile.hasCalibratedExposure)

        // Muted session with a matching profile: anchor energy is zero, so it is not calibrated.
        val muted = histogramSession("m", listOf(60_000L, 0L, 0L, 0L, 0L, 0L))
        val result = VolumeEstimate.forSessions(listOf(muted), curves, listOf(profile()))
        assertEquals(1, result.energySessions)
        assertEquals(0L, result.weightedMs)
        assertEquals(0, result.calibratedSessions)
        assertEquals(0L, result.calibratedMs)
        assertEquals(0L, result.anchorEquivalentMs)
        assertNull(result.estimatedAverageSplDb)
        assertFalse(result.hasCalibratedExposure)
    }

    @Test
    fun listeningLoadNeverShrinksActualTimeAndScalesLouderCalibratedListening() {
        // Anchor-step 60 s: conversation equivalent = actual 60 s, load = 60 s.
        val anchorSession = histogramSession("anchor", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        val anchor = VolumeEstimate.forSessions(listOf(anchorSession), curves, listOf(profile()))
        assertEquals(60_000L, anchor.softwareMs)
        assertEquals(60_000L, anchor.anchorEquivalentMs)
        assertEquals(60_000L, anchor.loadMs)
        // 60 s at 65 dB SPL: (60/3600) h × 4e-10 × 10^6.5 Pa²h.
        assertEquals((60.0 / 3600.0) * 4.0e-10 * 10.0.pow(6.5), anchor.estimatedExposurePa2h!!, 1e-18)

        // Max-step 60 s (g=0 vs anchor g=-18 dB): conversation equivalent × 10^1.8.
        val loudSession = histogramSession("loud", listOf(0L, 0L, 0L, 0L, 0L, 60_000L))
        val loud = VolumeEstimate.forSessions(listOf(loudSession), curves, listOf(profile()))
        val expectedEq = (60_000.0 * 10.0.pow(18.0 / 10.0)).roundToLong()
        assertEquals(expectedEq, loud.anchorEquivalentMs)
        assertEquals(expectedEq, loud.loadMs)
        assertTrue(loud.loadMs > loud.softwareMs)
        // Expected exposure at 83 dB SPL for one minute.
        assertEquals((60.0 / 3600.0) * 4.0e-10 * 10.0.pow(83.0 / 10.0), loud.estimatedExposurePa2h!!, 1e-16)
        assertEquals(83.0, loud.estimatedAverageSplDb!!, 1e-9)

        // Without a matching profile (or legacy data) load stays at actual time, never <1 min.
        val uncalibrated = VolumeEstimate.forSessions(listOf(anchorSession), curves)
        assertEquals(60_000L, uncalibrated.loadMs)
        assertNull(uncalibrated.estimatedExposurePa2h)
        val legacy = VolumeEstimate.forSessions(listOf(session("legacy", 60_000L, volumePctMs = 3_000_000L, volumeMs = 60_000L)))
        assertEquals(60_000L, legacy.loadMs)
        assertEquals(30_000L, legacy.weightedMs) // diagnostic legacy field unchanged
        assertNull(legacy.estimatedExposurePa2h)
    }

    @Test
    fun uncalibratedSessionsContributeActualTimeToLoadButNotToExposureTotal() {
        val anchored = histogramSession("a", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        val loud = histogramSession("b", listOf(0L, 0L, 0L, 0L, 0L, 60_000L))
        val legacy = session("legacy", 120_000L, volumePctMs = 6_000_000L, volumeMs = 120_000L)
        val result = VolumeEstimate.forSessions(listOf(anchored, loud, legacy), curves, listOf(profile()))
        val loudEq = (60_000.0 * 10.0.pow(18.0 / 10.0)).roundToLong()
        assertEquals(240_000L, result.softwareMs)
        assertEquals(60_000L + loudEq + 120_000L, result.loadMs)
        assertEquals(2, result.calibratedSessions)
        assertEquals(120_000L, result.calibratedMs)
        // Exposure total covers the two calibrated sessions only.
        val expected = (60.0 / 3600.0) * 4.0e-10 * 10.0.pow(6.5) +
            (60.0 / 3600.0) * 4.0e-10 * 10.0.pow(8.3)
        assertEquals(expected, result.estimatedExposurePa2h!!, 1e-16)
        assertEquals(120_000L, VolumeEstimate.loadMsForSession(legacy, curves, listOf(profile())))
    }
}
