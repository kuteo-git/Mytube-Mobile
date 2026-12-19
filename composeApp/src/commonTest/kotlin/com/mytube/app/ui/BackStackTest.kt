package com.mytube.app.ui

import com.mytube.app.ui.shell.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Back returns to the page somebody was on, whichever page that was. */
class BackStackTest {

    private fun walk(vararg places: Place) = places.fold(BackStack()) { stack, place -> stack.push(place) }

    private fun BackStack.backs(): List<Place> = generateSequence(pop(here)) { (place, rest) -> rest.pop(place) }.map { it.first }.toList()

    @Test
    fun backRetracesEveryStepInReverse() {
        val home = Place(Route.Home, Tab.Home, watched = "", visit = 0)
        val search = Place(Route.Search, Tab.Home, watched = "", visit = 1)
        val channel = Place(Route.Channel("a"), Tab.Home, watched = "", visit = 2)
        assertEquals(listOf(channel, search, home), walk(home, search, channel).backs())
    }

    @Test
    fun backReturnsToTheTabAPageWasOpenedFrom() {
        val playlists = Place(Route.Home, Tab.History, watched = "", visit = 3)
        assertEquals(playlists, walk(playlists).pop(here)?.first)
    }

    /** Reported 2026-11-07: the watch screen, a channel's avatar, back, and Home. */
    @Test
    fun backReturnsToTheVideoAPageWasOpenedOver() {
        val overHome = Place(Route.Home, Tab.Home, watched = "v1", visit = 4)
        assertEquals("v1", walk(overHome).pop(here)?.first?.watched)
    }

    /** Channel, a video, the same channel's name: back walks out, never round. */
    @Test
    fun theSameChannelTwiceIsTwoStepsBackNotALoop() {
        val home = Place(Route.Home, Tab.Home, watched = "", visit = 5)
        val channelUnderVideo = Place(Route.Channel("a"), Tab.Home, watched = "v1", visit = 6)
        assertEquals(listOf(channelUnderVideo, home), walk(home, channelUnderVideo).backs())
    }

    @Test
    fun nothingLeftIsNoPlace() {
        assertNull(BackStack().pop(here))
    }

    private val here = Place(Route.Subscriptions, Tab.Settings, watched = "", visit = 9)

    /** As Slack does: a page gone back from opens again on a swipe left. */
    @Test
    fun forwardReopensEveryPageGoneBackFromInTurn() {
        val settings = Place(Route.Home, Tab.Settings, watched = "", visit = 1)
        val subs = Place(Route.Subscriptions, Tab.Settings, watched = "", visit = 2)
        val channel = Place(Route.Channel("a"), Tab.Settings, watched = "", visit = 3)
        val (toSubs, once) = walk(settings, subs).pop(channel)!!
        val (toSettings, twice) = once.pop(toSubs)!!
        assertEquals(settings, toSettings)
        val (again, ahead) = twice.forward(toSettings)!!
        assertEquals(subs, again)
        assertEquals(channel, ahead.forward(again)!!.first)
        assertEquals(settings, ahead.pop(again)!!.first)
    }

    /** Forward never brings a video back up: back has put it down once. */
    @Test
    fun aPageGoneBackFromReopensWithoutItsVideo() {
        val overVideo = Place(Route.Channel("a"), Tab.Home, watched = "v1", visit = 2)
        val home = Place(Route.Home, Tab.Home, watched = "", visit = 1)
        val (_, stack) = walk(home).pop(overVideo)!!
        assertEquals("", stack.ahead.single().watched)
    }

    @Test
    fun openingAnotherPageForgetsTheWayForward() {
        val settings = Place(Route.Home, Tab.Settings, watched = "", visit = 1)
        val (_, back) = walk(settings).pop(here)!!
        assertEquals(emptyList(), back.push(settings).ahead)
    }

    @Test
    fun theWayForwardBelongsToTheTabItWasLeftOn() {
        val settings = Place(Route.Home, Tab.Settings, watched = "", visit = 1)
        val (_, back) = walk(settings).pop(here)!!
        assertEquals(here, back.aheadOn(Tab.Settings))
        assertNull(back.aheadOn(Tab.History))
        assertEquals(emptyList(), back.leftFor(Tab.History).ahead)
        assertEquals(listOf(here), back.leftFor(Tab.Settings).ahead)
    }
}
