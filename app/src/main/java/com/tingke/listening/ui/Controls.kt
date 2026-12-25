package com.tingke.listening.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tingke.listening.R
import com.tingke.listening.data.I18n
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeMotion
import com.tingke.listening.ui.theme.TingkeType

/**
 * Shared v0.17.2 UI-only controls: a 48dp single-choice chip and a progressive-disclosure
 * note used by Settings. They are deliberately small wrappers (no data or behaviour lives here)
 * so every screen keeps the same touch target, selected marker, and expand/collapse motion.
 */

/**
 * One option in a single-choice group. Material's FilterChip already exposes `selected`
 * semantics; the extra check icon keeps the choice readable without relying on colour alone.
 * The outer heightIn(min = 48dp) enlarges the tappable chip itself (not a tiny icon target).
 */
@Composable
internal fun TingkeChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val tagged = if (testTag != null) modifier.testTag(testTag) else modifier
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text,
                fontSize = TingkeType.LabelSp,
                lineHeight = TingkeType.LabelLineSp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(),
        modifier = tagged
            .heightIn(min = TingkeDimens.TouchTarget)
            .widthIn(min = TingkeDimens.TouchTarget),
    )
}

/**
 * Wrapping single-choice group. Options keep their natural width so 320dp screens and long
 * English labels wrap to another line instead of squeezing seven weekday chips into one row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> TingkeChoiceFlow(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTag: (T) -> String? = { null },
    enabled: (T) -> Boolean = { true },
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            TingkeChoiceChip(
                text = label(option),
                selected = option == selected,
                onClick = { onSelect(option) },
                enabled = enabled(option),
                testTag = testTag(option),
            )
        }
    }
}

/**
 * Short show/hide-notes disclosure for long rule and boundary paragraphs in Settings.
 * Default collapsed; the control is always a full 48dp touch target and exposes expanded /
 * collapsed state. Content is supplied by the caller so existing localisation keys stay in use.
 */
@Composable
internal fun HelpDisclosure(
    modifier: Modifier = Modifier,
    testTag: String? = null,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(TingkeMotion.CHEVRON_MS),
        label = "helpChevron",
    )
    val tagModifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Column(modifier.fillMaxWidth()) {
        TextButton(
            onClick = { expanded = !expanded },
            contentPadding = PaddingValues(horizontal = 4.dp),
            modifier = Modifier
                .heightIn(min = TingkeDimens.TouchTarget)
                .semantics {
                    stateDescription = I18n.translate(if (expanded) "已展开" else "已折叠")
                }
                .then(tagModifier),
        ) {
            Text(
                if (expanded) "收起说明" else "查看说明",
                fontSize = TingkeType.LabelSp,
                lineHeight = TingkeType.LabelLineSp,
                fontWeight = FontWeight.Medium,
                color = colors.primary,
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(TingkeDimens.IconChevron).rotate(chevronRotation),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(TingkeMotion.EXPAND_MS),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(TingkeMotion.EXPAND_FADE_MS)),
            exit = shrinkVertically(
                animationSpec = tween(TingkeMotion.COLLAPSE_MS),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(TingkeMotion.COLLAPSE_FADE_MS)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content,
            )
        }
    }
}
