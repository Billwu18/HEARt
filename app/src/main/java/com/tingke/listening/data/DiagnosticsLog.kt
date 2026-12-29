package com.tingke.listening.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Small, local-only event journal for diagnosing background tracking problems on real devices.
 *
 * This is deliberately NOT a general logcat capture: the app cannot read system logcat without
 * privileged permissions, and collecting arbitrary system/app logs would violate the local-first
 * privacy promise. Callers log only stable event codes, counts and low-sensitivity state flags
 * (never audio, notification text, headphone names/addresses or listening records).
 *
 * The file is capped and lives in the app's private files directory. It can be exported from
 * Settings → Headphones & background → Export diagnostics log, or pulled from a debug build with
 * `adb exec-out run-as com.tingke.listening cat files/diagnostics.log`.
 */
object DiagnosticsLog {
    const val FILE_NAME = "diagnostics.log"
    private const val MAX_FILE_BYTES = 96 * 1024
    private const val MAX_DETAIL_CHARS = 260
    private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")

    private val lock = Any()
    private var file: File? = null
    private var maxBytes: Int = MAX_FILE_BYTES

    /** Must be called once per process before any event is expected. */
    fun init(context: Context) {
        val dir = context.applicationContext.filesDir
        val metadata = appMetadata(context)
        synchronized(lock) {
            val target = File(dir, FILE_NAME)
            if (file == target && target.exists()) return
            file = target
            maxBytes = MAX_FILE_BYTES
            trimIfNeededLocked(target)
        }
        event("app", "process_start", metadata)
    }

    private fun appMetadata(context: Context): String {
        val pkg = try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        val code = when {
            pkg == null -> "?"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> pkg.longVersionCode.toString()
            else -> @Suppress("DEPRECATION") pkg.versionCode.toString()
        }
        val manufacturer = Build.MANUFACTURER.replace(' ', '_')
        val model = Build.MODEL.replace(' ', '_')
        return "app=${pkg?.versionName ?: "?"}($code) android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT} " +
            "device=$manufacturer/$model build=${Build.DISPLAY}"
    }

    /** Append one low-sensitivity event. Safe to call from main or background threads. */
    fun event(category: String, action: String, detail: String = "") {
        val f = synchronized(lock) { file } ?: return
        val now = System.currentTimeMillis()
        val stamp = timeFormat.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
        val cleanCategory = sanitize(category, 32)
        val cleanAction = sanitize(action, 48)
        val cleanDetail = sanitize(detail, MAX_DETAIL_CHARS)
        val line = buildString {
            append(stamp).append(" +").append(now)
            append(" | ").append(cleanCategory)
            append(" | ").append(cleanAction)
            if (cleanDetail.isNotEmpty()) append(" | ").append(cleanDetail)
        }
        synchronized(lock) {
            if (file != f) return
            try {
                f.parentFile?.mkdirs()
                f.appendText(line + "\n", Charsets.UTF_8)
                if (f.length() > maxBytes) trimIfNeededLocked(f)
            } catch (_: Exception) {
                // Diagnostics must never interfere with tracking or persistence.
            }
        }
    }

    /** Returns the current raw journal text (empty when diagnostics are unavailable). */
    fun snapshot(): String {
        val f = synchronized(lock) { file } ?: return ""
        return try {
            if (f.exists()) f.readText(Charsets.UTF_8) else ""
        } catch (_: Exception) {
            ""
        }
    }

    /** Test-only: point the journal at a fresh file with an explicit cap and no prior state. */
    internal fun initForTest(target: File, capBytes: Int) {
        synchronized(lock) {
            file = target
            maxBytes = capBytes.coerceAtLeast(128)
            try {
                target.delete()
            } catch (_: Exception) {
            }
            file = target
        }
    }

    internal fun resetForTest() {
        synchronized(lock) {
            file = null
            maxBytes = MAX_FILE_BYTES
        }
    }

    private fun sanitize(value: String, maxChars: Int): String =
        value.replace(Regex("[\\p{Cntrl}]+"), " ").replace(Regex("\\s+"), " ").trim().take(maxChars)

    private fun trimIfNeededLocked(target: File) {
        try {
            if (!target.exists() || target.length() <= maxBytes) return
            val lines = target.readLines(Charsets.UTF_8)
            val keep = ArrayList<String>()
            var used = 0
            for (line in lines.asReversed()) {
                val cost = line.toByteArray(Charsets.UTF_8).size + 1
                if (keep.isNotEmpty() && used + cost > maxBytes * 3 / 4) break
                keep.add(line)
                used += cost
            }
            val text = keep.asReversed().joinToString("\n", postfix = "\n")
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(text, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(text, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
            // If trimming fails, leave the file for a later attempt; never break startup.
        }
    }
}
