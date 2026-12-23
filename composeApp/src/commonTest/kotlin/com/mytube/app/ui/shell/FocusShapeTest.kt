package com.mytube.app.ui.shell

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * What outline the rim of a control the remote has landed on follows.
 *
 * Sizes are in pixels at density 2, so the 64dp tallest pill is 128px.
 */
class FocusShapeTest {

    private val density = 2f

    // --- focusRimShape ---------------------------------------------------------

    /** Every small square pressable in this app is a glyph clipped to a circle. */
    @Test
    fun `a small square control is ringed as a circle`() {
        assertEquals(CircleShape, focusRimShape(96f, 96f, density))
        // Nearly square, within the range a glyph's padding drifts by.
        assertEquals(CircleShape, focusRimShape(100f, 90f, density))
    }

    /**
     * `CircleShape` is itself `RoundedCornerShape(50)`, so the two compare
     * equal — and on a square a pill *is* a circle. What this pins is the half
     * that differs: a short wide control has round ends, not a card's corners.
     */
    @Test
    fun `a short wide control is ringed as a pill`() {
        val shape = focusRimShape(400f, 96f, density)

        assertEquals(RoundedCornerShape(percent = 50), shape)
        assertNotEquals(RoundedCornerShape(12.dp), shape)
    }

    @Test
    fun `the tallest pill is the 64dp line, and one pixel more is a card`() {
        assertEquals(RoundedCornerShape(percent = 50), focusRimShape(400f, 128f, density))
        assertEquals(RoundedCornerShape(12.dp), focusRimShape(400f, 129f, density))
    }

    /**
     * Regression: a shelf card is nearly as tall as it is wide, and the first
     * build on the television ringed every one of them with a circle. A card's
     * corners are the thumbnail's, whatever its proportions.
     */
    @Test
    fun `a nearly square shelf card is not ringed as a circle`() {
        val shape = focusRimShape(400f, 364f, density)

        assertNotEquals(CircleShape, shape)
        assertEquals(RoundedCornerShape(12.dp), shape)
    }

    @Test
    fun `a large exact square is a card, not a circle`() {
        assertEquals(RoundedCornerShape(12.dp), focusRimShape(300f, 300f, density))
    }

    /** The same pixels at a lower density are a bigger control, and the line moves with it. */
    @Test
    fun `the pill line is in dp, not pixels`() {
        assertEquals(RoundedCornerShape(percent = 50), focusRimShape(400f, 96f, 2f))
        assertEquals(RoundedCornerShape(12.dp), focusRimShape(400f, 96f, 1f))
    }

    @Test
    fun `nothing measured has square corners rather than a crash`() {
        assertEquals(RoundedCornerShape(0.dp), focusRimShape(0f, 0f, density))
        assertEquals(RoundedCornerShape(0.dp), focusRimShape(0f, 96f, density))
        assertEquals(RoundedCornerShape(0.dp), focusRimShape(96f, 0f, density))
    }
}
