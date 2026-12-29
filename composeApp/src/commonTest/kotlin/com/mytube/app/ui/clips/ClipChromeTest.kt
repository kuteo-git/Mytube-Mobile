package com.mytube.app.ui.clips

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClipChromeTest {
    private val chrome = ClipChrome(slop = 10f)

    private fun drag(vararg by: Float) = by.forEach { move(it, NestedScrollSource.UserInput) }

    private fun move(by: Float, source: NestedScrollSource) {
        val moved = Offset(0f, by)
        assertEquals(Offset.Zero, chrome.onPreScroll(moved, source), "it takes none of the drag")
        assertEquals(Offset.Zero, chrome.onPostScroll(consumed = moved, available = Offset.Zero, source))
    }

    @Test
    fun aFingerThatOnlyTremblesChangesNothing() {
        chrome.grabbed()
        drag(-6f, 5f, -6f, 5f)
        assertTrue(chrome.shown)
        chrome.show(false)
        drag(-6f, 5f, 4f)
        assertFalse(chrome.shown)
    }

    @Test
    fun aClipPeekedAtLeavesThemAsTheyWere() {
        chrome.grabbed()
        drag(-40f)
        assertFalse(chrome.shown)
        chrome.rested(turned = false)
        assertTrue(chrome.shown)

        chrome.show(false)
        chrome.grabbed()
        drag(-40f)
        chrome.rested(turned = false)
        assertFalse(chrome.shown)
    }

    @Test
    fun aClipTurnedToIsBare() {
        chrome.grabbed()
        drag(-40f)
        chrome.rested(turned = true)
        assertFalse(chrome.shown)
    }

    @Test
    fun aClipThatStandsStillHasThemUpAndKeepsThem() {
        chrome.show(false)
        chrome.stand(true)
        assertTrue(chrome.shown && chrome.standing)
        chrome.stand(false)
        assertTrue(chrome.shown, "moving again is no reason to take them away at once")
        assertFalse(chrome.standing)
    }

    @Test
    fun theSettlingOfASwipeSaysNothing() {
        move(-500f, NestedScrollSource.SideEffect)
        assertTrue(chrome.shown)
    }
}
