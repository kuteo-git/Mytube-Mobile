package com.mytube.app.ui.shell

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.mytube.app.R

/**
 * The same marks iOS draws, rendered once and carried here.
 *
 * # Why they are pictures rather than vectors
 *
 * They are SF Symbols, and the only place their outlines exist on this machine
 * is `Assets.car` inside `CoreGlyphs.bundle` — a compiled asset catalogue. The
 * font beside it, `SFUISymbols-Regular.otf`, holds nine glyphs, not nine
 * thousand, so there is nothing to read paths out of without SF Symbols.app.
 *
 * So each one was drawn once by AppKit at 192pt, white on nothing, and written
 * out as a PNG: the same renderer iOS uses, at four times the size this bar ever
 * draws them. `Icon` fits and tints them, so the red that crosses the bar as the
 * pill travels still costs a colour filter and no redraw.
 *
 * # The licence, stated rather than assumed
 *
 * Apple's terms allow SF Symbols *"solely for purposes of designing and
 * developing applications for Apple platforms"* — the restriction is on the
 * platform, not on whether an app is published. This app is a household client
 * that is never distributed, and the owner made that call knowing the term. It
 * is written down here so the next person reading this file is not left to
 * discover it.
 */
@Composable
actual fun TabGlyph(tab: Tab, selected: Boolean, tint: Color, modifier: Modifier) {
    Icon(
        painter = painterResource(tab.drawable(selected)),
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

/** The filled pair on the tab you are on, hollow on the others — iOS's pairing. */
private fun Tab.drawable(selected: Boolean): Int = when (this) {
    Tab.Home -> if (selected) R.drawable.ic_tab_house_fill else R.drawable.ic_tab_house
    // Rendered by tools/tab-glyph.swift.
    Tab.Clips -> if (selected) R.drawable.ic_tab_clips_fill else R.drawable.ic_tab_clips
    Tab.Films -> if (selected) R.drawable.ic_tab_film_fill else R.drawable.ic_tab_film
    // `clock.arrow.circlepath` has no filled pair, so the colour and the pill
    // mark it, as `list.triangle` is marked.
    Tab.History -> R.drawable.ic_tab_clock_arrow
    // The television's two, `play.square.stack` and `books.vertical`. The
    // first's filled pair lost its play mark at 20dp and read as a bin, so
    // the colour and the pill mark it.
    Tab.Subscriptions -> R.drawable.ic_tab_subscriptions
    Tab.Library -> if (selected) R.drawable.ic_tab_library_fill else R.drawable.ic_tab_library
    // `music.note.list` has no filled pair, so the colour and the pill mark it.
    Tab.Settings -> if (selected) R.drawable.ic_tab_gearshape_fill else R.drawable.ic_tab_gearshape
}
