package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The clock that replaced the Mytube mark has to stay inside the 80dp header
 * ("nó ko thay đổi layout hiện tại"): two lines, the time large, and still no
 * taller than the band the shelves are cut at. Measured at density 1, so a
 * pixel is a dp.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TvHeaderRenderTest {

    @Test
    fun theTwoLineClockFitsTheHeaderBand() = onSwing {
        var height = 0
        val scene = ImageComposeScene(width = 400, height = 200, density = Density(1f)) {
            CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
                MytubeTheme {
                    HeaderClock(Tokens.text2, Modifier.onGloballyPositioned { height = it.size.height })
                }
            }
        }
        try {
            scene.render()
            assertTrue(height in 48..80, "clock is two lines and within the 80dp header, was ${height}dp")
        } finally {
            scene.close()
        }
    }

    /** The clock is centred in the header, so a taller date would move the time on a feast. */
    @Test
    fun theWordsOnAColourAddNoHeight() = onSwing {
        fun heightOn(day: Long, flowers: TetFlowers? = null): Int {
            var height = 0
            val scene = ImageComposeScene(width = 400, height = 200, density = Density(1f)) {
                CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
                    MytubeTheme {
                        HeaderClockContent(
                            clockParts(day * 86_400L, VietnameseStrings),
                            Tokens.text2,
                            flowers,
                            Modifier.onGloballyPositioned { height = it.size.height },
                        )
                    }
                }
            }
            try {
                scene.render()
            } finally {
                scene.close()
            }
            return height
        }
        val plain = heightOn(20_814)
        assertEquals(plain, heightOn(20_855), "Tết")
        assertEquals(plain, heightOn(20_855, TetFlowers(Branch, Branch)), "its flowers, taller than the clock")
        assertEquals(plain, heightOn(21_372), "the full moon of a leap month")
    }

    private object Branch : Painter() {
        override val intrinsicSize = Size(120f, 78f)
        override fun DrawScope.onDraw() = drawRect(Color.Red)
    }
}
