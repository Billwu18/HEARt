package com.tingke.listening.data

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Volume-weighted relative estimate, volume-model v2 ("energy-weighted exposure equivalent").
 *
 * This is a transparent, relative index — NOT a measured sound dose, NOT ear-level SPL and
 * NOT a safety assessment. Android exposes system media-stream gain steps, not calibrated
 * sound pressure at the ear; headphone sensitivity, fit and the device's gain curve all vary.
 *
 * Energy weighting (new sessions with a usable histogram + validated system gain curve):
 *  - reference level = the session's maximum media-volume step `volumeMaxIndex`, gain g(max);
 *  - step weight w(i) = 10^((g(i) - g(max)) / 10), with mute (step 0) at weight 0;
 *  - counted energy = Σ volumeStepMs[i] × w(i);
 *  - effective energy ms = counted energy × effectiveMs / countedMs, rounded to the nearest
 *    millisecond. User corrections therefore scale the energy result like the software baseline.
 *
 * Fallback for old / incomplete data: without a valid histogram and a matching validated curve
 * the legacy linear estimate is used unchanged:
 *     weighted ms = effectiveMs × average media-volume percent / 100   (missing sample = 100 %).
 *
 * Calibrated absolute estimate (energy sessions with a matching, valid
 * [VolumeCalibrationProfile]):
 *  - anchor weight per step = 10^((g(i) - g(anchorIndex)) / 10), mute = 0;
 *  - session equivalent SPL = anchorSplDb + 10·log10(anchor energy per counted ms);
 *  - sessions combine by acoustic power (effectiveMs × 10^(eqSpl/10)) divided by their total
 *    effective ms; anchorEquivalentMs is the effective anchor-weighted energy.
 *  - This dB value is a subjective 1 kHz loudness anchor plus the platform's *system* gain
 *    curve. It is not measured ear SPL and not a dose; the uncertainty is ±15 dB or more,
 *    and nothing here supports a safety claim.
 */
object VolumeEstimate {

    const val MODEL_VERSION = 2

    /** Key of a platform STREAM_MUSIC system gain curve: output device type + maximum step. */
    data class GainCurveKey(val deviceType: Int, val maxIndex: Int)

    data class Result(
        val softwareMs: Long,
        /** Sum of per-session [weightedMsForSession] for all effective sessions. */
        val weightedMs: Long,
        /** Effective sessions that used energy weighting or carried a legacy avgVolumePercent. */
        val sampledSessions: Int,
        val totalSessions: Int,
        /** Effective sessions weighted by histogram energy + system curve. */
        val energySessions: Int = 0,
        /** Legacy-fallback sessions that carried a legacy avgVolumePercent sample. */
        val legacySessions: Int = 0,
        /** Energy sessions that matched a valid calibration profile and had anchor energy > 0. */
        val calibratedSessions: Int = 0,
        /** Total effective ms of the [calibratedSessions]. */
        val calibratedMs: Long = 0L,
        /** Anchor-step equivalent energy (effective ms) of the [calibratedSessions]. */
        val anchorEquivalentMs: Long = 0L,
        /** Power-averaged calibrated estimate, or null when no session could be calibrated. */
        val estimatedAverageSplDb: Double? = null,
        /**
         * v0.13.0: HEARt listening load / conversation-anchored equivalent (effective ms).
         * Per session = max(raw effectiveMs, anchorEquivalentMs of a matched calibration).
         * Always at least the actual listening time, so normal listening never collapses to
         * seconds; louder-than-anchor calibrated sessions grow by 10^(ΔdB/10). This is a
         * transparent health-habit index, NOT a measured sound dose or safety threshold.
         */
        val loadMs: Long = 0L,
        /**
         * v0.13.0: estimated physical sound exposure of calibrated sessions only, in Pa²h
         * (p_rms² × hours, p_ref=20 µPa); null when no calibrated session contributes.
         * Engineering estimate from the subjective anchor, not a measurement or a dose verdict.
         */
        val estimatedExposurePa2h: Double? = null,
    ) {
        val hasSample: Boolean get() = sampledSessions > 0
        val hasCalibratedExposure: Boolean get() = calibratedSessions > 0 && estimatedAverageSplDb != null
    }

    /** 0..100; missing sample is treated as 100 % (do not reduce known time without evidence). */
    fun weightPercent(avgVolumePercent: Int?): Int = (avgVolumePercent ?: 100).coerceIn(0, 100)

    /** Legacy linear weighting: nearest millisecond; integer arithmetic only. */
    fun weightedMs(baseMs: Long, avgVolumePercent: Int?): Long {
        val base = baseMs.coerceAtLeast(0L)
        if (base == 0L) return 0L
        return (base * weightPercent(avgVolumePercent) + 50L) / 100L
    }

    /**
     * Per-session weighted effective ms: energy-weighted when a valid histogram + curve exist,
     * otherwise the legacy linear fallback. Null if the session has no effective time.
     */
    fun weightedMsForSession(
        session: ListeningSession,
        curves: Map<GainCurveKey, List<Double?>>,
    ): Long? {
        val base = session.effectiveMs
        if (base <= 0L) return null
        val energy = energyFor(session, curves)
        if (energy != null) return energyEffectiveMs(energy, base)
        return weightedMs(base, session.avgVolumePercent)
    }

    /**
     * True when [weightedMsForSession] would use histogram energy for this session: effective
     * time > 0, complete non-negative histogram summing to countedMs, a curve registered under
     * the session's device type + max index with the same size, and a validated gain curve.
     */
    fun isEnergyUsable(
        session: ListeningSession,
        curves: Map<GainCurveKey, List<Double?>>,
    ): Boolean = session.effectiveMs > 0L && energyFor(session, curves) != null

    /**
     * v0.13.0 per-session listening load: raw effective time when uncalibrated/invalid;
     * otherwise max(raw effective time, anchor-step equivalent of the matched calibration).
     * Never below actual time, so 'listening for an hour' cannot collapse to seconds merely
     * because the system gain curve is steep. Null only when effective time is <= 0.
     */
    fun loadMsForSession(
        session: ListeningSession,
        curves: Map<GainCurveKey, List<Double?>>,
        profiles: List<VolumeCalibrationProfile> = emptyList(),
    ): Long? {
        val base = session.effectiveMs
        if (base <= 0L) return null
        val energy = energyFor(session, curves) ?: return base
        val profile = matchingProfile(session, energy.curve, profiles) ?: return base
        val anchorGain = energy.curve[profile.anchorIndex] ?: return base
        var anchorCounted = 0.0
        for (i in 1..profile.maxIndex) {
            val ms = session.volumeStepMs[i]
            if (ms == 0L) continue
            val g = energy.curve[i] ?: return base
            anchorCounted += ms.toDouble() * 10.0.pow((g - anchorGain) / 10.0)
        }
        if (anchorCounted <= 0.0 || !anchorCounted.isFinite()) return base
        val anchorEq = (anchorCounted * base.toDouble() / energy.countedMs.toDouble())
            .roundToLong().coerceAtLeast(0L)
        return maxOf(base, anchorEq)
    }

    fun forSessions(
        sessions: List<ListeningSession>,
        curves: Map<GainCurveKey, List<Double?>> = emptyMap(),
        profiles: List<VolumeCalibrationProfile> = emptyList(),
    ): Result {
        var software = 0L
        var weighted = 0L
        var sampled = 0
        var total = 0
        var energySessions = 0
        var legacySessions = 0
        var calibratedSessions = 0
        var calibratedMs = 0L
        var anchorEquivalentMs = 0L
        var aggregatePower = 0.0
        var load = 0L
        var exposurePa2h = 0.0

        for (session in sessions) {
            val base = session.effectiveMs
            if (base <= 0L) continue
            total += 1
            software += base
            load += base

            val energy = energyFor(session, curves)
            if (energy != null) {
                weighted += energyEffectiveMs(energy, base)
                energySessions += 1
                sampled += 1

                val profile = matchingProfile(session, energy.curve, profiles) ?: continue
                val anchorGain = energy.curve[profile.anchorIndex] ?: continue
                var anchorCounted = 0.0
                for (i in 1..profile.maxIndex) {
                    val ms = session.volumeStepMs[i]
                    if (ms == 0L) continue
                    val g = energy.curve[i] ?: continue
                    anchorCounted += ms.toDouble() * 10.0.pow((g - anchorGain) / 10.0)
                }
                if (anchorCounted <= 0.0 || !anchorCounted.isFinite()) continue
                val fraction = anchorCounted / energy.countedMs.toDouble()
                val sessionEqSpl = profile.anchorSplDb + 10.0 * log10(fraction)
                aggregatePower += base.toDouble() * 10.0.pow(sessionEqSpl / 10.0)
                exposurePa2h += (base.toDouble() / 3_600_000.0) * 4.0e-10 * 10.0.pow(sessionEqSpl / 10.0)
                calibratedSessions += 1
                calibratedMs += base
                val anchorEq = (anchorCounted * base.toDouble() / energy.countedMs.toDouble())
                    .roundToLong().coerceAtLeast(0L)
                anchorEquivalentMs += anchorEq
                if (anchorEq > base) load += anchorEq - base
            } else {
                weighted += weightedMs(base, session.avgVolumePercent)
                if (session.avgVolumePercent != null) {
                    sampled += 1
                    legacySessions += 1
                }
            }
        }

        val estimatedAverageSplDb = if (calibratedMs > 0L && aggregatePower > 0.0 && aggregatePower.isFinite()) {
            10.0 * log10(aggregatePower / calibratedMs.toDouble())
        } else {
            null
        }

        return Result(
            softwareMs = software,
            weightedMs = weighted,
            sampledSessions = sampled,
            totalSessions = total,
            energySessions = energySessions,
            legacySessions = legacySessions,
            calibratedSessions = calibratedSessions,
            calibratedMs = calibratedMs,
            anchorEquivalentMs = anchorEquivalentMs,
            estimatedAverageSplDb = estimatedAverageSplDb,
            loadMs = load,
            estimatedExposurePa2h = if (calibratedSessions > 0 && exposurePa2h > 0.0 && exposurePa2h.isFinite()) exposurePa2h else null,
        )
    }

    /** Validated energy input for one session: counted energy (ms-equivalent) for countedMs. */
    private class EnergySample(
        val countedMs: Long,
        val energyCounted: Double,
        val curve: List<Double?>,
    )

    /**
     * Returns the energy sample only when the histogram is complete and usable; any problem
     * (missing curve, wrong shape, invalid gains, sum mismatch) returns null so callers fall
     * back to the legacy linear estimate.
     */
    private fun energyFor(
        session: ListeningSession,
        curves: Map<GainCurveKey, List<Double?>>,
    ): EnergySample? {
        val steps = session.volumeStepMs
        if (steps.isEmpty()) return null
        val countedMs = session.countedMs
        if (countedMs <= 0L) return null
        val max = session.volumeMaxIndex
        if (max !in 2..VolumeCalibrationProfile.MAX_INDEX) return null
        val deviceType = session.volumeDeviceType
        if (deviceType <= 0) return null
        val curve = curves[GainCurveKey(deviceType, max)] ?: return null
        if (curve.size != steps.size) return null
        if (curve[0] != null) return null
        val validated = VolumeCalibrationMath.validateGainCurve(curve, max) ?: return null
        var sum = 0L
        for (ms in steps) {
            if (ms < 0L) return null
            if (ms > Long.MAX_VALUE - sum) return null
            sum += ms
        }
        if (sum != countedMs) return null
        val top = validated[max] ?: return null
        var energy = 0.0
        for (i in 1..max) {
            val ms = steps[i]
            if (ms == 0L) continue
            val g = validated[i] ?: return null
            energy += ms.toDouble() * 10.0.pow((g - top) / 10.0)
        }
        if (energy.isNaN() || energy.isInfinite() || energy < 0.0) return null
        return EnergySample(countedMs, energy, validated)
    }

    private fun energyEffectiveMs(sample: EnergySample, effectiveMs: Long): Long =
        (sample.energyCounted * effectiveMs.toDouble() / sample.countedMs.toDouble())
            .roundToLong().coerceAtLeast(0L)

    /** First valid profile whose key/device/max index match the session and whose curve matches. */
    private fun matchingProfile(
        session: ListeningSession,
        curve: List<Double?>,
        profiles: List<VolumeCalibrationProfile>,
    ): VolumeCalibrationProfile? {
        val namedKey = VolumeCalibrationMath.deviceKey(session.volumeDeviceType, session.deviceName, allowName = true)
        val unnamedKey = VolumeCalibrationMath.deviceKey(session.volumeDeviceType, session.deviceName, allowName = false)
        for (p in profiles) {
            if (p.deviceType != session.volumeDeviceType) continue
            if (p.maxIndex != session.volumeMaxIndex) continue
            if (p.deviceKey != namedKey && p.deviceKey != unnamedKey) continue
            if (!VolumeCalibrationMath.profileIsValid(p)) continue
            if (!VolumeCalibrationMath.curvesMatch(p.gainDb, curve)) continue
            return p
        }
        return null
    }
}
