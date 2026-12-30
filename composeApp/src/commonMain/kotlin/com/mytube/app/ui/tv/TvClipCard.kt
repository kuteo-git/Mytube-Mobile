package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.ui.clips.coverUrl
import com.mytube.app.ui.theme.Tokens

/** A clip by its cover, upright and still: on Home's shelf and among the saved ones. */
@Composable
internal fun TvClipCard(
    clip: Clip,
    mediaBaseUrl: String,
    modifier: Modifier,
    /** The picture's, which is what focus lands on. */
    pictureModifier: Modifier,
    onClick: () -> Unit,
) = Column(modifier) {
    val title = clip.text.ifBlank { clip.channelName }
    TvThumbnail(
        thumbnail = coverUrl(mediaBaseUrl, clip),
        title = title,
        durationSeconds = 0,
        watchedFraction = 0.0,
        opening = false,
        onClick = onClick,
        modifier = pictureModifier,
        aspectRatio = CLIP_ASPECT,
    )
    Text(
        title,
        color = Tokens.text,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Medium,
        // Two lines for every one, or a row grows as a longer title scrolls into it.
        minLines = 2,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 8.dp),
    )
}

internal const val CLIP_ASPECT = 9f / 16f

/** A cover on Home's shelf, the same with the remote on it or not. */
internal val TV_CLIP_WIDTH = 168.dp

internal fun previewClip(id: String, text: String) = Clip(
    id = id,
    handle = "kenhkhoahoc",
    channelName = "Kênh Khoa Học",
    text = text,
    aspect = CLIP_ASPECT,
    durationSeconds = 58.0,
    likes = 128_400,
    captions = ClipCaptions.Spoken("en", "clip-$id", "/$id.en.vtt", "/$id.vi-mt.vtt"),
)
