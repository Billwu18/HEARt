package com.tingke.listening.service

import com.tingke.listening.data.BreakRecord
import com.tingke.listening.data.EstimateStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Process-local observation of the foreground tracker. `status == null` means
 * the service is not running; the UI then shows "统计已暂停" or "统计中断"
 * depending on the persisted pause flag.
 */
object TrackingRuntime {
    val status: MutableStateFlow<EstimateStatus?> = MutableStateFlow(null)
    val invitePending: MutableStateFlow<Boolean> = MutableStateFlow(false)
    /** Non-null while a service-owned 30-second self-reported break is running (seconds left). */
    val breakRemainingSec: MutableStateFlow<Int?> = MutableStateFlow(null)
    /** Last completed break, for a short "撤销" receipt in the UI. */
    val breakCompleted: MutableStateFlow<BreakRecord?> = MutableStateFlow(null)
    /**
 * v0.15.0: the user tapped "留出空拍" at the continuous-listening reminder and the
     * service is waiting for real media pause before starting the 30 s break. Never true
     * while media keeps playing (no fake break).
     */
    val breakArmed: MutableStateFlow<Boolean> = MutableStateFlow(false)
}
