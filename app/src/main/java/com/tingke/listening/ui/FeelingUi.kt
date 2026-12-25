package com.tingke.listening.ui

import com.tingke.listening.data.I18n

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tingke.listening.data.FeelingEstimate
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.MAX_FEELING_LEVEL
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.TingkeTime
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeType

/* ============================== Feeling helpers ============================== */

internal fun feelingLevelLabel(level: Int): String = when (level.coerceIn(0, MAX_FEELING_LEVEL)) {
    0 -> "无"
    1 -> "轻微"
    else -> "明显"
}

internal fun fmtWholeMinutes(mins: Int): String {
    if (mins < 1) return "不足 1 分钟"
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "$h 小时 $m 分" else "$mins 分钟"
}

/** Human-readable range for the experimental estimate; never dB, %, or a risk label. */
internal fun feelingRangeLabel(range: FeelingEstimate.Range): String {
    if (!range.widened) return TingkeTime.fmtShort(range.lowMs)
    val lowMin = FeelingEstimate.lowerDisplayMinutes(range.lowMs)
    val highMin = FeelingEstimate.upperDisplayMinutesCeil(range.highMs)
    return if (highMin < 60) {
        val lowLabel = if (lowMin < 1) "不足 1" else "$lowMin"
        "$lowLabel–$highMin 分钟当量"
    } else {
        "${TingkeTime.fmtShort(range.lowMs)}–${fmtWholeMinutes(highMin.toInt())}当量"
    }
}

/* ============================== Post-listening prompt ============================== */

/**
 * Shown after a counted stretch ended (media paused or headphones gone) for the most recent
 * closed session that has no feeling note yet. Purely optional and never blocks any action.
 */
@Composable
internal fun FeelingPromptCard(
    session: ListeningSession,
    onRecord: () -> Unit,
    onLater: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(TingkeDimens.InviteCorner),
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("feelingPrompt"),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("听后感 · 可选", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.onTertiaryContainer)
                Text(
                    "本次聆听已结束，请记录当前耳部感受。",
                    fontSize = TingkeType.BodySp,
                    lineHeight = TingkeType.BodyLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onTertiaryContainer,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
                Text(
                    "记录此时的耳鸣、耳闷与耳内不适，用于“听后感估算（试验）”；原始记录不会被修改。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineSp,
                    color = colors.onTertiaryContainer,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Button(
                    onClick = onRecord,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("recordFeeling"),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                ) {
                    Text("记录", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
                TextButton(
                    onClick = onLater,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("laterFeeling"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("稍后", fontSize = 12.sp, lineHeight = 18.sp, color = colors.onTertiaryContainer)
                }
            }
        }
    }
}

/* ============================== Feeling sheet ============================== */

@Composable
private fun SymptomScaleRow(
    label: String,
    hint: String,
    value: Int,
    onChange: (Int) -> Unit,
    tag: String,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.width(6.dp))
            Text(
                hint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        TingkeChoiceFlow(
            options = listOf(0, 1, 2),
            selected = value.coerceIn(0, 2),
            label = { feelingLevelLabel(it) },
            onSelect = onChange,
            testTag = { "$tag-$it" },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun FeelingSheetContent(
    state: com.tingke.listening.data.PersistedState,
    sessionId: String,
    onClose: () -> Unit,
    onOpenEvidence: () -> Unit,
    toast: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val session = state.sessions.firstOrNull { it.id == sessionId && it.endMs != null && it.effectiveMs > 0L }
    if (session == null) {
        SheetHeader("听后感", onClose)
        Spacer(Modifier.height(12.dp))
        SheetParagraph("该段记录不存在、仍在计时或已全部修正，暂时无法记录听后感。")
        SecondarySheetButton("关闭", onClick = onClose)
        return
    }
    val existing = state.feelings.firstOrNull { it.sessionId == sessionId }
    var ringing by remember(sessionId) { mutableIntStateOf(existing?.ringing ?: 0) }
    var muffled by remember(sessionId) { mutableIntStateOf(existing?.muffled ?: 0) }
    var fullness by remember(sessionId) { mutableIntStateOf(existing?.fullness ?: 0) }

    val preview = FeelingEstimate.forSession(
        session.effectiveMs,
        HearingFeeling("preview", sessionId, 0L, ringing, muffled, fullness),
    )
    val endLabel = session.endMs?.let { TingkeTime.hhmm(it) } ?: I18n.translate("现在")

    SheetHeader(if (existing != null) "修改听后感" else "本次聆听已结束，请记录当前耳部感受。", onClose)
    Spacer(Modifier.height(8.dp))
    Text(
        buildString {
            append("${TingkeTime.hhmm(session.startMs)}–$endLabel · ${I18n.translate(session.kind.label)}")
            session.deviceName?.let { append(" · $it") }
        },
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = colors.onSurfaceVariant,
    )
    Spacer(Modifier.height(6.dp))
    Text("请按当前实际感受填写，本项无标准答案。", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))

    SymptomScaleRow("耳鸣", "嗡鸣、响铃或“嘶”声", ringing, { ringing = it }, "feelingRinging")
    SymptomScaleRow("耳闷", "听觉像隔了一层，声音发闷", muffled, { muffled = it }, "feelingMuffled")
    SymptomScaleRow("耳内不适", "胀、痛、发紧", fullness, { fullness = it }, "feelingFullness")

    Spacer(Modifier.height(6.dp))
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("feelingPreview"),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("软件记录（原始估算）", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
            Text(TingkeTime.fmtShort(session.effectiveMs), fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(6.dp))
            Text("听后感估算（试验）", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
            Text(
                feelingRangeLabel(preview),
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.testTag("feelingPreviewValue"),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "症状分 ${preview.maxScore} / 6 → 上界 +${FeelingEstimate.upperIncreasePercent(preview.maxScore)}%（下界不变）",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }

    Spacer(Modifier.height(10.dp))
    PrimarySheetButton(if (existing != null) "更新听后感" else "保存听后感", onClick = {
        val changed = TingkeStore.setFeeling(session.id, ringing, muffled, fullness, System.currentTimeMillis())
        if (changed) {
            toast("听后感已保存。")
            onClose()
        } else {
            toast("该段记录已不可用，听后感未保存。")
        }
    })
    Spacer(Modifier.height(8.dp))
    SecondarySheetButton("取消", onClick = onClose)
    Spacer(Modifier.height(4.dp))
    TextButton(
        onClick = onOpenEvidence,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("feelingEvidenceLink"),
    ) {
        Text("依据与算法：听后感不是声剂量 ›", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = colors.primary)
    }
    SheetSmall("本项为主观感受记录，不构成诊断。若耳鸣、耳闷或听力变化持续存在或影响日常生活，请咨询专业人员。")
}

/* ============================== Evidence / model sheet ============================== */

@Composable
internal fun FeelingEvidenceSheetContent(onClose: () -> Unit) {
    SheetHeader("听后感如何影响估算？", onClose)
    Spacer(Modifier.height(12.dp))
    SheetParagraph("结论：现有文献不支持以耳部感受反推声剂量。耳鸣、耳闷或不适在噪声暴露后较为常见，但与当时的实际声压及听力变化并非一一对应，也不构成诊断。")
    SheetHeading("文献线索")
    SheetParagraph("• 151 名学生在休闲噪声暴露后，73.5% 报告短暂耳鸣，6.6% 报告持续耳鸣；耳鸣特征无法预测其会转为短暂还是持续（Degeest 等, 2014）。")
    SheetParagraph("• 在 294 名成人中，终身噪声暴露未能预测噪声环境下的言语识别、自评听力或耳鸣困扰；仅见年轻人群中耳鸣患病率等探索性关联（Shehabi 等, 2022）。")
    SheetParagraph("• 在 3,330 名军人的问卷中，自报暂时性听力下降较“噪声接触频率”更能预测耳鸣与听力主诉，可作为主观易感性的线索，但不构成声能量测量（Brungart 等, 2019）。")
    SheetParagraph("• 以耳道或仿真耳测量个人播放器首选音量时，不同方法所得结果存在差异；实际耳内声级须经测量获得，无法由手机音量档位或时长直接推出（Worthington 等, 2009）。")
    SheetHeading("听刻的实际算法（feeling-model v1）")
    SheetParagraph("1. 仅对已结算、有效时长大于 0 且已记录听后感的会话计算；下界始终为软件记录的有效时长，不因无症状而降低。\n2. 耳鸣、耳闷、耳内不适分别按 无=0 / 轻微=1 / 明显=2 计分，总分 0–6。\n3. 上界 = 下界 × (1 + min(50%, 10% × 总分))，向上取整至毫秒；如总分 3 则上界 +30%。\n4. 今天页以“X–Y 分钟当量”显示。该处理仅将不确定性向保守方向放宽，并非更精确的声剂量，亦非安全阈值。")
    SheetHeading("参考与边界")
    SheetParagraph("WHO/ITU-T H.870 的“声音额度”以 dBA、周时长与 Pa²h 表示（成人 80 dB/40 小时每周，儿童 75 dB/40 小时每周），前提是经校准的声压测量。本应用无麦克风或声压计；基于主观 1 kHz 锚点的估算 dB 仅为试验性参考，误差可达 ±15 dB 或更大，不显示剂量百分比或“安全/危险”结论。")
    SheetSmall("文献：Degeest 2014, Noise & Health（doi:10.4103/1463-1741.127850）；Shehabi 2022, Front Aging Neurosci（doi:10.3389/fnagi.2022.890010）；Brungart 2019, Trends Hear（PMID 31524086）；Worthington 2009, JASA（doi:10.1121/1.3125798）；WHO/ITU-T H.870 (2022)。\n本文为一般信息，不构成医疗建议。")
    Spacer(Modifier.height(12.dp))
    SecondarySheetButton("已了解", onClick = onClose)
}

@Composable
internal fun VolumeEvidenceSheetContent(onClose: () -> Unit) {
    SheetHeader("聆听与暴露怎么算？", onClose)
    Spacer(Modifier.height(12.dp))
    SheetParagraph("结论：实际聆听时长是主数字，始终按计时记录；暴露当量是试验性估算，不是实测耳内声压、声剂量或安全阈值。Android 只提供系统媒体音量档位与系统增益曲线；耳机灵敏度、佩戴贴合度、EQ/DRC 与系统或耳机自带的音量处理仍会改变实际响度。")
    SheetHeading("HEARt 聆听负荷与暴露（listening-load-model v3）")
    SheetParagraph("1. 计时中每秒记录当前系统媒体音量档位，按实际档位累计停留毫秒数。\n2. 有匹配有效校准（主观 1 kHz 交谈锚点≈65 dB SPL + 系统档位增益）时，用能量积分估算每段平均声压级：L̄ ≈ 锚点声级 + 10·log10[Σ(档位毫秒×10^((g(i)-g(锚点))/10)) / 计数时长]；并按该段能量折算声暴露（p_rms²×小时，Pa²h）。锚点来自主观对照，不是实测；显示整数 dB 并附 ±15 dB 或更大提示。\n3. 主数字是实际聆听时长（有效软件时长）；交谈当量 = Σ 有效时长 × 10^((L̄−65)/10)：以约 65 dB 交谈为 1×，每高 10 dB 能量×10；校准未匹配或旧数据按 1× 计入当量（不缩小时长，也不虚增当量）。\n4. 旧记录无逐档直方图、曲线不可用或路由变化时，不计算暴露当量/Pa²h，只保留实际计时；仅已校准段计入暴露，并标出覆盖的段数。")
    SheetHeading("可说明与不可说明的范围")
    SheetParagraph("可说明：在同一使用者、同一设备与同一副耳机下，交谈当量可反映高音量与长时长的叠加；匹配校准时给出带 ±15 dB 或更大不确定度的估算平均声压级与声暴露。\n不可说明：结果非实测耳内声压，非 NIOSH/WHO 剂量或安全额度，不能判断安全性、听力损伤或风险等级。无外部声压计时，系统档位与主观锚点均无法验证个体真实声压。")
    SheetSmall("校准只对匹配的耳机、路线与系统增益曲线有效；路线、耳机设置或曲线变化后应重新校准。本功能为试验性估算，不构成医疗或安全建议。")
    Spacer(Modifier.height(12.dp))
    SecondarySheetButton("已了解", onClick = onClose)
}
