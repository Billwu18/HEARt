package com.tingke.listening.data

/**
 * v0.16.0: one plain-language line for the Today hero while listening is actually COUNTING.
 * Replaces the four selectable "display modes" as the lead message: actual minutes + one
 * concrete next action (prepare / take a 30-second break), instead of several experimental
 * numbers and caveats competing for attention.
 */
object ListeningGuidance {
    fun continuousGuidance(
        status: EstimateStatus?,
        continuousMs: Long,
        thresholdMinutes: Int,
        reminderEnabled: Boolean,
        armed: Boolean,
    ): String? {
        if (status != EstimateStatus.COUNTING || continuousMs <= 0L) return null
        val mins = (continuousMs / 60_000L).coerceAtLeast(1L)
        if (armed) return "空拍准备好了：暂停播放后自动开始 30 秒空拍。"
        if (!reminderEnabled) return "已连续聆听 $mins 分钟 · 休息 30 秒，缓解听觉疲劳。"
        val thresholdMs = LiveUpdatePolicy.thresholdMs(thresholdMinutes)
        val limitMin = (thresholdMs / 60_000L).toInt()
        val remaining = thresholdMs - continuousMs
        if (remaining <= 0L) return "已连续聆听 $mins 分钟 · 已达提醒阈值：暂停后可留出 30 秒空拍。"
        val remainingMin = ((remaining + 59_999L) / 60_000L).coerceAtLeast(1L)
        return if (remaining <= LiveUpdatePolicy.PREWARN_WINDOW_MS) {
            "已连续聆听 $mins 分钟 · 距 $limitMin 分钟提醒尚有 $remainingMin 分钟，可准备暂停。"
        } else {
            "已连续聆听 $mins 分钟 · 到 $limitMin 分钟提醒还有 $remainingMin 分钟。"
        }
    }
}
