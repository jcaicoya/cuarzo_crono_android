package com.cuarzopolar.cuarzocrono.audio

import com.cuarzopolar.cuarzocrono.model.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ToneSynthTest {

    @Test
    fun noneIsEmpty() {
        assertEquals(0, ToneSynth.samples(Tone.None).size)
    }

    @Test
    fun lengthIsTheSumOfTheSegments() {
        for (tone in Tone.entries) {
            val expected = tone.segments.sumOf { ToneSynth.frames(it.second) }
            assertEquals(tone.name, expected, ToneSynth.samples(tone).size)
        }
        assertEquals(ToneSynth.SAMPLE_RATE, ToneSynth.samples(Tone.LongBeep).size) // 1 s
    }

    @Test
    fun startsAndEndsSilentAndNeverClips() {
        for (tone in Tone.entries.filter { it != Tone.None }) {
            val samples = ToneSynth.samples(tone)
            assertEquals(tone.name, 0, samples.first().toInt())
            assertTrue(tone.name, abs(samples.last().toInt()) < Short.MAX_VALUE * 0.01)
            val peak = samples.maxOf { abs(it.toInt()) }
            assertTrue(tone.name, peak <= Short.MAX_VALUE * ToneSynth.LEVEL + 1)
            assertTrue(tone.name, peak > Short.MAX_VALUE * ToneSynth.LEVEL * 0.9)
        }
    }

    @Test
    fun frequencyZeroIsSilence() {
        val samples = ToneSynth.samples(Tone.DoubleBeep)
        val gapStart = ToneSynth.frames(0.1)
        val gapEnd = gapStart + ToneSynth.frames(0.08)
        assertTrue((gapStart until gapEnd).all { samples[it].toInt() == 0 })
    }
}
