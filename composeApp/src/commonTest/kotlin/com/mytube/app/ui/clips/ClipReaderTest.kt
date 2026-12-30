package com.mytube.app.ui.clips

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.repository.ClipRepository
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.ui.cast.Prefs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ClipReaderTest {
    private val asked = mutableListOf<String>()

    private inner class Captions : ClipRepository by FakeClips() {
        override suspend fun captions(path: String): List<SubtitleCue> {
            asked += "read $path"
            return listOf(SubtitleCue(0.0, 2.0, path))
        }
        override suspend fun prepareSpeech(clipId: String, style: TranslationStyle, ttsVoice: String) {
            asked += "prepare $clipId ${style.wire}"
        }
    }

    /** Speaks one line a poll, three in all. */
    private inner class Server(var translated: TranslationStyle? = null) : NarrationRepository {
        var lines = 0
        var forgets = false
        override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) = error("a clip's voice is named")
        override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) {
            asked += "start $videoId ${style.wire}"
            lines = 0
        }
        override suspend fun chooseStyle(videoId: String, style: TranslationStyle) = error("a clip's voice is the device's")
        override suspend fun translation(videoId: String) = translated.let {
            if (it == null) VideoTranslation.Unknown else VideoTranslation(it, true, listOf(StyleProgress(it, 3, 3)))
        }
        override suspend fun stop(videoId: String, ttsVoice: String) { asked += "stop $videoId" }
        override suspend fun state(videoId: String, ttsVoice: String): Narration {
            if (forgets) {
                forgets = false
                return Narration.Empty
            }
            lines++
            val spoken = (0 until lines).map { NarrationClip(it * 2.0, 2.0, "$videoId/$it", "") }
            return Narration(if (lines < 3) NarrationStatus.Running else NarrationStatus.Done, lines, 3, spoken)
        }
    }

    private class Switches(narrates: Boolean, var subtitles: String) : PreferencesRepository by Prefs(narrates) {
        var narrates = narrates
        var style = TranslationStyle.Draft
        override suspend fun narration() = narrates
        override suspend fun setNarration(on: Boolean) { narrates = on }
        override suspend fun subtitleLanguage() = subtitles
        override suspend fun setSubtitleLanguage(language: String) { subtitles = language }
        override suspend fun clipStyle() = style
        override suspend fun setClipStyle(style: TranslationStyle) { this.style = style }
    }

    private fun clip(id: Int, language: String = "en") = Clip(
        "$id", "c", "c", "", 0.5f, 10.0, 1,
        captions = ClipCaptions.Spoken(language, "clip-$id", "/$id.$language", if (language == "vi") "" else "/$id.mt"),
    )
    private val clips = (0..9).map { clip(it) }

    private val server = Server()

    private fun TestScope.reader(switches: Switches) = ClipReader(Captions(), server, switches, backgroundScope).also {
        it.readSwitches()
        it.turn(0)
    }

    private fun ClipReader.turn(to: Int) = show(clips[to], clips.drop(to + 1))

    @Test
    fun withBothSwitchesOffTheServerIsAskedForNothing() = runTest {
        reader(Switches(narrates = false, subtitles = ""))
        advanceTimeBy(5_000)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun narrationArrivesAsItIsSpokenAndTheNextThreeAreMadeReady() = runTest {
        val reader = reader(Switches(narrates = true, subtitles = ""))
        advanceTimeBy(400)
        assertEquals(listOf("clip-0/0"), reader.state.value.lines.map { it.clipUrl })
        advanceTimeBy(5_000)
        assertEquals(3, reader.state.value.lines.size)
        assertEquals(setOf("start clip-0 draft", "prepare 1 draft", "prepare 2 draft", "prepare 3 draft"), asked.toSet())
        asked.clear()
        reader.turn(1)
        advanceTimeBy(5_000)
        assertEquals(setOf("start clip-1 draft", "prepare 4 draft"), asked.toSet(), "each is made ready once")
    }

    @Test
    fun aClipTurnedAwayFromIsSilentAtOnceAndItsPassIsStopped() = runTest {
        val reader = reader(Switches(narrates = true, subtitles = ""))
        advanceTimeBy(400)
        reader.turn(1)
        assertTrue(reader.state.value.lines.isEmpty())
        runCurrent()
        assertTrue("stop clip-0" in asked)
    }

    @Test
    fun clipsFlickedPastAskForNothing() = runTest {
        val reader = reader(Switches(narrates = true, subtitles = "vi-x-mt"))
        for (page in 1..4) {
            advanceTimeBy(200)
            reader.turn(page)
        }
        advanceTimeBy(400)
        assertEquals(listOf("start clip-4 draft"), asked.filter { it.startsWith("start") })
        assertTrue(asked.none { it.startsWith("read /1") || it.startsWith("prepare 2") })
    }

    @Test
    fun vietnameseSubtitlesAloneAreReadWithNoPassOnceTranslated() = runTest {
        server.translated = TranslationStyle.Draft
        val reader = reader(Switches(narrates = false, subtitles = "vi-x-mt"))
        advanceTimeBy(5_000)
        assertEquals(listOf("read /0.mt"), asked)
        assertEquals("/0.mt", reader.state.value.cues.single().text)
        reader.chooseStyle(TranslationStyle.Playful)
        advanceTimeBy(5_000)
        assertTrue("start clip-0 lay" in asked)
        assertTrue(reader.state.value.lines.isEmpty(), "it is read, not spoken")
        assertTrue(asked.count { it == "read /0.mt" } > 1, "read again as it is written")
    }

    @Test
    fun aVietnameseClipIsNeitherTranslatedNorNarrated() = runTest {
        val reader = reader(Switches(narrates = true, subtitles = "vi-x-mt"))
        reader.show(clip(20, "vi"), listOf(clip(21, "vi")))
        advanceTimeBy(5_000)
        assertEquals(listOf("read /20.vi"), asked)
    }

    @Test
    fun aPassTheServerForgotIsAskedForAgain() = runTest {
        server.forgets = true
        val reader = reader(Switches(narrates = true, subtitles = ""))
        advanceTimeBy(6_000)
        assertEquals(2, asked.count { it == "start clip-0 draft" })
        assertEquals(3, reader.state.value.lines.size)
    }

    @Test
    fun anotherVoiceOnTheSameClipIsStartedAndNotStopped() = runTest {
        val switches = Switches(narrates = true, subtitles = "")
        val reader = reader(switches)
        advanceTimeBy(400)
        reader.chooseStyle(TranslationStyle.Crude)
        advanceTimeBy(5_000)
        assertTrue("start clip-0 bua" in asked && "prepare 1 bua" in asked)
        assertTrue("stop clip-0" !in asked, "the stop would reach the new pass")
        assertEquals(TranslationStyle.Crude, switches.style)
    }

    @Test
    fun theSwitchesAreTheVideoPlayersAndReadAgain() = runTest {
        val switches = Switches(narrates = false, subtitles = "")
        val reader = reader(switches)
        runCurrent()
        reader.toggleNarration()
        reader.chooseSubtitles(ClipSubtitles.Original)
        runCurrent()
        assertEquals(true to "en", switches.narrates to switches.subtitles)
        reader.rest()
        switches.narrates = false
        switches.subtitles = "vi"
        reader.readSwitches()
        reader.turn(0)
        runCurrent()
        assertEquals(false to "vi", reader.state.value.run { narrating to subtitleLanguage })
    }

    @Test
    fun offTheScreenNothingGoesOn() = runTest {
        val reader = reader(Switches(narrates = true, subtitles = ""))
        advanceTimeBy(400)
        reader.rest()
        runCurrent()
        assertTrue("stop clip-0" in asked)
        assertTrue(reader.state.value.lines.isNotEmpty(), "it is the same clip when they are back")
        asked.clear()
        advanceTimeBy(5_000)
        assertEquals(emptyList(), asked)
    }
}
