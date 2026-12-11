package com.mytube.app.domain.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EngineRouteTest {

    private val look = Look(
        now = 100.0,
        wantsToPlay = true,
        isLive = false,
        avPosition = 10.0,
        avPlaying = true,
        avArrived = false,
        vlcReading = 0.0,
        vlcPlayhead = 0.0,
        vlcPlaying = true,
        vlcMoving = false,
        vlcFailed = false,
    )

    /** Ticks [route] through [looks] in turn, collecting every act. */
    private fun run(route: Route, vararg looks: Look): Pair<Route, List<Act>> {
        var at = route
        val acts = mutableListOf<Act>()
        for (l in looks) {
            val t = at.ticked(l)
            at = t.route
            acts += t.acts
        }
        return at to acts
    }

    @Test
    fun aVideoOpensOnAvPlayerAndVlcIsPreparedBehindItOnlyWhenShaped() {
        val shaped = opened(shaped = true, now = 0.0)
        assertEquals(listOf(Act.VlcPrepare), shaped.acts)
        assertFalse(shaped.route.vlcHeard)

        val plain = opened(shaped = false, now = 0.0)
        assertEquals(Route.OnAv, plain.route)
        assertEquals(listOf(Act.VlcStop), plain.acts)
    }

    @Test
    fun aPlayingVideoIsHandedToVlcAtTheFrameVlcParkedOn() {
        val start = opened(shaped = true, now = 100.0).route
        val (route, acts) = run(
            start,
            look.copy(vlcMoving = false),
            look.copy(vlcMoving = true, avPosition = 10.0),
            // libVLC reports the target the moment it is asked, before arriving.
            look.copy(vlcReading = 12.5, vlcPlayhead = 12.5),
            look.copy(vlcReading = 12.5, vlcPlayhead = 12.6, now = 100.2),
            look.copy(vlcReading = 13.1, vlcPlayhead = 13.1, now = 100.9),
            look.copy(vlcReading = 13.1, vlcPlaying = false, avPosition = 12.0),
            look.copy(vlcReading = 13.1, vlcPlaying = false, avPosition = 13.09),
        )
        assertEquals(listOf(Act.VlcSeek(12.5), Act.VlcPause, Act.RevealVlc), acts)
        assertEquals(Route.OnVlc, route)
        assertTrue(route.vlcHeard)
    }

    @Test
    fun vlcIsParkedOnlyOnceItsClockMovesOnFromTheTargetHoweverLongThatTakes() {
        val landed = Route.ToVlc(Prep.Landed(target = 2321.7, reading = 2321.7), since = 100.0)
        // Measured on a four-hour video: the target reported at once, the real
        // clock still at the keyframe 6 s before it, for longer than a second.
        assertTrue(landed.ticked(look.copy(vlcReading = 2321.7, now = 105.0)).acts.isEmpty())
        assertTrue(landed.ticked(look.copy(vlcReading = 2315.39, now = 105.1)).acts.isEmpty())
        assertEquals(listOf(Act.VlcPause), landed.ticked(look.copy(vlcReading = 2322.1, now = 106.0)).acts)
    }

    @Test
    fun aLongSeekThatAvPlayerOvertakesIsAimedAheadOfItAgain() {
        val parked = Route.ToVlc(Prep.Parked(target = 2321.7), since = 100.0)
        val t = parked.ticked(look.copy(vlcPlaying = false, vlcReading = 2321.8, avPosition = 2323.2, now = 106.0))
        assertEquals(listOf(Act.VlcSeek(2323.2 + HAND_OVER_LEAD_SECONDS)), t.acts)
    }

    @Test
    fun avPlayerPastTheParkedFrameAimsVlcAheadAgainRatherThanJumpBack() {
        val parked = Route.ToVlc(Prep.Parked(target = 12.5), since = 99.0)
        val t = parked.ticked(look.copy(vlcPlaying = false, vlcReading = 12.6, avPosition = 14.0))
        assertEquals(listOf(Act.VlcSeek(14.0 + HAND_OVER_LEAD_SECONDS)), t.acts)
        assertFalse(t.route.vlcHeard)
    }

    @Test
    fun aPausedVideoIsHandedOverOnThePausedFrame() {
        val parked = Route.ToVlc(Prep.Parked(target = 12.5), since = 99.0)
        val paused = look.copy(vlcPlaying = false, vlcReading = 12.6, avPlaying = false, wantsToPlay = false)

        val far = parked.ticked(paused.copy(avPosition = 30.0))
        assertEquals(listOf(Act.VlcSeek(30.0)), far.acts)

        val near = parked.ticked(paused.copy(avPosition = 12.2))
        assertEquals(Route.OnVlc, near.route)
        assertEquals(listOf(Act.RevealVlc), near.acts)
    }

    @Test
    fun aBroadcastIsHandedOverAsSoonAsVlcPlays() {
        val t = opened(shaped = true, now = 100.0).route.ticked(look.copy(isLive = true, vlcMoving = true))
        assertEquals(Route.OnVlc, t.route)
        assertEquals(listOf(Act.RevealVlc), t.acts)
    }

    @Test
    fun aVlcThatFailsOrNeverGetsReadyLeavesTheVideoOnAvPlayer() {
        val opening = Route.ToVlc(Prep.Opening, since = 100.0)
        assertEquals(Transition(Route.OnAv, listOf(Act.VlcStop)), opening.ticked(look.copy(vlcFailed = true)))
        assertEquals(Transition(Route.ToVlc(Prep.Opening, 100.0), emptyList()), opening.ticked(look.copy(now = 108.3)))
        assertEquals(Transition(Route.OnAv, listOf(Act.VlcStop)), opening.ticked(look.copy(now = 131.0)))
    }

    @Test
    fun switchingOffBeforeTheSwapStopsVlcAndAvPlayerNeverStopped() {
        val t = Route.ToVlc(Prep.Parked(12.5), since = 99.0).shaped(on = false, hasVideo = true, now = 100.0)
        assertEquals(Route.OnAv, t.route)
        assertEquals(listOf(Act.VlcStop), t.acts)
    }

    @Test
    fun switchingOnWithNothingLoadedWaitsForTheVideo() {
        assertEquals(Route.OnAv, Route.OnAv.shaped(on = true, hasVideo = false, now = 0.0).route)
    }

    @Test
    fun thePlayingWayBackWaitsAheadUntilAvPlayerHasArrivedAndVlcReachesIt() {
        val start = Route.OnVlc.shaped(on = false, hasVideo = true, now = 100.0).route
        assertTrue(start.vlcHeard)
        val (route, acts) = run(
            start,
            look.copy(vlcPlayhead = 40.0),
            look.copy(vlcPlayhead = 41.99, avArrived = false),
            look.copy(vlcPlayhead = 41.99, avArrived = true),
        )
        assertEquals(listOf<Act>(Act.AvSeek(42.0), Act.RevealAv), acts)
        assertEquals(Route.OnAv, route)
    }

    @Test
    fun thePausedWayBackSwapsOnThePausedFrameOnceAvPlayerIsThere() {
        val paused = look.copy(wantsToPlay = false, vlcPlaying = false, vlcPlayhead = 40.0)
        val (route, acts) = run(
            Route.ToAv(AvPrep.Asking, since = 100.0),
            paused,
            paused,
            paused.copy(avArrived = true),
        )
        assertEquals(listOf<Act>(Act.AvSeek(40.0), Act.RevealAv), acts)
        assertEquals(Route.OnAv, route)
    }

    @Test
    fun pausingDuringThePlayingWayBackAsksAvPlayerForThePausedFrame() {
        val waiting = Route.ToAv(AvPrep.Waiting(target = 42.0), since = 100.0)
        val paused = look.copy(wantsToPlay = false, vlcPlaying = false, vlcPlayhead = 40.5, avArrived = true)
        val (_, acts) = run(waiting, paused, paused)
        assertEquals(listOf<Act>(Act.AvSeek(40.5)), acts)
    }

    @Test
    fun switchingBackOnDuringTheWayBackStaysOnVlc() {
        val t = Route.ToAv(AvPrep.Waiting(42.0), since = 100.0).shaped(on = true, hasVideo = true, now = 101.0)
        assertEquals(Transition(Route.OnVlc, emptyList()), t)
    }

    @Test
    fun aSeekReaimsTheEngineBeingMadeReady() {
        val parked = Route.ToVlc(Prep.Parked(12.5), since = 99.0).sought()
        assertEquals(listOf(Act.VlcSeek(80.0 + HAND_OVER_LEAD_SECONDS)), parked.ticked(look.copy(avPosition = 80.0)).acts)

        assertEquals(Route.ToVlc(Prep.Opening, 99.0), Route.ToVlc(Prep.Opening, 99.0).sought())
        assertIs<Route.ToAv>(Route.ToAv(AvPrep.Waiting(42.0), 99.0).sought()).also {
            assertEquals(AvPrep.Asking, it.prep)
        }
    }

    @Test
    fun theTickWakesTheAppOnlyWhileThereIsSomethingToRead() {
        assertEquals(0.0, tickSeconds(Route.OnAv, wantsToPlay = true, vlcPlaying = false))
        assertEquals(0.0, tickSeconds(Route.OnVlc, wantsToPlay = false, vlcPlaying = false))
        assertTrue(tickSeconds(Route.OnVlc, wantsToPlay = false, vlcPlaying = true) > 0)
        assertTrue(
            tickSeconds(Route.ToVlc(Prep.Opening, 0.0), false, false) <
                tickSeconds(Route.OnVlc, wantsToPlay = true, vlcPlaying = true),
        )
    }
}
