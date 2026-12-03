package com.arcade.astrohopper.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.sin
import kotlin.random.Random

class RetroSoundEngine {
    private val sampleRate = 22050
    var muted = false

    fun playJump() = playTone(260.0, 580.0, 110, Wave.SQUARE, 0.25)
    fun playCoin() = playSequence(listOf(987.77 to 70, 1318.51 to 180), Wave.SQUARE, 0.25)
    fun playStomp() = playTone(190.0, 65.0, 95, Wave.TRIANGLE, 0.35)
    fun playFireball() = playTone(620.0, 140.0, 85, Wave.NOISE, 0.22)
    fun playWarpPipe() = playSequence(
        listOf(330.0 to 70, 261.6 to 70, 196.0 to 110), Wave.TRIANGLE, 0.30
    )
    fun playPowerUp() = playSequence(
        listOf(330.0 to 55, 392.0 to 55, 659.3 to 55, 523.3 to 55, 587.3 to 55, 784.0 to 110),
        Wave.SQUARE, 0.25
    )
    fun playBossRoar() = playTone(130.0, 48.0, 260, Wave.NOISE, 0.35)
    fun playStageClear() = playSequence(
        listOf(523.3 to 90, 659.3 to 90, 784.0 to 90, 1046.5 to 240), Wave.SQUARE, 0.28
    )

    private enum class Wave { SQUARE, TRIANGLE, NOISE }

    private fun playSequence(notes: List<Pair<Double, Int>>, wave: Wave, vol: Double) {
        if (muted) return
        Thread {
            notes.forEach { (freq, ms) -> writePcm(freq, freq, ms, wave, vol) }
        }.start()
    }

    private fun playTone(fStart: Double, fEnd: Double, ms: Int, wave: Wave, vol: Double) {
        if (muted) return
        Thread { writePcm(fStart, fEnd, ms, wave, vol) }.start()
    }

    private fun writePcm(fStart: Double, fEnd: Double, ms: Int, wave: Wave, vol: Double) {
        val count = (sampleRate * ms / 1000.0).toInt().coerceAtLeast(1)
        val buffer = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = fStart + (fEnd - fStart) * t
            val env = 1.0 - (t * 0.65)
            phase += freq / sampleRate
            if (phase >= 1.0) phase -= 1.0
            val raw = when (wave) {
                Wave.SQUARE -> if (phase < 0.5) 1.0 else -1.0
                Wave.TRIANGLE -> 1.0 - 4.0 * kotlin.math.abs(phase - 0.5)
                Wave.NOISE -> (Random.nextDouble() * 2.0 - 1.0) * sin(t * Math.PI)
            }
            buffer[i] = (raw * env * vol * Short.MAX_VALUE).toInt().toShort()
        }
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(ms.toLong() + 15L)
            track.release()
        } catch (_: Exception) { }
    }
}
