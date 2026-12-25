package com.tingke.listening.audio

import com.tingke.listening.data.AudioObservation
import com.tingke.listening.data.Estimator
import com.tingke.listening.data.EstimateStatus

/**
 * In-process gate for the calibration test tone / v0.14.0 conversation-reference speech.
 *
 * v0.10.1 fix: the 1 kHz calibration tone is played with USAGE_MEDIA + CONTENT_TYPE_MUSIC
 * through the headphone route, so without this gate the tracker counted the 1.5 s test tone
 * as listening (and could show "Calibrated 3/3 sessions" including calibration samples).
 *
 * While a tone is actually playing, [active] is true in this app's single process:
 *  - TrackingService treats the observation as not playing media (status freezes / pauses);
 *  - it does not attribute the ending interval to a COUNTING session while the gate is active.
 * The gate is cleared by CalibrationTonePlayer.stop()/release() and on a play failure.
 * It is deliberately in-memory only (no storage, no permissions, no cross-app effect).
 */
object CalibrationToneGate {
    @Volatile
    var active: Boolean = false

    /** Return an observation with playback suppressed while the calibration tone owns the output. */
    fun effective(observation: AudioObservation): AudioObservation {
        return if (active) observation.copy(musicActive = false) else observation
    }

    /**
     * Convenience for tests/documentation: the status a fresh pause state takes while the
     * tone is active. This is not used by TrackingService (it still applies its normal
     * pause-grace state machine); it just documents the expected suppression behavior.
     */
    fun effectiveStatus(observation: AudioObservation, previous: EstimateStatus? = null): EstimateStatus {
        return Estimator.nextStatus(previous, effective(observation), positiveStreak = 0).first
    }
}
