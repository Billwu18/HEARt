package com.tingke.listening.data

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * v0.7.0 experimental volume calibration profile for one headphone route.
 *
 * This is NOT an ear-level SPL measurement. It combines one subjective loudness anchor
 * (1 kHz tone matched to a reference: normal face-to-face conversation, treated as ~65 dB SPL)
 * with the platform's *system* gain curve (AudioManager.getStreamVolumeDb for the routed
 * device type). Absolute SPL is an engineering estimate with an explicit wide uncertainty;
 * relative gain/energy weights between steps of the same profile are more trustworthy.
 *
 * No address, MAC or raw audio is stored. `deviceKey` uses the output device type and,
 * only when the user has enabled device-name capture, the normalized product name.
 */
data class VolumeCalibrationProfile(
    val algoVersion: Int = ALGO_VERSION,
    val deviceKey: String,
    val label: String,
    val kind: HeadphoneKind,
    val deviceType: Int,
    val maxIndex: Int,
    val anchorIndex: Int,
    val anchorSplDb: Double = ANCHOR_CONVERSATION_SPL_DB,
    val anchorDigitalDbfs: Double,
    /** Size maxIndex+1. Index 0 is always null (mute). */
    val gainDb: List<Double?>,
    val toneHz: Int = TONE_HZ,
    val createdAtMs: Long,
    val anchorUncertaintyDb: Double = ANCHOR_UNCERTAINTY_DB,
    /**
     * v0.14.0: "tone_1k" (legacy fixed-volume 1 kHz matching) or "voice_ref" (the user
     * adjusts system volume while listening to the normalized conversation reference speech,
     * then locks that step; anchorDigitalDbfs is the reference asset's RMS dBFS).
     * Missing in old state/import files → default tone_1k, preserving old profiles.
     */
    val method: String = METHOD_TONE_1K,
) {
    val anchorGainDb: Double? get() = gainDb.getOrNull(anchorIndex)
    val isVoiceReference: Boolean get() = method == METHOD_VOICE_REF

    companion object {
        const val ALGO_VERSION = 1
        const val TONE_HZ = 1000
        const val ANCHOR_CONVERSATION_SPL_DB = 65.0
        const val ANCHOR_UNCERTAINTY_DB = 15.0
        const val MAX_PROFILES = 16
        const val MAX_INDEX = 1000
        const val METHOD_TONE_1K = "tone_1k"
        const val METHOD_VOICE_REF = "voice_ref"
    }
}

/** Pure calibration math, unit-testable without Android. */
object VolumeCalibrationMath {
    const val ANCHOR_SPL_DB = VolumeCalibrationProfile.ANCHOR_CONVERSATION_SPL_DB
    const val UNCERTAINTY_DB = VolumeCalibrationProfile.ANCHOR_UNCERTAINTY_DB

    /** Digital peak level of the 1 kHz test tone, in dBFS (20*log10(peak)). */
    /** Quiet but usually audible in a quiet room; avoids "nothing happens" at very low levels. */
    const val START_DBFS = -36
    const val MIN_DBFS = -60
    /**
     * v0.13.0: raised from -18 to -6 dBFS so low-sensitivity headphones can reach a
     * conversation-like loudness at the safe mid volume steps. It is still user-driven:
     * start at -36 dBFS, +3 dB steps only while tapping "Louder", never automatic.
     */
    const val MAX_DBFS = -6
    const val STEP_DB = 3
    const val TONE_DURATION_MS = 1500
    const val FADE_MS = 50
    const val SAMPLE_RATE_HZ = 48000
    const val MAX_TRIAL_PLAYS = 24

    const val ANCHOR_MIN_FRACTION = 0.30
    const val ANCHOR_MAX_FRACTION = 0.80
    const val MONOTONIC_TOLERANCE_DB = 0.1
    const val MIN_RANGE_DB = 6.0
    const val MAX_STEP_DB = 24.0
    const val MAX_ABS_GAIN_DB = 120.0

    fun normalizeName(raw: String?): String? {
        val cleaned = raw?.trim()?.replace(Regex("\\s+"), " ")?.take(48)?.lowercase()
        return cleaned?.takeIf { it.isNotEmpty() }
    }

    fun labelFor(rawName: String?, allowName: Boolean, kind: HeadphoneKind): String {
        val cleaned = rawName?.trim()?.replace(Regex("\\s+"), " ")?.take(80)
        return if (allowName && !cleaned.isNullOrEmpty()) cleaned else kind.label
    }

    /** Never includes an address/MAC; unnamed routes of the same type intentionally share one key. */
    fun deviceKey(deviceType: Int, rawName: String?, allowName: Boolean): String {
        val name = normalizeName(rawName)
        return "v1|$deviceType|" + if (allowName && name != null) name else "unnamed"
    }

    /** Only the safe middle of the media slider is used as the anchor (30–80 % of steps). */
    fun anchorIndexRange(maxIndex: Int): IntRange? {
        if (maxIndex < 2 || maxIndex > VolumeCalibrationProfile.MAX_INDEX) return null
        val lo = max(1, ceil(ANCHOR_MIN_FRACTION * maxIndex).toInt())
        val hi = min(maxIndex, floor(ANCHOR_MAX_FRACTION * maxIndex).toInt())
        return if (lo <= hi) lo..hi else null
    }

    /**
     * Validate a raw stream gain curve read from AudioManager.getStreamVolumeDb.
     * Returns the normalized curve (index 0 = null, indices 1..maxIndex finite) or null if
     * the platform/OEM curve is unusable. Never partially fits or fabricates missing points.
     */
    fun validateGainCurve(raw: List<Double?>, maxIndex: Int): List<Double?>? {
        if (maxIndex !in 2..VolumeCalibrationProfile.MAX_INDEX) return null
        if (raw.size != maxIndex + 1) return null
        val out = MutableList<Double?>(maxIndex + 1) { null }
        var previous: Double? = null
        var minimum = Double.POSITIVE_INFINITY
        for (i in 1..maxIndex) {
            val g = raw[i] ?: return null
            if (g.isNaN() || g.isInfinite() || abs(g) > MAX_ABS_GAIN_DB) return null
            if (previous != null) {
                if (g < previous!! - MONOTONIC_TOLERANCE_DB) return null
                if (g - previous!! > MAX_STEP_DB) return null
            }
            out[i] = g
            previous = g
            minimum = min(minimum, g)
        }
        val top = out[maxIndex] ?: return null
        if (top - minimum < MIN_RANGE_DB) return null
        return out
    }

    fun profileIsValid(p: VolumeCalibrationProfile): Boolean {
        if (p.algoVersion != VolumeCalibrationProfile.ALGO_VERSION) return false
        if (p.deviceKey.isBlank() || p.deviceKey.length > 200) return false
        if (p.label.isBlank() || p.label.length > 80) return false
        if (p.maxIndex !in 2..VolumeCalibrationProfile.MAX_INDEX) return false
        if (p.gainDb.size != p.maxIndex + 1 || p.gainDb[0] != null) return false
        if (p.anchorIndex !in 1..p.maxIndex) return false
        if (p.anchorSplDb.isNaN() || p.anchorSplDb.isInfinite() || p.anchorSplDb !in 0.0..140.0) return false
        if (p.anchorDigitalDbfs.isNaN() || p.anchorDigitalDbfs.isInfinite()) return false
        if (p.anchorDigitalDbfs < MIN_DBFS - 0.01 || p.anchorDigitalDbfs > MAX_DBFS + 0.01) return false
        if (p.anchorUncertaintyDb.isNaN() || p.anchorUncertaintyDb.isInfinite()) return false
        if (p.anchorUncertaintyDb !in 0.0..30.0) return false
        if (p.toneHz != VolumeCalibrationProfile.TONE_HZ) return false
        if (p.method != VolumeCalibrationProfile.METHOD_TONE_1K &&
            p.method != VolumeCalibrationProfile.METHOD_VOICE_REF
        ) return false
        if (p.createdAtMs <= 0L) return false
        // Re-use the same structural checks for gains 1..max (index 0 is already null).
        var previous: Double? = null
        var minimum = Double.POSITIVE_INFINITY
        for (i in 1..p.maxIndex) {
            val g = p.gainDb[i] ?: return false
            if (g.isNaN() || g.isInfinite() || abs(g) > MAX_ABS_GAIN_DB) return false
            if (previous != null) {
                if (g < previous!! - MONOTONIC_TOLERANCE_DB) return false
                if (g - previous!! > MAX_STEP_DB) return false
            }
            previous = g
            minimum = min(minimum, g)
        }
        val top = p.gainDb[p.maxIndex] ?: return false
        return top - minimum >= MIN_RANGE_DB
    }

    fun clampDigitalDbfs(value: Int): Int = value.coerceIn(MIN_DBFS, MAX_DBFS)

    /** @return estimate or null for mute / invalid profile / out-of-range index. */
    fun estimateSplDb(
        p: VolumeCalibrationProfile,
        index: Int,
        digitalDbfs: Double = p.anchorDigitalDbfs,
    ): Double? {
        if (!profileIsValid(p)) return null
        if (index !in 1..p.maxIndex) return null
        if (digitalDbfs.isNaN() || digitalDbfs.isInfinite()) return null
        val g = p.gainDb[index] ?: return null
        val a = p.gainDb[p.anchorIndex] ?: return null
        return p.anchorSplDb + (g - a) + (digitalDbfs - p.anchorDigitalDbfs)
    }

    /** Gain difference vs the anchor step at the same digital level. Null for mute/invalid. */
    fun gainDeltaDb(p: VolumeCalibrationProfile, index: Int): Double? {
        if (!profileIsValid(p) || index !in 1..p.maxIndex) return null
        val g = p.gainDb[index] ?: return null
        val a = p.gainDb[p.anchorIndex] ?: return null
        return g - a
    }

    /** Relative energy weight vs the anchor step: 10^(delta dB / 10). Mute = 0.0, invalid = null. */
    fun relativeWeight(p: VolumeCalibrationProfile, index: Int): Double? {
        if (!profileIsValid(p) || index !in 0..p.maxIndex) return null
        if (index == 0) return 0.0
        val delta = gainDeltaDb(p, index) ?: return null
        return 10.0.pow(delta / 10.0)
    }

    fun curvesMatch(stored: List<Double?>, current: List<Double?>): Boolean {
        if (stored.size != current.size) return false
        if (stored.isEmpty()) return true
        if (stored[0] != null || current[0] != null) return false
        for (i in 1 until stored.size) {
            val a = stored[i] ?: return false
            val b = current[i] ?: return false
            if (abs(a - b) > 0.15) return false
        }
        return true
    }

    fun percentForIndex(index: Int, maxIndex: Int): Int {
        if (maxIndex <= 0) return 0
        return ((index.toDouble() / maxIndex) * 100.0).roundToInt().coerceIn(0, 100)
    }

    /** Peak amplitude for a sine with the given peak level in dBFS. */
    fun peakAmplitudeForDbfs(dbfs: Int): Double = 10.0.pow(dbfs / 20.0)

    /** Estimated loudness text uses whole dB and always accompanies the ±15 dB uncertainty. */
    fun displayDb(value: Double): Int = value.roundToInt()
}

/** Pure 1 kHz PCM-16 mono waveform used by the calibration AudioTrack player. */
object CalibrationToneWave {
    const val SAMPLE_RATE_HZ = VolumeCalibrationMath.SAMPLE_RATE_HZ
    const val DURATION_MS = VolumeCalibrationMath.TONE_DURATION_MS
    const val FADE_MS = VolumeCalibrationMath.FADE_MS
    const val TONE_HZ = VolumeCalibrationProfile.TONE_HZ

    private val sampleCount = SAMPLE_RATE_HZ * DURATION_MS / 1000
    private val fadeSamples = SAMPLE_RATE_HZ * FADE_MS / 1000

    fun samples(peakDbfs: Int): ShortArray {
        val clamped = peakDbfs.coerceIn(VolumeCalibrationMath.MIN_DBFS, VolumeCalibrationMath.MAX_DBFS)
        val peak = VolumeCalibrationMath.peakAmplitudeForDbfs(clamped) * Short.MAX_VALUE
        val out = ShortArray(sampleCount)
        for (i in 0 until sampleCount) {
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i >= sampleCount - fadeSamples -> (sampleCount - 1 - i).toDouble() / fadeSamples
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val s = kotlin.math.sin(2.0 * Math.PI * TONE_HZ * i / SAMPLE_RATE_HZ) * peak * env
            out[i] = s.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
