package com.mytube.app.ui.clips

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
    var takes = 0L

    /** What the server was left with, in the order it was; the first of [followsTake] is how long the next takes. */
    val follows = mutableListOf<Boolean>()
    val followsTake = ArrayDeque<Long>()

    override suspend fun next(count: Int, have: List<String>): List<Clip> {
        asked += have
        if (refuses) error("no answer")
        val answer = answers.removeFirstOrNull().orEmpty()
        delay(takes)
        return answer
    }
    override suspend fun covers(count: Int, keep: List<String>): List<Clip> = answers.removeFirstOrNull().orEmpty()
    override suspend fun watched(profileId: String, watch: ClipWatch) {
        assertEquals(PROFILE, profileId)
        watched += watch
    }
    override suspend fun react(clipId: String, reaction: ClipReaction) { if (refuses) error("no answer") }
    override suspend fun save(clipId: String, saved: Boolean) { if (refuses) error("no answer") }
    override suspend fun saved(offset: Int): List<Clip> = answers.removeFirstOrNull().orEmpty()
    override suspend fun follow(handle: String, followed: Boolean) {
        delay(followsTake.removeFirstOrNull() ?: 0)
        follows += followed
    }
    override suspend fun followed(): List<ClipChannel> = emptyList()
    override suspend fun genres(): List<ClipChoice> = emptyList()
    override suspend fun chooseGenres(keys: List<String>) = Unit
    override suspend fun regions(): List<ClipChoice> = emptyList()
    override suspend fun chooseRegions(keys: List<String>) = Unit
    override suspend fun captions(path: String): List<SubtitleCue> = emptyList()
    override suspend fun prepareSpeech(clipId: String, style: TranslationStyle, ttsVoice: String) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class ClipsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clips = FakeClips()
    private var now = 0L

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun page(from: Int, count: Int = 10) = (from until from + count).map { clip("$it") }
    private fun model(source: ClipSource = ClipSource.ForYou) = ClipsViewModel(clips, RecordedPasses(), Prefs(), source, PROFILE, television = false, nowMillis = { now })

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
        assertTrue(ClipWatch("0", 25.0, 2, picked = false) in clips.watched)
        assertTrue(ClipWatch("1", 0.0, 0, picked = false) in clips.watched)
    }

    @Test
    fun theClipLeftKeepsItsPlaceUntilAnotherIsTurnedTo() = runTest(dispatcher) {
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        assertEquals(0.0, model.leftAt("0"))
        model.leave("0", watchedSeconds = 25.0, positionSeconds = 5.0)
        assertEquals(5.0, model.leftAt("0"))
        assertEquals(0.0, model.leftAt("1"))
        model.turnTo(0, 0.0)
        assertEquals(5.0, model.leftAt("0"), "the screen says its page again as it comes back")
        model.turnTo(1, 0.0)
        assertEquals(0.0, model.leftAt("0"), "a clip swiped back to starts from its beginning")
    }

    @Test
    fun theFirstClipIsSeenThoughTheAppIsClosedOnIt() = runTest(dispatcher) {
        clips.answers += page(0)
        model().setShowing(true)
        runCurrent()
        assertEquals(listOf(ClipWatch("0", 0.0, 0, picked = false)), clips.watched)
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
        model.follow(model.state.value.clips[0].handle, true, refused = {})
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
    fun aCoverPickedGoesOnThroughTheRestThenWhatWasWaiting() = runTest(dispatcher) {
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.turnTo(1, 3.0)
        model.setShowing(false)
        val covers = listOf(clip("a"), clip("b"), clip("3"), clip("c"))
        model.startFrom(covers[1], covers)
        model.setShowing(true)
        runCurrent()
        assertEquals("b", model.state.value.current?.id)
        assertEquals(listOf("a", "b", "3", "c", "2", "4", "5"), model.state.value.clips.take(7).map { it.id }, "the two seen are gone, and none is there twice")
        assertEquals(setOf("0", "1", "b"), model.seen)
        assertTrue(clips.watched.last() == ClipWatch("b", 0.0, 0, picked = true))
        model.turnTo(4, 5.0)
        runCurrent()
        assertTrue(ClipWatch("b", 5.0, 0, picked = true) in clips.watched, "to the end")
        assertTrue(ClipWatch("2", 0.0, 0, picked = false) in clips.watched, "what was waiting was dealt")
    }

    @Test
    fun aCoverThatLeftTheShelfAsItWasPressedStillOpens() = runTest(dispatcher) {
        val model = model()
        model.startFrom(clip("gone"), listOf(clip("a")))
        assertEquals("gone", model.state.value.current?.id)
    }

    @Test
    fun anAnswerOnItsWayDoesNotLandAmongTheCovers() = runTest(dispatcher) {
        clips.takes = 1_000
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.startFrom(clip("a"), listOf(clip("a"), clip("b")))
        advanceTimeBy(1_500)
        assertEquals(listOf("a", "b"), model.state.value.clips.map { it.id })
        // Off the screen, or it asks again for as long as the test's clock can run.
        model.setShowing(false)
    }

    @Test
    fun clipsLeftWaitingForHoursAreChosenAgainAfterTheOneOnTheScreen() = runTest(dispatcher) {
        clips.answers += page(0)
        clips.answers += page(20)
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.setShowing(false)
        now += 60 * 60 * 1000
        model.setShowing(true)
        runCurrent()
        assertEquals("1", model.state.value.clips[1].id, "an hour is nothing")
        model.setShowing(false)
        now += 7 * 60 * 60 * 1000
        model.setShowing(true)
        runCurrent()
        assertEquals(listOf("0", "20"), model.state.value.clips.take(2).map { it.id })
    }

    /** Six hours on, what waited here goes, and never the covers just picked from. */
    @Test
    fun aCoverPickedHoursLaterStillGoesOnThroughTheRestOfThem() = runTest(dispatcher) {
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.setShowing(false)
        now += 7 * 60 * 60 * 1000L

        val covers = listOf(clip("a"), clip("b"), clip("c"))
        model.startFrom(covers[0], covers)
        clips.answers += page(20)
        model.setShowing(true)
        runCurrent()

        assertEquals(listOf("a", "b", "c") + (20..29).map { "$it" }, model.state.value.clips.map { it.id })
    }

    /** The corner's clip is taken down after another has been opened from its cover. */
    @Test
    fun aClipLeftAfterAnotherWasPickedIsStillToldAndTheOtherStartsAtItsStart() = runTest(dispatcher) {
        val model = ClipsViewModel(clips, RecordedPasses(), Prefs(), ClipSource.Saved(listOf(clip("0")), 0), PROFILE, television = true)
        model.setShowing(true)
        model.startFrom(clip("9"), listOf(clip("9")))
        model.leave("0", watchedSeconds = 25.0, positionSeconds = 5.0)
        runCurrent()
        assertEquals(0.0, model.leftAt("9"))
        assertTrue(clips.watched.none { it.clipId == "9" && it.seconds > 0 }, "${clips.watched}")
        assertTrue(ClipWatch("0", 25.0, 2, picked = false) in clips.watched, "${clips.watched}")
    }

    @Test
    fun aTelevisionLeftOnCountsAClipForThreeRoundsOrTwoMinutes() = runTest(dispatcher) {
        val long = clip("long").copy(durationSeconds = 100.0)
        val model = ClipsViewModel(clips, RecordedPasses(), Prefs(), ClipSource.Saved(listOf(clip("0"), long), 0), PROFILE, television = true)
        model.setShowing(true)
        model.turnTo(1, 8 * 3600.0)
        model.leave("long", 8 * 3600.0, 0.0)
        runCurrent()
        assertTrue(ClipWatch("0", 120.0, 12, picked = false) in clips.watched, "${clips.watched}")
        assertTrue(ClipWatch("long", 300.0, 3, picked = false) in clips.watched)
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

    private fun TestScope.shownOnTheThird(): ClipsViewModel {
        clips.answers += page(0)
        val model = model()
        model.setShowing(true)
        runCurrent()
        model.turnTo(1, 1.0)
        model.turnTo(2, 1.0)
        runCurrent()
        return model
    }

    @Test
    fun withOtherCountriesChosenTheClipsAfterThisOneAreChosenAgain() = runTest(dispatcher) {
        val model = shownOnTheThird()
        clips.answers += page(100, 5)
        model.chooseAgain()
        assertEquals(10, model.state.value.clips.size, "nothing goes before there is something in its place")
        runCurrent()
        assertEquals(listOf("0", "1", "2"), clips.asked.last())
        assertEquals(listOf("0", "1", "2", "100", "101", "102", "103", "104"), model.state.value.clips.map { it.id })
        assertEquals("2", model.state.value.current?.id)
    }

    @Test
    fun anAnswerAskedForBeforeTheCountriesChangedIsNotUsed() = runTest(dispatcher) {
        clips.answers += page(0)
        clips.answers += page(50, 5)
        clips.answers += page(100, 5)
        clips.takes = 100
        val model = model()
        model.setShowing(true)
        advanceTimeBy(101)
        model.turnTo(5, 1.0)
        advanceTimeBy(50)
        model.chooseAgain()
        advanceTimeBy(500)
        val ids = model.state.value.clips.map { it.id }
        assertTrue("50" !in ids, "$ids")
        assertEquals(listOf("5", "100"), ids.subList(5, 7))
    }

    @Test
    fun aCountryWithNoClipYetEmptiesWhatIsToCome() = runTest(dispatcher) {
        val model = shownOnTheThird()
        model.chooseAgain()
        runCurrent()
        assertEquals(listOf("0", "1", "2"), model.state.value.clips.map { it.id })
        assertEquals(ClipsEnd.AllSeen, model.state.value.end)
        model.setShowing(false)
    }

    @Test
    fun aServerThatDidNotAnswerIsAskedAgainAtTheNextSwipe() = runTest(dispatcher) {
        val model = shownOnTheThird()
        clips.refuses = true
        model.chooseAgain()
        runCurrent()
        assertEquals(10, model.state.value.clips.size)
        clips.refuses = false
        clips.answers += page(100, 5)
        model.turnTo(3, 1.0)
        runCurrent()
        assertEquals(listOf("3", "100"), model.state.value.clips.map { it.id }.subList(3, 5))
    }

    @Test
    fun theSavedShelfIsNotChosenByCountry() = runTest(dispatcher) {
        val model = model(ClipSource.Saved(page(0), at = 0))
        model.setShowing(true)
        model.chooseAgain()
        runCurrent()
        assertTrue(clips.asked.isEmpty())
        assertEquals(10, model.state.value.clips.size)
    }

    @Test
    fun theLastCountryStaysTickedAndTheLastGenreNeedNot() {
        val rows = listOf(ClipChoice("vn", true), ClipChoice("kr", false))
        assertEquals(rows, ticked(rows, "vn", mayBeNone = false))
        assertEquals(listOf("vn", "kr"), ticked(rows, "kr", mayBeNone = false).filter { it.chosen }.map { it.key })
        assertTrue(ticked(rows, "vn", mayBeNone = true).none { it.chosen })
    }

    @Test
    fun unfollowedAndFollowedAgainAtOnceTheServerHearsThemInOrder() = runTest(dispatcher) {
        clips.followsTake += listOf(500L, 0L)
        val model = model()
        model.follow("a", false, refused = {})
        model.follow("a", true, refused = {})
        advanceTimeBy(1_000)
        assertEquals(listOf(false, true), clips.follows)
    }
}

private const val PROFILE = "u_a"
