package com.mytube.app.ui.clips

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mytube.app.domain.player.ClipPlayers

/**
 * The deck's three pictures, in one platform view that stays where it is.
 *
 * The pager over it carries the words and the buttons; the pictures are moved
 * to match it, by [position] (1.4 is four tenths of the way from the second
 * clip to the third), read again on every frame of a swipe. No platform view is
 * put on the screen or taken off it while a finger is moving.
 *
 * [zoom] is how much larger than whole the clip of a page is drawn (`clipScale`),
 * read again on every frame of a pinch.
 */
@Composable
expect fun ClipStage(players: ClipPlayers, position: () -> Float, zoom: (page: Int) -> Float, modifier: Modifier)
