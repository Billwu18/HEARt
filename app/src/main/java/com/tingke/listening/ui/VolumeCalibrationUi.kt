package com.tingke.listening.ui

import com.tingke.listening.data.I18n

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tingke.listening.R
import com.tingke.listening.audio.CalibrationAudio
import com.tingke.listening.audio.CalibrationReferencePlayer
import com.tingke.listening.audio.CalibrationRoute
import com.tingke.listening.audio.CalibrationTonePlayer
import com.tingke.listening.data.CalibrationReference
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.VolumeCalibrationMath
import com.tingke.listening.data.VolumeCalibrationProfile
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeMotion
import com.tingke.listening.ui.theme.TingkeType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val CAL_TAG = "volumeCalibration"

/**
 * v0.7.0 experimental volume calibration page.
 *
 * One subjective anchor (1 kHz tone matched to normal face-to-face conversation, treated as
 * ~65 dB SPL) + the platform's per-step gain curve gives an approximate table for every media
 * volume step of the current headphone. Absolute SPL is labelled as a low-confidence
 * engineering estimate (±15 dB); the relative energy weight is the more defensible number.
 * Existing Today/Hero estimates and the old volume-weighted mode are deliberately unchanged.
 */
@Composable
internal fun VolumeCalibrationPage(state: PersistedState) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val allowNames = state.captureDeviceNames
    val allowNamesLatest = rememberUpdatedState(allowNames)
    val player = remember { CalibrationTonePlayer(context) }
    val referencePlayer = remember { CalibrationReferencePlayer(context) }

    var route by remember { mutableStateOf<CalibrationRoute?>(null) }
    var mediaVolume by remember { mutableStateOf(CalibrationAudio.readMediaVolume(context)) }
    var curve by remember { mutableStateOf<List<Double?>?>(null) }
    var attemptRoute by remember { mutableStateOf<CalibrationRoute?>(null) }
    var attemptVolume by remember { mutableStateOf(CalibrationAudio.readMediaVolume(context)) }
    var attemptCurve by remember { mutableStateOf<List<Double?>?>(null) }

    var safetyAccepted by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf("auto") } // auto / overview / setup / trial
    var levelDb by rememberSaveable { mutableIntStateOf(VolumeCalibrationMath.START_DBFS) }
    var playsUsed by rememberSaveable { mutableIntStateOf(0) }
    var upperLimitConfirmed by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var referencePlaying by remember { mutableStateOf(false) }
    var referencePlays by rememberSaveable { mutableIntStateOf(0) }
    var referenceLang by rememberSaveable { mutableStateOf(if (I18n.isEnglish()) "en" else "zh") }
    val referenceResource = if (referenceLang == "en") R.raw.calibration_reference_en else R.raw.calibration_reference_zh
    var preview by remember { mutableStateOf<VolumeCalibrationProfile?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var showTech by remember { mutableStateOf(false) }
    var pendingDeleteKey by remember { mutableStateOf<String?>(null) }
    var expandedCalibrationKey by rememberSaveable { mutableStateOf<String?>(null) }

    fun stopTone() {
        player.stop()
        playing = false
    }

    fun stopReference() {
        referencePlayer.stop()
        referencePlaying = false
    }

    fun stopAllAudio() {
        stopTone()
        stopReference()
    }

    fun clearAttempt() {
        attemptRoute = null
        attemptCurve = null
        preview = null
    }

    fun playToneAt(targetLevel: Int) {
        if (playsUsed >= VolumeCalibrationMath.MAX_TRIAL_PLAYS) {
            message = "本轮试听次数已用完。请先休息；如果仍听不清，请降低系统媒体音量，稍后再重新开始，不要长时间反复试听。"
            return
        }
        val ok = player.play(targetLevel) { playing = false }
        if (ok) {
            playing = true
            playsUsed += 1
            message = null
        } else {
            message = "无法播放测试音。请确认已连接耳机、媒体音量未静音，并暂停正在播放的其他音乐或视频后重试。"
        }
    }

    fun playReference() {
        if (referencePlaying) {
            stopReference()
            return
        }
        if (referencePlays >= CalibrationReference.MAX_PLAYS) {
            message = "本轮参考声试听次数已用完。请先休息；稍后可重新开始，不要长时间反复试听。"
            return
        }
        stopTone()
        val ok = referencePlayer.play(referenceResource) { referencePlaying = false }
        if (ok) {
            referencePlaying = true
            referencePlays += 1
            message = null
        } else {
            referencePlaying = false
            message = "无法播放对话参考。请确认已连接耳机、媒体音量未静音，并暂停正在播放的其他音乐或视频后重试。"
        }
    }

    fun beginVoiceAttempt() {
        val r = route
        val c = curve
        if (r == null || c == null) {
            message = "暂时无法读取可靠的设备增益曲线，不能进行校准。"
            return
        }
        if (!CalibrationReference.isAnchorAllowed(mediaVolume.maxIndex, mediaVolume.index)) {
            message = null
            mode = "setup"
            return
        }
        stopAllAudio()
        attemptRoute = r
        attemptVolume = mediaVolume
        attemptCurve = c
        referencePlays = 0
        upperLimitConfirmed = false
        preview = null
        message = null
        mode = "voice"
    }

    fun beginAttempt() {
        val r = route
        val c = curve
        val range = VolumeCalibrationMath.anchorIndexRange(mediaVolume.maxIndex)
        if (r == null || c == null) {
            message = "暂时无法读取可靠的设备增益曲线，不能进行校准。"
            return
        }
        if (range == null || mediaVolume.index !in range) {
            message = null
            mode = "setup"
            return
        }
        attemptRoute = r
        attemptVolume = mediaVolume
        attemptCurve = c
        levelDb = VolumeCalibrationMath.START_DBFS
        playsUsed = 0
        upperLimitConfirmed = false
        preview = null
        message = null
        mode = "trial"
        stopTone()
    }

    LaunchedEffect(Unit) {
        while (true) {
            val newRoute = CalibrationAudio.detectRoute(context, allowNamesLatest.value)
            val newVolume = CalibrationAudio.readMediaVolume(context)
            val newCurve = if (newRoute != null && newVolume.maxIndex >= 2) {
                CalibrationAudio.readGainCurve(context, newRoute.deviceType, newVolume.maxIndex)
            } else {
                null
            }
            val activeAttempt = attemptRoute
            if (activeAttempt != null) {
                val volumeChanged = if (mode == "voice") false else (
                    newVolume.index != attemptVolume.index ||
                        newVolume.maxIndex != attemptVolume.maxIndex
                    )
                val changed = newRoute?.key != activeAttempt.key ||
                    newRoute?.deviceType != activeAttempt.deviceType ||
                    volumeChanged ||
                    newCurve != attemptCurve
                if (changed) {
                    stopAllAudio()
                    clearAttempt()
                    mode = "overview"
                    message = "设备或系统媒体音量已发生变化，本次试听已取消，请重新开始。"
                }
            }
            if (newRoute?.key != route?.key || newRoute?.deviceType != route?.deviceType ||
                newVolume != mediaVolume || newCurve != curve
            ) {
                route = newRoute
                mediaVolume = newVolume
                curve = newCurve
            }
            delay(600)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
            referencePlayer.release()
        }
    }

    val storedForKey = route?.let { r -> state.volumeCalibrations.firstOrNull { it.deviceKey == r.key } }
    val savedProfile = storedForKey?.takeIf { p ->
        route != null && curve != null && p.maxIndex == mediaVolume.maxIndex &&
            VolumeCalibrationMath.curvesMatch(p.gainDb, curve!!)
    }
    val staleProfile = storedForKey != null && savedProfile == null
    val effectiveMode = when (mode) {
        "setup", "trial", "voice", "overview" -> mode
        else -> if (savedProfile != null) "overview" else "setup"
    }

    Column(Modifier.fillMaxWidth().testTag(CAL_TAG)) {
        Surface(
            shape = RoundedCornerShape(TingkeDimens.CalendarCellCorner),
            color = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("安全提示", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "本页为工程估算，不是声级计或医疗检测，不构成安全保证。请先从中低音量开始；若出现耳痛、耳鸣、头晕或其他不适，应立即停止。旧版 1 kHz 流程保持系统音量固定，仅调节测试音；语音速配由用户手动调节系统音量至正常交谈响度，应用不会自动提高。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (message != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    message!!,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("calibrationMessage"),
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (route == null) {
            CalibrationNote(
                title = "未检测到耳机",
                body = "请先连接要校准的耳机（蓝牙、有线或 USB 耳机），并确认媒体声音从耳机而不是手机扬声器输出。手机扬声器不参与校准。连接后返回本页，会自动重新检测。",
            )
            Spacer(Modifier.height(TingkeDimens.SectionGap))
            SavedCalibrationsSection(
                profiles = state.volumeCalibrations,
                currentDeviceKey = null,
                expandedKey = expandedCalibrationKey,
                showTech = showTech,
                onToggleTech = { showTech = !showTech },
                onToggle = { key ->
                    expandedCalibrationKey = if (expandedCalibrationKey == key) null else key
                    showTech = false
                },
                onRecalibrate = null,
                onDelete = { profile -> pendingDeleteKey = profile.deviceKey },
            )
            return@Column
        }

        if (curve == null) {
            CalibrationNote(
                title = "本机无法获取系统增益曲线",
                body = "系统未提供可靠的媒体档位增益（可能返回全 0、异常值，或不支持蓝牙绝对音量）。为避免给出虚假的 dB 数值，本页不提供校准表；“聆听与暴露（试验）”仍可记录实际聆听时长，但不会计算交谈当量、估算 dB 或声暴露。请更换设备或耳机，或更新系统后再试。",
            )
            Spacer(Modifier.height(TingkeDimens.SectionGap))
            SavedCalibrationsSection(
                profiles = state.volumeCalibrations,
                currentDeviceKey = route?.key,
                expandedKey = expandedCalibrationKey,
                showTech = showTech,
                onToggleTech = { showTech = !showTech },
                onToggle = { key ->
                    expandedCalibrationKey = if (expandedCalibrationKey == key) null else key
                    showTech = false
                },
                onRecalibrate = null,
                onDelete = { profile -> pendingDeleteKey = profile.deviceKey },
            )
            return@Column
        }

        CalibrationNote(
            title = "当前耳机：${route!!.label}",
            body = buildString {
                append("类型：${route!!.kind.label}；系统媒体音量：第 ${mediaVolume.index}/${mediaVolume.maxIndex} 档（约 ${mediaVolume.percent}%）。")
                if (route!!.isBluetooth) append("\n蓝牙绝对音量与耳机自身音量可能改变实际输出，估算偏差更大。")
                if (!allowNames || route!!.key.endsWith("|unnamed")) {
                    append("\n未开启耳机名称记录：同类型耳机共用一个校准档案。如需区分多副耳机，请到“耳机与后台”开启名称记录后再重新校准。")
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "三步：① 把系统媒体音量调到中低档　② 用“对话参考速配”或 1 kHz 试听　③ 确认像正常交谈后查看估算并保存",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = colors.primary,
        )
        Spacer(Modifier.height(8.dp))

        // Viewing an existing calibration never requires re-acknowledging the safety card.
        if (effectiveMode == "overview" && savedProfile != null) {
            Text(
                "当前耳机已有保存的校准档案。可在下方设备列表中展开查看详情、重新校准或删除。",
                fontSize = TingkeType.LabelSp,
                lineHeight = TingkeType.BodyLineSp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            SavedCalibrationsSection(
                profiles = state.volumeCalibrations,
                currentDeviceKey = route?.key,
                expandedKey = expandedCalibrationKey,
                showTech = showTech,
                onToggleTech = { showTech = !showTech },
                onToggle = { key ->
                    expandedCalibrationKey = if (expandedCalibrationKey == key) null else key
                    showTech = false
                },
                onRecalibrate = { profile ->
                    if (profile.deviceKey == route?.key) {
                        stopTone()
                        mode = "setup"
                        message = null
                    }
                },
                onDelete = { profile -> pendingDeleteKey = profile.deviceKey },
            )
            return@Column
        }

        // Safety acknowledgement is only needed before starting a new trial / recalibration.
        if (!safetyAccepted) {
            Button(
                onClick = {
                    safetyAccepted = true
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationSafetyAccept"),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text("已了解，从低音量开始", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "点按后可在下方选择“对话参考速配”（约 1 分钟），或使用旧版 1 kHz 精细流程；应用不会自动更改系统音量。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
            return@Column
        }

        if (effectiveMode == "voice" && preview == null) {
            Text(
                "第 2 步 · 用对话参考定锚（试验）",
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "佩戴耳机后，先将系统媒体音量调至较低档。点按“播放对话参考”，再通过手机音量键调节，直至语音听感等同于安静房间内约 1 米外的平静交谈：不耳语、不费力。调节完成后点按“锁定此音量”。应用不会自动更改系统音量。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "参考语音语言",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            val referenceLangs = listOf("zh" to "中文", "en" to "English")
            TingkeChoiceFlow(
                options = referenceLangs,
                selected = referenceLangs.firstOrNull { it.first == referenceLang },
                label = { it.second },
                onSelect = { (lang, _) ->
                    if (referenceLang != lang) {
                        stopReference()
                        referenceLang = lang
                    }
                },
                testTag = { "calibrationRefLang-${it.first}" },
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("当前系统媒体音量", fontSize = 12.sp, lineHeight = 17.sp)
                    Text(
                        "第 ${mediaVolume.index}/${mediaVolume.maxIndex} 档（约 ${mediaVolume.percent}%）",
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (mediaVolume.percent >= 80) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (mediaVolume.index >= mediaVolume.maxIndex) {
                                "已到最高档。若仍明显比正常交谈轻，请不要锁定：取消后换一副容易推响的耳机，或改用旧版 1 kHz 流程只保留相对权重；不要为了找到刻度而继续加响。"
                            } else {
                                "已接近高档。只有在中低档听起来明显偏轻时才继续调高；如果感到刺耳、耳痛或任何不适，请立即停止。"
                            },
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { playReference() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("calibrationVoicePlay"),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text(
                    if (referencePlaying) "停止播放" else "播放对话参考（约 5 秒）",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.height(4.dp))
            val refLangLabel = I18n.translate(if (referenceLang == "en") "英语" else "中文")
            Text(
                "已试听 $referencePlays/${CalibrationReference.MAX_PLAYS} 次 · 参考声为${refLangLabel}合成语音，只用于帮助回忆正常交谈的响度，不会自动循环或变响。",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    stopAllAudio()
                    val rNow = route
                    val cNow = curve
                    val mNow = mediaVolume
                    if (attemptRoute == null || attemptCurve == null || rNow == null || cNow == null ||
                        rNow.key != attemptRoute?.key || rNow.deviceType != attemptRoute?.deviceType ||
                        attemptCurve != cNow
                    ) {
                        clearAttempt()
                        mode = "setup"
                        message = "设备、耳机或增益曲线已发生变化，本次试听已取消，请重新开始。"
                        return@Button
                    }
                    if (referencePlays <= 0) {
                        message = "请先播放一次对话参考，确认能听到声音后，再锁定音量。"
                        return@Button
                    }
                    if (!CalibrationReference.isAnchorAllowed(mNow.maxIndex, mNow.index)) {
                        message = "请先把系统媒体音量调到至少约 10% 后再锁定。"
                        return@Button
                    }
                    if (mNow.index >= mNow.maxIndex && !upperLimitConfirmed) {
                        upperLimitConfirmed = true
                        message = "已到系统媒体音量最高档。请再确认：这段语音确实像正常交谈一样响，而不是仍然偏轻。若仍偏轻，请不要保存 dB；取消后换一副容易推响的耳机。再次点按才会继续预览。"
                        return@Button
                    }
                    val profile = VolumeCalibrationProfile(
                        deviceKey = rNow.key,
                        label = rNow.label,
                        kind = rNow.kind,
                        deviceType = rNow.deviceType,
                        maxIndex = mNow.maxIndex,
                        anchorIndex = mNow.index,
                        anchorSplDb = VolumeCalibrationMath.ANCHOR_SPL_DB,
                        anchorDigitalDbfs = CalibrationReference.RMS_DBFS,
                        gainDb = cNow,
                        createdAtMs = System.currentTimeMillis(),
                        method = VolumeCalibrationProfile.METHOD_VOICE_REF,
                    )
                    if (!VolumeCalibrationMath.profileIsValid(profile)) {
                        message = "本次数据未通过校验，请重试。"
                    } else {
                        preview = profile
                        message = null
                    }
                },
                enabled = referencePlays > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationVoiceLock"),
                shape = RoundedCornerShape(20.dp),
            ) { Text("响度匹配完成，锁定此音量 → 查看估算", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(2.dp))
            TextButton(
                onClick = { stopAllAudio(); clearAttempt(); mode = "setup"; message = null },
                modifier = Modifier.heightIn(min = 48.dp).testTag("calibrationVoiceCancel"),
            ) { Text("取消本次试听", fontSize = 13.sp) }
            return@Column
        }

        if (effectiveMode == "trial" && preview == null) {
            Text(
                "第 2 步 · 试听并调整测试音大小",
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "请保持系统媒体音量在第 ${attemptVolume.index}/${attemptVolume.maxIndex} 档（约 ${attemptVolume.percent}%），不要调整。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (playing) stopTone() else playToneAt(levelDb)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("calibrationPlay"),
                shape = RoundedCornerShape(22.dp),
            ) {
                Text(
                    if (playing) "停止试听" else "试听 1.5 秒（1 kHz）",
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("测试音电平", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                            Text("这里只调整测试音，不是手机音量", fontSize = 12.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
                        }
                        Text(
                            "$levelDb dBFS",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            modifier = Modifier.testTag("calibrationLevel"),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val fraction = ((levelDb - VolumeCalibrationMath.MIN_DBFS).toFloat() /
                        (VolumeCalibrationMath.MAX_DBFS - VolumeCalibrationMath.MIN_DBFS)).coerceIn(0f, 1f)
                    Box(
                        Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                            .background(colors.surfaceContainerHighest),
                    ) {
                        Box(
                            Modifier.fillMaxWidth(fraction).fillMaxHeight()
                                .background(colors.primary),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Text("较低", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                    Text("安全上限（−6 dBFS）", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                stopTone()
                                upperLimitConfirmed = false
                                val next = VolumeCalibrationMath.clampDigitalDbfs(levelDb - VolumeCalibrationMath.STEP_DB)
                                levelDb = next
                                playToneAt(next)
                            },
                            enabled = levelDb > VolumeCalibrationMath.MIN_DBFS,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("calibrationSofter"),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("降低 3 dB", fontSize = 13.sp, lineHeight = 18.sp) }
                        OutlinedButton(
                            onClick = {
                                stopTone()
                                upperLimitConfirmed = false
                                val next = VolumeCalibrationMath.clampDigitalDbfs(levelDb + VolumeCalibrationMath.STEP_DB)
                                levelDb = next
                                playToneAt(next)
                            },
                            enabled = levelDb < VolumeCalibrationMath.MAX_DBFS,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("calibrationLouder"),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("提高 3 dB", fontSize = 13.sp, lineHeight = 18.sp) }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "每次点“更轻/更响”后会自动试听新的测试音 1.5 秒；也可随时点上方“试听”。本轮已试听 $playsUsed/${VolumeCalibrationMath.MAX_TRIAL_PLAYS} 次。",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "把测试音调到“安静房间里、面对面正常说话”的响度（主观对照 ≈ 65 dB SPL）。测试音为短促单音，不会自动变响，也不会循环播放；听不到时可点“更响”，太响时点“更轻”或停止。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
            if (levelDb >= VolumeCalibrationMath.MAX_DBFS) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "已到测试音上限（−6 dBFS）。如果它仍明显比正常交谈轻，请不要按“已接近目标”保存 dB；请取消本次试听，把系统媒体音量调到中低档范围内更高一档后再试。若已在 80% 档仍偏轻，则本次只应保留相对权重，不要保存 dB。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.error,
                    modifier = Modifier.testTag("calibrationUpperWarning"),
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    stopTone()
                    val rNow = route
                    val cNow = curve
                    val mNow = mediaVolume
                    val changed = attemptRoute == null || rNow == null || cNow == null ||
                        rNow.key != attemptRoute?.key ||
                        attemptRoute?.deviceType != rNow.deviceType ||
                        attemptCurve != cNow || mNow != attemptVolume
                    if (changed) {
                        clearAttempt()
                        mode = "overview"
                        message = "设备、系统音量或增益曲线已变化，请从当前档位重新开始本次校准。"
                        return@Button
                    }
                    if (playsUsed <= 0) {
                        message = "请先点一次“试听 1.5 秒（1 kHz）”，确认听到测试音后，再记录本次匹配。"
                        return@Button
                    }
                    if (levelDb >= VolumeCalibrationMath.MAX_DBFS && !upperLimitConfirmed) {
                        upperLimitConfirmed = true
                        message = "已到测试音最高档。请再确认：它确实和正常交谈一样响，而不是仍然偏轻。若仍偏轻，请不要保存 dB：取消本次试听，把系统媒体音量调高一档（仍在 30%–80% 内）后再试；若已在 80% 档，则本次只保留相对权重、不要保存 dB。再次点按“查看估算”才会继续预览。"
                        return@Button
                    }
                    val profile = VolumeCalibrationProfile(
                        deviceKey = rNow.key,
                        label = rNow.label,
                        kind = rNow.kind,
                        deviceType = rNow.deviceType,
                        maxIndex = mNow.maxIndex,
                        anchorIndex = mNow.index,
                        anchorSplDb = VolumeCalibrationMath.ANCHOR_SPL_DB,
                        anchorDigitalDbfs = levelDb.toDouble(),
                        gainDb = cNow,
                        createdAtMs = System.currentTimeMillis(),
                    )
                    if (!VolumeCalibrationMath.profileIsValid(profile)) {
                        message = "本次数据未通过校验，请重试。"
                    } else {
                        preview = profile
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationPreview"),
                shape = RoundedCornerShape(20.dp),
            ) { Text("响度已接近目标 → 查看估算", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(2.dp))
            TextButton(
                onClick = { stopTone(); clearAttempt(); mode = "overview"; message = null },
                modifier = Modifier.heightIn(min = 48.dp).testTag("calibrationCancelTrial"),
            ) { Text("取消本次试听", fontSize = 13.sp, lineHeight = 18.sp) }
            Spacer(Modifier.height(2.dp))
            Text(
                "如果调到最响（−6 dBFS）仍明显比正常说话声轻，请不要继续调高系统音量寻找刻度，也不要把这次匹配保存成 dB；请先休息，稍后可在中低档位重新尝试。如耳部不适，请立即停止。",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.onSurfaceVariant,
            )
            return@Column
        }

        if (preview != null) {
            CalibrationPreviewCard(
                profile = preview!!,
                onRetry = {
                    stopAllAudio()
                    val wasVoice = preview!!.isVoiceReference
                    preview = null
                    message = null
                    if (wasVoice) {
                        referencePlays = 0
                        upperLimitConfirmed = false
                        mode = "voice"
                    } else {
                        playsUsed = 0
                        levelDb = VolumeCalibrationMath.START_DBFS
                        upperLimitConfirmed = false
                        mode = "trial"
                    }
                },
                onSave = {
                    val p = preview!!
                    stopAllAudio()
                    TingkeStore.upsertVolumeCalibration(p)
                    expandedCalibrationKey = p.deviceKey
                    clearAttempt()
                    mode = "overview"
                    message = "已保存这副耳机的校准（仅保存在本机）。可随时重新校准或删除。"
                    showTech = false
                },
                showTech = showTech,
                onToggleTech = { showTech = !showTech },
            )
            return@Column
        }

        // Setup / not yet calibrated.
        if (staleProfile) {
            Text(
                "这副耳机的系统音量曲线或档位与上次校准时不同（可能因系统升级或蓝牙链路变化），上次结果不再显示；请在本页重新校准。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.error,
            )
            Spacer(Modifier.height(6.dp))
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("推荐 · 对话参考速配（试验，约 1 分钟）", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "直接播放一段正常交谈语音，通过手机音量键调节至“约 1 米外平静交谈”的响度并锁定。无需将 1 kHz 提示音想象为语音；系统音量由用户手动调节，应用不会自动更改。适用于正常音量或较难驱动的耳机。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { beginVoiceAttempt() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationVoiceStart"),
                    shape = RoundedCornerShape(20.dp),
                ) { Text("用对话参考定锚", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "旧版：1 kHz 单音精细试听（固定系统音量，30%–80%）",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        val range = VolumeCalibrationMath.anchorIndexRange(mediaVolume.maxIndex)
        val inSafeWindow = range != null && mediaVolume.index in range
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (inSafeWindow) colors.secondaryContainer else colors.errorContainer,
            contentColor = if (inSafeWindow) colors.onSecondaryContainer else colors.onErrorContainer,
            modifier = Modifier.fillMaxWidth().testTag("calibrationVolumeCard"),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("第 1 步 · 系统媒体音量", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "当前：第 ${mediaVolume.index}/${mediaVolume.maxIndex} 档（约 ${mediaVolume.percent}%）",
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        range == null -> "当前设备的媒体音量档位过少，无法进行档位校准。"
                        inSafeWindow -> "✓ 已在中低档范围内（需要第 ${range.first}–${range.last} 档，约 30%–80%）。请保持当前音量，不要调整手机音量键。"
                        else -> "尚未进入可校准范围：请按手机音量键，将媒体音量调到第 ${range.first}–${range.last} 档（约 30%–80%）。不要为了寻找刻度而调到最大；应用不会自动更改系统音量。"
                    },
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { beginAttempt() },
            enabled = inSafeWindow,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationStart"),
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(
                if (inSafeWindow) "开始试听校准" else "请先将系统媒体音量调至中低档",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        if (!inSafeWindow) {
            Spacer(Modifier.height(4.dp))
            Text(
                "调整到合适范围后，这里会自动更新（约每 0.6 秒检查一次），按钮会变为“开始试听校准”。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
                "流程：固定系统媒体音量 → 只调测试音（${VolumeCalibrationMath.START_DBFS} 起，−60 到 −6 dBFS，每次 ±3 dB）→ 匹配“正常交谈≈65 dB SPL” → 查看估算并保存。仅支持耳机；不读取麦克风，不联网。",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(TingkeDimens.SectionGapLarge))
        SavedCalibrationsSection(
            profiles = state.volumeCalibrations,
            currentDeviceKey = route?.key,
            expandedKey = expandedCalibrationKey,
            showTech = showTech,
            onToggleTech = { showTech = !showTech },
            onToggle = { key ->
                expandedCalibrationKey = if (expandedCalibrationKey == key) null else key
                showTech = false
            },
            onRecalibrate = { profile ->
                if (profile.deviceKey == route?.key) {
                    stopTone()
                    mode = "setup"
                    message = null
                }
            },
            onDelete = { profile -> pendingDeleteKey = profile.deviceKey },
        )
    }

    val pendingDeleteProfile = pendingDeleteKey?.let { key -> state.volumeCalibrations.firstOrNull { it.deviceKey == key } }
    if (pendingDeleteProfile != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteKey = null },
            title = { Text("删除此耳机的校准档案？") },
            text = { Text("删除后仅显示现有的相对音量估算，不会影响聆听记录；需要时可重新校准。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val key = pendingDeleteKey
                        if (key != null) {
                            TingkeStore.removeVolumeCalibration(key)
                            if (expandedCalibrationKey == key) expandedCalibrationKey = null
                            if (route?.key == key) mode = "setup"
                            message = "已删除此耳机的校准档案。"
                        }
                        pendingDeleteKey = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("calibrationDeleteConfirm"),
                ) { Text("删除校准") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteKey = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("取消") }
            },
        )
    }
}


@Composable
private fun CalibrationNote(title: String, body: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(body, fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun CalibrationPreviewCard(
    profile: VolumeCalibrationProfile,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    showTech: Boolean,
    onToggleTech: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("估算预览 · 未保存", fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                if (profile.isVoiceReference)
                    "锚点：第 ${profile.anchorIndex}/${profile.maxIndex} 档，对话参考（${profile.anchorDigitalDbfs.toInt()} dBFS RMS 归一）被判断为“像正常交谈≈65 dB SPL”（主观试验锚点）。"
                else
                    "锚点：第 ${profile.anchorIndex}/${profile.maxIndex} 档，测试音 ${profile.anchorDigitalDbfs.toInt()} dBFS，主观匹配为“正常交谈≈65 dB SPL”。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "当前档估算约 ${VolumeCalibrationMath.displayDb(VolumeCalibrationMath.estimateSplDb(profile, profile.anchorIndex) ?: 65.0)} dB SPL（工程估算，误差可达 ±15 dB 或更大）。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            CalibrationTable(profile = profile, showTech = showTech)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onToggleTech, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (showTech) "收起技术详情" else "查看技术详情：系统增益差", fontSize = 12.sp, lineHeight = 18.sp)
            }
            Text(
                "保存后会覆盖这副耳机之前的校准；保存前不会更改旧数据。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationSave"),
                shape = RoundedCornerShape(20.dp),
            ) { Text("保存本次校准", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationRetry"),
                shape = RoundedCornerShape(20.dp),
            ) { Text(if (profile.isVoiceReference) "返回重新调整参考声" else "返回重新调整测试音", fontSize = 14.sp, lineHeight = 20.sp) }
        }
    }
}

@Composable
private fun SavedCalibrationsSection(
    profiles: List<VolumeCalibrationProfile>,
    currentDeviceKey: String?,
    expandedKey: String?,
    showTech: Boolean,
    onToggleTech: () -> Unit,
    onToggle: (String) -> Unit,
    onRecalibrate: ((VolumeCalibrationProfile) -> Unit)?,
    onDelete: (VolumeCalibrationProfile) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val entries = remember(profiles, currentDeviceKey) { CalibrationGrouping.group(profiles, currentDeviceKey) }
    Column(Modifier.fillMaxWidth().testTag("calibrationDeviceList")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "已保存的校准档案",
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                "按设备收纳 · 共 ${entries.size} 副",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(4.dp))
        if (entries.isEmpty()) {
            Text(
                "尚未保存任何校准。完成一次校准后会按设备收纳在这里。",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        } else {
            entries.forEach { entry ->
                CalibrationDeviceGroup(
                    entry = entry,
                    expanded = expandedKey == entry.deviceKey,
                    showTech = showTech,
                    onToggleTech = onToggleTech,
                    onToggle = { onToggle(entry.deviceKey) },
                    onRecalibrate = if (entry.isCurrentDevice) {
                        onRecalibrate?.let { cb -> { cb(entry.profile) } }
                    } else {
                        null
                    },
                    onDelete = { onDelete(entry.profile) },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CalibrationDeviceGroup(
    entry: CalibrationDeviceEntry,
    expanded: Boolean,
    showTech: Boolean,
    onToggleTech: () -> Unit,
    onToggle: () -> Unit,
    onRecalibrate: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val profile = entry.profile
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(TingkeMotion.CHEVRON_MS),
        label = "calibrationChevron",
    )
    val methodLabel = if (profile.isVoiceReference) "对话参考" else "1 kHz 试听"
    val subtitle = I18n.translate(profile.kind.label) + " · " + I18n.translate(methodLabel) + " · " + formatCalSavedAt(profile.createdAtMs)
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                    .semantics { stateDescription = I18n.translate(if (expanded) "已展开" else "已折叠") }
                    .testTag("calibrationDeviceRow"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(TingkeDimens.IconBadge).clip(CircleShape)
                        .background(if (entry.isCurrentDevice) colors.primary else colors.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_headphones),
                        contentDescription = null,
                        tint = if (entry.isCurrentDevice) colors.onPrimary else colors.onSecondaryContainer,
                        modifier = Modifier.size(TingkeDimens.IconBadgeGlyph),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        profile.label,
                        fontSize = TingkeType.CardTitleSp,
                        lineHeight = TingkeType.CardTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.isCurrentDevice) {
                        Text(
                            "当前耳机",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary,
                        )
                    }
                    Text(
                        subtitle,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "≈ ${VolumeCalibrationMath.displayDb(profile.anchorSplDb)} dB SPL",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (expanded) "收起详情" else "查看详情",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary,
                        )
                        Icon(
                            painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(TingkeDimens.IconChevron).rotate(rotation),
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(TingkeMotion.EXPAND_MS), expandFrom = Alignment.Top) +
                    fadeIn(tween(TingkeMotion.EXPAND_FADE_MS)),
                exit = shrinkVertically(animationSpec = tween(TingkeMotion.COLLAPSE_MS), shrinkTowards = Alignment.Top) +
                    fadeOut(tween(TingkeMotion.COLLAPSE_FADE_MS)),
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                    CalibrationResultCard(
                        profile = profile,
                        showTech = showTech,
                        onToggleTech = onToggleTech,
                        onRecalibrate = onRecalibrate,
                        onDelete = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalibrationResultCard(
    profile: VolumeCalibrationProfile,
    showTech: Boolean,
    onToggleTech: () -> Unit,
    onRecalibrate: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("校准详情", fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "锚点档（第 ${profile.anchorIndex}/${profile.maxIndex} 档）≈ ${VolumeCalibrationMath.displayDb(profile.anchorSplDb)} dB SPL（主观估算，±15 dB）。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            CalibrationTable(profile = profile, showTech = showTech)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onToggleTech, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (showTech) "收起技术详情" else "查看技术详情：系统增益差", fontSize = 12.sp, lineHeight = 18.sp)
            }
            Text(
                "估算表仅适用于当前耳机和当前系统音量设置；更换耳机，或蓝牙链路、系统升级导致档位或曲线变化后，需要重新校准。相对暴露权重以锚点档为 1×：例如某档为 2×，听 1 小时相当于在锚点档听 2 小时（同一耳机、同一参考口径内的相对折算，不是医疗或安全剂量）。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (onRecalibrate != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRecalibrate,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("calibrationRecalibrate"),
                        shape = RoundedCornerShape(20.dp),
                    ) { Text("重新校准", fontSize = 14.sp, lineHeight = 20.sp) }
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("calibrationDelete"),
                        shape = RoundedCornerShape(20.dp),
                    ) { Text("删除校准", fontSize = 14.sp, lineHeight = 20.sp) }
                }
            } else {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calibrationDelete"),
                    shape = RoundedCornerShape(20.dp),
                ) { Text("删除校准", fontSize = 14.sp, lineHeight = 20.sp) }
                Spacer(Modifier.height(4.dp))
                Text(
                    "连接这副耳机后才能重新校准；当前仍可查看或删除此档案。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "工程估算 · 非声级计 · 非医疗 · 不构成安全保证。主观锚点、耳机灵敏度、佩戴泄漏、EQ 与蓝牙绝对音量等因素，都可能造成 ±15 dB 或更大的偏差。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CalibrationTable(profile: VolumeCalibrationProfile, showTech: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("档位", fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("估算响度", fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1.1f))
            Text("相对权重", fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, modifier = Modifier.weight(0.9f))
        }
        HorizontalDivider(color = colors.outlineVariant)
        // 0 = mute (never given a dB value).
        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
            Text("静音", fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("—", fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(1.1f))
            Text("0×", fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(0.9f))
        }
        for (i in 1..profile.maxIndex) {
            val spl = VolumeCalibrationMath.estimateSplDb(profile, i)
            val w = VolumeCalibrationMath.relativeWeight(profile, i)
            val delta = VolumeCalibrationMath.gainDeltaDb(profile, i)
            val isAnchor = i == profile.anchorIndex
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${i}/${profile.maxIndex}" + if (isAnchor) I18n.translate(" · 锚点") else "",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontWeight = if (isAnchor) FontWeight.Medium else FontWeight.Normal,
                        color = colors.onSurface,
                    )
                    Text("约 ${VolumeCalibrationMath.percentForIndex(i, profile.maxIndex)}%", fontSize = TingkeType.CaptionSp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
                }
                Text(
                    if (spl == null) "无法估算" else "约 ${VolumeCalibrationMath.displayDb(spl)} dB",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1.1f),
                )
                Text(
                    if (w == null) "—" else formatWeight(w),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurface,
                    modifier = Modifier.weight(0.9f),
                )
            }
            if (showTech) {
                val gainText = if (delta == null) "无系统增益" else {
                    val sign = if (delta >= 0) "+" else "−"
                    "系统增益 ${sign}${String.format(Locale.US, "%.1f", kotlin.math.abs(delta))} dB（相对锚点）· 原始 ${String.format(Locale.US, "%.1f", profile.gainDb[i] ?: 0.0)} dB"
                }
                Text(
                    gainText,
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = 16.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                )
            }
        }
        HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            "列说明：估算响度 = 65 dB + 系统增益差（±15 dB，工程估算，取整到 1 dB）；相对权重 = 10^(增益差/10)，以锚点档为 1×。",
            fontSize = TingkeType.CaptionSp,
            lineHeight = 16.sp,
            color = colors.onSurfaceVariant,
        )
    }
}

private fun formatWeight(weight: Double): String {
    if (weight <= 0.0) return "0×"
    return when {
        weight >= 100.0 -> "${weight.roundToInt()}×"
        weight >= 10.0 -> String.format(Locale.US, "%.0f×", weight)
        weight >= 1.0 -> String.format(Locale.US, "%.1f×", weight)
        else -> String.format(Locale.US, "%.2f×", weight)
    }
}

private fun formatCalSavedAt(atMs: Long): String {
    val zoned = Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault())
    return if (I18n.isEnglish()) {
        zoned.format(DateTimeFormatter.ofPattern("MMM d HH:mm", Locale.US))
    } else {
        zoned.format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.SIMPLIFIED_CHINESE))
    }
}
