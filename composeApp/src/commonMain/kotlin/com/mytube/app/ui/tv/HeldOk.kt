package com.mytube.app.ui.tv

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * OK held on a television, wherever the remote is: the video playing in the
 * corner takes the whole screen, and the one on the whole screen goes to the
 * corner. With neither, it is a press.
 *
 * A remote repeats OK for as long as it is held, the first time after a long
 * press's wait, so the second key down without an up is the hold. It is heard
 * at the app's root ([hearsHeldOk]) and answered on the way back up
 * ([onHeldOk]), so a control with an answer of its own is asked before the app.
 *
 * Once answered, the rest of the hold reaches nothing: the player it opens
 * reads each OK as pause or play, a menu takes it as a press of its first
 * line, and the control under it takes the letting go as its click.
 */
class HeldOk {
    private var down = false
    private var spent = false

    /** Whether the OK being heard is a repeat of one still down. */
    var held = false
        private set

    /** Takes every OK first; true for one belonging to a hold already answered. */
    fun hears(type: KeyEventType): Boolean {
        val answered = spent
        held = down && type == KeyEventType.KeyDown
        down = type == KeyEventType.KeyDown
        if (!down) spent = false
        return answered
    }

    /** Another key: OK is up, though a keyboard that opened over the app may have taken the letting go. */
    fun hearsAnotherKey() {
        hears(KeyEventType.KeyUp)
    }

    /** This hold has been answered. */
    fun spend() {
        spent = true
    }
}

/** The app's [HeldOk]; the one provided by nobody hears nothing, so nothing is held. */
val LocalHeldOk = staticCompositionLocalOf { HeldOk() }

/** At the app's root, before anything reads the key. */
fun Modifier.hearsHeldOk(ok: HeldOk): Modifier = onPreviewKeyEvent { event ->
    if (event.isOk) return@onPreviewKeyEvent ok.hears(event.type)
    ok.hearsAnotherKey()
    false
}

/** What a hold does here; false from [answer] leaves it to whoever is outside. */
fun Modifier.onHeldOk(ok: HeldOk, answer: () -> Boolean): Modifier = onKeyEvent { event ->
    val answered = event.isOk && ok.held && answer()
    if (answered) ok.spend()
    answered
}

internal val KeyEvent.isOk get() = key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter
