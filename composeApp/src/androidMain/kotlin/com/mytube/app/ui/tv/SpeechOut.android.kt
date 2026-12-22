package com.mytube.app.ui.tv

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberSpeechOut(): SpeechOut? {
    val out = remember { TrackSpeechOut() }
    DisposableEffect(out) { onDispose { out.stop() } }
    return out
}

/**
 * One streaming AudioTrack per answer, built at the first piece's rate. A
 * write blocks until the track takes it, so every write and release runs on
 * one thread, in order; [stop] pauses the track from any thread, which ends
 * a blocked write, and releases it on that thread after the write returns.
 */
private class TrackSpeechOut : SpeechOut {
    private val writing = Dispatchers.IO.limitedParallelism(1)
    private val releasing = CoroutineScope(SupervisorJob() + writing)

    private class Playing(val track: AudioTrack, val rate: Int, val bufferFrames: Int) {
        var frames = 0L
    }

    @Volatile
    private var playing: Playing? = null

    override suspend fun write(samples: ShortArray, rate: Int) = withContext(writing) {
        val now = playing?.takeIf { it.rate == rate } ?: run {
            stop()
            opened(rate).also { playing = it }
        }
        var at = 0
        while (at < samples.size && playing === now) {
            val n = now.track.write(samples, at, samples.size - at)
            if (n <= 0) break
            at += n
        }
        now.frames += at
    }

    override suspend fun drained() {
        val now = playing ?: return
        val heard = now.frames
        // A track holding less than its start threshold never starts: the
        // end of an answer is pushed through with silence.
        withContext(writing) {
            if (playing === now) now.track.write(ShortArray(now.bufferFrames), 0, now.bufferFrames)
        }
        while (playing === now && now.track.playbackHeadPosition < heard) delay(DRAIN_POLL_MILLIS)
    }

    override fun stop() {
        val now = playing ?: return
        playing = null
        now.track.pause()
        now.track.flush()
        releasing.launch { now.track.release() }
    }

    private fun opened(rate: Int): Playing {
        val minimum = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bytes = maxOf(minimum * 2, rate / 10 * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bytes)
            .build()
        track.play()
        return Playing(track, rate, bytes / 2)
    }

    private companion object {
        const val DRAIN_POLL_MILLIS = 30L
    }
}
