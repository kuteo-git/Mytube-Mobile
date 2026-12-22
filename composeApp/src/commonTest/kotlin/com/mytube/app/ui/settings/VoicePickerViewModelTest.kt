package com.mytube.app.ui.settings

import com.mytube.app.domain.model.Profile
import com.mytube.app.domain.model.VoiceCatalogue
import com.mytube.app.domain.repository.ServerRepository
import com.mytube.app.ui.cast.Prefs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VoicePickerViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the default comes first, then a chosen voice no longer listed, then the rest by name`() {
        val catalogue = VoiceCatalogue("Đức Trí", listOf("Ngọc Linh", "Đức Trí", "Adam", "Mai Anh"))
        assertEquals(
            listOf(
                VoiceRow("", listed = true),
                VoiceRow("Lê Yến", listed = false),
                VoiceRow("Adam", listed = true),
                VoiceRow("Đức Trí", listed = true),
                VoiceRow("Mai Anh", listed = true),
                VoiceRow("Ngọc Linh", listed = true),
            ),
            voiceRows(catalogue, chosen = "Lê Yến"),
        )
    }

    @Test
    fun `choosing a voice is remembered on this device`() = runTest(dispatcher) {
        val prefs = VoicePrefs("")
        val model = picker(prefs = prefs)
        model.choose(" Mai Anh ")
        advanceUntilIdle()
        assertEquals("Mai Anh", model.state.value.chosen)
        assertEquals("Mai Anh", prefs.voice)
    }

    @Test
    fun `a sample pauses the video only once it is about to be heard`() = runTest(dispatcher) {
        val server = Voices()
        val clips = Clips()
        val model = picker(server, clips = clips)
        var paused = 0

        model.toggleSample("Mai Anh") { paused++ }
        dispatcher.scheduler.runCurrent()
        assertEquals(VoiceSample.Fetching("Mai Anh"), model.state.value.sample)
        assertEquals(0, paused, "paused while the server was still synthesising")

        server.answer.complete(byteArrayOf(1))
        advanceUntilIdle()
        assertEquals(VoiceSample.Playing("Mai Anh"), model.state.value.sample)
        assertEquals(1, paused)
        assertEquals(listOf("Mai Anh"), server.asked)

        clips.end()
        assertEquals(VoiceSample.Silent, model.state.value.sample)
    }

    @Test
    fun `pressing the playing sample again stops it`() = runTest(dispatcher) {
        val server = Voices().also { it.answer.complete(byteArrayOf(1)) }
        val clips = Clips()
        val model = picker(server, clips = clips)
        model.toggleSample("Mai Anh") {}
        advanceUntilIdle()
        model.toggleSample("Mai Anh") {}
        assertEquals(VoiceSample.Silent, model.state.value.sample)
        assertTrue(clips.stopped > 0)
    }

    @Test
    fun `the default row plays the household's default voice`() = runTest(dispatcher) {
        val server = Voices().also { it.answer.complete(byteArrayOf(1)) }
        val model = picker(server)
        model.toggleSample("") {}
        advanceUntilIdle()
        assertEquals(listOf("Đức Trí"), server.asked)
        assertEquals(VoiceSample.Playing(""), model.state.value.sample)
    }

    @Test
    fun `a sample that cannot be had says so and plays nothing`() = runTest(dispatcher) {
        val server = Voices().also { it.answer.completeExceptionally(IllegalStateException("502")) }
        var paused = false
        val model = picker(server)
        model.toggleSample("Mai Anh") { paused = true }
        advanceUntilIdle()
        assertEquals(VoiceSample.Silent, model.state.value.sample)
        assertTrue(model.state.value.sampleFailed)
        assertEquals(false, paused)
    }

    private fun TestScope.picker(
        server: Voices = Voices(),
        prefs: VoicePrefs = VoicePrefs(""),
        clips: Clips = Clips(),
    ): VoicePickerViewModel {
        val model = VoicePickerViewModel(server, prefs, clips)
        advanceUntilIdle()
        return model
    }

    private class VoicePrefs(var voice: String) : Prefs() {
        override suspend fun ttsVoice() = voice
        override suspend fun setTtsVoice(voice: String) {
            this.voice = voice
        }
    }

    private class Clips : ClipPlayer {
        var stopped = 0
        private var onEnd: (() -> Unit)? = null
        override fun play(wav: ByteArray, onEnd: () -> Unit) {
            this.onEnd = onEnd
        }
        override fun loop(sound: ByteArray) = Unit
        override fun stop() {
            stopped++
            onEnd = null
        }
        fun end() = onEnd?.invoke()
    }

    private class Voices : ServerRepository {
        val answer = CompletableDeferred<ByteArray>()
        val asked = mutableListOf<String>()
        override suspend fun voices() = VoiceCatalogue("Đức Trí", listOf("Mai Anh", "Đức Trí"))
        override fun speech(text: String, voice: String) = kotlinx.coroutines.flow.emptyFlow<ByteArray>()

        override suspend fun voiceSample(voice: String): ByteArray {
            asked += voice
            return answer.await()
        }
        override suspend fun baseUrl() = "http://mac:8180"
        override suspend fun setBaseUrl(url: String) = Unit
        override suspend fun language() = ""
        override suspend fun setLanguage(tag: String) = Unit
        override suspend fun profiles() = emptyList<Profile>()
        override suspend fun profileId() = ""
        override suspend fun setProfileId(id: String) = Unit
        override suspend fun reachable(url: String) = true
    }
}
