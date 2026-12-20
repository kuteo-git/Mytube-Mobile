package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt

/**
 * The second playback opens at. A broadcast always opens at its live edge; a
 * video watched to the end, or never started, opens at zero when resumed.
 */
fun openingSecond(start: StartAt, isLive: Boolean, isInProgress: Boolean, watchPositionSeconds: Int): Double = when {
    isLive -> 0.0
    start is StartAt.At -> start.seconds.toDouble()
    start is StartAt.Resume && isInProgress -> watchPositionSeconds.toDouble()
    else -> 0.0
}
