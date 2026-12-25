package com.tingke.listening.data

import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Last local export / import receipt (v0.6.0). Stored only in app-private SharedPreferences,
 * never included in exports or uploaded. Counts and time help answer "did my last backup /
 * import actually happen?" without keeping a full operation log.
 */
object TransferLog {
    private const val PREFS = "tingke-transfer-log"
    private const val KEY_EXPORT_AT = "export.at"
    private const val KEY_EXPORT_SESSIONS = "export.sessions"
    private const val KEY_IMPORT_AT = "import.at"
    private const val KEY_IMPORT_SESSIONS = "import.sessions"
    private const val KEY_IMPORT_FEELINGS = "import.feelings"

    data class Entry(val atMs: Long, val sessions: Int, val feelings: Int? = null)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recordExport(context: Context, atMs: Long, sessions: Int) {
        prefs(context).edit()
            .putLong(KEY_EXPORT_AT, atMs)
            .putInt(KEY_EXPORT_SESSIONS, sessions)
            .apply()
    }

    fun recordImport(context: Context, atMs: Long, sessions: Int, feelings: Int) {
        prefs(context).edit()
            .putLong(KEY_IMPORT_AT, atMs)
            .putInt(KEY_IMPORT_SESSIONS, sessions)
            .putInt(KEY_IMPORT_FEELINGS, feelings)
            .apply()
    }

    fun lastExport(context: Context): Entry? {
        val p = prefs(context)
        val at = p.getLong(KEY_EXPORT_AT, -1L)
        if (at <= 0L) return null
        return Entry(at, p.getInt(KEY_EXPORT_SESSIONS, 0))
    }

    fun lastImport(context: Context): Entry? {
        val p = prefs(context)
        val at = p.getLong(KEY_IMPORT_AT, -1L)
        if (at <= 0L) return null
        return Entry(at, p.getInt(KEY_IMPORT_SESSIONS, 0), p.getInt(KEY_IMPORT_FEELINGS, 0))
    }

    /**
     * "今天 14:02" / "Today 14:02" for today's receipt, otherwise "12月19日 21:10" /
     * "Dec 19 21:10". The formatted label follows the app's current I18n language.
     */
    fun timeLabel(atMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = Instant.ofEpochMilli(atMs).atZone(zone)
        val time = dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
        val isToday = TingkeTime.dayKey(atMs, zone) == TingkeTime.dayKey(nowMs, zone)
        return if (I18n.isEnglish()) {
            if (isToday) {
                "Today $time"
            } else {
                val month = dateTime.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                "$month ${dateTime.dayOfMonth} $time"
            }
        } else if (isToday) {
            "今天 $time"
        } else {
            dateTime.format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
        }
    }

    /** Singular/plural-safe session count used by the local transfer receipts. */
    fun sessionsLabel(count: Int): String =
        if (count == 1) I18n.translate("1 段记录") else I18n.translate("$count 段记录")

    /** Singular/plural-safe check-in count used by the local transfer receipts. */
    fun checkInsLabel(count: Int): String =
        if (count == 1) I18n.translate("1 条听后感") else I18n.translate("$count 条听后感")

    fun exportReceiptText(entry: Entry, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        I18n.translate("上次导出：") +
            timeLabel(entry.atMs, nowMs, zone) +
            " · " +
            sessionsLabel(entry.sessions)

    fun importReceiptText(entry: Entry, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        I18n.translate("上次导入：") +
            timeLabel(entry.atMs, nowMs, zone) +
            " · " +
            sessionsLabel(entry.sessions) +
            " · " +
            checkInsLabel(entry.feelings ?: 0)
}
