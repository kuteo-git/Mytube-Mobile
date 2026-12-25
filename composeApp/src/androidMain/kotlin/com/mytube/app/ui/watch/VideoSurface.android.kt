package com.mytube.app.ui.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.player.PictureFrame
import com.mytube.app.player.AndroidVideoPlayer

@UnstableApi
@Composable
actual fun VideoSurface(player: VideoPlayer, modifier: Modifier, fill: () -> Float) {
    val engine = (player as? AndroidVideoPlayer)?.engine ?: return

    // A new frame for a new player. The surface is the engine's: the frame
    // that asked last holds it (only in `factory`, or two frames composed at
    // once would pass it back and forth on every recomposition).
    key(engine) {
        AndroidView(
            modifier = modifier,
            factory = { context -> PictureFrame(context).also { engine.host(it) } },
            // Crop is decided by the frame, not by scaling the Compose node: a
            // real Android view scaled by a `graphicsLayer` draws the picture
            // at the wrong size inside a correctly sized frame. `update` runs
            // again whenever the fraction it reads moves, without recomposing.
            update = { engine.setFill(fill()) },
            onRelease = { engine.unhost(it) },
        )
    }
}

/** A TextureView is drawn by the window, so Compose can record it. */
@Composable
actual fun rememberPictureBackdrop(): LayerBackdrop? = rememberLayerBackdrop()
