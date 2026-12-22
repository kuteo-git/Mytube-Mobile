package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import com.mytube.app.ui.settings.ClipPlayer
import kotlin.coroutines.cancellation.CancellationException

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
 * The assistant's sounds on a [ClipPlayer] and its spoken answer on a
 * [SpeechOut]: the answer's first sound ends the thinking loop, a press of
 * the microphone ends anything.
 */
class AssistantCues(
    private val player: ClipPlayer,
    private val speech: SpeechOut,
    private val sounds: AssistantSounds,
) {
    private var thinking = false

    /**
     * The start sound. The remote is heard from the same moment, not once the
     * sound has ended: begun after it, the first word was lost (see [SpeechEnd]).
     */
    fun listening() {
        thinking = false
        speech.stop()
        player.play(sounds.start) {}
    }

    /** A recording that holds something is being looked for until the answer speaks. */
    fun recorded(heldSomething: Boolean) {
        if (!heldSomething) return
        thinking = true
        player.loop(sounds.thinking)
    }

    /** Nothing was made out of the question, so nothing is looked for. */
    fun notHeard() {
        thinking = false
        speech.stop()
        player.play(sounds.end) {}
    }

    /**
     * Queues a stretch of the answer behind what was said before it. Only the
     * voice stops when it is cancelled, never the player: a piece cut off by
     * the microphone, cancelled once the next answer began, once stopped that
     * answer's thinking sound.
     */
    suspend fun say(samples: ShortArray, rate: Int) {
        if (thinking) {
            thinking = false
            player.stop()
        }
        try {
            speech.write(samples, rate)
        } catch (e: CancellationException) {
            speech.stop()
            throw e
        }
    }

    /**
     * The answer said all it had, perhaps nothing: returns once it has been
     * heard. The loop stops, never a listening chime.
     */
    suspend fun answered() {
        if (thinking) {
            thinking = false
            player.stop()
        }
        try {
            speech.drained()
        } catch (e: CancellationException) {
            speech.stop()
            throw e
        }
    }

    fun stop() {
        thinking = false
        player.stop()
        speech.stop()
    }
}
