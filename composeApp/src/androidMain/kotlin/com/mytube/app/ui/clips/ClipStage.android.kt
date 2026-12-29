package com.mytube.app.ui.clips

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.pageIn
import com.mytube.app.player.AndroidClipPlayers
import com.mytube.app.player.ExoClipPicture

@UnstableApi
@SuppressLint("ViewConstructor")
private class StageView(context: Context, private val pictures: List<ExoClipPicture>) : FrameLayout(context) {
    private var position = 0f
    private var zoom: (Int) -> Float = { 1f }

    init {
        setBackgroundColor(Color.BLACK)
        pictures.forEach {
            (it.parent as? ViewGroup)?.removeView(it)
            addView(it, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
    }

    fun place(position: Float, zoom: (page: Int) -> Float) {
        this.position = position
        this.zoom = zoom
        place()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        place()
    }

    private fun place() = pictures.forEachIndexed { index, picture ->
        val page = pageIn(index, position)
        picture.translationY = (page - position) * height
        picture.zoom = zoom(page)
    }
}

@UnstableApi
@Composable
actual fun ClipStage(players: ClipPlayers, position: () -> Float, zoom: (page: Int) -> Float, modifier: Modifier) {
    val shown = players as? AndroidClipPlayers ?: return
    key(shown) {
        AndroidView(
            factory = { StageView(it, shown.pictures) },
            // A view draws past its own edge, and the next clip waits just under it.
            modifier = modifier.clipToBounds(),
            update = { it.place(position(), zoom) },
            onRelease = { it.removeAllViews() },
        )
    }
}
