package com.tingke.listening.data

/**
 * EXPERIMENTAL, deliberately simple, non-clinical heuristic (feeling-model v1).
 *
 * What the literature does NOT support: deriving sound energy / dose from ear sensations.
 * Tinnitus, muffled hearing or fullness after listening are common and non-specific, and
 * large studies show weak/inconsistent links between noise exposure and self-reported symptoms.
 *
 * What this model does instead: leave the software-recorded lower bound untouched and raise a
 * conservative upper bound only when the listener reports symptoms. The adjustment is additive
 * in severity, capped at +50 %, and is never displayed as dB, a "safe dose %", or a diagnosis.
 * The raw "software record" stays selectable and exports unchanged.
 */
object FeelingEstimate {

    const val MODEL_VERSION = 1
    const val MAX_SYMPTOM_SCORE = 6
    const val MAX_UPPER_INCREASE_PERCENT = 50

    data class Range(
        val lowMs: Long,
        val highMs: Long,
        val hasFeeling: Boolean,
        val maxScore: Int,
    ) {
        val hasAnyFeelingRecord: Boolean get() = hasFeeling
        val widened: Boolean get() = highMs > lowMs
    }

    /** 0 for no symptoms, then +10 percentage points per severity point, capped at +50 %. */
    fun upperIncreasePercent(score: Int): Int =
        (score.coerceIn(0, MAX_SYMPTOM_SCORE) * 10).coerceAtMost(MAX_UPPER_INCREASE_PERCENT)

    /** Conservative upper bound in milliseconds. Never below the raw baseline. */
    fun highBoundMs(baseMs: Long, score: Int): Long {
        val base = baseMs.coerceAtLeast(0L)
        val pct = upperIncreasePercent(score)
        if (pct == 0 || base == 0L) return base
        // ceil(base * pct / 100) without floating point drift.
        val extra = (base * pct + 99L) / 100L
        return base + extra
    }

    fun forSession(baseMs: Long, feeling: HearingFeeling?): Range {
        val base = baseMs.coerceAtLeast(0L)
        if (feeling == null) return Range(base, base, hasFeeling = false, maxScore = 0)
        val score = feeling.symptomScore.coerceIn(0, MAX_SYMPTOM_SCORE)
        return Range(base, highBoundMs(base, score), hasFeeling = true, maxScore = score)
    }

    fun forSessions(sessions: List<ListeningSession>, feelings: List<HearingFeeling>): Range {
        val bySession = feelings.associateBy { it.sessionId }
        var low = 0L
        var high = 0L
        var any = false
        var maxScore = 0
        for (session in sessions) {
            val feeling = bySession[session.id]
            val r = forSession(session.effectiveMs, feeling)
            low += r.lowMs
            high += r.highMs
            if (feeling != null) {
                any = true
                if (r.maxScore > maxScore) maxScore = r.maxScore
            }
        }
        return Range(low, high, any, maxScore)
    }

    /** Display minutes: lower bound rounded down, upper bound rounded up. */
    fun lowerDisplayMinutes(lowMs: Long): Long = TingkeTime.minutesOf(lowMs)

    fun upperDisplayMinutesCeil(highMs: Long): Long {
        val ms = highMs.coerceAtLeast(0L)
        return (ms + MINUTE_MS - 1L) / MINUTE_MS
    }
}
