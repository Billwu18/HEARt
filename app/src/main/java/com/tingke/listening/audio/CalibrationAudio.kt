package com.tingke.listening.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.tingke.listening.data.CalibrationToneWave
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.VolumeCalibrationMath

/** The currently detected headphone-like output route (no address/MAC is retained). */
data class CalibrationRoute(
    val deviceType: Int,
    val kind: HeadphoneKind,
    val label: String,
    val key: String,
    val rawProductName: String?,
    val isBluetooth: Boolean,
)

/**
 * Small Android-only audio bridge for calibration: detect the headphone route, read the
 * platform's per-step STREAM_MUSIC gains, and play a short, gently faded 1 kHz tone through
 * AudioTrack. No microphone, no third-party library, no internet permission.
 */
object CalibrationAudio {

    private val headphoneTypes: Set<Int> = buildSet {
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        add(AudioDeviceInfo.TYPE_USB_HEADSET)
        add(AudioDeviceInfo.TYPE_HEARING_AID)
        add(AudioDeviceInfo.TYPE_BLE_HEADSET)
    }

    private val routePriority = listOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
    )

    /**
     * On Android 13+ ask AudioManager which device media audio would actually route to.
     * This matters with Bluetooth earbuds: the output list can also contain an inactive
     * SCO/BLE node, and picking it would make the whole gain curve unreadable. If the
     * platform cannot answer, fall back to all outputs ordered by headphone priority.
     */
    private fun mediaOutputCandidates(am: AudioManager): List<AudioDeviceInfo> {
        val all = try {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        } catch (_: Exception) {
            emptyList()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val selected = am.getAudioDevicesForAttributes(attrs)
                if (selected.isNotEmpty()) return selected
            } catch (_: Exception) {
            }
        }
        return all
    }

    private fun kindFor(type: Int): HeadphoneKind? = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> HeadphoneKind.WIRED

        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> HeadphoneKind.BLUETOOTH

        AudioDeviceInfo.TYPE_USB_HEADSET -> HeadphoneKind.USB
        AudioDeviceInfo.TYPE_HEARING_AID -> HeadphoneKind.HEARING_AID
        else -> null
    }

    /**
     * Pick one connected headphone output. If several are connected we current pick the first
     * route returned by the platform; the user can disconnect the others if it is ambiguous.
     */
    fun detectRoute(context: Context, allowName: Boolean): CalibrationRoute? {
        val am = context.getSystemService(AudioManager::class.java) ?: return null
        val devices = mediaOutputCandidates(am)
        val info = devices
            .filter { it.type in headphoneTypes }
            .minByOrNull { routePriority.indexOf(it.type).let { p -> if (p < 0) 99 else p } }
            ?: return null
        val kind = kindFor(info.type) ?: return null
        val rawName = try {
            info.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
        val label = VolumeCalibrationMath.labelFor(rawName, allowName, kind)
        val key = VolumeCalibrationMath.deviceKey(info.type, rawName, allowName)
        return CalibrationRoute(
            deviceType = info.type,
            kind = kind,
            label = label,
            key = key,
            rawProductName = rawName,
            isBluetooth = kind == HeadphoneKind.BLUETOOTH,
        )
    }

    fun isHeadphoneTypeSupported(type: Int): Boolean = kindFor(type) != null

    /**
     * Read g(0..maxIndex) for STREAM_MUSIC on this device type. Index 0 is treated as mute
     * (null) regardless of what the platform reports. Returns a validated curve or null.
     */
    fun readGainCurve(context: Context, deviceType: Int, maxIndex: Int): List<Double?>? {
        val am = context.getSystemService(AudioManager::class.java) ?: return null
        val raw = MutableList<Double?>(maxIndex + 1) { null }
        for (i in 1..maxIndex) {
            raw[i] = try {
                val v = am.getStreamVolumeDb(AudioManager.STREAM_MUSIC, i, deviceType).toDouble()
                if (v.isNaN() || v.isInfinite()) null else v
            } catch (_: Exception) {
                null
            }
        }
        return VolumeCalibrationMath.validateGainCurve(raw, maxIndex)
    }

    data class MediaVolume(val index: Int, val maxIndex: Int) {
        val percent: Int
            get() = if (maxIndex <= 0) 0 else ((index.toDouble() / maxIndex) * 100.0).toInt().coerceIn(0, 100)
    }

    fun readMediaVolume(context: Context): MediaVolume {
        val am = context.getSystemService(AudioManager::class.java) ?: return MediaVolume(0, 0)
        return try {
            MediaVolume(maxOf(0, am.getStreamVolume(AudioManager.STREAM_MUSIC)), maxOf(0, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)))
        } catch (_: Exception) {
            MediaVolume(0, 0)
        }
    }
}

/**
 * One short 1.5 s tone per tap; no loop and no automatic volume increase. Start/finish fade
 * 50 ms to avoid clicks. Playback is always initiated from a UI click while a headphone route
 * is present; the caller must stop/release on lifecycle end.
 */
class CalibrationTonePlayer(context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var finishRunnable: Runnable? = null
    private var worker: Thread? = null

    @Volatile
    private var generation = 0L

    /**
     * Streaming mode is used instead of MODE_STATIC: Bluetooth (A2DP/LE) has a long, variable
     * pipeline, and a short blocking stream is the most compatible way to deliver a 1.5 s tone.
     * One tone per click; no loop, no automatic volume increase. Caller must stop/release on
     * lifecycle end.
     */
    fun play(dbfs: Int, onFinished: () -> Unit): Boolean {
        stop()
        val samples = CalibrationToneWave.samples(dbfs)
        val audioTrack: AudioTrack = try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(CalibrationToneWave.SAMPLE_RATE_HZ)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val minBufferBytes = AudioTrack.getMinBufferSize(
                CalibrationToneWave.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            val bufferBytes = maxOf(minBufferBytes, 8192)
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return false
        }
        if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
            try {
                audioTrack.release()
            } catch (_: Exception) {
            }
            return false
        }
        val token = ++generation
        track = audioTrack
        return try {
            // v0.10.1: suppress listening attribution for the calibration tone (see gate docs).
            CalibrationToneGate.active = true
            audioTrack.play()
            val writing = Thread {
                try {
                    var offset = 0
                    while (offset < samples.size && token == generation) {
                        val chunk = minOf(2048, samples.size - offset)
                        val written = audioTrack.write(samples, offset, chunk)
                        if (written <= 0) break
                        offset += written
                    }
                } catch (_: Exception) {
                    // stop()/release() from another callback can interrupt a blocking write.
                }
            }
            worker = writing
            writing.start()
            val done = Runnable {
                finishRunnable = null
                if (token == generation) {
                    stop()
                    onFinished()
                }
            }
            finishRunnable = done
            handler.postDelayed(done, CalibrationToneWave.DURATION_MS + 80L)
            true
        } catch (_: Exception) {
            CalibrationToneGate.active = false
            try {
                audioTrack.release()
            } catch (_: Exception) {
            }
            track = null
            false
        }
    }

    fun stop() {
        generation++
        CalibrationToneGate.active = false
        finishRunnable?.let { handler.removeCallbacks(it) }
        finishRunnable = null
        val t = track
        track = null
        if (t != null) {
            try {
                t.pause()
            } catch (_: Exception) {
            }
            try {
                t.flush()
            } catch (_: Exception) {
            }
            try {
                t.release()
            } catch (_: Exception) {
            }
        }
        worker = null
    }

    fun release() {
        stop()
    }
}
