package com.fkbuddies.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.*

private const val RATE = 22050
private var playing: AudioTrack? = null

/** Every effect is made from math, so there are no sound files or libraries. */
private fun wave(seconds: Float, sample: (t: Float, fade: Float) -> Float): ShortArray {
    val n = (RATE * seconds).toInt()
    return ShortArray(n) { (sample(it / RATE.toFloat(), 1f - it / n.toFloat()).coerceIn(-1f, 1f) * 22000).toInt().toShort() }
}

private val noise = java.util.Random(7)
private fun hiss() = noise.nextFloat() * 2 - 1

val plop by lazy { wave(.25f) { t, f -> sin(2 * PI.toFloat() * (520 * t - 700 * t * t)) * f } }
val geiger by lazy { wave(.12f) { t, _ -> if ((t * 1000).toInt() % 40 < 3) hiss() else 0f } }
val crack by lazy { wave(.15f) { _, f -> hiss() * f * f * f } }
val shatter by lazy { wave(.9f) { t, f -> hiss() * f * f * f * .7f + sin(2 * PI.toFloat() * 55 * t) * f } }

fun play(sound: ShortArray) {
    runCatching {
        playing?.release()
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(sound.size * 2)
            .build()
        track.write(sound, 0, sound.size)
        track.play()
        playing = track
    }
}
