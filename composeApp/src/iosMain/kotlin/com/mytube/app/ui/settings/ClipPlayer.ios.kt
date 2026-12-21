package com.mytube.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes

@Composable
actual fun rememberClipPlayer(): ClipPlayer {
    val player = remember { IosClipPlayer() }
    DisposableEffect(player) { onDispose { player.stop() } }
    return player
}

private class IosClipPlayer : ClipPlayer {
    private val scope = MainScope()
    private var playing: AVAudioPlayer? = null
    private var watch: Job? = null

    @OptIn(ExperimentalForeignApi::class)
    override fun play(wav: ByteArray, onEnd: () -> Unit) {
        stop()
        val data = wav.usePinned { NSData.dataWithBytes(it.addressOf(0), wav.size.toULong()) }
        val made = AVAudioPlayer(data = data, error = null)
        playing = made
        made.play()
        // AVAudioPlayer reports its end to a delegate; a delegate object for
        // one sample is more machinery than asking it twice a second.
        watch = scope.launch {
            delay(200)
            while (made.playing) delay(100)
            if (playing === made) {
                playing = null
                onEnd()
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun loop(sound: ByteArray) {
        stop()
        val data = sound.usePinned { NSData.dataWithBytes(it.addressOf(0), sound.size.toULong()) }
        val made = AVAudioPlayer(data = data, error = null)
        made.numberOfLoops = -1
        playing = made
        made.play()
    }

    override fun stop() {
        watch?.cancel()
        watch = null
        playing?.stop()
        playing = null
    }
}
