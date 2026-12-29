package com.mytube.app.ui.clips

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.pageIn
import com.mytube.app.player.IosClipPicture
import com.mytube.app.player.IosClipPlayers
import com.mytube.app.ui.watch.withoutImplicitAnimation
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIColor
import platform.UIKit.UIView

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class StageView(private val pictures: List<IosClipPicture>) : UIView(frame = CGRectZero.readValue()) {
    private var position = 0f
    private var zoom: (Int) -> Float = { 1f }

    init {
        backgroundColor = UIColor.blackColor
        clipsToBounds = true
        pictures.forEach { addSubview(it.view) }
    }

    fun place(position: Float, zoom: (page: Int) -> Float) {
        this.position = position
        this.zoom = zoom
        place()
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        place()
    }

    private fun place() = withoutImplicitAnimation {
        bounds.useContents {
            pictures.forEachIndexed { index, picture ->
                val page = pageIn(index, position)
                picture.view.setFrame(CGRectMake(0.0, (page - position) * size.height, size.width, size.height))
                picture.zoom = zoom(page).toDouble()
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
@Composable
actual fun ClipStage(players: ClipPlayers, position: () -> Float, zoom: (page: Int) -> Float, modifier: Modifier) {
    val shown = players as? IosClipPlayers ?: return
    val stage = remember(shown) { StageView(shown.pictures) }
    UIKitView(
        factory = { stage },
        modifier = modifier,
        // Compose watches what the first run reads, and puts the move in the
        // same transaction as its own frame.
        update = { it.place(position(), zoom) },
        // The pager takes every touch.
        properties = UIKitInteropProperties(interactionMode = null, isNativeAccessibilityEnabled = false),
    )
}
