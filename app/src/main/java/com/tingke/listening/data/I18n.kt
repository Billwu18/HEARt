package com.tingke.listening.data

import android.content.res.Configuration
import java.util.Locale

/**
 * Lightweight runtime localization layer.
 *
 * The app's base copy lives in Chinese Kotlin literals (and the 36 health tips).
 * Compose's shared Text wrapper, Snackbar messages, notification builders and
 * accessibility labels pass their final visible strings through [translate].
 * English comes from the generated [EnglishCatalog]: exact matches for static
 * strings and order-preserving templates for interpolated strings. Values that are
 * themselves Chinese (e.g. weekdays or duration fragments) are translated recursively.
 *
 * Locale selection follows Android's app resources: the system language on
 * Android 12, or the per-app language chosen in system settings on Android 13+
 * (see res/xml/locales_config.xml). No network, no third-party library.
 */
object I18n {
    @Volatile
    var language: String = "zh"
        private set

    fun isEnglish(): Boolean = language == "en"

    fun setLanguage(tag: String?) {
        language = if (tag?.lowercase(Locale.ROOT)?.startsWith("zh") == true) "zh" else "en"
    }

    fun setLanguageFromConfiguration(configuration: Configuration) {
        val locales = configuration.locales
        setLanguage(if (locales.isEmpty) Locale.getDefault().language else locales[0].language)
    }

    /** Translate final visible text when the app language is English; Chinese is returned untouched. */
    fun translate(text: String): String {
        if (language != "en" || text.isEmpty()) return text
        return translateEnglish(text, 0)
    }

    private fun translateEnglish(text: String, depth: Int): String {
        if (depth > 3) return text
        EnglishCatalog.exact[text]?.let { return it }
        for (rule in EnglishCatalog.rules) {
            val match = rule.regex.matchEntire(text) ?: continue
            return rule.render(match) { capture -> translateEnglish(capture, depth + 1) }
        }
        return text
    }
}

/**
 * One interpolated source string. The source pattern captures each ⟦n⟧ placeholder;
 * the English template reuses those markers, possibly in a different order.
 */
class I18nTemplateRule(pattern: String, private val englishTemplate: String) {
    val regex = Regex(pattern, RegexOption.DOT_MATCHES_ALL)

    fun render(match: MatchResult, translateCapture: (String) -> String): String {
        val out = StringBuilder()
        var i = 0
        val t = englishTemplate
        while (i < t.length) {
            if (t[i] == '⟦') {
                val close = t.indexOf('⟧', i + 1)
                val number = if (close > i) t.substring(i + 1, close).toIntOrNull() else null
                if (number != null && number in 1 until match.groupValues.size) {
                    out.append(translateCapture(match.groupValues[number]))
                    i = close + 1
                    continue
                }
            }
            out.append(t[i])
            i += 1
        }
        return out.toString()
    }
}
