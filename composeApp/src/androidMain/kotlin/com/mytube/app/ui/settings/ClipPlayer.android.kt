package com.mytube.app.ui.settings

import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

@Composable
actual fun rememberClipPlayer(): ClipPlayer {
    val context = LocalContext.current
    val player = remember { AndroidClipPlayer(File(context.cacheDir, "voice-sample.wav")) }
    DisposableEffect(player) { onDispose { player.stop() } }
    return player
}

private class AndroidClipPlayer(private val file: File) : ClipPlayer {
    private var playing: MediaPlayer? = null

    override fun play(wav: ByteArray, onEnd: () -> Unit) {
        stop()
        file.writeBytes(wav)
        val made = MediaPlayer()
        playing = made
        made.setDataSource(file.path)
        made.setOnCompletionListener {
            if (playing === made) {
                stop()
                onEnd()
            }
        }
        made.prepare()
        made.start()
    }

    override fun stop() {
        playing?.release()
        playing = null
    }
}
