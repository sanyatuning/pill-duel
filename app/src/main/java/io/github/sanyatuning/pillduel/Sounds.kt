package io.github.sanyatuning.pillduel

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class Sounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        .build()

    private val ids = Sound.entries.associateWith { sound ->
        val file = File(context.cacheDir, "${sound.name}.wav")
        file.writeBytes(wav(synth(sound)))
        pool.load(file.path, 1)
    }

    fun play(sound: Sound) {
        pool.play(ids.getValue(sound), 1f, 1f, 1, 0, 1f)
    }

    fun release() = pool.release()

    private class Sweep(val fromHz: Double, val toHz: Double, val ms: Int, val volume: Double = 0.35)

    private fun synth(sound: Sound) = when (sound) {
        Sound.MOVE -> listOf(Sweep(900.0, 900.0, 25, 0.12))
        Sound.ROTATE -> listOf(Sweep(600.0, 1000.0, 50, 0.2))
        Sound.LAND -> listOf(Sweep(220.0, 90.0, 80, 0.4))
        Sound.CLEAR -> listOf(660.0, 880.0, 1100.0).map { Sweep(it, it, 60) }
        Sound.ATTACK -> listOf(Sweep(400.0, 1500.0, 160))
        Sound.GARBAGE -> listOf(Sweep(500.0, 140.0, 200))
        Sound.WIN -> listOf(523.0, 659.0, 784.0, 1047.0).map { Sweep(it, it, 130) }
        Sound.LOSE -> listOf(392.0, 311.0, 233.0).map { Sweep(it, it, 200) }
        Sound.COUNT -> listOf(Sweep(660.0, 660.0, 120, 0.3))
        Sound.GO -> listOf(Sweep(1320.0, 1320.0, 250, 0.3))
    }.flatMap(::render)

    private fun render(sweep: Sweep): List<Short> {
        val samples = SAMPLE_RATE * sweep.ms / 1000
        var phase = 0.0
        return List(samples) { i ->
            val progress = i.toDouble() / samples
            phase += 2 * PI * (sweep.fromHz + (sweep.toHz - sweep.fromHz) * progress) / SAMPLE_RATE
            val square = if (sin(phase) >= 0) 1.0 else -1.0
            val envelope = (1 - progress) * minOf(1.0, i / 40.0)
            (square * envelope * sweep.volume * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun wav(samples: List<Short>): ByteArray {
        val data = samples.size * 2
        return ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
            put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2).putShort(2).putShort(16)
            put("data".toByteArray()).putInt(data)
            samples.forEach { putShort(it) }
        }.array()
    }

    private companion object {
        const val SAMPLE_RATE = 22050
    }
}
