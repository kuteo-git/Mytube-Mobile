package com.mytube.app.ui.watch

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.ui.home.imageModel

/**
 * What a video being opened looks like before anything of it has played:
 * the picture and name of the row that was pressed. [None] when the video
 * was opened from no list, a link say, and nothing about it is known yet.
 */
data class Cover(val title: String, val thumbnailPath: String) {
    val hasPicture: Boolean get() = thumbnailPath.isNotEmpty()

    companion object {
        val None = Cover("", "")
    }
}

/**
 * Whether this video's picture has been drawn yet, given whether it had been.
 *
 * Neither VLC draws a frame until it is told to play: the video put back as
 * the miniplayer when the app starts is loaded and never played, and its
 * window was black, in the bar and opened (reported with a recording from the
 * iPhone). Playing is not a frame either: the clock runs with the sound while
 * the decoder waits for a keyframe, and the surface, moved from video to
 * video, still shows the last one's frame (a second or two on the
 * Chromecast). So the cover goes when the engine has displayed a frame of
 * this video. Once drawn it stays drawn: a pause holds the last frame.
 */
internal fun hasPicture(drawn: Boolean, playback: PlaybackState): Boolean =
    drawn || (playback.hasFrame && playback.isPlaying && !playback.isBuffering)

/**
 * The video's own thumbnail, over its window until the first frame, then
 * faded away. Drawn over the surface, never under: on iOS the picture is a
 * UIKit view that takes no alpha from Compose and hides whatever is beneath it.
 */
@Composable
internal fun PictureCover(
    mediaBaseUrl: String,
    thumbnailPath: String,
    shown: Boolean,
    scale: ContentScale,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(COVER_FADE_MILLIS), label = "cover")
    if (alpha == 0f) return
    AsyncImage(
        model = imageModel(mediaBaseUrl, thumbnailPath),
        contentDescription = null,
        contentScale = scale,
        modifier = modifier.graphicsLayer { this.alpha = alpha },
    )
}

/**
 * A thin arc running round the edge of the miniplayer's round window while
 * the video is loading, so the thumbnail under it is not covered. Turned in
 * the layer, never in composition: an infinite animation read there redraws
 * the bar's caller every frame.
 */
@Composable
internal fun LoadingRim(modifier: Modifier = Modifier) {
    val turn = rememberInfiniteTransition(label = "rim")
    val angle = turn.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(RIM_TURN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "rim angle",
    )
    Canvas(modifier.graphicsLayer { rotationZ = angle.value }) {
        val stroke = RIM_STROKE.toPx()
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = RIM_SWEEP,
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

private const val COVER_FADE_MILLIS = 150
private const val RIM_TURN_MILLIS = 900
private const val RIM_SWEEP = 100f
private val RIM_STROKE = 2.dp
