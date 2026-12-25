package com.mytube.app.ui

import javax.swing.SwingUtilities

/**
 * Runs [block] on Swing's thread, where Compose's global snapshot manager
 * sends state changes to every open scene. A scene drawn or closed from the
 * test's own thread changes under it: an IndexOutOfBoundsException in
 * `Transition.calculateTotalDurationNanos`, one run in two, reported in
 * whichever coroutine test ran next.
 */
fun onSwing(block: () -> Unit) {
    var failure: Throwable? = null
    SwingUtilities.invokeAndWait { runCatching(block).onFailure { failure = it } }
    failure?.let { throw it }
}
