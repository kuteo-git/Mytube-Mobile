package com.mytube.app.ui.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.Cover
import com.mytube.app.ui.watch.KeepScreenOn
import com.mytube.app.ui.watch.PauseIcon
import com.mytube.app.ui.watch.VideoSurface
import com.mytube.app.ui.watch.WatchState
import com.mytube.app.ui.watch.WatchViewModel
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The video playing on in the corner of the television, over whatever page is
 * being browsed.
 *
 * Something to watch and nothing to press: a control floating over a list is
 * one the D-pad cannot find its way out of. It is reached from the rail's
 * [TvCornerVideo] item, and from anywhere by holding OK ([HeldOk]), which over
 * the player is also what puts the video here.
 */
@Composable
fun TvMiniPlayer(viewModel: WatchViewModel, mediaBaseUrl: String, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvMiniPlayerContent(state, viewModel.player, mediaBaseUrl, modifier)
}

@Composable
fun TvMiniPlayerContent(
    state: WatchState,
    /** Null in a preview, which has no video to draw. */
    player: VideoPlayer?,
    mediaBaseUrl: String,
    modifier: Modifier = Modifier,
) {
    KeepScreenOn((state as? WatchState.Playing)?.playback?.isPlaying == true)
    val pictureWidth = MINI_HEIGHT * state.cornerAspect()
    val width by animateDpAsState(pictureWidth, tween(RESHAPE_MILLIS), label = "corner width")
    CornerWindow(width, MINI_HEIGHT, state.rimRuns(), modifier) { CornerPicture(state, player, mediaBaseUrl, pictureWidth) }
}

/** The television's corner, whatever plays in it: a rounded black window, and the light round it while [plays]. */
@Composable
internal fun CornerWindow(width: Dp, height: Dp, plays: Boolean, modifier: Modifier, picture: @Composable BoxScope.() -> Unit) =
    Box(modifier.padding(end = TV_SAFE_HORIZONTAL, bottom = TV_SAFE_VERTICAL).size(width, height)) {
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(Radius.thumbnail)).background(Color.Black),
            contentAlignment = Alignment.Center,
            content = picture,
        )
        // Beside the window, not in it: the window's clip would cut the glow in half.
        RunningRim(plays, Modifier.matchParentSize())
    }

@Composable
private fun CornerPicture(state: WatchState, player: VideoPlayer?, mediaBaseUrl: String, pictureWidth: Dp) {
    when (state) {
        is WatchState.Loading ->
            TvLoadingCover(mediaBaseUrl, state.cover.untitled(), shown = true, loading = true, COVER_SIZE)

        is WatchState.Playing -> {
            // At its last size from the start, the window opening over it:
            // VLC draws the picture again at every size it is given.
            if (player != null) VideoSurface(player, Modifier.requiredSize(pictureWidth, MINI_HEIGHT))
            val playback = state.playback
            val failed = playback.error.isNotEmpty()
            TvLoadingCover(
                mediaBaseUrl = mediaBaseUrl,
                cover = Cover("", state.video.thumbnailPath),
                shown = !state.hasPicture,
                loading = !failed,
                modifier = COVER_SIZE,
            )
            when {
                failed -> CouldNotPlay()
                !state.hasPicture -> Unit
                playback.isBuffering -> TvSpinner(disc = CORNER_DISC)
                !playback.isPlaying -> CornerPaused()
            }
        }

        is WatchState.Failed, is WatchState.Unavailable, is WatchState.Upcoming -> CouldNotPlay()
    }
}

/** Whether the light runs round the window: only while there is a picture and it moves. */
internal fun WatchState.rimRuns(): Boolean =
    this is WatchState.Playing && hasPicture && playback.isPlaying && !playback.isBuffering &&
        !playback.hasEnded && playback.error.isEmpty()

/**
 * Whether Back from the whole screen keeps this video in the corner: one on
 * its way, playing or paused. One that failed or has ended is closed.
 */
internal fun WatchState.fitsTheCorner(): Boolean = when (this) {
    is WatchState.Loading -> true
    is WatchState.Playing -> playback.error.isEmpty() && !playback.hasEnded
    is WatchState.Failed, is WatchState.Unavailable, is WatchState.Upcoming -> false
}

/**
 * The shape of the corner's window: the picture's own, so that nothing of it
 * is cut and no bars are drawn around it. Wide while there is no picture.
 */
internal fun WatchState.cornerAspect(): Float {
    val playing = this as? WatchState.Playing ?: return WIDE
    val aspect = playing.playback.pictureAspect
    if (!playing.hasPicture || aspect <= 0f || playing.playback.error.isNotEmpty()) return WIDE
    return aspect.coerceIn(NARROWEST_CORNER, WIDEST_CORNER)
}

/** Too small for words: the card it was opened from says which video this is. */
private fun Cover.untitled() = copy(title = "")

@Composable
private fun CouldNotPlay() = Text(
    text = LocalStrings.current.couldNotPlay,
    color = Tokens.text,
    fontSize = 16.sp,
    lineHeight = 20.sp,
    textAlign = TextAlign.Center,
    modifier = Modifier.padding(Space.md),
)

@Composable
internal fun CornerPaused(modifier: Modifier = Modifier) = Box(
    modifier.size(CORNER_DISC).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
    contentAlignment = Alignment.Center,
) {
    Icon(PauseIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(CORNER_DISC / 2))
}

private const val WIDE = 16f / 9f

/** Past any film or phone video: a shape from a broken file does not cover the page. */
internal const val NARROWEST_CORNER = 0.5f
internal const val WIDEST_CORNER = 2.8f

/** A 16:9 video is a quarter of the television's 960dp wide, the household's word. */
private val MINI_HEIGHT = 135.dp

/** Not the window's own size: the cover asks for its picture again at every width it is given. */
private val COVER_SIZE = Modifier.requiredSize(MINI_HEIGHT * WIDE, MINI_HEIGHT)

private const val RESHAPE_MILLIS = 300

/** Fits the narrowest window. */
internal val CORNER_DISC = 48.dp

/** How far up from the screen's foot the corner's video reaches: what a list under it ends clear of. */
val TV_MINI_ROOM = MINI_HEIGHT + TV_SAFE_VERTICAL

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvMiniPlayerOpeningPreview() = preview(WatchState.Loading(Cover.None))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvMiniPlayerFailedVietnamesePreview() = preview(WatchState.Failed(""))

@Composable
private fun preview(state: WatchState) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides VietnameseStrings) {
        Box(Modifier.fillMaxSize().background(Tokens.surface)) {
            TvMiniPlayerContent(state, player = null, mediaBaseUrl = "", Modifier.align(Alignment.BottomEnd))
        }
    }
}
