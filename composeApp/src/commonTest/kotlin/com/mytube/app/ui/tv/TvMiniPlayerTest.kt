package com.mytube.app.ui.tv

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.ui.watch.Cover
import com.mytube.app.ui.watch.WatchState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TvMiniPlayerTest {
    private val video = Video(
        id = "v", title = "t",
        channel = Channel(id = "c", name = "", handle = "", avatarPath = ""),
        durationSeconds = 60, viewCount = 1, publishedAt = "", thumbnailPath = "",
    )

    private fun playing(playback: PlaybackState) = WatchState.Playing(video = video, playback = playback)

    @Test
    fun aVideoOpeningPlayingOrPausedGoesToTheCorner() {
        assertTrue(WatchState.Loading(Cover.None).fitsTheCorner())
        assertTrue(playing(PlaybackState(isPlaying = true)).fitsTheCorner())
        assertTrue(playing(PlaybackState(isPlaying = false)).fitsTheCorner())
    }

    /** Back from any of these is leaving it: nothing in the corner would ever move. */
    @Test
    fun aVideoThatFailedOrHasEndedIsClosed() {
        assertFalse(WatchState.Failed("").fitsTheCorner())
        assertFalse(WatchState.Unavailable(video, "").fitsTheCorner())
        assertFalse(WatchState.Upcoming(video).fitsTheCorner())
        assertFalse(playing(PlaybackState(error = "refused")).fitsTheCorner())
        assertFalse(playing(PlaybackState(hasEnded = true)).fitsTheCorner())
    }

    private fun shape(playback: PlaybackState, hasPicture: Boolean = true) =
        WatchState.Playing(video = video, playback = playback, hasPicture = hasPicture).cornerAspect()

    @Test
    fun theCornerTakesTheShapeOfThePicture() {
        assertEquals(2.4f, shape(PlaybackState(pictureAspect = 2.4f)))
        assertEquals(9f / 16f, shape(PlaybackState(pictureAspect = 9f / 16f)))
    }

    /** The cover, the spinner and the words about a failure are laid out for a wide window. */
    @Test
    fun withNoPictureToShowTheCornerIsWide() {
        assertEquals(16f / 9f, WatchState.Loading(Cover.None).cornerAspect())
        assertEquals(16f / 9f, WatchState.Failed("").cornerAspect())
        assertEquals(16f / 9f, shape(PlaybackState(pictureAspect = 2.4f), hasPicture = false))
        assertEquals(16f / 9f, shape(PlaybackState(pictureAspect = 0f)), "not known yet")
        assertEquals(16f / 9f, shape(PlaybackState(pictureAspect = 9f / 16f, error = "refused")))
    }

    @Test
    fun aShapeNoFilmHasDoesNotCoverThePage() {
        assertEquals(WIDEST_CORNER, shape(PlaybackState(pictureAspect = 12f)))
        assertEquals(NARROWEST_CORNER, shape(PlaybackState(pictureAspect = 0.01f)))
    }

    private fun rimRuns(playback: PlaybackState, hasPicture: Boolean = true) =
        WatchState.Playing(video = video, playback = playback, hasPicture = hasPicture).rimRuns()

    /** The running rim says "playing", so it is there for nothing else. */
    @Test
    fun theRimRunsOnlyWhileTheVideoPlays() {
        assertTrue(rimRuns(PlaybackState(isPlaying = true)))
        assertFalse(rimRuns(PlaybackState(isPlaying = false)), "paused")
        assertFalse(rimRuns(PlaybackState(isPlaying = true), hasPicture = false), "still its cover")
        assertFalse(rimRuns(PlaybackState(isPlaying = true, isBuffering = true)), "the spinner's turn")
        assertFalse(rimRuns(PlaybackState(isPlaying = true, error = "refused")))
        assertFalse(rimRuns(PlaybackState(isPlaying = true, hasEnded = true)))
        assertFalse(WatchState.Loading(Cover.None).rimRuns())
        assertFalse(WatchState.Failed("").rimRuns())
    }
}
