package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.player.ClipPlayersFactory
import com.mytube.app.ui.Route
import com.mytube.app.ui.clips.ClipAlone
import com.mytube.app.ui.clips.ClipRelay
import com.mytube.app.ui.clips.ClipStage
import com.mytube.app.ui.clips.ClipsViewModel
import com.mytube.app.ui.clips.coverUrl
import com.mytube.app.ui.clips.rememberClipSitting
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.math.sqrt
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A clip put down on the way to another page, going round in the television's corner. */
internal data class ClipCorner(
    val viewModel: ClipsViewModel,
    val clip: Clip,
    /** The page that shows it whole again. */
    val page: Route,
    val paused: Boolean,
)

/**
 * The clip in the corner: the one it was left on, still playing in the picture
 * it had ([ClipRelay]), round and round. It turns to no other, or clips nobody looks at would
 * count as seen.
 *
 * Like the video's ([TvMiniPlayer]) it is watched and never focused.
 */
@Composable
internal fun TvClipCorner(
    corner: ClipCorner,
    relay: ClipRelay,
    playersFactory: ClipPlayersFactory,
    mediaBaseUrl: String,
    /** Nothing over the page wants the sound. */
    active: Boolean,
    /** It will not play. */
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sitting = rememberClipSitting(
        corner.viewModel, playersFactory, mediaBaseUrl, active, dropped = false,
        alone = remember(corner.viewModel) { ClipAlone(corner.paused, onGone) },
        relay = relay,
    )
    LaunchedEffect(corner.paused) { if (corner.paused) sitting.paused = true }
    val drawn = corner.clip.id in sitting.framed
    ClipWindow(
        size = clipCornerSize(corner.clip.aspect),
        plays = active && drawn && !sitting.paused,
        paused = sitting.paused,
        late = sitting.isLate,
        modifier,
    ) {
        sitting.players?.let { ClipStage(it, { sitting.pager.currentPage.toFloat() }, { 1f }, Modifier.fillMaxSize()) }
        TvClipCover(coverUrl(mediaBaseUrl, corner.clip), shown = !drawn)
    }
}

@Composable
private fun ClipWindow(size: DpSize, plays: Boolean, paused: Boolean, late: Boolean, modifier: Modifier, picture: @Composable () -> Unit) =
    CornerWindow(size.width, size.height, plays, modifier) {
        picture()
        if (paused) CornerPaused(Modifier.align(Alignment.Center))
        else if (late) TvSpinner(Modifier.align(Alignment.Center), disc = CORNER_DISC)
    }

/** The corner's window in a clip's own shape, and as large as a video's is there: upright, it stands instead of lying. */
internal fun clipCornerSize(aspect: Float): DpSize {
    val shape = (if (aspect > 0f) aspect else UPRIGHT).coerceIn(NARROWEST_CORNER, WIDEST_CORNER)
    val height = sqrt(CORNER_AREA / shape)
    return DpSize((height * shape).dp, height.dp)
}

/** How far up from the screen's foot this clip reaches there: what a list under it ends clear of. */
internal val ClipCorner.room: Dp get() = clipCornerSize(clip.aspect).height + TV_SAFE_VERTICAL

private const val UPRIGHT = 9f / 16f

/** A 16:9 video's 240 by 135. */
private const val CORNER_AREA = 240f * 135f

@Composable
private fun PreviewOf(aspect: Float, paused: Boolean) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true) {
        Box(Modifier.fillMaxSize()) {
            ClipWindow(clipCornerSize(aspect), plays = !paused, paused, late = false, Modifier.align(Alignment.BottomEnd)) {}
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipCornerPreview() = PreviewOf(UPRIGHT, paused = false)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipCornerWidePausedPreview() = PreviewOf(16f / 9f, paused = true)
