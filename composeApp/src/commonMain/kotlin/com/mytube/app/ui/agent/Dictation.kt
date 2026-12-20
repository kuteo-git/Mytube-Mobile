package com.mytube.app.ui.agent

import androidx.compose.runtime.Composable

/**
 * Hold-to-talk: the words heard while the search button is held, and the
 * whole of them once it is let go.
 *
 * The platform's own recogniser on each side (Android's `SpeechRecognizer`,
 * iOS's `SFSpeechRecognizer`), in the app's language. Called on the main
 * thread, and every callback comes back on it.
 */
interface Dictation {
    /**
     * Starts listening. [onHeard] gets what has been heard so far, again and
     * again. [onRefused] instead when the microphone or the recogniser is not
     * allowed: the system has been asked, and the next hold can listen.
     */
    fun start(onHeard: (String) -> Unit, onRefused: () -> Unit)

    /** Stops listening; [onDone] gets everything heard, empty when nothing was. */
    fun finish(onDone: (String) -> Unit)

    /** Stops listening and forgets what was heard. */
    fun cancel()
}

/** Null where this device has no recogniser: no hold on the search button. */
@Composable
expect fun rememberDictation(languageCode: String): Dictation?
