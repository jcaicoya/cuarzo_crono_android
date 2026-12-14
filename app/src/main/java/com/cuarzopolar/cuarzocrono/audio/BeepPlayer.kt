package com.cuarzopolar.cuarzocrono.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.cuarzopolar.cuarzocrono.model.Tone
import java.util.concurrent.Executors

/** Plays the workout tones. An interface so UI tests can run silently. */
fun interface TonePlayer {
    fun play(tone: Tone)

    companion object {
        val Silent = TonePlayer { }
    }
}

/**
 * Generated tones on the media stream: they sound in silent mode, follow the media volume and
 * mix with the user's music (no audio focus is requested). Each tone cuts the one still playing.
 *
 * Creating and starting tracks can block, so all audio work runs on a private thread, never on
 * the main one.
 */
class BeepPlayer : TonePlayer {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "BeepPlayer") }

    /** Only touched on [executor]. */
    private val tracks = mutableMapOf<Tone, AudioTrack>()
    private var playing: AudioTrack? = null

    override fun play(tone: Tone) {
        if (tone == Tone.None) return
        executor.execute { runCatching { playNow(tone) } }
    }

    private fun playNow(tone: Tone) {
        playing?.let { if (it.playState != AudioTrack.PLAYSTATE_STOPPED) it.stop() }
        val track = tracks.getOrPut(tone) { makeTrack(tone) }
        if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
        track.reloadStaticData() // back to the first sample
        track.play()
        playing = track
    }

    private fun makeTrack(tone: Tone): AudioTrack {
        val samples = ToneSynth.samples(tone)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(ToneSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()
        track.write(samples, 0, samples.size)
        return track
    }
}
