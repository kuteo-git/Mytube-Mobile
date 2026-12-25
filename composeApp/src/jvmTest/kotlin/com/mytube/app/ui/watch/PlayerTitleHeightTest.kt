package com.mytube.app.ui.watch

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Turned sideways, the title's pane stood 60dp tall beside the 48dp
 * buttons of the same row ("cái group view nó có chiều cao bằng với cái
 * view còn lại cùng hàng"): each line took the theme's 24sp line height.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PlayerTitleHeightTest {
    private fun heights(channel: String): Pair<Int, Int> {
        var title = 0
        var button = 0
        val scene = ImageComposeScene(width = 1600, height = 400, density = Density(2f)) {
            MytubeTheme {
                Row {
                    ControlButton(
                        icon = ChevronIcon,
                        label = "Back",
                        onClick = {},
                        modifier = Modifier.onGloballyPositioned { button = it.size.height },
                    )
                    PlayerTitle(
                        title = "15 Mind Blowing Ways to Use Claude in 2027",
                        channel = channel,
                        modifier = Modifier.weight(1f).onGloballyPositioned { title = it.size.height },
                    )
                }
            }
        }
        scene.render()
        scene.close()
        return title to button
    }

    @Test
    fun aTitleOverItsChannelIsAsTallAsTheButtons() = onSwing {
        val (title, button) = heights("Nate Herk | AI Automation")
        assertEquals(button, title)
    }

    @Test
    fun aTitleWithNoChannelIsAsTallAsTheButtons() = onSwing {
        val (title, button) = heights("")
        assertEquals(button, title)
    }
}
