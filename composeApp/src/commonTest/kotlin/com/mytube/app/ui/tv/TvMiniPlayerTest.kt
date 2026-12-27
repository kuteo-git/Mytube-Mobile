package com.mytube.app.ui.tv

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.ui.watch.Cover
import com.mytube.app.ui.watch.WatchState
import kotlin.test.Test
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
}
