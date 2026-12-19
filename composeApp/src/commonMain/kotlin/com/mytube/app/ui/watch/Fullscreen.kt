package com.mytube.app.ui.watch

import androidx.compose.runtime.Composable

/**
 * Fill the screen with the picture, and give it back.
 *
 * `expect/actual` rather than a port, and this is the case the rule was written
 * for: there is no object with methods here, only a call into whatever the
 * platform's window is. Android turns the device sideways and hides the system
 * bars; iOS is a no-op, because there is no Xcode project in this repository and
 * writing an untested rotation would be a claim with nothing behind it.
 *
 * A composable rather than a function, because both platforms need the thing
 * that owns the window — an Activity, a UIViewController — and finding it is the
 * work. Called with the state rather than as an event, so a screen that is
 * disposed while fullscreen cannot leave the phone stuck sideways.
 */
@Composable
expect fun ApplyFullscreen(mode: Fullscreen)

/**
 * How the picture fills the screen.
 *
 * [Portrait] is reached by pulling the page under the picture down: the phone
 * stays upright and the video sits in the middle of a black screen, the way
 * YouTube's own does. [Landscape] is the zoom button's, which turns the phone.
 */
enum class Fullscreen {
    Off,
    Portrait,
    Landscape,
    ;

    val on: Boolean get() = this != Off
}

/**
 * What the watch screen draws while the window turns: the layout of the way
 * the window is, not of the way it was [asked] to be. The phone is upright
 * everywhere but sideways fullscreen, so a [wide] window is one turning
 * into it or out of it.
 *
 * Drawn the moment it was asked for, the sideways layout was laid out in an
 * upright window for the frames before the turn, and on iOS that frame was
 * what Compose crossfaded from through the turn: the picture squashed to a
 * strip, then twice over, turning. A turn refused never makes the window
 * wide, so once [waited] long enough the layout asked for is drawn anyway.
 */
internal fun turningLayout(asked: Fullscreen, wide: Boolean, waited: Boolean): Fullscreen = when {
    asked == Fullscreen.Landscape -> if (wide || waited) Fullscreen.Landscape else Fullscreen.Off
    wide -> Fullscreen.Landscape
    else -> asked
}
