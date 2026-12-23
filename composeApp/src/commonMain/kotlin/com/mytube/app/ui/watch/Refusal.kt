package com.mytube.app.ui.watch

import com.mytube.app.ui.i18n.Strings

/** What the refusal alert says about a video that cannot be watched. */
data class Refusal(
    val title: String,
    val detail: String,
    /** Offers Try again beside OK: the failure may not happen twice. */
    val retries: Boolean,
)

/**
 * Why the open video cannot be watched, or null while it can, or may yet.
 *
 * Every way a video turns out unwatchable ends in the same alert, whose OK
 * leaves it: a YouTube premiere not yet shown was answered with an HLS
 * playlist the gateway then could not build, and the page sat on "could not
 * play" with nothing to do but go back by hand.
 */
fun refusalOf(state: WatchState, strings: Strings): Refusal? = when (state) {
    is WatchState.Loading -> null
    is WatchState.Failed -> Refusal(strings.couldNotPlay, state.message.ifBlank { strings.couldNotPlayDetail }, retries = true)
    is WatchState.Upcoming -> Refusal(strings.upcomingTitle, strings.upcomingComeBack, retries = false)
    is WatchState.Unavailable -> Refusal(strings.unavailableTitle, unavailableCopy(state.reason, strings), retries = false)
    is WatchState.Playing ->
        if (state.playback.failed) {
            Refusal(strings.couldNotPlay, state.playback.error, retries = true)
        } else {
            null
        }
}
