package com.tingke.listening

import com.tingke.listening.data.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class I18nTest {

    @Before
    fun chineseDefault() = I18n.setLanguage("zh")

    @After
    fun restoreChinese() = I18n.setLanguage("zh")

    @Test
    fun chineseIsReturnedUntouched() {
        assertEquals("今天", I18n.translate("今天"))
        assertEquals("听刻 · 空拍中（自报）", I18n.translate("听刻 · 空拍中（自报）"))
        assertFalse(I18n.isEnglish())
    }

    @Test
    fun englishTranslatesStaticCopyAndUnknownTextFallsBack() {
        I18n.setLanguage("en")
        assertTrue(I18n.isEnglish())
        assertEquals("Today", I18n.translate("今天"))
        assertEquals("HEARt · On a break (self-reported)", I18n.translate("听刻 · 空拍中（自报）"))
        assertEquals("Under 1", I18n.translate("不足 1"))
        assertEquals("Mon", I18n.translate("周一"))
        assertEquals("Tingke-only-unknown", I18n.translate("Tingke-only-unknown"))
        // Language tag matching: zh-CN stays Chinese, any non-Chinese falls back to English.
        I18n.setLanguage("zh-CN")
        assertEquals("今天", I18n.translate("今天"))
        I18n.setLanguage("en-US")
        assertEquals("Today", I18n.translate("今天"))
    }

    @Test
    fun englishTranslatesInterpolatedCopyWithNumbersAndReorderedPlaceholders() {
        I18n.setLanguage("en")
        assertEquals("12 min", I18n.translate("12 分钟"))
        assertEquals("About 1 hr 20 min", I18n.translate("约 1 小时 20 分"))
        assertEquals("1h 20m", I18n.translate("1时20分"))
        assertEquals(
            "Break countdown: 27 s remaining. Tap to open HEARt; the break may be canceled at any time.",
            I18n.translate("空拍倒计时：还剩 27 秒。点按打开听刻，可随时取消。"),
        )
        assertEquals("Listened 60 min", I18n.translate("已听60分"))
        assertEquals("Break: 5 sec left", I18n.translate("空拍剩5秒"))
    }

    @Test
    fun nestedChineseValuesInsideTemplatesAreTranslatedRecursively() {
        I18n.setLanguage("en")
        // The outer template inserts a duration that itself comes from a template.
        assertEquals("Today 12 min", I18n.translate("今天 12 分钟"))
    }

    @Test
    fun weeklyLetterDynamicLinesTranslateWithNestedDurationsAndWeekdays() {
        I18n.setLanguage("en")
        assertEquals(
            "In the last 7 days, the day with the most software-recorded time is Sat (4 hr 7 min).",
            I18n.translate("最近 7 天中，软件记录时长最长的一天是周六（4 小时 7 分）。"),
        )
        assertEquals(
            "Headphones with the most recorded time in the last 7 days: WH-1000XM5 (2 sessions · 1 hr 5 min).",
            I18n.translate("最近 7 天累计记录时长最长的耳机：WH-1000XM5（2 段 · 1 小时 5 分）。"),
        )
        assertEquals(
            "Self-set time budget: 2 hr 0 min per week · last 7 days' recorded time is 120% of budget (over the budget)",
            I18n.translate("自设时间预算：每周 2 小时 0 分 · 最近 7 天已记录时长占预算的 120%（超过自设预算）").trim(),
        )
    }

    @Test
    fun energyExposureCopyTranslatesToEnglish() {
        I18n.setLanguage("en")
        assertEquals("Energy exposure (experimental)", I18n.translate("能量暴露当量（试验）"))
        assertEquals(
            "No volume samples yet; showing software-recorded time for now; not measured dB or a sound dose.",
            I18n.translate("暂无音量采样，暂按软件记录显示；非实测 dB 或声剂量。"),
        )
        assertEquals(
            "Calibrated 1/2 sessions · estimated average ≈ 68 dB SPL (±15 dB or more, experimental subjective-anchor estimate, not measured)",
            I18n.translate("已校准 1/2 段 · 估算平均约 68 dB SPL（±15 dB 或更大，主观锚点试验估算，非实测）"),
        )
    }

    @Test
    fun uiUxPassCopyTranslatesToEnglish() {
        I18n.setLanguage("en")
        assertEquals("Today shows a single main number", I18n.translate("今天页只显示一个主数字"))
        assertEquals("Experimental data folded inside the card", I18n.translate("卡片内可展开的试验数据"))
        assertEquals("Light", I18n.translate("浅色"))
        assertEquals("Selected", I18n.translate("已选中"))
        assertEquals("No record", I18n.translate("无记录"))
        assertEquals("12/23", I18n.translate("12月23日"))
        assertEquals("Light/dark mode and accent color", I18n.translate("深浅模式与重点色方案"))
        assertEquals("Expanded", I18n.translate("已展开"))
        assertEquals("Collapsed", I18n.translate("已折叠"))
    }

    @Test
    fun calibrationGroupingAndReferenceLanguageCopyTranslatesToEnglish() {
        I18n.setLanguage("en")
        assertEquals("Chinese", I18n.translate("中文"))
        assertEquals("English", I18n.translate("英语"))
        assertEquals("Reference voice language", I18n.translate("参考语音语言"))
        assertEquals("Calibration details", I18n.translate("校准详情"))
        assertEquals("Current headphones", I18n.translate("当前耳机"))
        assertEquals("View details", I18n.translate("查看详情"))
        assertEquals("Hide details", I18n.translate("收起详情"))
        assertEquals("Conversation reference", I18n.translate("对话参考"))
        assertEquals("1 kHz tone", I18n.translate("1 kHz 试听"))
        assertEquals("Grouped by device · 2 saved", I18n.translate("按设备收纳 · 共 2 副"))
        assertEquals(
            "Connect this headphone to recalibrate; the profile may still be viewed or deleted.",
            I18n.translate("连接这副耳机后才能重新校准；当前仍可查看或删除此档案。"),
        )
    }

    @Test
    fun v0172UxPassCopyTranslatesToEnglish() {
        I18n.setLanguage("en")
        assertEquals("Show notes", I18n.translate("查看说明"))
        assertEquals("Hide notes", I18n.translate("收起说明"))
        assertEquals(
            "Changes appearance only; records, estimates, and permissions are unaffected.",
            I18n.translate("仅改变界面外观，不影响记录、估算或权限。"),
        )
        assertEquals(
            "Off by default · invited 10 s after pausing, valid for 90 s",
            I18n.translate("默认关闭 · 暂停 10 秒后邀请，90 秒内有效"),
        )
        assertEquals(
            "Off by default · reminds at the threshold; one tap prepares a break",
            I18n.translate("默认关闭 · 达到阈值后提醒，点一下准备空拍"),
        )
        assertEquals(
            "Off by default · saves only the headphone name, never its address or MAC",
            I18n.translate("默认关闭 · 只保存耳机名称，不保存地址或 MAC"),
        )
        assertEquals(
            "Resumes after a restart if the notification is still allowed; interrupted time is not backfilled",
            I18n.translate("重启后若通知仍可见，自动恢复；不补记中断时段"),
        )
        assertEquals(
            "Off by default · asks when headphones connect while tracking is paused",
            I18n.translate("默认关闭 · 耳机连接且统计暂停时询问"),
        )
        assertEquals("No records today yet", I18n.translate("今日暂无记录"))
        assertEquals(
            "Start playback through headphones and the first estimate will appear here.",
            I18n.translate("开始播放并经耳机输出后，此处显示首段估算。"),
        )
        assertEquals(
            "Media playback is not paused",
            I18n.translate("不暂停媒体播放"),
        )
        assertEquals(
            "Resumes from now; paused time is not added back.",
            I18n.translate("从当前时刻继续，不补记暂停时段。"),
        )
        assertEquals(
            "Restarts from now; interrupted time is not added back.",
            I18n.translate("从当前时刻重新开始，不补记中断时段。"),
        )
        assertEquals(
            "Timing starts only after playback is actually paused. Exit at any time to continue listening.",
            I18n.translate("实际暂停播放后开始计时；需要继续聆听时可随时退出。"),
        )
        assertEquals(
            "Continuous reminders are optional and off by default; playback is never paused or resumed automatically.",
            I18n.translate("连续提醒为可选项，默认关闭；不自动暂停或续播。"),
        )
        assertTrue(
            I18n.translate("听刻主要估算耳机播放时长，可在用户暂停后提示留出 30 秒空拍，并每周生成一封信；预算与提醒为可选项。空拍邀请与连续提醒默认关闭。退出应用后统计继续进行；重启手机后，通知可见时自动恢复。")
                .startsWith("HEARt estimates headphone playback time"),
        )
    }

    @Test
    fun calendarPrefixAndWeeklySingularEnglishAreNatural() {
        I18n.setLanguage("en")
        // Calendar day card / Today experimental line: colon needs a following space in English.
        assertEquals(
            "Check-in estimate (experimental): No check-ins yet",
            I18n.translate("听后感估算（试验）：") + I18n.translate("暂无听后感记录"),
        )
        assertEquals(
            "Check-in estimate (experimental): 1 hr 0 min–1 hr 4 min equivalent",
            I18n.translate("听后感估算（试验）：") + "1 hr 0 min–1 hr 4 min equivalent",
        )
        // Weekly letter: one day must be singular; counts >= 2 keep the existing plural template.
        assertEquals(
            "Only 1 day in the last 7 days has a valid record. Accumulate several days before reviewing.",
            I18n.translate("最近 7 天仅 1 天有有效记录，建议积累数日后再回看。"),
        )
        assertEquals(
            "Only 2 days in the last 7 days have valid records. Accumulate several days before reviewing.",
            I18n.translate("最近 7 天仅 2 天有有效记录，建议积累数日后再回看。"),
        )
        // Chinese stays exactly as before (singular uses the same visible Chinese sentence).
        I18n.setLanguage("zh")
        assertEquals(
            "最近 7 天仅 1 天有有效记录，建议积累数日后再回看。",
            I18n.translate("最近 7 天仅 1 天有有效记录，建议积累数日后再回看。"),
        )
    }

    @Test
    fun shortenedHeroCopyAndHeatLegendKeepEnglishMappings() {
        I18n.setLanguage("en")
        assertEquals("Estimate only", I18n.translate("仅估算"))
        assertEquals("Estimated headphone playback time", I18n.translate("估算耳机播放时长"))
        assertEquals("Media playback is not paused", I18n.translate("不暂停媒体播放"))
        assertEquals(
            "Each date cell shows the day's “software-recorded” estimate; a stronger fill means longer. Select a date for details.",
            I18n.translate("日期格内显示当日“软件记录”的估算时长，底色越明显表示时长越长。选择日期可查看详情。"),
        )
    }

    @Test
    fun persistenceFailureBannerAndRetryButtonTranslateToEnglish() {
        I18n.setLanguage("en")
        assertEquals(
            "Your records haven't been saved yet. Keep the app open and try again.",
            I18n.translate("本机记录暂未成功保存。请保持应用开启并重试。"),
        )
        assertEquals("Retry", I18n.translate("重试"))
    }
}
