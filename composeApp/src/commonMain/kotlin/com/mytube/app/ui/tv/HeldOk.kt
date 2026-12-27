package com.mytube.app.ui.tv

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * What OK held on a card does on a television: the video playing in the
 * corner takes the whole screen. With none there, the card is pressed.
 *
 * The remote repeats OK for as long as it is held. The player it opens reads
 * each OK as pause or play, and a menu takes it as a press of its first line,
 * so the rest of a hold is dropped by [dropsHeldOk] at the app's root.
 */
class HeldOk(
    /** Puts the corner's video on the whole screen; false with none there. */
    private val expand: () -> Boolean,
) {
    private var spent = false

    fun held(press: () -> Unit) {
        spend()
        if (!expand()) press()
    }

    /** This hold has been answered: what it opened does not hear the rest of it. */
    fun spend() {
        spent = true
    }

    /** Whether this key event of OK belongs to a hold already answered. Letting go ends it. */
    fun isSpent(type: KeyEventType): Boolean {
        if (type == KeyEventType.KeyUp) spent = false
        return spent
    }
}

/** The app's [HeldOk], read by every card; with nothing provided a hold is a press. */
val LocalHeldOk = staticCompositionLocalOf { HeldOk { false } }

fun Modifier.dropsHeldOk(ok: HeldOk): Modifier = onPreviewKeyEvent { event ->
    when (event.key) {
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> ok.isSpent(event.type)
        else -> false
    }
}
