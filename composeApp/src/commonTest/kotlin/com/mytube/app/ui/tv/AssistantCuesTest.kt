package com.mytube.app.ui.tv

import com.mytube.app.ui.settings.ClipPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class AssistantCuesTest {
    private val sounds = AssistantSounds(start = byteArrayOf(1), end = byteArrayOf(2), thinking = byteArrayOf(3))
    private val answer = byteArrayOf(9)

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
        val cues = AssistantCues(player, sounds)
        cues.listening { cues.recorded(heldSomething = true) }
        cues.say(answer)
        cues.answered()
        assertEquals(listOf("play 1", "loop 3", "play 9"), player.sounds)
    }

    @Test
    fun nothingHeardSoundsTheEndAndNeverThinks() {
        val player = Heard()
        val cues = AssistantCues(player, sounds)
        cues.listening { cues.recorded(heldSomething = false) }
        cues.notHeard()
        assertEquals(listOf("play 1", "play 2"), player.sounds)
    }

    @Test
    fun aRecordingTheGatewayMadeNothingOfEndsItsThinkingWithTheEndSound() {
        val player = Heard()
        val cues = AssistantCues(player, sounds)
        cues.recorded(heldSomething = true)
        cues.notHeard()
        assertEquals(listOf("loop 3", "play 2"), player.sounds)
    }

    @Test
    fun anAnswerWithNothingToSayStopsTheThinking() {
        val player = Heard()
        val cues = AssistantCues(player, sounds)
        cues.recorded(heldSomething = true)
        cues.answered()
        assertEquals(listOf("loop 3", "stop"), player.sounds)
    }

    @Test
    fun anAnswerEndingAsTheMicrophoneIsPressedAgainLeavesItsChime() {
        val player = Heard()
        val cues = AssistantCues(player, sounds)
        cues.recorded(heldSomething = true)
        cues.listening {}
        cues.answered()
        assertEquals(listOf("loop 3", "play 1"), player.sounds)
    }
}
