package com.cuarzopolar.cuarzocrono.audio

import com.cuarzopolar.cuarzocrono.model.Tone
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Turns a [Tone] into 16-bit mono PCM samples. Same synthesis as the iOS `BeepPlayer`. */
object ToneSynth {
    const val SAMPLE_RATE = 44_100

    /** Peak level, as a fraction of full scale. */
    const val LEVEL = 0.8

    /** Fade in and out of every segment, in seconds: avoids clicks. */
    const val FADE = 0.005

    /** Frames of a segment of [duration] seconds. */
    fun frames(duration: Double): Int = (SAMPLE_RATE * duration).toInt()

    /** Sine segments one after the other; frequency 0 is silence. */
    fun samples(tone: Tone): ShortArray {
        val total = tone.segments.sumOf { frames(it.second) }
        val samples = ShortArray(total)
        val fadeFrames = SAMPLE_RATE * FADE
        var offset = 0
        for ((frequency, duration) in tone.segments) {
            val count = frames(duration)
            for (i in 0 until count) {
                val envelope = min(1.0, min(i / fadeFrames, (count - i) / fadeFrames))
                val value = sin(2 * PI * frequency * i / SAMPLE_RATE) * LEVEL * envelope
                samples[offset + i] = (value * Short.MAX_VALUE).roundToInt().toShort()
            }
            offset += count
        }
        return samples
    }
}
