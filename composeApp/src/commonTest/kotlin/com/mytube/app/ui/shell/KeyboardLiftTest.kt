package com.mytube.app.ui.shell

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Numbers in points from the iPhone 16e simulator: an 844pt screen, a 47pt
 * status bar, a 34pt home indicator, the voice sheet 553pt tall, and a
 * keyboard of 335pt with its suggestion bar.
 */
class KeyboardLiftTest {

    private fun lift(keyboard: Int, sheetHeight: Int = 553, container: Int = 844) =
        keyboardLift(keyboard = keyboard, homeIndicator = 34, statusBar = 47, container = container, sheetHeight = sheetHeight, margin = 10)

    @Test
    fun noKeyboardMovesNothing() {
        assertEquals(KeyboardLift(lift = 0, covered = 0), lift(keyboard = 0))
    }

    @Test
    fun aShortSheetRisesOverTheKeyboardWhole() {
        // The keyboard less the home indicator, whose room the sheet keeps.
        assertEquals(KeyboardLift(lift = 301, covered = 0), lift(keyboard = 335, sheetHeight = 200))
    }

    @Test
    fun aTallSheetStopsUnderTheStatusBarAndSaysHowMuchIsCovered() {
        // Its top was at 844 - 10 - 553 = 281; it may rise to 47 + 10 = 57.
        assertEquals(KeyboardLift(lift = 224, covered = 77), lift(keyboard = 335))
    }

    @Test
    fun aSheetAlreadyUnderTheStatusBarDoesNotRise() {
        assertEquals(KeyboardLift(lift = 0, covered = 301), lift(keyboard = 335, sheetHeight = 800))
    }
}
