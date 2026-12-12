package com.mytube.app.ui.watch

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.player.VlcVideoPlayer
import org.videolan.libvlc.util.VLCVideoLayout

@UnstableApi
@Composable
actual fun VideoSurface(player: VideoPlayer, modifier: Modifier, fill: Boolean) {
    val engine = (player as? VlcVideoPlayer)?.engine ?: return

    AndroidView(
        modifier = modifier,
        // A TextureView inside (`attach`): a SurfaceView left stale pixels over
        // the film on the TV, and has nothing Compose can record for the glass
        // over it. The app draws its own controls and captions, in Compose,
        // shared with iOS; VLC draws only a broadcast's captions.
        factory = { context -> VLCVideoLayout(context).also { engine.attach(it) } },
        // Again on update: the player behind the surface may be replaced while
        // the view lives on, and crop is decided by VLC, not by scaling the
        // Compose node — a real Android view scaled by a `graphicsLayer` draws
        // the picture at the wrong size inside a correctly sized frame.
        update = {
            engine.attach(it)
            engine.setFill(fill)
        },
        onRelease = { engine.detach(it) },
    )
}

/** A TextureView is drawn by the window, so Compose can record it. */
@Composable
actual fun rememberPictureBackdrop(): LayerBackdrop? = rememberLayerBackdrop()
