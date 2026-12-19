package com.example.honorpiano

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.pow

class PianoSynthEngine(context: Context) {

    private val soundPool: SoundPool
    private val softIds = ConcurrentHashMap<Int, Int>()
    private val hardIds = ConcurrentHashMap<Int, Int>()
    private val basePitches = (21..108).toList()

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(16)
            .setAudioAttributes(attrs)
            .build()

        val am = context.assets
        for (bp in basePitches) {
            try {
                am.openFd("piano_samples/p_${bp}_soft.ogg").use { afd ->
                    softIds[bp] = soundPool.load(afd, 1)
                }
                am.openFd("piano_samples/p_${bp}_hard.ogg").use { afd ->
                    hardIds[bp] = soundPool.load(afd, 1)
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun playNote(pitch: Int, durationSec: Float, volume: Float = 0.85f) {
        val clamped = pitch.coerceIn(21, 108)
        val nearest = basePitches.minByOrNull { abs(it - clamped) } ?: 60
        // 音量 >= 0.72（右手主旋律或真琴重击）选强音层，否则选轻柔层
        val targetMap = if (volume >= 0.72f) hardIds else softIds
        val sid = targetMap[nearest] ?: softIds[nearest] ?: return
        val semitoneDiff = clamped - nearest
        val rate = (2.0.pow(semitoneDiff / 12.0)).toFloat().coerceIn(0.5f, 2.0f)
        val vol = volume.coerceIn(0.1f, 1.0f)
        soundPool.play(sid, vol, vol, 1, 0, rate)
    }

    fun release() {
        try {
            soundPool.release()
        } catch (_: Throwable) {
        }
    }
}
