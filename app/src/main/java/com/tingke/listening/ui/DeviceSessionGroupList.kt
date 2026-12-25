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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tingke.listening.R
import com.tingke.listening.data.DeviceSessionGroup
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.SessionGrouping
import com.tingke.listening.data.TingkeTime
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeMotion
import com.tingke.listening.ui.theme.TingkeType

/**
 * Compact per-device record list shared by Today and the calendar day detail.
 * Collapsed groups show model + segment count + together time; tapping one reveals
 * every session in that group (the existing SessionRow opens the session detail sheet).
 */
@Composable
internal fun DeviceSessionGroupList(
    sessions: List<ListeningSession>,
    feelings: List<HearingFeeling>,
    onSessionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Today passes true (newest first); calendar keeps the historical oldest-first order. */
    newestFirst: Boolean = false,
) {
    val groups = remember(sessions, newestFirst) { SessionGrouping.group(sessions, newestFirst) }
    val feelingIds = remember(feelings) { feelings.map { it.sessionId }.toSet() }
    // Deliberately not keyed by the group list: adding a new device/group must not collapse
    // the group the user is currently reading.
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }

    Column(modifier) {
        groups.forEach { group ->
            val expanded = expandedKey == group.key
            DeviceGroupRow(
                group = group,
                expanded = expanded,
                onClick = { expandedKey = if (expanded) null else group.key },
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(TingkeMotion.EXPAND_MS), expandFrom = Alignment.Top) +
                    fadeIn(tween(TingkeMotion.EXPAND_FADE_MS)),
                exit = shrinkVertically(animationSpec = tween(TingkeMotion.COLLAPSE_MS), shrinkTowards = Alignment.Top) +
                    fadeOut(tween(TingkeMotion.COLLAPSE_FADE_MS)),
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 8.dp)) {
                    group.sessions.forEach { session ->
                        GroupedSessionRow(
                            session = session,
                            hasFeeling = session.id in feelingIds,
                            onClick = { onSessionClick(session.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceGroupRow(
    group: DeviceSessionGroup,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(TingkeMotion.CHEVRON_MS),
        label = "groupChevron",
    )
    val subtitle = if (group.named) {
        "${group.kindLabel} · ${group.count} 段"
    } else {
        "未记录名称 · ${group.count} 段"
    }
    val total = TingkeTime.fmtShort(group.effectiveMs)
    val description = "${group.title}，${group.count} 段，合计 $total" +
        (if (group.hasOpenSession) "，含进行中的记录" else "") +
        if (expanded) "，点按收起明细" else "，点按展开明细"

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = TingkeDimens.TitleInset, vertical = 10.dp)
            .semantics {
                contentDescription = I18n.translate(description)
                stateDescription = I18n.translate(if (expanded) "已展开" else "已折叠")
            }
            .testTag("deviceGroupRow"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(TingkeDimens.IconBadge).clip(CircleShape)
                    .background(if (group.hasOpenSession) colors.primary else colors.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_headphones),
                    contentDescription = null,
                    tint = if (group.hasOpenSession) colors.onPrimary else colors.onSecondaryContainer,
                    modifier = Modifier.size(TingkeDimens.IconBadgeGlyph),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.title,
                    fontSize = TingkeType.CardTitleSp,
                    lineHeight = TingkeType.CardTitleLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    subtitle,
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineSp,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    total,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (expanded) "收起明细" else "查看每段",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary,
                    )
                    Icon(
                        painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(TingkeDimens.IconChevron).rotate(arrowRotation),
                    )
                }
            }
        }
        if (group.hasOpenSession) {
            Spacer(Modifier.height(2.dp))
            Text(
                "含进行中的记录",
                fontSize = TingkeType.CaptionSp,
                lineHeight = TingkeType.CaptionLineSp,
                color = colors.primary,
                modifier = Modifier.padding(start = 52.dp),
            )
        }
    }
}

/**
 * Compact child row for an expanded device group. The model/kind is already in the group
 * header, so this row only carries the time range, status/feeling/correction notes, and the
 * *effective* duration that matches the group total. Tapping still opens the full session sheet
 * (where the raw counted value and correction remain visible).
 */
@Composable
private fun GroupedSessionRow(
    session: ListeningSession,
    hasFeeling: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val endLabel = session.endMs?.let { TingkeTime.hhmm(it) } ?: I18n.translate("现在")
    val open = session.endMs == null
    val correctedMinutes = if (session.correctedMs > 0L) {
        (session.correctedMs / 60_000L).coerceAtLeast(1L)
    } else {
        0L
    }
    val notes = buildList {
        add(if (open) "计时中" else "已结算")
        if (hasFeeling) add("已记听后感")
        if (correctedMinutes > 0L) add("已调整 −${correctedMinutes} 分")
    }.joinToString(" · ") { I18n.translate(it) }
    val duration = if (open) {
        val totalSeconds = (session.effectiveMs / 1000L).coerceAtLeast(0L)
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val s = totalSeconds % 60L
        if (h > 0L) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        else "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    } else {
        val mins = TingkeTime.minutesOf(session.effectiveMs)
        if (mins < 1L) "不足 1 分" else "$mins 分"
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag("sessionRow"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${TingkeTime.hhmm(session.startMs)}–$endLabel",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                notes,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            duration,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
        )
    }
}
