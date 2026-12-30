package com.mytube.app.domain.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ClipDeckTest {

    private class FakePicture : ClipPicture {
        var url = ""
        var opens = 0
        var playing = false
        var rewinds = 0
        var unreachable = false
        var isOpen = false
        override var hasFrame = false
        override var hasFailed = false
        override var onChange: () -> Unit = {}
        override fun open(clip: DeckClip, at: Double) {
            url = clip.url
            positionSeconds = at
            opens++
            isOpen = true
            playing = false
            hasFrame = false
            hasFailed = unreachable
        }
        override fun letGo() { isOpen = false; playing = false; hasFrame = false }
        override fun play() { playing = true }
        override fun pause() { playing = false }
        override fun seekTo(seconds: Double) { positionSeconds = seconds; if (seconds == 0.0) rewinds++ }
        override var positionSeconds = 0.0
        override var volume = 1f
        fun draw() { hasFrame = true; onChange() }
    }

    private val time = TestTimeSource()
    private val nothingOpen = List<DeckClip?>(DECK_PICTURES) { null }
    private val clips = List(8) { DeckClip("c$it", "http://lan/$it.mp4", 9f / 16f) }
    private val pictures = List(DECK_PICTURES) { FakePicture() }
    private val givenUp = mutableListOf<Int>()
    private var left: Pair<String, Double>? = null
    private val leftAt = { clip: DeckClip -> left?.takeIf { it.first == clip.id }?.second ?: 0.0 }

    private fun deck(scope: CoroutineScope) = ClipDeck(pictures, scope, leftAt, givenUp::add, neighbours = listOf(+1, -1), nothingOpen, time).apply { deal(clips) }
    private val playingNow get() = pictures.filter { it.playing }.map { it.url }

    @Test
    fun anyThreePagesInARowHaveAPictureEach() {
        for (page in 0..20) assertEquals(3, setOf(pictureOf(page), pictureOf(page + 1), pictureOf(page + 2)).size)
    }

    @Test
    fun aPictureStaysWithItsPageThroughAWholeSwipe() {
        // Half way from 4 to 5 and past it, the pictures of both stay put.
        for (position in listOf(4f, 4.3f, 4.49f, 4.51f, 4.9f, 5f)) {
            assertEquals(4, pageIn(pictureOf(4), position), "at $position")
            assertEquals(5, pageIn(pictureOf(5), position), "at $position")
        }
    }

    @Test
    fun aClipThatArrivesWhileItsPageIsWaitedOnPlays() = runTest {
        val deck = ClipDeck(pictures, backgroundScope, leftAt, givenUp::add, neighbours = listOf(+1, -1), nothingOpen, time)
        deck.setPlaying(true)
        deck.turnTo(0)
        assertTrue(playingNow.isEmpty())
        deck.deal(clips)
        assertEquals(listOf(clips[0].url), playingNow)
        deck.deal(clips + DeckClip("more", "http://lan/more.mp4", 9f / 16f))
        assertEquals(1, pictures[pictureOf(0)].opens, "a longer list opens nothing again")
    }

    @Test
    fun theNextClipIsOpenedWhileTheLastSwipeStillSettles() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(3)
        deck.openNext()
        assertEquals(clips[4].url, pictures[pictureOf(4)].url)
        assertEquals(0, pictures.sumOf { it.rewinds }, "nothing on the screen jumps back to its start")
    }

    @Test
    fun theNextClipIsOpenBeforeItIsTurnedTo() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        deck.openNeighbours()
        val next = pictures[pictureOf(1)]
        assertEquals(clips[1].url, next.url)
        assertFalse(next.playing)

        deck.turnTo(1)
        assertEquals(1, next.opens, "turned to, not opened again")
        assertEquals(listOf(clips[1].url), playingNow)
    }

    @Test
    fun aWeakDeviceHasTwoOpenAtMost() = runTest {
        val deck = ClipDeck(pictures, backgroundScope, leftAt, givenUp::add, neighbours = listOf(+1), nothingOpen, time).apply { deal(clips) }
        val open = { pictures.indices.filter { pictures[it].isOpen }.toSet() }
        deck.setPlaying(true)
        for (page in listOf(0, 1, 2, 1, 0, 1, 5, 4)) {
            deck.turnTo(page)
            assertEquals(listOf(clips[page].url), playingNow, "at $page")
            assertTrue(open().size <= 2, "turning to $page: ${open()}")
            deck.openNext()
            assertTrue(open().size <= 2, "arriving at $page: ${open()}")
            deck.openNeighbours()
            assertEquals(setOf(pictureOf(page), pictureOf(page + 1)), open(), "at rest on $page")
            assertEquals(clips[page + 1].url, pictures[pictureOf(page + 1)].url)
        }
    }

    @Test
    fun aClipOnItsOwnOpensNoOther() = runTest {
        val deck = ClipDeck(pictures, backgroundScope, leftAt, givenUp::add, neighbours = emptyList(), nothingOpen, time).apply { deal(clips) }
        deck.setPlaying(true)
        deck.turnTo(2)
        deck.openNext()
        deck.openNeighbours()
        assertEquals(listOf(pictureOf(2)), pictures.indices.filter { pictures[it].isOpen })
        assertEquals(clips[2].id, deck.clipId)
    }

    @Test
    fun letGoAndPlayedAgainAClipGoesOnFromWhereItWasLeft() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(2)
        deck.openNeighbours()
        left = clips[2].id to 7.5
        deck.letGo()
        assertTrue(pictures.none { it.isOpen || it.playing })
        assertEquals(emptySet(), deck.framed.value)

        deck.setPlaying(true)
        assertEquals(listOf(clips[2].url), playingNow)
        assertEquals(7.5, deck.positionSeconds)
        assertTrue(pictures.all { it.isOpen }, "both neighbours too")
    }

    @Test
    fun nothingIsANeighbourUntilAClipIsTurnedTo() = runTest {
        val deck = deck(backgroundScope)
        deck.openNeighbours()
        deck.openNext()
        assertEquals(0, pictures.sumOf { it.opens })
    }

    @Test
    fun onlyOneClipPlaysHoweverFastTheSwipes() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        for (page in listOf(0, 1, 2, 3, 2, 3, 4, 7, 6)) {
            deck.turnTo(page)
            assertEquals(listOf(clips[page].url), playingNow, "at $page")
        }
    }

    @Test
    fun aClipDuckedUnderItsNarrationIsFullAgainOnceLeft() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        deck.volume = 0.2f
        assertEquals(0.2f, pictures[pictureOf(0)].volume)
        deck.turnTo(1)
        assertEquals(1f, pictures[pictureOf(0)].volume, "it is the picture of page 3 next")
        assertEquals(1f, deck.volume)
    }

    @Test
    fun seekingAndThePlaceAreTheCurrentClips() = runTest {
        val deck = deck(backgroundScope)
        assertEquals(0.0, deck.positionSeconds)
        assertFalse(deck.isPlaying)
        deck.setPlaying(true)
        deck.turnTo(2)
        deck.seekTo(7.0)
        assertEquals(7.0, deck.positionSeconds)
        assertEquals(7.0, pictures[pictureOf(2)].positionSeconds)
        assertFalse(deck.isPlaying, "nothing is seen of it yet")
        pictures[pictureOf(2)].draw()
        assertTrue(deck.isPlaying)
    }

    @Test
    fun theOneGoneBackToStartsFromItsBeginning() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        deck.turnTo(1)
        deck.openNeighbours()
        assertEquals(1, pictures[pictureOf(0)].rewinds)
        assertEquals(1, pictures[pictureOf(0)].opens)
    }

    @Test
    fun aCoverGoesOnlyOnceItsOwnPictureIsUp() = runTest {
        val deck = deck(backgroundScope)
        deck.turnTo(0)
        assertEquals(emptySet(), deck.framed.value)
        pictures[pictureOf(0)].draw()
        assertEquals(setOf("c0"), deck.framed.value)
        // The picture goes to page 3 and shows nothing of it yet.
        deck.turnTo(3)
        assertEquals(emptySet(), deck.framed.value)
    }

    @Test
    fun aClipWithNoPictureIsOpenedAgainThenGivenUp() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        advanceTimeBy(NO_PICTURE_MILLIS + 1)
        assertEquals(2, pictures[0].opens)
        assertEquals(emptyList(), givenUp)
        advanceTimeBy(NO_PICTURE_MILLIS)
        assertEquals(listOf(0), givenUp)
    }

    @Test
    fun aClipThatDrewItsPictureIsLeftAlone() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        pictures[0].draw()
        advanceTimeBy(NO_PICTURE_MILLIS * 3)
        assertEquals(1, pictures[0].opens)
        assertEquals(emptyList(), givenUp)
    }

    @Test
    fun withTheWifiGoneOneClipIsPassedAndNoMoreUntilAPictureIsBack() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        advanceTimeBy(NO_PICTURE_MILLIS * 3)
        assertEquals(listOf(0), givenUp)
        pictures[1].unreachable = true
        deck.turnTo(1)
        advanceTimeBy(NO_PICTURE_MILLIS * 20)
        assertEquals(listOf(0), givenUp, "every clip waiting would be used up with nobody watching")
        assertTrue(pictures[1].opens > 2, "and it is tried until the wifi is back")
        pictures[1].unreachable = false
        advanceTimeBy(NO_PICTURE_MILLIS)
        pictures[1].draw()
        deck.turnTo(2)
        advanceTimeBy(NO_PICTURE_MILLIS * 3)
        assertEquals(listOf(0, 2), givenUp)
    }

    @Test
    fun aClipThatFailsWhileItPlaysIsOpenedAgain() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        pictures[0].draw()
        advanceTimeBy(NO_PICTURE_MILLIS * 3)
        assertEquals(1, pictures[0].opens)
        time += 5.seconds
        pictures[0].hasFailed = true
        pictures[0].onChange()
        time += 60.seconds
        assertEquals(5.0, deck.watchedSeconds, "a picture standing still is not watched")
        advanceTimeBy(NO_PICTURE_MILLIS + 1)
        assertEquals(2, pictures[0].opens)
        assertTrue(pictures[0].playing)
    }

    @Test
    fun aClipThatFailsWhileItPlaysGoesOnFromWhereItWas() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        pictures[0].draw()
        pictures[0].positionSeconds = 7.0
        pictures[0].hasFailed = true
        pictures[0].onChange()
        advanceTimeBy(NO_PICTURE_MILLIS + 1)
        assertEquals(2, pictures[0].opens)
        assertEquals(7.0, pictures[0].positionSeconds)
    }

    /** What a phone does to an app out of sight can take the player's clock with it. */
    @Test
    fun aFailedClipWhoseClockIsGoneGoesOnFromWhereItWasLeft() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        pictures[0].draw()
        left = "c0" to 7.0
        pictures[0].positionSeconds = 0.0
        pictures[0].hasFailed = true
        pictures[0].onChange()
        advanceTimeBy(NO_PICTURE_MILLIS + 1)
        assertEquals(7.0, pictures[0].positionSeconds)
    }

    @Test
    fun onlyTheClipLeftGoesOnAndItsNeighboursStartFromTheirBeginnings() = runTest {
        left = "c3" to 7.0
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(3)
        deck.openNeighbours()
        assertEquals(listOf(0.0, 7.0, 0.0), (2..4).map { pictures[pictureOf(it)].positionSeconds })
    }

    @Test
    fun theClipTakenOutOfTheListUnderItsPageGivesWay() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(1)
        deck.deal(clips.take(1) + clips.drop(2))
        assertEquals(listOf(clips[2].url), playingNow)
        deck.deal(clips.take(1))
        assertEquals(emptyList(), playingNow)
    }

    @Test
    fun aNeighbourThatFailedIsOpenedAgainWhenTurnedTo() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        deck.openNeighbours()
        pictures[1].hasFailed = true
        deck.turnTo(1)
        assertEquals(2, pictures[1].opens)
        assertTrue(pictures[1].playing)
    }

    @Test
    fun onlyTheTimeItMovesIsWatched() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        time += 2.seconds
        assertEquals(0.0, deck.watchedSeconds, "its cover was up")
        pictures[0].draw()
        time += 5.seconds
        deck.setPlaying(false)
        time += 60.seconds
        assertEquals(5.0, deck.watchedSeconds)
        deck.setPlaying(true)
        time += 1.seconds
        assertEquals(6.0, deck.watchedSeconds)
        deck.turnTo(1)
        assertEquals(0.0, deck.watchedSeconds)
    }

    @Test
    fun aClosedDeckHearsNothingMore() = runTest {
        val deck = deck(backgroundScope)
        deck.setPlaying(true)
        deck.turnTo(0)
        deck.close()
        pictures[0].draw()
        assertEquals(emptySet(), deck.framed.value)
        advanceTimeBy(NO_PICTURE_MILLIS * 3)
        assertEquals(emptyList(), givenUp)
    }

    @Test
    fun aPhoneShapedClipMayFillTheScreenAndAWideOneIsAlwaysWhole() {
        assertTrue(mayFillTheScreen(9f / 16f))
        assertFalse(mayFillTheScreen(1f))
        assertFalse(mayFillTheScreen(16f / 9f))
        assertFalse(mayFillTheScreen(0f), "a shape nobody knows")
    }

    @Test
    fun aClipGrowsFromWholeUntilNoBarIsLeft() {
        val phone = 390f / 844f
        assertEquals(1f, clipScale(9f / 16f, phone, fill = 0f))
        assertEquals((9f / 16f) / phone, clipScale(9f / 16f, phone, fill = 1f), 0.001f, "taller than the clip: up to its height")
        assertEquals(1.5f, clipScale(0.4f, 0.6f, fill = 1f), 0.001f, "wider than the clip: up to its width")
        assertEquals(1.25f, clipScale(0.4f, 0.6f, fill = 0.5f), 0.001f)
        assertEquals(1f, clipScale(16f / 9f, phone, fill = 1f), "a wide clip")
        assertEquals(1f, clipScale(9f / 16f, 0f, fill = 1f), "a screen not measured yet")
    }

    @Test
    fun theClipsPlayOnlyAtRestOnTheirTabWithNothingOverIt() {
        assertTrue(clipsArePlaying(onTab = true, tabsMoving = false, covered = false))
        assertFalse(clipsArePlaying(onTab = true, tabsMoving = true, covered = false))
        assertFalse(clipsArePlaying(onTab = true, tabsMoving = false, covered = true))
        assertFalse(clipsArePlaying(onTab = false, tabsMoving = false, covered = false))
    }
}
