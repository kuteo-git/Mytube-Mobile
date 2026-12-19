package com.mytube.app.ui.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.player.VlcVideoPlayer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectZero
import platform.QuartzCore.CATransaction
import platform.UIKit.UIColor
import platform.UIKit.UIView

/**
 * The picture, iOS side: VLC's view, held by whichever surface asked last.
 *
 * VLC draws into one view, so the page's surface and the miniplayer's cannot
 * both hold it. The miniplayer composes its surface before the page's
 * disposes, so the surface that asks last takes the view, and one leaving
 * gives it up only if it still holds it.
 *
 * ## The view lays itself out; `onResize` is not trusted to do it
 *
 * `UIKitView`'s `onResize` does not fire in this version of Compose
 * Multiplatform (measured: a picture area of the right size, drawing
 * nothing). `layoutSubviews` is where UIKit asks a view to lay out its
 * contents, on every bounds change, with no help from the interop API.
 */
@OptIn(ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
private class VideoContainer(private val player: VlcVideoPlayer) : UIView(frame = CGRectZero.readValue()) {

    /**
     * How far this surface crops, 0 to 1. A pinch changes it on every frame
     * of its settling without changing the bounds, so it is applied at once.
     */
    var fill = 0.0
        set(value) {
            if (field == value) return
            field = value
            if (player.view.superview == this) bounds.useContents { player.fit(value, size.width, size.height) }
        }

    override fun layoutSubviews() {
        super.layoutSubviews()
        val view = player.view
        if (view.superview != this) return
        // Bounds and centre, not frame: the engine scales the view to crop
        // it, and a view's frame is undefined under a transform. The crop
        // overflows the box, which clips it.
        withoutImplicitAnimation {
            bounds.useContents {
                view.setBounds(CGRectMake(0.0, 0.0, size.width, size.height))
                view.setCenter(CGPointMake(size.width / 2, size.height / 2))
            }
        }
        bounds.useContents { player.fit(fill, size.width, size.height) }
    }

    fun hold() {
        val view = player.view
        if (view.superview == this) return
        view.removeFromSuperview()
        addSubview(view)
        setNeedsLayout()
    }

    fun letGo() {
        val view = player.view
        if (view.superview == this) view.removeFromSuperview()
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun VideoSurface(player: VideoPlayer, modifier: Modifier, fill: () -> Float) {
    val vlc = player as? VlcVideoPlayer ?: return
    val container = remember(vlc) {
        VideoContainer(vlc).apply {
            backgroundColor = UIColor.blackColor
            clipsToBounds = true
        }
    }
    // Every frame of the pinch's settling, read outside composition.
    val currentFill by rememberUpdatedState(fill)
    LaunchedEffect(container) {
        snapshotFlow { currentFill() }.collect { container.fill = it.toDouble() }
    }
    SideEffect { container.hold() }
    DisposableEffect(container) {
        onDispose { container.letGo() }
    }
    UIKitView(modifier = modifier, factory = { container })
}

/**
 * Runs a layer change with CoreAnimation's implicit animation switched off.
 *
 * # Why every geometry change here has to go through this
 *
 * A `CALayer` that is not a view's own backing layer has **implicit animations
 * on by default**: setting `frame`, `bounds` or `videoGravity` outside an
 * explicit transaction starts an animation to the new value, and the default
 * duration is a quarter of a second. UIKit turns those off for a `UIView`'s own
 * layer during its own layout, not for a layer added by hand nor for a view
 * moved from a gesture's frame. (It was found with an `AVPlayerLayer`.)
 *
 * What that costs is not a nicety. The drag to the miniplayer resizes the
 * picture on **every frame**, so every frame started a fresh quarter-second
 * animation toward a target that had already moved — the picture eased toward
 * the finger instead of following it, and carried on easing for a quarter of a
 * second *after the finger stopped*. Reported from the phone as the video
 * cropping "like an animation", and as it cropping on after the drag ended.
 * Compose had the geometry right the whole time; CoreAnimation was
 * interpolating it.
 *
 * The animation Compose does want — the picture travelling and shrinking — is
 * Compose's own, driven by the drag's offset. There is no second one to keep.
 */
@OptIn(ExperimentalForeignApi::class)
internal inline fun withoutImplicitAnimation(block: () -> Unit) {
    CATransaction.begin()
    CATransaction.setDisableActions(true)
    try {
        block()
    } finally {
        CATransaction.commit()
    }
}

/** See the expect: Compose never draws VLC's view. */
@Composable
actual fun rememberPictureBackdrop(): LayerBackdrop? = null
