package com.mytube.app.ui.shell

import com.mytube.app.ui.home.stroke
import com.mytube.app.ui.i18n.Strings
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The tab icons, outlined.
 *
 * Outlines rather than filled shapes, matching the web app's Lucide set, and
 * written out rather than pulled from `material-icons-extended` — several
 * megabytes for four glyphs.
 */
internal fun tabIcon(tab: Tab): ImageVector = when (tab) {
    Tab.Home -> HomeIcon
    Tab.Clips -> ClipsTabIcon
    Tab.Films -> FilmsTabIcon
    Tab.History -> HistoryTabIcon
    Tab.Subscriptions -> SubscriptionsTabIcon
    Tab.Library -> LibraryTabIcon
    Tab.Settings -> SettingsIcon
}

/** A play button on a stack of cards, as `play.square.stack` draws Subscriptions. */
private val SubscriptionsTabIcon: ImageVector by lazy {
    stroke("Subscriptions") {
        moveTo(5f, 9f); lineTo(19f, 9f); lineTo(19f, 20f); lineTo(5f, 20f); close()
        moveTo(7f, 6.5f); lineTo(17f, 6.5f)
        moveTo(9f, 4f); lineTo(15f, 4f)
        moveTo(10.5f, 12f); lineTo(14.5f, 14.5f); lineTo(10.5f, 17f); close()
    }
}

/** Books standing on a shelf, as `books.vertical` draws Library. */
private val LibraryTabIcon: ImageVector by lazy {
    stroke("Library") {
        moveTo(4f, 5f); lineTo(8f, 5f); lineTo(8f, 20f); lineTo(4f, 20f); close()
        moveTo(10f, 7f); lineTo(14f, 7f); lineTo(14f, 20f); lineTo(10f, 20f); close()
        moveTo(15.5f, 6f); lineTo(19.5f, 5f); lineTo(21f, 19f); lineTo(17f, 20f); close()
    }
}

/** A strip of film: a frame between two rows of sprocket holes, as `film` draws it. */
private val FilmsTabIcon: ImageVector by lazy {
    stroke("Films") {
        moveTo(5f, 4.5f); lineTo(19f, 4.5f); lineTo(19f, 19.5f); lineTo(5f, 19.5f); close()
        moveTo(8.5f, 4.5f); lineTo(8.5f, 19.5f)
        moveTo(15.5f, 4.5f); lineTo(15.5f, 19.5f)
        moveTo(5f, 8f); lineTo(8.5f, 8f); moveTo(5f, 12f); lineTo(8.5f, 12f); moveTo(5f, 16f); lineTo(8.5f, 16f)
        moveTo(15.5f, 8f); lineTo(19f, 8f); moveTo(15.5f, 12f); lineTo(19f, 12f); moveTo(15.5f, 16f); lineTo(19f, 16f)
    }
}

/**
 * A clock with a counter-clockwise arrow over it — the "recents" mark, as
 * YouTube and iOS both draw Watch History (`clock.arrow.circlepath`). The arrow
 * at the top says *back in time*, which a bare clock does not.
 */
private val HistoryTabIcon: ImageVector by lazy {
    stroke("History") {
        // The dial.
        moveTo(12f, 6.5f)
        curveTo(15f, 6.5f, 17.5f, 9f, 17.5f, 12f)
        curveTo(17.5f, 15f, 15f, 17.5f, 12f, 17.5f)
        curveTo(9f, 17.5f, 6.5f, 15f, 6.5f, 12f)
        // The hands.
        moveTo(12f, 9f); lineTo(12f, 12f); lineTo(14f, 13.5f)
        // The counter-clockwise arrow closing the open top-left of the dial.
        moveTo(6.5f, 12f); curveTo(6.5f, 9f, 9f, 6.5f, 12f, 6.5f)
        moveTo(4.2f, 8.5f); lineTo(6.5f, 9.2f); lineTo(7.2f, 6.9f)
    }
}

private val HomeIcon: ImageVector by lazy {
    stroke("Home") {
        moveTo(3f, 10f); lineTo(12f, 3f); lineTo(21f, 10f)
        lineTo(21f, 20f); lineTo(3f, 20f); close()
    }
}

/**
 * A cog, not a sun.
 *
 * The spokes-and-circle version read as brightness — which is what it is in
 * every other app that draws it. Compared against the web app, Settings is a
 * gear: a ring with teeth, drawn as eight short radial strokes at the rim rather
 * than lines running out into space.
 */
private val SettingsIcon: ImageVector by lazy {
    stroke("Settings") {
        moveTo(12f, 9.2f)
        curveTo(10.5f, 9.2f, 9.2f, 10.5f, 9.2f, 12f)
        curveTo(9.2f, 13.5f, 10.5f, 14.8f, 12f, 14.8f)
        curveTo(13.5f, 14.8f, 14.8f, 13.5f, 14.8f, 12f)
        curveTo(14.8f, 10.5f, 13.5f, 9.2f, 12f, 9.2f)
        close()
        moveTo(12f, 4.2f)
        curveTo(16.3f, 4.2f, 19.8f, 7.7f, 19.8f, 12f)
        curveTo(19.8f, 16.3f, 16.3f, 19.8f, 12f, 19.8f)
        curveTo(7.7f, 19.8f, 4.2f, 16.3f, 4.2f, 12f)
        curveTo(4.2f, 7.7f, 7.7f, 4.2f, 12f, 4.2f)
        close()
        // The teeth: short strokes crossing the rim, not rays leaving it.
        moveTo(12f, 2.6f); lineTo(12f, 5.4f)
        moveTo(12f, 18.6f); lineTo(12f, 21.4f)
        moveTo(2.6f, 12f); lineTo(5.4f, 12f)
        moveTo(18.6f, 12f); lineTo(21.4f, 12f)
        moveTo(5.4f, 5.4f); lineTo(7.3f, 7.3f)
        moveTo(16.7f, 16.7f); lineTo(18.6f, 18.6f)
        moveTo(18.6f, 5.4f); lineTo(16.7f, 7.3f)
        moveTo(7.3f, 16.7f); lineTo(5.4f, 18.6f)
    }
}

/** A tab's name, for both shells' labels — the phone's bar and the television's rail. */
fun tabLabel(tab: Tab, strings: Strings): String = when (tab) {
    Tab.Home -> strings.navHome
    Tab.Clips -> strings.navClips
    Tab.Films -> strings.navFilms
    Tab.History -> strings.historyTitle
    Tab.Subscriptions -> strings.subscriptionsTitle
    Tab.Library -> strings.libraryTitle
    Tab.Settings -> strings.navSettings
}

/** The magnifier in the search field's own segment, as the web app draws it. */
internal val SearchIcon: ImageVector by lazy {
    stroke("Search") {
        moveTo(11f, 4f)
        curveTo(14.9f, 4f, 18f, 7.1f, 18f, 11f)
        curveTo(18f, 14.9f, 14.9f, 18f, 11f, 18f)
        curveTo(7.1f, 18f, 4f, 14.9f, 4f, 11f)
        curveTo(4f, 7.1f, 7.1f, 4f, 11f, 4f)
        close()
        moveTo(16.2f, 16.2f); lineTo(21f, 21f)
    }
}

/** A clip: a square with a play mark. */
internal val ClipsTabIcon: ImageVector by lazy {
    stroke("Clips") {
        moveTo(7f, 4f); lineTo(17f, 4f); quadTo(20f, 4f, 20f, 7f)
        lineTo(20f, 17f); quadTo(20f, 20f, 17f, 20f)
        lineTo(7f, 20f); quadTo(4f, 20f, 4f, 17f)
        lineTo(4f, 7f); quadTo(4f, 4f, 7f, 4f); close()
        moveTo(10f, 8.5f); lineTo(15.5f, 12f); lineTo(10f, 15.5f); close()
    }
}
