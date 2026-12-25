package com.tingke.listening.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri

/**
 * v0.14.0: plays one short bundled conversation-reference clip through the media route.
 * No loop, no automatic volume change, no network, no recording. While the clip is playing
 * [CalibrationToneGate.active] suppresses listening attribution, exactly like the 1 kHz tone.
 */
class CalibrationReferencePlayer(context: Context) {
    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null
    private var generation = 0L

    fun play(resourceId: Int, onFinished: () -> Unit): Boolean {
        stop()
        val token = ++generation
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(appContext, Uri.parse("android.resource://${appContext.packageName}/$resourceId"))
            mp.setOnCompletionListener {
                if (token == generation) {
                    stop()
                    onFinished()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (token == generation) {
                    stop()
                    onFinished()
                }
                true
            }
            mp.prepare()
            CalibrationToneGate.active = true
            mp.start()
            player = mp
            true
        } catch (_: Exception) {
            CalibrationToneGate.active = false
            try {
                mp.release()
            } catch (_: Exception) {
            }
            player = null
            false
        }
    }

    fun stop() {
        generation++
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        CalibrationToneGate.active = false
    }

    fun release() = stop()
}
