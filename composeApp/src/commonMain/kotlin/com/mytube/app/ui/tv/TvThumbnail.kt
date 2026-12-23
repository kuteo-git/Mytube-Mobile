package com.mytube.app.ui.tv

import com.mytube.app.ui.home.WatchedBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Dimension
import coil3.size.Size as CoilSize
import com.mytube.app.ui.home.BadgeBackground
import com.mytube.app.ui.home.OpeningOverlay
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatDuration
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.rememberMenuAnchor
import com.mytube.app.ui.theme.Tokens

/**
 * A video's picture on a television, and the thing focus lands on.
 *
 * The one place the focus target, its rim and everything drawn over a thumbnail
 * live — the shelf card, the list row and the playlist tile all draw it. Those
 * were the pieces tuned on the television one measurement at a time, and two
 * copies of them is how one copy stops being tuned.
 *
 * The words under or beside a picture are read, not aimed at, so the rim goes
 * round the picture alone, the way YouTube's TV app draws it.
 */
@Composable
fun TvThumbnail(
    /** What the picture loads: a resolved library path or an upstream URL; empty for none. */
    thumbnail: String,
    title: String,
    durationSeconds: Int,
    watchedFraction: Double,
    /** Being written into the catalogue: the picture says so and takes no press. */
    opening: Boolean,
    onClick: () -> Unit,
    /**
     * What a long press of OK offers — the phone card's dots, which a remote
     * has no way to aim at. Empty for no menu. **No default**: a card that
     * forgets it is a video nobody can save from the sofa.
     */
    menu: List<MenuAction>,
    modifier: Modifier = Modifier,
    /** Drawn in the middle when there is no picture — a playlist with nothing in it. */
    placeholder: ImageVector? = null,
    /** A chart's place, drawn in the picture's top corner; [NO_RANK] for none. */
    rank: Int = NO_RANK,
    /** Width over height: a video's 16:9, or a film poster's 2:3. */
    aspectRatio: Float = 16f / 9f,
    /** Drawn over the picture, filling it: a moment's still from the storyboard. */
    cover: (@Composable (Modifier) -> Unit)? = null,
) {
    val (anchor, show) = rememberMenuAnchor()
    val decodeWidth = with(LocalDensity.current) { thumbnailDecodeWidth(aspectRatio).roundToPx() }
    val context = LocalPlatformContext.current
    // Dropped for the URL it came as when YouTube has no 1280x720 picture.
    var sharper by remember(thumbnail) { mutableStateOf(sharperYouTubeThumbnail(thumbnail)) }
    val request = remember(thumbnail, sharper, decodeWidth) {
        ImageRequest.Builder(context)
            .data(sharper ?: thumbnail)
            .size(CoilSize(Dimension(decodeWidth), Dimension.Undefined))
            .memoryCacheKey(cardCacheKey(thumbnail))
            .build()
    }
    Box(
        modifier
            .aspectRatio(aspectRatio)
            .then(if (menu.isEmpty()) Modifier else anchor)
            // Before the clip, so the rise is the picture's and the rim is not
            // shaved by the corner it follows.
            .pressable(
                enabled = !opening,
                rimShape = RoundedCornerShape(Radius.thumbnail),
                onLongClick = if (menu.isEmpty()) null else ({ show(menu) }),
                onClick = onClick,
            )
            .clip(RoundedCornerShape(Radius.thumbnail))
            // Only where no picture will cover it. Under every loaded image it
            // was one more layer of the screen's largest surface, painted on
            // every frame — the shelves showed red in HWUI's overdraw view.
            .then(if (thumbnail.isEmpty()) Modifier.background(Tokens.surface) else Modifier),
    ) {
        if (thumbnail.isNotEmpty()) {
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                // The surface until the picture arrives, or if it never does.
                placeholder = ColorPainter(Tokens.surface),
                error = ColorPainter(Tokens.surface),
                onError = { sharper = null },
                modifier = Modifier.fillMaxSize(),
            )
        } else if (placeholder != null) {
            Icon(
                imageVector = placeholder,
                contentDescription = null,
                tint = Tokens.text2,
                modifier = Modifier.align(Alignment.Center).size(40.dp),
            )
        }
        cover?.invoke(Modifier.fillMaxSize())
        if (rank != NO_RANK) {
            Text(
                text = rank.toString(),
                color = Tokens.text,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Space.sm)
                    .clip(RoundedCornerShape(Radius.badge))
                    .background(BadgeBackground)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (durationSeconds > 0) {
            Text(
                text = formatDuration(durationSeconds),
                color = Tokens.text,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Space.sm)
                    .clip(RoundedCornerShape(Radius.badge))
                    .background(BadgeBackground)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        // The phone card's red hairline, for the phone card's reason: only a
        // video somebody has actually started.
        if (watchedFraction > 0.01) {
            WatchedBar(watchedFraction)
        }
        if (opening) OpeningOverlay()
    }
}

/**
 * How wide a television picture is decoded: the widest it is ever drawn (the
 * large shelf's card; nothing grows on focus), so it is decoded once.
 *
 * Not the size it is laid out at, which Coil reads from the first layout and
 * keeps: a card first laid out on a shelf the remote was not on (264dp) kept
 * that decode when its shelf became the large one and bloomed, its picture
 * stretched half again, blurry on the Chromecast. Decoding again at each new
 * size would decode a whole shelf on every move up or down.
 */
internal fun thumbnailDecodeWidth(aspectRatio: Float): Dp =
    if (aspectRatio < 1f) TV_POSTER_WIDTH_LARGE else TV_CARD_WIDTH_LARGE

/**
 * YouTube's 1280x720 picture for a video whose URL names a smaller one, or
 * null to keep the URL as it is.
 *
 * Rows that come from YouTube rather than the library (a chart, search, a
 * channel's page) carry `hqdefault`, a 480x270 picture in a 480x360 frame,
 * stretched to about 780 pixels on a large shelf card. Not every video has
 * `hq720`; the caller falls back to the URL it was given. A custom crop
 * (`hq720_custom_N`) is served only with its signature, so it is left alone.
 */
internal fun sharperYouTubeThumbnail(url: String): String? {
    val match = YOUTUBE_SMALL_THUMBNAIL.matchEntire(url) ?: return null
    return "https://i.ytimg.com/vi/${match.groupValues[1]}/hq720.jpg"
}

private val YOUTUBE_SMALL_THUMBNAIL =
    Regex("""https://i\.ytimg\.com/vi/([A-Za-z0-9_-]+)/(?:default|mqdefault|hqdefault|sddefault)\.jpg(?:\?.*)?""")

/**
 * The memory cache's name for a card's picture, by the URL the card was
 * given: the player's loading cover shows it while its own, decoded at the
 * screen's width, is on its way. Without it the first 0.3 s were black.
 */
internal fun cardCacheKey(thumbnail: String): String = "tv-card:$thumbnail"

/** A card with no place on a chart. */
const val NO_RANK = 0
