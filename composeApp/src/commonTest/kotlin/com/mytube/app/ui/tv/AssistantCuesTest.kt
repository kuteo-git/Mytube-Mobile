package com.mytube.app.ui.tv

import com.mytube.app.ui.settings.ClipPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class AssistantCuesTest {
    private val sounds = AssistantSounds(start = byteArrayOf(1), end = byteArrayOf(2), thinking = byteArrayOf(3))
    private val answer = shortArrayOf(9)

    /** The voice, heard into the same list: every write heard at once, but for [lasting]. */
    private class Voice(private val heard: MutableList<String>, private val lasting: Boolean = false) : SpeechOut {
        override suspend fun write(samples: ShortArray, rate: Int) {
            heard += "say ${samples.single()}"
            if (lasting) kotlinx.coroutines.awaitCancellation()
        }
        override suspend fun drained() {}
        override fun stop() {
            heard += "hush"
        }
    }

    /** Every clip ends at once, but for [lasting], which plays until replaced. */
    private class Heard : ClipPlayer {
        val sounds = mutableListOf<String>()
        override fun play(wav: ByteArray, onEnd: () -> Unit) {
            sounds += "play ${wav.single()}"
            onEnd()
        }
        override fun loop(sound: ByteArray) {
            sounds += "loop ${sound.single()}"
        }
        override fun stop() {
            sounds += "stop"
        }
    }

    @Test
    fun aQuestionHeardLoopsTheThinkingSoundUntilTheAnswerSpeaksWithNoEndSound() = runTest {
        val player = Heard()
        val cues = AssistantCues(player, Voice(player.sounds), sounds)
        cues.listening()
        cues.recorded(heldSomething = true)
        cues.say(answer, 48_000)
        cues.answered()
        assertEquals(listOf("hush", "play 1", "loop 3", "stop", "say 9"), player.sounds)
    }

    @Test
    fun nothingHeardSoundsTheEndAndNeverThinks() {
        val player = Heard()
        val cues = AssistantCues(player, Voice(player.sounds), sounds)
        cues.listening()
        cues.recorded(heldSomething = false)
        cues.notHeard()
        assertEquals(listOf("hush", "play 1", "hush", "play 2"), player.sounds)
    }

    @Test
    fun aRecordingTheGatewayMadeNothingOfEndsItsThinkingWithTheEndSound() {
        val player = Heard()
        val cues = AssistantCues(player, Voice(player.sounds), sounds)
        cues.recorded(heldSomething = true)
        cues.notHeard()
        assertEquals(listOf("loop 3", "hush", "play 2"), player.sounds)
    }

    @Test
    fun anAnswerWithNothingToSayStopsTheThinking() = runTest {
        val player = Heard()
        val cues = AssistantCues(player, Voice(player.sounds), sounds)
        cues.recorded(heldSomething = true)
        cues.answered()
        assertEquals(listOf("loop 3", "stop"), player.sounds)
    }

    @Test
    fun anAnswerEndingAsTheMicrophoneIsPressedAgainLeavesItsChime() = runTest {
        val player = Heard()
        val cues = AssistantCues(player, Voice(player.sounds), sounds)
        cues.recorded(heldSomething = true)
        cues.listening()
        cues.answered()
        assertEquals(listOf("loop 3", "hush", "play 1"), player.sounds)
    }

    /**
     * Reported: the thinking sound now and then never played. A question
     * asked while the last answer was still being said: that answer's piece
     * was cut off by the start sound and never ended, and when the new
     * answer began it was cancelled, and its cancellation stopped the
     * player, which by then played the thinking loop.
     */
    @Test
    fun anAnswerCutOffByTheMicrophoneNeverStopsTheNextQuestionsThinking() = runTest {
        val player = Heard()
        val cues = AssistantCues(player, Voice(player.sounds, lasting = true), sounds)
        val saying = launch { cues.say(answer, 48_000) }
        runCurrent()
        cues.listening()
        cues.recorded(heldSomething = true)
        saying.cancel()
        runCurrent()
        assertEquals(listOf("say 9", "hush", "play 1", "loop 3", "hush"), player.sounds)
    }
}
