package com.mytube.app.ui.watch

import kotlin.test.Test
import kotlin.test.assertEquals

class PageFadeTest {
    @Test
    fun thePageIsWholeAtRestAndGoneBeforeHalfTheJourney() {
        assertEquals(1f, pageFade(0f))
        assertEquals(0f, pageFade(0.46f))
        assertEquals(0f, pageFade(1f))
    }

    @Test
    fun thePageFadesAsTheFingerMoves() {
        assertEquals(0.56f, pageFade(0.2f), 0.001f)
    }
}
