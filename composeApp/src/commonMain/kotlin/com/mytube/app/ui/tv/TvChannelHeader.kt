package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Channel
import com.mytube.app.ui.home.ChannelAvatar
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.theme.Tokens

/**
 * A channel's top on the television, as YouTube's TV app draws it: the
 * channel's banner across the right, fading into the page on its left and
 * its foot, and the channel's picture, name and counts on the left over it.
 *
 * The phone draws no banner (see `Header` in `ChannelScreen`): there it was
 * 200dp of somebody else's picture over the first video. A television has
 * the width for it beside the name, and the household asked for YouTube's.
 * The fades are baked strips ([scrim]), never a gradient over the area.
 */
@Composable
fun TvChannelHeader(
    channel: Channel,
    meta: String,
    mediaBaseUrl: String,
    subscribe: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth().heightIn(min = HEADER_MIN_HEIGHT)) {
        if (channel.bannerPath.isNotEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth(BANNER_SHARE)
                    .aspectRatio(SAFE_WIDTH / SAFE_HEIGHT)
                    .align(Alignment.TopEnd),
            ) {
                AsyncImage(
                    model = imageModel(mediaBaseUrl, channel.bannerPath),
                    contentDescription = null,
                    contentScale = BannerSafeArea,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().scrim(FADE_LEFT, ScrimAxis.Across))
                Box(Modifier.fillMaxSize().scrim(FADE_DOWN, ScrimAxis.Down))
            }
        }
        Row(
            Modifier.align(Alignment.CenterStart).padding(start = Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            ChannelAvatar(channel.name, mediaBaseUrl, channel.avatarPath, size = 112.dp)
            Column(Modifier.width(INFO_WIDTH), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    channel.name,
                    color = Tokens.text,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta.isNotEmpty()) TvMetaText(meta)
                subscribe()
            }
        }
    }
}

/**
 * How far to scale a banner so the box shows its middle band: YouTube's
 * banner is 2560x1440 and only the middle 1546x423 is made to be seen on
 * every device; around it is usually a fill. Cropped to fill the box like
 * any picture, the Thuy Nga banner showed its green fill above and below.
 */
internal fun bannerScale(picture: Size, box: Size): Float = maxOf(
    box.width / (picture.width * SAFE_WIDTH / BANNER_WIDTH),
    box.height / (picture.height * SAFE_HEIGHT / BANNER_TALL),
)

/** [bannerScale] as a [ContentScale], centred by the image's alignment. */
private val BannerSafeArea = object : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor =
        bannerScale(srcSize, dstSize).let { ScaleFactor(it, it) }
}

private const val BANNER_WIDTH = 2560f
private const val BANNER_TALL = 1440f
private const val SAFE_WIDTH = 1546f
private const val SAFE_HEIGHT = 423f
private val HEADER_MIN_HEIGHT = 176.dp
private const val BANNER_SHARE = 0.6f
private val INFO_WIDTH = 420.dp
// Only the banner's edges meet the page: measured on the emulator, a fade
// across half the picture left a dark smear where the banner should be.
private val FADE_LEFT = Brush.horizontalGradient(0f to Tokens.bg, 0.3f to Color.Transparent)
private val FADE_DOWN = Brush.verticalGradient(0.75f to Color.Transparent, 1f to Tokens.bg)
