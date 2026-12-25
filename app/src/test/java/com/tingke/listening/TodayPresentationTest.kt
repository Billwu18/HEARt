package com.tingke.listening

import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.TodayPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayPresentationTest {

    @Test
    fun boundaryTagIsPersistentAndShort() {
        assertEquals("仅估算", TodayPresentation.BOUNDARY_TAG)
        assertTrue(TodayPresentation.BOUNDARY_TAG.length <= 12)
    }

    @Test
    fun stateNotesCoverAllSevenStatusesAndStayShort() {
        val notes = EstimateStatus.entries.associateWith {
            TodayPresentation.stateNote(it, notificationsEnabled = true)
        }
        assertEquals(7, notes.size)
        assertEquals("耳机已连接且正在播放媒体。", notes[EstimateStatus.COUNTING])
        assertEquals("耳机已连接，暂无媒体播放；连接本身不计入。", notes[EstimateStatus.IDLE_HEADPHONES])
        assertEquals("未检测到耳机；连接并播放后开始估算。", notes[EstimateStatus.WAITING_FOR_HEADPHONES])
        assertEquals("检测到媒体播放，但无法确认经耳机输出；该时段未计入主数字。", notes[EstimateStatus.AMBIGUOUS])
        assertEquals("暂停期间不计入；恢复后重新计时。", notes[EstimateStatus.MEDIA_PAUSED])
        assertEquals("暂停期间不计入；继续后从当前时刻起计时。", notes[EstimateStatus.USER_PAUSED])
        assertEquals("统计服务未运行；恢复后从恢复时刻起计时，中断不补回。", notes[EstimateStatus.INTERRUPTED])
        assertTrue(notes.values.all { it.length <= 30 })
        assertTrue(notes.values.none { it.contains("单一候选输出") || it.contains("无竞争外接输出") })
    }

    @Test
    fun stateNotesUseConcisePermissionVariants() {
        assertEquals(
            "通知权限不可用；授予通知权限后方可继续统计。",
            TodayPresentation.stateNote(EstimateStatus.USER_PAUSED, notificationsEnabled = false),
        )
        assertEquals(
            "通知权限不可用；授予通知权限后方可重新开启统计。",
            TodayPresentation.stateNote(EstimateStatus.INTERRUPTED, notificationsEnabled = false),
        )
        assertEquals(
            TodayPresentation.stateNote(EstimateStatus.COUNTING, true),
            TodayPresentation.stateNote(EstimateStatus.COUNTING, false),
        )
    }

    @Test
    fun feelingNoteOnlyAppliesToFeelingModeAndIsShort() {
        assertNull(TodayPresentation.feelingNote(false, false, true, true, "2 分钟", "2–3 分钟当量"))
        assertNull(TodayPresentation.feelingNote(true, true, true, true, "2 分钟", "2–3 分钟当量"))
        assertEquals(
            "软件记录 2 分钟 · 试验性相对指标，非声剂量。",
            TodayPresentation.feelingNote(true, false, hasFeeling = true, widened = true, lowLabel = "2 分钟", rangeLabel = "2–3 分钟当量"),
        )
        assertEquals(
            "软件记录 2 分钟 · 暂无放宽；非声剂量。",
            TodayPresentation.feelingNote(true, false, hasFeeling = true, widened = false, lowLabel = "2 分钟", rangeLabel = "2 分钟"),
        )
        assertEquals(
            "暂无听后感记录，暂按软件记录显示；非声剂量。",
            TodayPresentation.feelingNote(true, false, hasFeeling = false, widened = false, lowLabel = "2 分钟", rangeLabel = "2 分钟"),
        )
    }

    @Test
    fun volumeNoteOnlyAppliesToVolumeModeAndNamesTheBoundary() {
        assertNull(TodayPresentation.volumeNote(false, 1, true, "2 分钟", "1 分钟"))
        assertEquals("暂无计入时段。", TodayPresentation.volumeNote(true, 0, false, "不足 1 分钟", "不足 1 分钟"))
        assertEquals(
            "暂无音量采样，当前只显示实际计时；未计算暴露当量。",
            TodayPresentation.volumeNote(true, 1, hasSample = false, softwareLabel = "2 分钟", equivalentLabel = null),
        )
        assertEquals(
            "软件记录 2 分钟 · 尚未匹配有效校准，当前只记录实际聆听时长；未计算暴露当量。",
            TodayPresentation.volumeNote(true, 1, hasSample = true, softwareLabel = "2 分钟", equivalentLabel = null),
        )
        assertEquals(
            "软件记录 2 分钟 · 交谈当量 ≈ 3 分钟（按已校准段估算；试验性，非实测声剂量）。",
            TodayPresentation.volumeNote(true, 1, hasSample = true, softwareLabel = "2 分钟", equivalentLabel = "3 分钟"),
        )
        assertNull(TodayPresentation.exposureNote(false, 1, 2, 68.2))
        assertNull(TodayPresentation.exposureNote(true, 0, 2, 68.2))
        assertNull(TodayPresentation.exposureNote(true, 1, 2, null))
        assertEquals(
            "已校准 1/2 段 · 估算平均约 68 dB SPL（±15 dB 或更大，主观锚点试验估算，非实测）",
            TodayPresentation.exposureNote(true, 1, 2, 68.2),
        )
        assertEquals(
            "已校准 1/2 段 · 估算平均约 68 dB SPL · 估算声暴露约 0.001265 Pa²h（±15 dB 或更大，主观锚点试验估算，非实测）",
            TodayPresentation.exposureNote(true, 1, 2, 68.2, 0.001265),
        )
    }

    @Test
    fun optionalCardSlotGivesInvitePriorityWithoutLosingPendingPrompt() {
        assertFalse(TodayPresentation.shouldShowFeelingPrompt(inviteVisible = true, pendingSessionId = "s1", dismissedFor = null))
        assertFalse(TodayPresentation.shouldShowFeelingPrompt(inviteVisible = true, pendingSessionId = "s1", dismissedFor = "s1"))
        assertTrue(TodayPresentation.shouldShowFeelingPrompt(inviteVisible = false, pendingSessionId = "s1", dismissedFor = null))
        assertFalse(TodayPresentation.shouldShowFeelingPrompt(inviteVisible = false, pendingSessionId = "s1", dismissedFor = "s1"))
        assertFalse(TodayPresentation.shouldShowFeelingPrompt(inviteVisible = false, pendingSessionId = null, dismissedFor = null))
        // Dismissal is scoped to one session: a later pending session can still show.
        assertTrue(TodayPresentation.shouldShowFeelingPrompt(inviteVisible = false, pendingSessionId = "s2", dismissedFor = "s1"))
    }

    @Test
    fun multiFactorNoteOnlyAppliesToItsModeAndNamesTheBoundary() {
        assertNull(
            TodayPresentation.multiFactorNote(false, 1, true, true, "2 分钟", "1–2 分钟当量")
        )
        assertEquals(
            "暂无计入时段。",
            TodayPresentation.multiFactorNote(true, 0, false, false, "不足 1 分钟", "不足 1 分钟"),
        )
        assertEquals(
            "暂无音量或听后感样本，暂按软件记录显示；非实测 dB 或声剂量。",
            TodayPresentation.multiFactorNote(true, 1, false, false, "2 分钟", "2 分钟"),
        )
        assertEquals(
            "软件记录 2 分钟 · 试验性相对指标，非实测 dB 或声剂量。",
            TodayPresentation.multiFactorNote(true, 1, true, true, "2 分钟", "1–2 分钟当量"),
        )
    }
}
