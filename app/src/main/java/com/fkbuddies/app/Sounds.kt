package com.fkbuddies.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.*

private const val RATE = 22050
private var playing: AudioTrack? = null
private var ambient: AudioTrack? = null

/** Every effect is made from math, so there are no sound files or libraries. */
private fun wave(seconds: Float, sample: (t: Float, fade: Float) -> Float): ShortArray {
    val n = (RATE * seconds).toInt()
    return ShortArray(n) { (sample(it / RATE.toFloat(), 1f - it / n.toFloat()).coerceIn(-1f, 1f) * 22000).toInt().toShort() }
}

private val noise = java.util.Random(7)
private fun hiss() = noise.nextFloat() * 2 - 1
private fun tone(hz: Float, t: Float) = sin(2 * PI.toFloat() * hz * t)

val plop by lazy { wave(.25f) { t, f -> sin(2 * PI.toFloat() * (520 * t - 700 * t * t)) * f } }
val geiger by lazy { wave(.12f) { t, _ -> if ((t * 1000).toInt() % 40 < 3) hiss() else 0f } }
val crack by lazy { wave(.15f) { _, f -> hiss() * f * f * f } }
val shatter by lazy { wave(.9f) { t, f -> hiss() * f * f * f * .7f + tone(55f, t) * f } }
val clink by lazy { wave(.3f) { t, f -> (tone(2300f, t) + tone(3450f, t)) * .35f * f * f * f } }
val bubble by lazy { wave(.09f) { t, f -> sin(2 * PI.toFloat() * (260 * t + 2200 * t * t)) * .25f * f } }

private fun start(sound: ShortArray): AudioTrack {
    val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(sound.size * 2)
        .build()
    track.write(sound, 0, sound.size)
    track.play()
    return track
}

fun play(sound: ShortArray) {
    runCatching { playing?.release(); playing = start(sound) }
}

/** Background sounds use their own track so they never cut off an effect. */
fun playAmbient(sound: ShortArray) {
    runCatching { ambient?.release(); ambient = start(sound) }
}
