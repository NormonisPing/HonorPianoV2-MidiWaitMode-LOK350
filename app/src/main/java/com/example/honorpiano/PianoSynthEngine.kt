package com.example.honorpiano

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

class PianoSynthEngine {

    private val sampleRate = 24000
    private val waveCache = ConcurrentHashMap<Int, ShortArray>()

    fun playNote(pitch: Int, durationSec: Float, volume: Float = 0.72f) {
        Thread {
            try {
                val pcm = getOrBuildPcm(pitch.coerceIn(21, 108), durationSec.coerceIn(0.18f, 2.4f), volume)
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufSize = maxOf(minBuf, pcm.size * 2)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong().coerceIn(200L, 2600L) + 120L)
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }.start()
    }

    private fun getOrBuildPcm(pitch: Int, durationSec: Float, volume: Float): ShortArray {
        val quantDur = ((durationSec * 10).toInt()).coerceIn(2, 24)
        val key = (pitch shl 8) or quantDur
        waveCache[key]?.let { return it }

        val realDur = quantDur / 10f
        val totalSamples = (sampleRate * realDur).toInt()
        val freq = 440.0 * 2.0.pow((pitch - 69) / 12.0)
        val out = ShortArray(totalSamples)

        val isBass = pitch < 55
        val isTreble = pitch > 80
        val h1 = if (isBass) 0.76 else if (isTreble) 0.82 else 0.66
        val h2 = if (isBass) 0.18 else if (isTreble) 0.14 else 0.22
        val h3 = if (isBass) 0.05 else if (isTreble) 0.04 else 0.08
        val h4 = if (isBass) 0.01 else if (isTreble) 0.0 else 0.04
        val decayRate = if (isBass) 2.1 else if (isTreble) 4.6 else 3.0

        var prev = 0.0
        val lpAlpha = if (isTreble) 0.45 else 0.85

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.006).coerceAtMost(1.0)
            val decay = exp(-decayRate * t / realDur)
            val release = if (i > totalSamples - 480) ((totalSamples - i) / 480.0).coerceAtLeast(0.0) else 1.0
            val env = attack * decay * release

            val w = 2.0 * PI * freq * t
            val raw = h1 * sin(w) +
                h2 * sin(2.0 * w) * exp(-2.2 * t) +
                h3 * sin(3.0 * w) * exp(-4.2 * t) +
                h4 * sin(4.0 * w) * exp(-6.5 * t)

            prev = prev + lpAlpha * (raw - prev)
            val sample = (prev * env * volume * 25000.0).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }

        if (waveCache.size < 260) waveCache[key] = out
        return out
    }
}
