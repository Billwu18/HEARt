package com.tingke.listening

import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.ListeningGuidance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningGuidanceTest {
    private val minute = 60_000L

    private fun line(status: EstimateStatus? = EstimateStatus.COUNTING, mins: Int, threshold: Int = 60, enabled: Boolean = true, armed: Boolean = false) =
        ListeningGuidance.continuousGuidance(status, mins * minute, threshold, enabled, armed)

    @Test
    fun onlyShowsWhileActuallyCounting() {
        assertNull(ListeningGuidance.continuousGuidance(EstimateStatus.MEDIA_PAUSED, 10 * minute, 60, true, false))
        assertNull(ListeningGuidance.continuousGuidance(EstimateStatus.WAITING_FOR_HEADPHONES, 10 * minute, 60, true, false))
        assertNull(ListeningGuidance.continuousGuidance(EstimateStatus.COUNTING, 0L, 60, true, false))
        assertNull(ListeningGuidance.continuousGuidance(null, 10 * minute, 60, true, false))
    }

    @Test
    fun plainLanguageProgressAndNextAction() {
        assertEquals("已连续聆听 20 分钟 · 到 60 分钟提醒还有 40 分钟。", line(mins = 20))
        assertEquals("已连续聆听 56 分钟 · 距 60 分钟提醒尚有 4 分钟，可准备暂停。", line(mins = 56))
        assertEquals("已连续聆听 60 分钟 · 已达提醒阈值：暂停后可留出 30 秒空拍。", line(mins = 60))
        assertEquals("已连续聆听 75 分钟 · 已达提醒阈值：暂停后可留出 30 秒空拍。", line(mins = 75))
        assertEquals("空拍准备好了：暂停播放后自动开始 30 秒空拍。", line(mins = 60, armed = true))
    }

    @Test
    fun reminderDisabledStillSuggestsAGentleBufferButNeverMentionsThreshold() {
        val text = line(mins = 45, enabled = false)!!
        assertTrue(text.contains("休息 30 秒"))
        assertTrue(!text.contains("分钟提醒"))
        // A short continuous stretch is shown as 1 minute rather than "0 minutes".
        assertTrue(ListeningGuidance.continuousGuidance(EstimateStatus.COUNTING, 10_000L, 60, true, false)!!.startsWith("已连续聆听 1 分钟"))
        assertEquals("已连续聆听 1 分钟 · 休息 30 秒，缓解听觉疲劳。", ListeningGuidance.continuousGuidance(EstimateStatus.COUNTING, 10_000L, 60, false, false))
    }

    @Test
    fun usesClampedReminderThreshold() {
        // threshold 0 clamps to 5 minutes (LiveUpdatePolicy).
        assertEquals("已连续聆听 3 分钟 · 距 5 分钟提醒尚有 2 分钟，可准备暂停。", line(mins = 3, threshold = 0))
    }
}
