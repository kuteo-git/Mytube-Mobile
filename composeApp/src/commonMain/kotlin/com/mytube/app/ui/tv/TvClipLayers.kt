package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** What is open at the right of a clip on a television. */
internal enum class TvClipPanel { None, Captions, Menu, Channels, Genres, Regions }

/** The buttons over a clip: pause in the middle, the others in a column at its right, top to bottom, and the time line under both. */
internal enum class TvClipButton { Play, Follow, Like, Dislike, Save, Captions, Menu, Seek }

/**
 * What lies over a clip on a television, and where the remote was in it.
 *
 * Kept with its page: a page opened from here covers it, or takes its place,
 * and Back from that page finds the panel and the row it was opened from.
 */
@Stable
internal class TvClipLayers(
    controls: Boolean = false,
    panel: TvClipPanel = TvClipPanel.None,
    button: TvClipButton = TvClipButton.Play,
    menuRow: String = "",
) {
    var controls by mutableStateOf(controls)
        private set
    var panel by mutableStateOf(panel)
        private set
    var button by mutableStateOf(button)

    /** The row of the menu pressed last. */
    var menuRow by mutableStateOf(menuRow)

    /** Entered at [first]; already there, the remote stays on its button. */
    fun show(first: TvClipButton) {
        if (!controls) button = first
        controls = true
    }

    fun clear() {
        controls = false
        panel = TvClipPanel.None
    }

    fun open(panel: TvClipPanel) {
        if (panel == TvClipPanel.Menu) menuRow = ""
        this.panel = panel
    }

    /** Takes the newest layer away; false with nothing over the clip. */
    fun back(): Boolean {
        when (panel) {
            TvClipPanel.Channels, TvClipPanel.Genres, TvClipPanel.Regions -> panel = TvClipPanel.Menu
            TvClipPanel.Captions, TvClipPanel.Menu -> panel = TvClipPanel.None
            TvClipPanel.None -> {
                if (!controls) return false
                controls = false
            }
        }
        return true
    }

    companion object {
        val Saver = listSaver<TvClipLayers, Any>(
            save = { listOf(it.controls, it.panel.name, it.button.name, it.menuRow) },
            restore = {
                TvClipLayers(
                    it[0] as Boolean, TvClipPanel.valueOf(it[1] as String), TvClipButton.valueOf(it[2] as String), it[3] as String,
                )
            },
        )
    }
}

@Composable
internal fun rememberTvClipLayers(): TvClipLayers = rememberSaveable(saver = TvClipLayers.Saver) { TvClipLayers() }

/** The button [by] below [from] among those [shown], the time line last; the ends hold. */
internal fun buttonBeside(from: TvClipButton, by: Int, shown: List<TvClipButton>): TvClipButton {
    val column = shown - TvClipButton.Play
    val at = column.indexOf(from)
    return if (at < 0) from else column[(at + by).coerceIn(column.indices)]
}
