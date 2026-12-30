package com.mytube.app.ui.clips

import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.DeckClip

/** A clip's players on their way from one place on the screen to another, playing as they go. */
internal class ClipHandover(
    val viewModel: ClipsViewModel,
    val players: ClipPlayers,
    /** Clips whose own picture is up. */
    val framed: Set<String>,
    /** What each picture has open. */
    val open: List<DeckClip?>,
)

/**
 * Hands the clip playing on from the whole screen to the corner and back.
 *
 * Opened again there it showed its cover, its first frame, and then jumped to
 * the second it had been left at.
 */
internal class ClipRelay {
    private var passOn: (() -> ClipHandover)? = null
    private var passed: ClipHandover? = null

    /** The players on the screen now are handed over by [passOn]. */
    fun holds(passOn: () -> ClipHandover) {
        this.passOn = passOn
    }

    fun letGoOf(passOn: () -> ClipHandover) {
        if (this.passOn === passOn) this.passOn = null
    }

    /** Called as the clip changes place, before the place it goes to is on the screen. */
    fun pass() {
        val held = passOn ?: return
        passOn = null
        drop()
        passed = held()
    }

    fun take(viewModel: ClipsViewModel): ClipHandover? {
        val taken = passed?.takeIf { it.viewModel === viewModel }
        if (taken == null) drop()
        passed = null
        return taken
    }

    /** Releases what was passed and never taken. */
    fun drop() {
        passed?.players?.release()
        passed = null
    }
}
