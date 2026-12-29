package com.mytube.app.ui.tv

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.Image
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.asPainter
import coil3.memory.MemoryCache
import coil3.SingletonImageLoader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.watch.Cover

/**
 * The video being opened, from the press to its first frame: its picture
 * over the whole screen, its name, and [TvSpinner]. Faded away once the
 * frame is there. Not [loading], a failure is said over it and nothing
 * spins. Without it the stream's two seconds were a black screen.
 */
@Composable
internal fun TvLoadingCover(
    mediaBaseUrl: String,
    cover: Cover,
    shown: Boolean,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(COVER_FADE_MILLIS), label = "loading cover")
    if (alpha == 0f) return
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        if (cover.hasPicture) {
            // Decoded at the screen's width, never a card's: the picture is
            // stretched over the whole television.
            val (width, height) = with(LocalDensity.current) { maxWidth.roundToPx() to maxHeight.roundToPx() }
            val context = LocalPlatformContext.current
            // Dropped for the URL it came as when YouTube has no 1280x720 picture.
            var sharper by remember(cover) { mutableStateOf(sharperYouTubeThumbnail(cover.thumbnailPath)) }
            val request = remember(cover, sharper, width, height) {
                ImageRequest.Builder(context)
                    .data(sharper ?: imageModel(mediaBaseUrl, cover.thumbnailPath))
                    .size(width, height)
                    .build()
            }
            val cardPicture = rememberCardPicture(imageModel(mediaBaseUrl, cover.thumbnailPath))
            val picture = rememberAsyncImagePainter(model = request, onError = { sharper = null })
            val arrived by picture.state.collectAsState()
            Image(
                painter = if (cardPicture == null || arrived is AsyncImagePainter.State.Success) picture else cardPicture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().scrim(COVER_SHADE, ScrimAxis.Down))
        }
        if (loading) TvSpinner(Modifier.align(Alignment.Center))
        if (cover.title.isNotEmpty()) {
            Text(
                cover.title,
                color = Color.White,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(TITLE_SHARE)
                    .padding(start = TV_SAFE_HORIZONTAL, bottom = TV_SAFE_VERTICAL + 24.dp),
            )
        }
    }
}

/**
 * A card's own picture, already decoded, or null when no card showed [thumbnail].
 * To be drawn until the large one has arrived: AsyncImage draws nothing, not even
 * a placeholder, before its request starts, and those frames were black.
 */
@Composable
internal fun rememberCardPicture(thumbnail: String): Painter? {
    val context = LocalPlatformContext.current
    return remember(thumbnail) {
        SingletonImageLoader.get(context).memoryCache?.get(MemoryCache.Key(cardCacheKey(thumbnail)))?.image?.asPainter(context)
    }
}

/**
 * The player's spinner: white on a dark disc, so it reads over a white frame
 * as well as a black one. A bare white arc vanished into a bright picture.
 */
@Composable
internal fun TvSpinner(modifier: Modifier = Modifier, disc: Dp = SPINNER_DISC) {
    Box(
        modifier
            .size(disc)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = Color.White, strokeWidth = disc / 22, modifier = Modifier.size(disc * 6 / 11))
    }
}

/**
 * Drawn over the picture, under the spinner and the name: dimmed enough
 * that both read over any frame, darker at the foot where the name sits.
 */
private val COVER_SHADE = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.35f),
    0.55f to Color.Black.copy(alpha = 0.35f),
    1f to Color.Black.copy(alpha = 0.85f),
)

private const val COVER_FADE_MILLIS = 200
private const val TITLE_SHARE = 0.7f
private val SPINNER_DISC = 88.dp
