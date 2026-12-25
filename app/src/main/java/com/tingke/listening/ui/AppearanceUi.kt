package com.tingke.listening.ui

import com.tingke.listening.data.I18n

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tingke.listening.data.DEFAULT_THEME_SEED_HEX
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.THEME_SEED_PRESETS
import com.tingke.listening.data.ThemeDarkMode
import com.tingke.listening.data.ThemeMode
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.normalizeThemeSeedHex
import com.tingke.listening.ui.theme.parseThemeSeedArgb
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeType

private data class DarkModeOption(val mode: ThemeDarkMode, val label: String, val testTag: String)

private val DARK_MODE_OPTIONS = listOf(
    DarkModeOption(ThemeDarkMode.SYSTEM, "跟随系统", "darkModeSystem"),
    DarkModeOption(ThemeDarkMode.LIGHT, "浅色", "darkModeLight"),
    DarkModeOption(ThemeDarkMode.DARK, "深色", "darkModeDark"),
)

/**
 * Appearance card: fixed brand scheme, Android 12+ Monet dynamic colour or a user seeded
 * Material 3 scheme generated with Material Color Utilities. Each colour mode has a light and
 * a dark palette; the "深浅模式" control follows the system (default) or overrides it.
 *
 * v0.17.2: the actual controls come first. The long explanation of how each scheme is generated
 * stays available, unchanged, behind a 48dp "查看说明" disclosure so the page scans as controls,
 * not prose. It only changes UI colours and never records/analytics/permissions.
 */
@Composable
internal fun AppearanceSettingsCard(state: PersistedState) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var hexDraft by remember(state.themeSeedHex) { mutableStateOf(state.themeSeedHex) }
    val seedNormalized = normalizeThemeSeedHex(state.themeSeedHex) ?: DEFAULT_THEME_SEED_HEX
    val themeModes = listOf(ThemeMode.FIXED, ThemeMode.MONET, ThemeMode.CUSTOM)
    val themeLabels = mapOf(
        ThemeMode.FIXED to "固定青绿",
        ThemeMode.MONET to "莫奈取色",
        ThemeMode.CUSTOM to "自定义重点色",
    )
    val themeTags = mapOf(
        ThemeMode.FIXED to "themeModeFixed",
        ThemeMode.MONET to "themeModeMonet",
        ThemeMode.CUSTOM to "themeModeCustom",
    )

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Text(
                "外观、重点色与深浅",
                fontSize = TingkeType.CardTitleSp,
                lineHeight = TingkeType.CardTitleLineSp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "仅改变界面外观，不影响记录、估算或权限。",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "深浅模式",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            TingkeChoiceFlow(
                options = DARK_MODE_OPTIONS,
                selected = DARK_MODE_OPTIONS.firstOrNull { it.mode == state.darkMode },
                label = { it.label },
                onSelect = { option -> TingkeStore.update { it.copy(darkMode = option.mode) } },
                testTag = { it.testTag },
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "重点色方案",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            TingkeChoiceFlow(
                options = themeModes,
                selected = state.themeMode,
                label = { themeLabels.getValue(it) },
                onSelect = { mode ->
                    TingkeStore.update {
                        if (mode == ThemeMode.CUSTOM) {
                            it.copy(
                                themeMode = ThemeMode.CUSTOM,
                                themeSeedHex = normalizeThemeSeedHex(it.themeSeedHex) ?: DEFAULT_THEME_SEED_HEX,
                            )
                        } else {
                            it.copy(themeMode = mode)
                        }
                    }
                },
                testTag = { themeTags.getValue(it) },
            )
            when (state.themeMode) {
                ThemeMode.FIXED -> Unit

                ThemeMode.MONET -> {
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { openSystemWallpaperSettings(context) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .heightIn(min = TingkeDimens.TouchTarget)
                            .testTag("openSystemThemeSettings"),
                    ) {
                        Text(
                            "打开系统壁纸与个性化设置",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary,
                        )
                    }
                }

                ThemeMode.CUSTOM -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "种子色（点按选择）",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        THEME_SEED_PRESETS.forEach { (hex, label) ->
                            val selected = seedNormalized == hex
                            val swatch = Color(parseThemeSeedArgb(hex))
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        hexDraft = hex
                                        TingkeStore.update { it.copy(themeMode = ThemeMode.CUSTOM, themeSeedHex = hex) }
                                    }
                                    .semantics { contentDescription = I18n.translate("重点色种子 $label $hex") }
                                    .testTag("themeSeed${hex.removePrefix("#")}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) colors.primary else colors.outlineVariant,
                                            shape = CircleShape,
                                        )
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = hexDraft,
                        onValueChange = { raw ->
                            val next = raw.take(7).uppercase()
                            hexDraft = next
                            normalizeThemeSeedHex(next)?.let { valid ->
                                TingkeStore.update { it.copy(themeMode = ThemeMode.CUSTOM, themeSeedHex = valid) }
                            }
                        },
                        singleLine = true,
                        isError = normalizeThemeSeedHex(hexDraft) == null,
                        label = { Text("自定义种子色 #RRGGBB", fontSize = 13.sp) },
                        supportingText = {
                            Text(
                                if (normalizeThemeSeedHex(hexDraft) == null) "格式 #RRGGBB（6 位十六进制）"
                                else "由该种子色生成完整的 Material 3 配色，自动适配浅色与深色",
                                fontSize = 12.sp,
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("themeSeedInput"),
                    )
                }
            }
            HelpDisclosure(testTag = "appearanceHelp") {
                Text(
                    "仅改变界面外观，不影响记录。深浅模式可跟随系统，亦可单独选择浅色或深色。莫奈取色（Android 12 及以上）依据系统壁纸与主题生成 Material You 调色板；自定义重点色由种子色生成完整的 Material 3 配色。三种方案均随深浅模式切换。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    "跟随系统时，界面随 Android 的深色主题自动切换；手动选择浅色或深色后，界面与系统栏会同步变化。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
                when (state.themeMode) {
                    ThemeMode.FIXED -> Text(
                        "使用听刻原型的品牌青绿色，提供配套的浅色与深色配色。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.onSurfaceVariant,
                    )

                    ThemeMode.MONET -> Text(
                        "当前采用系统莫奈取色。可在系统的“壁纸与个性化 / 颜色”中更换壁纸或重点色，返回后查看；部分厂商可能不提供系统重点色自定义。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.onSurfaceVariant,
                    )

                    ThemeMode.CUSTOM -> Unit
                }
                Text(
                    "各模式共用同一套排版与边界说明；莫奈取色、自定义重点色均不会改变估算、周信、日历或导出数据，也不会新增权限。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

private fun openSystemWallpaperSettings(context: Context) {
    val intent = Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, I18n.translate("系统未提供壁纸设置入口，可前往“设置 › 壁纸与个性化”调整。"), Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, I18n.translate("无法打开系统壁纸设置。"), Toast.LENGTH_SHORT).show()
    }
}
