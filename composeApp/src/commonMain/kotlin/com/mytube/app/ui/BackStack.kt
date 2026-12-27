package com.mytube.app.ui

import com.mytube.app.ui.shell.PageSide
import com.mytube.app.ui.shell.Tab

/**
 * Somewhere back can return to: the page, the tab under it, and the video
 * expanded over it when the next page was opened ("" when none was).
 * [visit] tells this time on the page from any other, so the page opens
 * again where it was read to (`pageKey`), and a page opened anew does not.
 */
internal data class Place(val route: Route, val tab: Tab, val watched: String, val visit: Long)

/**
 * Where somebody has been, most recent last, and the pages gone back from,
 * the last one gone back from last ([ahead]). Back returns to exactly the
 * last place, whichever page opened the current one; forward, a swipe left
 * as in Slack, opens again the page just gone back from.
 *
 * It replaced one remembered origin for channels and a fixed answer for every
 * other page (Home, or the Playlists tab), which sent a page opened from the
 * watch screen or from search to somewhere the viewer had not been.
 */
internal data class BackStack(val places: List<Place> = emptyList(), val ahead: List<Place> = emptyList()) {
    /** A page opened from [from]: the way forward is forgotten, as a browser's is. */
    fun push(from: Place) = BackStack(places + from)

    /**
     * The place to return to and what is left, [here] kept ahead without its
     * video (back has put that down once), or null when nothing is.
     */
    fun pop(here: Place): Pair<Place, BackStack>? = places.lastOrNull()?.let {
        it to BackStack(places.dropLast(1), ahead + here.copy(watched = ""))
    }

    /** The page gone back from last and what is left, [here] a step back from it, or null. */
    fun forward(here: Place): Pair<Place, BackStack>? = ahead.lastOrNull()?.let {
        it to BackStack(places + here, ahead.dropLast(1))
    }

    /** The page a swipe left opens on [tab]: only the one gone back from on that tab. */
    fun aheadOn(tab: Tab): Place? = ahead.lastOrNull()?.takeIf { it.tab == tab }

    /** Another tab taken: the way forward from the last one is forgotten. */
    fun leftFor(tab: Tab): BackStack = if (ahead.isEmpty() || aheadOn(tab) != null) this else copy(ahead = emptyList())
}

/** The key a page's saved state is kept under: one per visit to it. */
internal fun pageKey(route: Route, visit: Long): String = "$visit/$route"

/** What a page swipe reports: its side and how far across it is, and how it ended. */
internal sealed interface PageSwipe {
    data class Move(val side: PageSide, val fraction: Float) : PageSwipe
    data class Release(val commit: Boolean) : PageSwipe
}

/**
 * Whether the app's Back is offered at all.
 *
 * Not over the expanded video where back is a swipe from the left edge. On
 * iOS, Compose turns an enabled back handler into a pan from that edge which
 * cancels every touch starting there, and the seek bar starts there: measured
 * on the phone, four drags from its start were cancelled as they began. The
 * video still collapses by its own drag down and its chevron.
 */
internal fun offersBack(watchExpanded: Boolean, somewhereToGo: Boolean, edgeSwipeIsBack: Boolean): Boolean =
    if (watchExpanded) !edgeSwipeIsBack else somewhereToGo

/** Where the video being watched is: the phone's miniplayer and the television's corner are both [Small]. */
internal enum class VideoPlace { None, Small, Full }

/** What Back does; see [backAct]. */
internal enum class BackAct { PutVideoDown, PreviousPage, HomeTab, CloseVideo }

/**
 * Back's one step from here, from the most recently opened thing outwards, or
 * null to leave it to the system, which closes the app.
 *
 * The small video is closed by Back on a television only, where it has no
 * button of its own; the phone's has its X, and plays on as the app is left.
 */
internal fun backAct(video: VideoPlace, onPage: Boolean, onHomeTab: Boolean, television: Boolean): BackAct? = when {
    video == VideoPlace.Full -> BackAct.PutVideoDown
    onPage -> BackAct.PreviousPage
    !onHomeTab -> BackAct.HomeTab
    television && video == VideoPlace.Small -> BackAct.CloseVideo
    else -> null
}
