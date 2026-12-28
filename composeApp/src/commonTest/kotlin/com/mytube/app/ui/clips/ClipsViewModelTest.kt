package com.mytube.app.ui.clips

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipGenre
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.ClipWatch
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.repository.ClipRepository
import com.mytube.app.ui.cast.Prefs
import com.mytube.app.ui.watch.RecordedPasses
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private fun clip(id: String, handle: String = "c$id") =
    Clip(id, handle, handle, "", aspect = 0.5f, durationSeconds = 10.0, likes = 1)

internal class FakeClips : ClipRepository {
    val answers = ArrayDeque<List<Clip>>()
    val asked = mutableListOf<List<String>>()
    val watched = mutableListOf<ClipWatch>()
    var refuses = false

    override suspend fun next(count: Int, have: List<String>): List<Clip> {
        asked += have
        if (refuses) error("no answer")
        return answers.removeFirstOrNull().orEmpty()
    }
    override suspend fun watched(watch: ClipWatch) { watched += watch }
    override suspend fun react(clipId: String, reaction: ClipReaction) { if (refuses) error("no answer") }
    override suspend fun save(clipId: String, saved: Boolean) { if (refuses) error("no answer") }
    override suspend fun saved(offset: Int): List<Clip> = answers.removeFirstOrNull().orEmpty()
    override suspend fun follow(handle: String, followed: Boolean) = Unit
    override suspend fun followed(): List<ClipChannel> = emptyList()
    override suspend fun genres(): List<ClipGenre> = emptyList()
    override suspend fun chooseGenres(keys: List<String>) = Unit
    override suspend fun captions(path: String): List<SubtitleCue> = emptyList()
    override suspend fun prepareSpeech(clipId: String, style: TranslationStyle, ttsVoice: String) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class ClipsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clips = FakeClips()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun page(from: Int, count: Int = 10) = (from until from + count).map { clip("$it") }
    private fun model(source: ClipSource = ClipSource.ForYou) = ClipsViewModel(clips, RecordedPasses(), Prefs(), source)

    @Test
    fun nothingIsAskedForUntilTheTabIsOnTheScreen() = runTest(dispatcher) {
        clips.answers += page(0)
        val model = model()
        runCurrent()
        assertTrue(clips.asked.isEmpty())
        model.setShowing(true)
        runCurrent()
        assertEquals(1, clips.asked.size)
    }

    @Test
    fun moreAreAskedForBeforeTheyRunOutNamingThoseHeld() = runTest(dispatcher) {
        clips.answers += page(0)
        clips.answers += page(8)
        val model = model()
        model.setShowing(true)
        runCurrent()
        repeat(3) { model.turnTo(it + 1, 1.0) }
        runCurrent()
        assertEquals(1, clips.asked.size)
        model.turnTo(4, 1.0)
        runCurrent()
        assertEquals((0 until 10).map { "$it" }, clips.asked.last())
        // Two the server gave again are held once: a repeated key crashes the pager.
        assertEquals((0 until 18).map { "$it" }, model.state.value.clips.map { it.id })
    }

    @Test
    fun aClipIsSeenAsItIsTurnedToAndWeighedAsItIsLeft() = runTest(dispatcher) {
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.turnTo(1, 25.0)
        runCurrent()
        // The first is seen once its list is there, with no swipe.
        assertTrue(ClipWatch("0", 25.0, 2) in clips.watched)
        assertTrue(ClipWatch("1", 0.0, 0) in clips.watched)
    }

    @Test
    fun theFirstClipIsSeenThoughTheAppIsClosedOnIt() = runTest(dispatcher) {
        clips.answers += page(0)
        model().setShowing(true)
        runCurrent()
        assertEquals(listOf(ClipWatch("0", 0.0, 0)), clips.watched)
    }

    @Test
    fun withEveryClipSeenItSaysSoAndKeepsAskingOnlyWhileShown() = runTest(dispatcher) {
        val model = model()
        model.setShowing(true)
        runCurrent()
        assertEquals(ClipsEnd.AllSeen, model.state.value.end)
        clips.answers += emptyList<Clip>()
        clips.answers += page(0)
        advanceTimeBy(21_000)
        assertEquals(10, model.state.value.clips.size)

        val hidden = model()
        hidden.setShowing(true)
        runCurrent()
        hidden.setShowing(false)
        val before = clips.asked.size
        advanceTimeBy(60_000)
        assertEquals(before, clips.asked.size)
    }

    @Test
    fun aServerThatDoesNotAnswerIsSaidAndAskedAgainOnRequest() = runTest(dispatcher) {
        clips.refuses = true
        val model = model()
        model.setShowing(true)
        runCurrent()
        assertEquals(ClipsEnd.Unreachable, model.state.value.end)
        clips.refuses = false
        clips.answers += page(0)
        model.retry()
        runCurrent()
        assertEquals(10, model.state.value.clips.size)
    }

    @Test
    fun whatTheServerRefusedIsPutBack() = runTest(dispatcher) {
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        clips.refuses = true
        model.save(model.state.value.clips[0], true)
        assertTrue(model.state.value.clips[0].saved)
        runCurrent()
        assertFalse(model.state.value.clips[0].saved)
    }

    @Test
    fun followingAChannelIsShownOnEveryClipOfIt() = runTest(dispatcher) {
        clips.answers += listOf(clip("1", "same"), clip("2", "other"), clip("3", "same"))
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.follow(model.state.value.clips[0], true)
        assertEquals(listOf(true, false, true), model.state.value.clips.map { it.followed })
    }

    @Test
    fun aDislikedChannelsClipsStillToComeAreTakenAway() = runTest(dispatcher) {
        clips.answers += listOf(clip("0", "bad"), clip("1", "bad"), clip("2", "good"), clip("3", "bad"), clip("4", "good"))
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.turnTo(1, 1.0)
        model.setShowing(false)
        model.react(model.state.value.clips[1], ClipReaction.Dislike)
        assertEquals(listOf("0", "1", "2", "4"), model.state.value.clips.map { it.id })
        assertEquals("1", model.state.value.current?.id, "the one showing stays until it is swiped")
    }

    @Test
    fun aDislikeAmongTheSavedTakesNothingAway() = runTest(dispatcher) {
        val model = model(ClipSource.Saved(listOf(clip("0", "bad"), clip("1", "bad")), at = 0))
        model.react(model.state.value.clips[0], ClipReaction.Dislike)
        assertEquals(2, model.state.value.clips.size)
    }

    @Test
    fun theSavedShelfOpensAtTheOnePressedAndEnds() = runTest(dispatcher) {
        val model = model(ClipSource.Saved(page(0, 3), at = 2))
        assertEquals("2", model.state.value.current?.id)
        model.setShowing(true)
        runCurrent()
        assertEquals(ClipsEnd.ThatIsAll, model.state.value.end)
        assertTrue(clips.asked.isEmpty())
    }
}
