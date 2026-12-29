package com.mytube.app.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * A tab's mark, drawn by whichever platform is showing it.
 *
 * # Why this is a seam and not one vector
 *
 * Every other icon in this app is one `ImageVector` shared by both platforms,
 * and that is right for a bookmark or a thumb. A tab bar is the one place a
 * phone's own vocabulary shows, and iOS has a vocabulary: **SF Symbols**, with a
 * hollow mark for the tab you are not on and a filled one for the tab you are.
 *
 * It cannot be shared, and the reason is a licence rather than a preference.
 * Apple's terms allow SF Symbols *"solely for purposes of designing and
 * developing applications for Apple platforms"* — they may not be embedded in
 * an Android app, and redrawing them to get around that is the thing the term
 * is aimed at. So iOS asks `UIImage` for the symbol and Android keeps the
 * vectors this app drew.
 *
 * The cost is the one this charter has already paid three times over icons: two
 * sets have to agree about what each mark *means*. A stack of cards once meant
 * a playlist here and a sun once meant brightness. The names are chosen to be
 * the obvious translation of each vector and are written down beside them.
 */
@Composable
expect fun TabGlyph(
    tab: Tab,
    /** Filled on the tab you are on, hollow on the others — iOS's own pairing. */
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
)

/**
 * The SF Symbol a tab wears where iOS draws it, and the vector each one translates.
 *
 * Chosen to be the obvious reading of the mark Android draws, because two icon
 * sets in one app have to agree about meaning — this charter records a stack of
 * cards that meant "playlist" and a sun that meant "brightness", both wrong and
 * both found on a phone.
 */
internal fun Tab.symbol(selected: Boolean): String = when (this) {
    // A house. `house.fill` is the filled pair iOS itself uses for a tab bar.
    Tab.Home -> if (selected) "house.fill" else "house"
    Tab.Clips -> if (selected) "play.square.fill" else "play.square"
    // A strip of film, filled on its own tab like the house.
    Tab.Films -> if (selected) "film.fill" else "film"
    // A clock with a counter-clockwise arrow: iOS's own "recents" mark, which is
    // what Watch History is. No filled pair in the set, so the colour and the
    // pill mark the chosen one, as `list.triangle` does.
    Tab.History -> "clock.arrow.circlepath"
    // A television's only; an iPhone never shows them.
    Tab.Subscriptions -> "play.square.stack"
    Tab.Library -> if (selected) "books.vertical.fill" else "books.vertical"
    // Lines with a music note. No filled pair, so the colour and the pill mark
    // the chosen one. (Was `list.triangle`; the household picked this.)
    // A cog. `gearshape` rather than `gear`, which is the older heavier one.
    Tab.Settings -> if (selected) "gearshape.fill" else "gearshape"
}
