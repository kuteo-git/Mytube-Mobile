package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import com.mytube.app.ui.settings.ClipPlayer
import com.mytube.app.ui.settings.playToEnd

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

    /** The start sound, then [listen]: the sound is never in the recording. */
    fun listening(listen: () -> Unit) {
        thinking = false
        player.play(sounds.start, listen)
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
        player.play(sounds.end) {}
    }

    suspend fun say(wav: ByteArray) {
        thinking = false
        player.playToEnd(wav)
    }

    /** The answer said all it had, perhaps nothing: the loop stops, never a listening chime. */
    fun answered() {
        if (thinking) stop()
    }

    fun stop() {
        thinking = false
        player.stop()
    }
}
