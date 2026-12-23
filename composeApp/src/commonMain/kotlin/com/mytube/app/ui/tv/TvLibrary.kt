package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.playlist.BookmarkIcon
import com.mytube.app.ui.playlist.PlaylistIcon
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.Tokens

/**
 * The top of the television's Library: its title, a tile for the playlists
 * and one for Saved, then the heading of the history under them, as YouTube's
 * TV app lays out its Library. One heading item, so focus on a tile brings
 * the title into view with it (see [headingItem]).
 */
/** Where the Library's tiles lead. */
class TvLibraryLinks(val onOpenPlaylists: () -> Unit, val onOpenSaved: () -> Unit)

@Composable
fun TvLibraryHeading(links: TvLibraryLinks) {
    val strings = LocalStrings.current
    Column {
        ScreenTitle(strings.libraryTitle)
        Row(
            Modifier.padding(vertical = Space.md),
            horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
        ) {
            LibraryTile(strings.playlists, PlaylistIcon, links.onOpenPlaylists)
            LibraryTile(strings.savedTitle, BookmarkIcon, links.onOpenSaved)
        }
        TvSectionTitle(strings.historyTitle)
    }
}

@Composable
private fun LibraryTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(TILE_WIDTH, TILE_HEIGHT)
            .pressable(onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(Tokens.surface)
            .padding(Space.md),
    ) {
        Icon(icon, null, tint = Tokens.text, modifier = Modifier.size(28.dp).align(Alignment.TopStart))
        Text(
            label,
            color = Tokens.text,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

private val TILE_WIDTH = 264.dp
private val TILE_HEIGHT = 112.dp
private val TILE_GAP = 18.dp
