package com.mytube.app.ui.settings

import androidx.compose.runtime.Composable

/** The jvm target only runs tests and has no speaker. */
@Composable
actual fun rememberClipPlayer(): ClipPlayer = object : ClipPlayer {
    override fun play(wav: ByteArray, onEnd: () -> Unit) = Unit
    override fun loop(sound: ByteArray) = Unit
    override fun stop() = Unit
}
