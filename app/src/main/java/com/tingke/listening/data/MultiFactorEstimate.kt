package com.tingke.listening.data

/**
 * EXPERIMENTAL, deliberately transparent multi-factor "jointly weighted" estimate
 * (multi-factor-model v3). It is NOT a sound dose, dB, medical score, or calibrated
 * hearing-risk index.
 *
 * It brings the existing duration, system-media-volume and self-reported-feeling factors
 * together for ONE display mode rather than inventing new physical units:
 *
 *   low  = per session: VolumeEstimate.loadMsForSession(session, curves, profiles)
 *   high = low × (1 + min(50 %, 10 % × symptom score))     (per session, summed)
 *
 *  - effective software time is the baseline; it can only disappear if there is no counted session;
 *  - the lower bound is the conversation-anchored listening load: actual effective time
 *    for uncalibrated sessions; when a valid calibration matches it is at least actual time
 *    and grows by 10^(ΔdB/10) for loudness above the conversation anchor. The old linear
 *    volume-percent fallback is kept only in VolumeEstimate's diagnostic weightedMs value;
 *    it no longer shrinks the user-visible multi-factor estimate;
 *  - the feeling multiplier is the existing conservative 0..+50 % heuristic, applied only
 *    to a session that actually has a recorded feeling; missing feeling means 0 % (equal bounds).
 *
 * Because the multiplication is per session (with integer rounding exactly like the two
 * single-factor models), the total equals the sum of the corresponding per-session bounds.
 */
object MultiFactorEstimate {

    const val MODEL_VERSION = 3
    const val MAX_SYMPTOM_SCORE = FeelingEstimate.MAX_SYMPTOM_SCORE
    const val MAX_FEELING_UPPER_PERCENT = FeelingEstimate.MAX_UPPER_INCREASE_PERCENT

    data class Result(
        /** Sum of raw effective software time (the unweighted baseline). */
        val softwareMs: Long,
        /** Sum of per-session volume-weighted time; lower bound of the joint estimate. */
        val lowMs: Long,
        /** Volume-weighted time then raised conservatively by recorded feeling scores. */
        val highMs: Long,
        val sampledSessions: Int,
        val totalSessions: Int,
        val feelingSessions: Int,
        val maxScore: Int,
    ) {
        val hasVolumeSample: Boolean get() = sampledSessions > 0
        val hasFeeling: Boolean get() = feelingSessions > 0
        val widened: Boolean get() = highMs > lowMs
    }

    fun forSessions(
        sessions: List<ListeningSession>,
        feelings: List<HearingFeeling>,
        curves: Map<VolumeEstimate.GainCurveKey, List<Double?>> = emptyMap(),
        profiles: List<VolumeCalibrationProfile> = emptyList(),
    ): Result {
        val feelingBySession = feelings.associateBy { it.sessionId }
        var software = 0L
        var low = 0L
        var high = 0L
        var sampled = 0
        var total = 0
        var feelingSessions = 0
        var maxScore = 0
        for (session in sessions) {
            val base = session.effectiveMs
            if (base <= 0L) continue
            val volumeWeighted = VolumeEstimate.loadMsForSession(session, curves, profiles) ?: continue
            total += 1
            software += base
            if (VolumeEstimate.isEnergyUsable(session, curves) || session.avgVolumePercent != null) {
                sampled += 1
            }
            val feeling = feelingBySession[session.id]
            val score = feeling?.symptomScore?.coerceIn(0, MAX_SYMPTOM_SCORE) ?: 0
            low += volumeWeighted
            high += FeelingEstimate.highBoundMs(volumeWeighted, score)
            if (feeling != null) {
                feelingSessions += 1
                if (score > maxScore) maxScore = score
            }
        }
        return Result(
            softwareMs = software,
            lowMs = low,
            highMs = high,
            sampledSessions = sampled,
            totalSessions = total,
            feelingSessions = feelingSessions,
            maxScore = maxScore,
        )
    }

    /** Display minutes: lower bound down, upper bound up (same convention as feeling range). */
    fun lowDisplayMinutes(lowMs: Long): Long = TingkeTime.minutesOf(lowMs)

    fun highDisplayMinutesCeil(highMs: Long): Long {
        val ms = highMs.coerceAtLeast(0L)
        return (ms + MINUTE_MS - 1L) / MINUTE_MS
    }
}
