package com.mytube.app.ui.tv

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.mytube.app.R
import kotlin.concurrent.thread

@Composable
actual fun rememberRemoteListener(): RemoteListener? {
    val context = LocalContext.current
    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val listener = remember { AudioRecordListener() }
    DisposableEffect(listener) { onDispose { listener.cancel() } }
    return if (allowed) listener else null
}

@Composable
actual fun rememberAssistantSounds(): AssistantSounds? {
    val resources = LocalContext.current.resources
    return remember {
        fun read(id: Int) = resources.openRawResource(id).use { it.readBytes() }
        AssistantSounds(
            start = read(R.raw.assistant_start),
            end = read(R.raw.assistant_end),
            thinking = read(R.raw.assistant_thinking),
        )
    }
}

/**
 * The remote's voice arrives as the system's voice-recognition input (the
 * television's remote submix) once the press has opened its microphone.
 */
private class AudioRecordListener : RemoteListener {
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var take = 0

    override fun start(onDone: (ByteArray?) -> Unit) {
        val mine = ++take
        thread(name = "remote-listener") {
            val wav = record { take == mine }
            main.post { if (take == mine) onDone(wav) }
        }
    }

    override fun cancel() {
        take++
    }

    private fun record(current: () -> Boolean): ByteArray? {
        val rate = SpeechEnd.SAMPLE_RATE
        val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minimum * 4)
        } catch (_: SecurityException) {
            return null
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        val pcm = ShortArray(rate * (SpeechEnd.LONGEST_MILLIS / 1000).toInt())
        val slice = rate / 10
        var filled = 0
        val end = SpeechEnd()
        try {
            record.startRecording()
            while (current() && filled + slice <= pcm.size) {
                val n = record.read(pcm, filled, slice)
                if (n <= 0) break
                val stop = end.heard(pcm, filled, filled + n)
                filled += n
                if (stop) break
            }
        } finally {
            record.stop()
            record.release()
        }
        if (!end.spoke) return null
        // The input being switched at the press is not the question.
        val skip = (rate * SpeechEnd.SWITCHING_MILLIS / 1000).toInt().coerceAtMost(filled)
        return wavOf(pcm.copyOfRange(skip, filled), filled - skip, rate)
    }
}
