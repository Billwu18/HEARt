package com.tingke.listening.data

import kotlin.math.roundToInt
import java.util.Locale

/**
 * Pure presentation policy for the Today tab (2026-12-19 copy-tightening pass).
 *
 * The first screen keeps only a short state/mode line plus a persistent boundary tag.
 * Assumptions and the three estimation definitions live in the existing “计时规则” sheet.
 * These rules are pure so the priority and the exact wording can be unit-tested.
 */
object TodayPresentation {

    /** Persistent top-right boundary tag on the Hero card. */
const val BOUNDARY_TAG = "仅估算"

    /**
     * One-line-ish state description under the headline. Detailed assumptions, permissions
     * and "why ignored" rules stay in the Info sheet / Settings / Onboarding.
     */
    fun stateNote(status: EstimateStatus, notificationsEnabled: Boolean): String = when (status) {
        EstimateStatus.COUNTING -> "耳机已连接且正在播放媒体。"
        EstimateStatus.IDLE_HEADPHONES -> "耳机已连接，暂无媒体播放；连接本身不计入。"
        EstimateStatus.WAITING_FOR_HEADPHONES -> "未检测到耳机；连接并播放后开始估算。"
        EstimateStatus.AMBIGUOUS -> "检测到媒体播放，但无法确认经耳机输出；该时段未计入主数字。"
        EstimateStatus.MEDIA_PAUSED -> "暂停期间不计入；恢复后重新计时。"
        EstimateStatus.USER_PAUSED ->
            if (!notificationsEnabled) "通知权限不可用；授予通知权限后方可继续统计。"
            else "暂停期间不计入；继续后从当前时刻起计时。"
        EstimateStatus.INTERRUPTED ->
            if (!notificationsEnabled) "通知权限不可用；授予通知权限后方可重新开启统计。"
            else "统计服务未运行；恢复后从恢复时刻起计时，中断不补回。"
    }

    /**
     * Short secondary line for feeling-estimate mode. The full formula, scoring and
     * literature boundary stay in the Info sheet and the existing feeling-evidence sheet.
     * [rangeLabel] and [lowLabel] are already formatted by the UI helper.
     */
    fun feelingNote(
        showFeelingEstimate: Boolean,
        showVolumeEstimate: Boolean,
        hasFeeling: Boolean,
        widened: Boolean,
        lowLabel: String,
        rangeLabel: String,
    ): String? {
        if (!showFeelingEstimate || showVolumeEstimate) return null
        return when {
            hasFeeling && widened -> "软件记录 $lowLabel · 试验性相对指标，非声剂量。"
            hasFeeling -> "软件记录 $lowLabel · 暂无放宽；非声剂量。"
            else -> "暂无听后感记录，暂按软件记录显示；非声剂量。"
        }
    }

    /**
     * Short secondary line for the experimental energy/exposure mode. New records are
     * energy-weighted by their per-step duration histogram; records without a usable
     * histogram fall back to the legacy linear average-volume ratio. Full formula in Info.
     */
    fun volumeNote(
        showVolumeEstimate: Boolean,
        totalSessions: Int,
        hasSample: Boolean,
        softwareLabel: String,
        equivalentLabel: String? = null,
    ): String? {
        if (!showVolumeEstimate) return null
        return when {
            totalSessions == 0 -> "暂无计入时段。"
            !hasSample -> "暂无音量采样，当前只显示实际计时；未计算暴露当量。"
            equivalentLabel == null -> "软件记录 $softwareLabel · 尚未匹配有效校准，当前只记录实际聆听时长；未计算暴露当量。"
            else -> "软件记录 $softwareLabel · 交谈当量 ≈ $equivalentLabel（按已校准段估算；试验性，非实测声剂量）。"
        }
    }

    /**
     * Optional absolute-SPL estimate line for the experimental volume/exposure mode.
     * Only shown when at least one counted session had a matching, valid calibration profile
     * and a valid gain curve. The value is anchored to the subjective 1 kHz conversation
     * reference, never a measurement; display rounds to whole dB and keeps the uncertainty.
     */
    fun exposureNote(
        showVolumeEstimate: Boolean,
        calibratedSessions: Int,
        totalSessions: Int,
        estimatedAverageSplDb: Double?,
        estimatedExposurePa2h: Double? = null,
    ): String? {
        if (!showVolumeEstimate || calibratedSessions <= 0 || totalSessions <= 0) return null
        val db = estimatedAverageSplDb?.takeIf { it.isFinite() } ?: return null
        val pa2h = estimatedExposurePa2h?.takeIf { it.isFinite() && it > 0.0 }
        if (pa2h != null) {
            val paText = String.format(Locale.US, "%.4g", pa2h)
            return "已校准 $calibratedSessions/$totalSessions 段 · 估算平均约 ${db.roundToInt()} dB SPL · 估算声暴露约 $paText Pa²h（±15 dB 或更大，主观锚点试验估算，非实测）"
        }
        return "已校准 $calibratedSessions/$totalSessions 段 · 估算平均约 ${db.roundToInt()} dB SPL（±15 dB 或更大，主观锚点试验估算，非实测）"
    }

    /**
     * Short secondary line for the experimental multi-factor "jointly weighted" mode.
     * The complete formula (volume weight, feeling multiplier, fallbacks per session) lives in
     * the Info sheet; this is only the Today-card explanation and bound label.
     */
    fun multiFactorNote(
        showMultiFactorEstimate: Boolean,
        totalSessions: Int,
        hasVolumeSample: Boolean,
        hasFeeling: Boolean,
        softwareLabel: String,
        rangeLabel: String,
    ): String? {
        if (!showMultiFactorEstimate) return null
        return when {
            totalSessions == 0 -> "暂无计入时段。"
            !hasVolumeSample && !hasFeeling -> "暂无音量或听后感样本，暂按软件记录显示；非实测 dB 或声剂量。"
            else -> "软件记录 $softwareLabel · 试验性相对指标，非实测 dB 或声剂量。"
        }
    }

    /**
     * Single optional-card slot on Today: while the break invitation is visible it owns the
     * slot; the feeling prompt waits (not dismissed, not lost) and can appear after the
     * invitation is resolved/hidden in the next recomposition.
     */
    fun shouldShowFeelingPrompt(
        inviteVisible: Boolean,
        pendingSessionId: String?,
        dismissedFor: String?,
    ): Boolean = !inviteVisible && pendingSessionId != null && pendingSessionId != dismissedFor
}
