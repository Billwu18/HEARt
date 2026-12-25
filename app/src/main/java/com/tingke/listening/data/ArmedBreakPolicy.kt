package com.tingke.listening.data

/**
 * v0.15.0 "到点一键，暂停即空拍".
 *
 * Tapping "留出空拍" at the continuous-listening reminder arms a break; it must NOT start
 * while media keeps playing. The 30 s self-reported break starts only on the first real
 * MEDIA_PAUSED tick. If the user never pauses within 2 minutes, silently disarm and
 * acknowledge this continuous-reminder stretch (no fake break, no repeated nag).
 */
object ArmedBreakPolicy {
    const val TIMEOUT_MS = 120_000L

    enum class TickAction { KEEP, START_BREAK, DISARM, DISARM_ACK }

    fun onTick(
        armedSinceMono: Long?,
        nowMono: Long,
        status: EstimateStatus?,
        breakActive: Boolean,
    ): TickAction {
        if (armedSinceMono == null || breakActive) return TickAction.KEEP
        if (status == EstimateStatus.MEDIA_PAUSED) return TickAction.START_BREAK
        val age = (nowMono - armedSinceMono).coerceAtLeast(0L)
        if (status != EstimateStatus.COUNTING || age >= TIMEOUT_MS) {
            return if (age >= TIMEOUT_MS) TickAction.DISARM_ACK else TickAction.DISARM
        }
        return TickAction.KEEP
    }

    fun canArm(
        status: EstimateStatus?,
        liveUpdateEnabled: Boolean,
        continuousMs: Long,
        thresholdMinutes: Int,
        acknowledged: Boolean,
        armed: Boolean,
        breakActive: Boolean,
    ): Boolean = status == EstimateStatus.COUNTING &&
        liveUpdateEnabled &&
        !acknowledged &&
        !armed &&
        !breakActive &&
        continuousMs >= LiveUpdatePolicy.thresholdMs(thresholdMinutes)
}
