package com.mytube.app.ui.settings

import androidx.compose.runtime.Composable
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Plays one short recording to its end: a voice's sample. Not the video's
 * player, which holds one picture and its narrator; a sample is heard over a
 * paused video.
 */
interface ClipPlayer {
    /** Plays [wav] from the start, replacing anything playing; [onEnd] when it finishes. */
    fun play(wav: ByteArray, onEnd: () -> Unit)

    /** Plays [sound] over and over, replacing anything playing, until stopped or replaced. */
    fun loop(sound: ByteArray)

    /** Silent at once; the pending [onEnd] is never called. */
    fun stop()
}

/** Plays [wav] and returns at its end; cancelled, the clip stops. A [ClipPlayer.stop] from elsewhere never returns. */
suspend fun ClipPlayer.playToEnd(wav: ByteArray) = suspendCancellableCoroutine { done ->
    play(wav) { done.resume(Unit) }
    done.invokeOnCancellation { stop() }
}

/** Released when it leaves the composition. */
@Composable
expect fun rememberClipPlayer(): ClipPlayer
