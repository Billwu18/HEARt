package com.tingke.listening.data

import android.media.AudioManager

/**
 * Reads the platform's *system* STREAM_MUSIC gain curves for the device types / max indices
 * needed by sessions that carry a volume histogram.
 *
 * Only keys structurally needed by a session are read (non-empty `volumeStepMs`,
 * `volumeMaxIndex` in 2..1000, `volumeDeviceType` > 0); duplicates collapse to one read.
 * A curve is `[null, g(1), ..., g(max)]` as validated by
 * [VolumeCalibrationMath.validateGainCurve]; keys whose curve cannot be read or fails
 * validation are skipped, so those sessions keep the legacy linear estimate.
 */
object AudioGainCurves {

    fun load(
        audioManager: AudioManager,
        sessions: List<ListeningSession>,
    ): Map<VolumeEstimate.GainCurveKey, List<Double?>> {
        return try {
            val keys = LinkedHashSet<VolumeEstimate.GainCurveKey>()
            for (session in sessions) {
                if (session.volumeStepMs.isEmpty()) continue
                val max = session.volumeMaxIndex
                if (max !in 2..VolumeCalibrationProfile.MAX_INDEX) continue
                val deviceType = session.volumeDeviceType
                if (deviceType <= 0) continue
                keys.add(VolumeEstimate.GainCurveKey(deviceType, max))
            }
            val out = LinkedHashMap<VolumeEstimate.GainCurveKey, List<Double?>>()
            for (key in keys) {
                try {
                    val raw = ArrayList<Double?>(key.maxIndex + 1)
                    raw.add(null) // step 0 is mute and never gets a gain
                    for (i in 1..key.maxIndex) {
                        raw.add(
                            audioManager.getStreamVolumeDb(
                                AudioManager.STREAM_MUSIC,
                                i,
                                key.deviceType,
                            ).toDouble(),
                        )
                    }
                    val curve = VolumeCalibrationMath.validateGainCurve(raw, key.maxIndex) ?: continue
                    out[key] = curve
                } catch (e: Exception) {
                    // Skip this key only; other routes/max indices stay independent.
                }
            }
            out
        } catch (e: Exception) {
            emptyMap()
        }
    }
}
