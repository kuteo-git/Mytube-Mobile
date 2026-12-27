package com.mytube.app.ui.watch

import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull

/** A server that does not answer holds the switch no longer than this. */
private const val LAST_PLACE_WAIT_MILLIS = 1_000L

/**
 * Stores another profile ([store]) once the place the last one had reached is
 * with the server ([lastPlace], from [WatchViewModel.stop]).
 *
 * A request goes out as whichever profile is stored when it is sent. Stored
 * first, the video one member was watching was filed in the next one's history.
 */
internal suspend fun switchProfile(lastPlace: Job?, store: suspend () -> Unit) {
    withTimeoutOrNull(LAST_PLACE_WAIT_MILLIS) { lastPlace?.join() }
    store()
}
