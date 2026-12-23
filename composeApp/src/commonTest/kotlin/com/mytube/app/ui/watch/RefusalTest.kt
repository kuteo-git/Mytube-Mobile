package com.mytube.app.ui.watch

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RefusalTest {
    private val s = VietnameseStrings

    /** Jlbvdj-O2iw, a premiere: offered HLS, and the playlist answered 502. */
    @Test
    fun aVideoThePlayerCouldNotOpenIsRefusedWithARetry() {
        val refusal = refusalOf(playing(PlaybackState(error = "HTTP 502")), s)!!
        assertEquals(s.couldNotPlay, refusal.title)
        assertEquals("HTTP 502", refusal.detail)
        assertTrue(refusal.retries)
    }

    @Test
    fun aVideoRecoveringFromADroppedConnectionIsNotRefused() {
        assertNull(refusalOf(playing(PlaybackState(error = "reset", isBuffering = true)), s))
        assertNull(refusalOf(playing(PlaybackState(isPlaying = true)), s))
        assertNull(refusalOf(WatchState.Loading(Cover.None), s))
    }

    @Test
    fun aRefusalForGoodOffersNoRetry() {
        val gone = refusalOf(WatchState.Unavailable(video, "private"), s)!!
        assertEquals(s.unavailablePrivate, gone.detail)
        assertFalse(gone.retries)
        val early = refusalOf(WatchState.Upcoming(video), s)!!
        assertEquals(s.upcomingComeBack, early.detail)
        assertFalse(early.retries)
    }

    @Test
    fun aPageThatCouldNotLoadSaysSoEvenWithNoMessage() {
        assertEquals(s.couldNotPlayDetail, refusalOf(WatchState.Failed(""), s)!!.detail)
        assertTrue(refusalOf(WatchState.Failed("timeout"), s)!!.retries)
    }

    private val video = Video(
        id = "Jlbvdj-O2iw",
        title = "A premiere",
        channel = Channel(id = "c", name = "c", handle = "@c", avatarPath = "", subscriberCount = 0, subscribed = false),
        durationSeconds = 0,
        viewCount = 1,
        publishedAt = "",
        thumbnailPath = "",
    )

    private fun playing(playback: PlaybackState) = WatchState.Playing(video = video, playback = playback)
}
