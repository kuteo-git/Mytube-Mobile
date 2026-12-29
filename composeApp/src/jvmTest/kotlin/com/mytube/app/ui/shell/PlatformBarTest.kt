package com.mytube.app.ui.shell

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.mytube.app.ui.onSwing
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where the platform is told to draw the tab bar's glass, whatever the painted bar under it is doing. */
@OptIn(ExperimentalComposeUiApi::class)
class PlatformBarTest {
    private var leaves by mutableStateOf(false)
    private var platform by mutableStateOf(false)
    private lateinit var scene: ImageComposeScene
    private var clock = 0L

    @AfterTest
    fun nothingIsLeftInTheRegistry() = NativeGlassRegistry.panes.clear()

    private fun drive(block: () -> Unit) = onSwing {
        scene = ImageComposeScene(width = 390 * 2, height = 844 * 2, density = Density(2f)) {
            CompositionLocalProvider(LocalNativeGlass provides true) {
                AppShell(
                    current = Tab.Clips,
                    tabs = listOf(Tab.Home, Tab.Clips, Tab.Settings),
                    onSelect = {},
                    barLeaves = { leaves },
                    platformBar = platform,
                    topHidden = 0f,
                ) {}
            }
        }
        try {
            frames(3)
            block()
        } finally {
            scene.close()
        }
    }

    private fun frames(n: Int) = repeat(n) {
        clock += 16
        scene.render(clock * 1_000_000)
    }

    @Test
    fun itsPlaceIsTheBarsAtRestHoweverFarThePaintedOneHasGone() = drive {
        platform = true
        frames(30)
        val rest = bar().y
        assertTrue(bar().visible)

        // The painted bar leaves, and the platform takes over at each frame of its way.
        for (after in 1..20) {
            platform = false
            leaves = false
            frames(30)
            leaves = true
            frames(after)
            platform = true
            frames(30)
            leaves = false
            frames(30)
            assertEquals(rest, bar().y, "taken over $after frames after the bar began to leave")
            assertTrue(bar().visible)
        }
    }

    private fun bar() = NativeGlassRegistry.panes.getValue("bar-tabs")
}
