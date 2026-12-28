package com.mytube.app.ui.clips

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.pageIn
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
private class StageView(private val pictures: List<UIView>) : UIView(frame = CGRectZero.readValue()) {
    var position = 0f
        set(value) {
            field = value
            place()
        }

    init {
        backgroundColor = UIColor.blackColor
        clipsToBounds = true
        pictures.forEach(::addSubview)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        place()
    }

    private fun place() = withoutImplicitAnimation {
        bounds.useContents {
            pictures.forEachIndexed { index, picture ->
                val top = (pageIn(index, position) - position) * size.height
                picture.setFrame(CGRectMake(0.0, top, size.width, size.height))
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
@Composable
actual fun ClipStage(players: ClipPlayers, position: () -> Float, modifier: Modifier) {
    val shown = players as? IosClipPlayers ?: return
    val stage = remember(shown) { StageView(shown.pictures.map { it.view }) }
    UIKitView(
        factory = { stage },
        modifier = modifier,
        // Compose watches what the first run reads, and puts the move in the
        // same transaction as its own frame.
        update = { it.position = position() },
        // The pager takes every touch.
        properties = UIKitInteropProperties(interactionMode = null, isNativeAccessibilityEnabled = false),
    )
}
