package com.tingke.listening

import com.tingke.listening.data.FeelingEstimate
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.MultiFactorEstimate
import com.tingke.listening.data.VolumeEstimate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiFactorEstimateTest {

    private fun session(
        id: String,
        countedMs: Long,
        volumeMs: Long = 0L,
        volumePctMs: Long = 0L,
        correctedMs: Long = 0L,
    ) = ListeningSession(
        id = id,
        startMs = 1_000L,
        endMs = 1_000L + countedMs,
        countedMs = countedMs,
        kind = HeadphoneKind.BLUETOOTH,
        correctedMs = correctedMs,
        volumeMs = volumeMs,
        volumePctMs = volumePctMs,
    )

    @Test
    fun noVolumeSampleAndNoFeelingEqualsSoftwareRecord() {
        val result = MultiFactorEstimate.forSessions(listOf(session("a", 60_000L)), emptyList())
        assertEquals(60_000L, result.softwareMs)
        assertEquals(60_000L, result.lowMs)
        assertEquals(60_000L, result.highMs)
        assertFalse(result.hasVolumeSample)
        assertFalse(result.hasFeeling)
        assertFalse(result.widened)
        assertEquals(1, result.totalSessions)
    }

    @Test
    fun legacyVolumePercentDoesNotShrinkTheLowerBound() {
        // v0.13.0: the lower bound is actual effective time unless a valid calibration
        // yields a larger conversation-equivalent load. Load never collapses to 50 %.
        val result = MultiFactorEstimate.forSessions(
            listOf(session("a", 60_000L, volumeMs = 60_000L, volumePctMs = 3_000_000L)),
            emptyList(),
        )
        assertEquals(60_000L, result.softwareMs)
        assertEquals(60_000L, result.lowMs)
        assertEquals(60_000L, result.highMs)
        assertTrue(result.hasVolumeSample)
        assertFalse(result.hasFeeling)
        assertFalse(result.widened)
    }

    @Test
    fun missingVolumeSampleDefaultsToHundredPercentBeforeFeelingAdjustment() {
        val feeling = HearingFeeling("f", "a", 2_000L, ringing = 1, muffled = 0, fullness = 0)
        val result = MultiFactorEstimate.forSessions(listOf(session("a", 60_000L)), listOf(feeling))
        assertEquals(60_000L, result.lowMs)
        assertEquals(66_000L, result.highMs) // +10 % for score 1
        assertTrue(result.widened)
        assertTrue(result.hasFeeling)
        assertEquals(1, result.maxScore)
    }

    @Test
    fun volumeAndFeelingAreCombinedPerSession() {
        // Base 120_000 ms -> load 120_000; score 2 -> +20 % -> 144_000.
        val feeling = HearingFeeling("f", "a", 2_000L, ringing = 2, muffled = 0, fullness = 0)
        val result = MultiFactorEstimate.forSessions(
            listOf(session("a", 120_000L, volumeMs = 120_000L, volumePctMs = 6_000_000L)),
            listOf(feeling),
        )
        assertEquals(120_000L, result.softwareMs)
        assertEquals(120_000L, result.lowMs)
        assertEquals(144_000L, result.highMs)
        assertTrue(result.widened)
        assertEquals(2, result.maxScore)
    }

    @Test
    fun sessionsAreSummedWithTheirOwnSamplesAndFeelings() {
        val a = session("a", 120_000L, volumeMs = 120_000L, volumePctMs = 6_000_000L) // load = actual 120k
        val b = session("b", 60_000L) // no sample -> 60k
        val feelingA = HearingFeeling("fa", "a", 2_000L, ringing = 2, muffled = 0, fullness = 0) // +20% of 120k = 144k
        val feelingB = HearingFeeling("fb", "b", 2_000L, ringing = 1, muffled = 1, fullness = 0) // +20% of 60k = 72k
        val result = MultiFactorEstimate.forSessions(listOf(a, b), listOf(feelingA, feelingB))
        assertEquals(180_000L, result.softwareMs)
        assertEquals(180_000L, result.lowMs)
        assertEquals(216_000L, result.highMs)
        assertEquals(2, result.totalSessions)
        assertEquals(1, result.sampledSessions)
        assertEquals(2, result.feelingSessions)
        assertEquals(2, result.maxScore)
    }

    @Test
    fun effectiveTimeExcludesUserCorrectionAndZeroTimeIsIgnored() {
        val a = session("a", countedMs = 90_000L, correctedMs = 30_000L) // effective 60k
        val zero = session("z", countedMs = 30_000L, correctedMs = 30_000L) // ignored
        val result = MultiFactorEstimate.forSessions(listOf(a, zero), emptyList())
        assertEquals(60_000L, result.softwareMs)
        assertEquals(60_000L, result.lowMs)
        assertEquals(60_000L, result.highMs)
        assertEquals(1, result.totalSessions)
    }

    @Test
    fun displayMinutesFloorLowAndCeilHigh() {
        assertEquals(1L, MultiFactorEstimate.lowDisplayMinutes(60_000L))
        assertEquals(1L, MultiFactorEstimate.lowDisplayMinutes(119_999L))
        assertEquals(1L, MultiFactorEstimate.highDisplayMinutesCeil(60_000L))
        assertEquals(2L, MultiFactorEstimate.highDisplayMinutesCeil(60_001L))
        assertEquals(0L, MultiFactorEstimate.highDisplayMinutesCeil(0L))
    }

    // ----- v2 energy weighting -----

    private val curve5: List<Double?> = listOf(null, -30.0, -24.0, -18.0, -10.0, 0.0)
    private val curves: Map<VolumeEstimate.GainCurveKey, List<Double?>> =
        mapOf(VolumeEstimate.GainCurveKey(8, 5) to curve5)

    private fun histogramSession(
        id: String,
        steps: List<Long>,
        countedMs: Long = steps.sum(),
        volumeMs: Long = 0L,
        volumePctMs: Long = 0L,
        correctedMs: Long = 0L,
    ) = ListeningSession(
        id = id,
        startMs = 1_000L,
        endMs = 1_000L + countedMs,
        countedMs = countedMs,
        kind = HeadphoneKind.BLUETOOTH,
        correctedMs = correctedMs,
        volumeMs = volumeMs,
        volumePctMs = volumePctMs,
        volumeStepMs = steps,
        volumeMaxIndex = 5,
        volumeDeviceType = 8,
    )

    @Test
    fun uncalibratedHistogramKeepsActualTimeAsLoadWithOrWithoutCurve() {
        // The histogram sits at step 3 (-18 dB vs max). Without a matched calibration the
        // listening load is actual time, not the tiny full-volume equivalent (951 ms).
        val s = histogramSession(
            "e",
            listOf(0L, 0L, 0L, 60_000L, 0L, 0L),
            volumeMs = 60_000L,
            volumePctMs = 60_000L * 90,
        )
        assertEquals(90, s.avgVolumePercent)

        // Legacy linear percent no longer shrinks the user-visible lower bound.
        val legacy = MultiFactorEstimate.forSessions(listOf(s), emptyList())
        assertEquals(60_000L, legacy.softwareMs)
        assertEquals(60_000L, legacy.lowMs)
        assertEquals(60_000L, legacy.highMs)
        assertEquals(1, legacy.sampledSessions)
        assertEquals(1, legacy.totalSessions)

        // A curve alone (no valid matching calibration) still keeps actual time as load.
        val energy = MultiFactorEstimate.forSessions(listOf(s), emptyList(), curves)
        assertEquals(60_000L, energy.softwareMs)
        assertEquals(60_000L, energy.lowMs)
        assertEquals(60_000L, energy.highMs)
        assertEquals(1, energy.sampledSessions)
        assertEquals(1, energy.totalSessions)
        assertTrue(energy.hasVolumeSample)
        assertFalse(energy.widened)
    }

    @Test
    fun feelingsWidenTheLoadBoundAndHistogramOnlySessionsCountAsSampled() {
        val s = histogramSession("e", listOf(0L, 0L, 0L, 60_000L, 0L, 0L))
        assertNull(s.avgVolumePercent)
        val feeling = HearingFeeling("f", "e", 2_000L, ringing = 1, muffled = 0, fullness = 0)
        val result = MultiFactorEstimate.forSessions(listOf(s), listOf(feeling), curves)
        assertEquals(60_000L, result.softwareMs)
        assertEquals(60_000L, result.lowMs)
        assertEquals(FeelingEstimate.highBoundMs(60_000L, 1), result.highMs)
        assertEquals(66_000L, result.highMs) // 60 000 + 10 %
        assertTrue(result.widened)
        assertEquals(1, result.sampledSessions) // energy counts even without a legacy average
        assertEquals(1, result.feelingSessions)
        assertEquals(1, result.maxScore)
        assertEquals(1, result.totalSessions)
    }
}
