package com.tingke.listening.data

/**
 * v0.14.0 conversation-reference calibration (Flow A, experimental).
 *
 * The two bundled reference clips are locally synthesized speech (zh / en) normalized to
 * the same RMS digital level. The user listens through headphones and adjusts ONLY the
 * system media volume until the speech sounds like a calm friend talking from about one
 * metre away in a quiet room; that step becomes the subjective ≈65 dB SPL anchor.
 * This is not a measurement; ±15 dB or wider uncertainty remains. No raw audio is stored.
 */
object CalibrationReference {
    /** RMS digital level (dBFS) of both bundled reference clips after normalization. */
    const val RMS_DBFS = -23.0
    const val MAX_PLAYS = 20

    /**
     * Voice flow lets the user try from 10 % of the media steps up to 100 % so a headphone
     * that is very quiet at the classic 30–80 % steps can still reach a comfortable anchor.
     * The app never changes system volume itself; every change is a user volume-key press.
     */
    fun anchorRange(maxIndex: Int): IntRange? {
        if (maxIndex < 2 || maxIndex > VolumeCalibrationProfile.MAX_INDEX) return null
        val low = maxOf(1, maxIndex / 10)
        return low..maxIndex
    }

    fun isAnchorAllowed(maxIndex: Int, index: Int): Boolean =
        index in (anchorRange(maxIndex) ?: IntRange.EMPTY)
}
