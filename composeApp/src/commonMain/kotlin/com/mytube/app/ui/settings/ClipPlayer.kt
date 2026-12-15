package com.mytube.app.ui.settings

import androidx.compose.runtime.Composable

/**
 * Plays one short recording to its end: a voice's sample. Not the video's
 * player, which holds one picture and its narrator; a sample is heard over a
 * paused video.
 */
interface ClipPlayer {
    /** Plays [wav] from the start, replacing anything playing; [onEnd] when it finishes. */
    fun play(wav: ByteArray, onEnd: () -> Unit)

    /** Silent at once; the pending [onEnd] is never called. */
    fun stop()
}

/** Released when it leaves the composition. */
@Composable
expect fun rememberClipPlayer(): ClipPlayer
