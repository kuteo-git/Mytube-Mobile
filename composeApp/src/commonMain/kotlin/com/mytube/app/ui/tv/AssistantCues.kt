package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import com.mytube.app.ui.settings.ClipPlayer
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The R1 speaker's own sounds, so a question asked at the television sounds
 * as one asked at the speaker: [start] as it begins to listen, [thinking]
 * looped while a question heard is looked for, [end] only when nothing will be.
 */
class AssistantSounds(val start: ByteArray, val end: ByteArray, val thinking: ByteArray)

/** Null where nothing listens through a remote. */
@Composable
expect fun rememberAssistantSounds(): AssistantSounds?

/**
 * The assistant's sounds and its spoken answer, on one [ClipPlayer], so each
 * ends the one before it: the answer's first piece ends the thinking loop, a
 * press of the microphone ends anything.
 */
class AssistantCues(private val player: ClipPlayer, private val sounds: AssistantSounds) {
    private var thinking = false

    /** Which sound the player holds now: a piece cut off stops nothing after it. */
    private var clip = 0

    /**
     * The start sound. The remote is heard from the same moment, not once the
     * sound has ended: begun after it, the first word was lost (see [SpeechEnd]).
     */
    fun listening() {
        thinking = false
        clip++
        player.play(sounds.start) {}
    }

    /** A recording that holds something is being looked for until the answer speaks. */
    fun recorded(heldSomething: Boolean) {
        if (!heldSomething) return
        thinking = true
        clip++
        player.loop(sounds.thinking)
    }

    /** Nothing was made out of the question, so nothing is looked for. */
    fun notHeard() {
        thinking = false
        clip++
        player.play(sounds.end) {}
    }

    /**
     * Says one piece of the answer and returns at its end. Cancelled, it stops
     * the player only while the piece is still what it plays: a piece cut off
     * by the microphone, cancelled once the next answer began, stopped that
     * answer's thinking sound.
     */
    suspend fun say(wav: ByteArray) {
        thinking = false
        val mine = ++clip
        suspendCancellableCoroutine { done ->
            player.play(wav) { done.resume(Unit) }
            done.invokeOnCancellation { if (clip == mine) stop() }
        }
    }

    /** The answer said all it had, perhaps nothing: the loop stops, never a listening chime. */
    fun answered() {
        if (thinking) stop()
    }

    fun stop() {
        thinking = false
        clip++
        player.stop()
    }
}
