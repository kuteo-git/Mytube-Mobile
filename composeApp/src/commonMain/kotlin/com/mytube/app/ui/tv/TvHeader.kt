package com.mytube.app.ui.tv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.agent.MicIcon
import com.mytube.app.ui.home.stroke
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.SearchIcon
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.Tokens

/**
 * The top of the television's Home and Films: the microphone, the search
 * pill, and the app's mark on the right, as YouTube's TV app draws its own
 * (measured on the Chromecast, 2026-12-23). It stays where it is while the
 * shelves move under it, and the shelves are cut at its foot, so nothing of
 * the shelf above the one in focus shows.
 */
@Composable
internal fun TvPageHeader(
    /** The microphone: the search agent, listening. */
    onListen: () -> Unit,
    /** The pill: the keyboard search. */
    onSearch: () -> Unit,
) {
    val strings = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(TV_HEADER_HEIGHT)
            .padding(start = FOCUS_MAX_OUTSET, end = TV_SAFE_HORIZONTAL, top = HEADER_TOP),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(PILL_HEIGHT)
                .pressable(onClick = onListen)
                .clip(CircleShape)
                .background(Tokens.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MicIcon, contentDescription = strings.search, tint = Tokens.text, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier
                .width(SEARCH_PILL_WIDTH)
                .height(PILL_HEIGHT)
                .pressable(onClick = onSearch)
                .clip(RoundedCornerShape(percent = 50))
                .background(Tokens.surface)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(SearchIcon, contentDescription = null, tint = Tokens.text2, modifier = Modifier.size(16.dp))
            Text(strings.search, color = Tokens.text2, fontSize = 16.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.weight(1f))
        MytubeMark(Modifier.height(PILL_HEIGHT))
    }
}

/**
 * The app's mark and its name: the house with a play in it that the launcher
 * icon and the web app's favicon draw, never YouTube's rounded rectangle.
 */
@Composable
private fun MytubeMark(modifier: Modifier) {
    val strings = LocalStrings.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(26.dp)) {
            // The launcher's paths, on their 32-unit box.
            val unit = size.minDimension / 32f
            val house = Path().apply {
                moveTo(16f * unit, 3.5f * unit)
                lineTo(30.6f * unit, 14.6f * unit)
                lineTo(30.6f * unit, 27f * unit)
                quadraticTo(30.6f * unit, 29.6f * unit, 28f * unit, 29.6f * unit)
                lineTo(4f * unit, 29.6f * unit)
                quadraticTo(1.4f * unit, 29.6f * unit, 1.4f * unit, 27f * unit)
                lineTo(1.4f * unit, 14.6f * unit)
                close()
            }
            drawPath(house, Tokens.brand)
            val play = Path().apply {
                moveTo(13f * unit, 15.5f * unit)
                lineTo(21f * unit, 20f * unit)
                lineTo(13f * unit, 24.5f * unit)
                close()
            }
            drawPath(play, Color.White)
        }
        Text(strings.appName, color = Tokens.text, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
    }
}

/** Lucide's rotate-ccw: ask again. */
internal val RefreshIcon: ImageVector by lazy {
    stroke("Refresh") {
        moveTo(3f, 12f)
        arcToRelative(9f, 9f, 0f, true, false, 9f, -9f)
        arcToRelative(9.75f, 9.75f, 0f, false, false, -6.74f, 2.74f)
        lineTo(3f, 8f)
        moveTo(3f, 3f)
        verticalLineToRelative(5f)
        horizontalLineToRelative(5f)
    }
}

/** From the screen's top to where the shelves are cut: the header's height. */
internal val TV_HEADER_HEIGHT = 80.dp

/** The pill's top: its centre at YouTube's 50dp. */
private val HEADER_TOP = 32.dp

/** YouTube's TV app's search pill: 36dp tall. */
private val PILL_HEIGHT = 36.dp
private val SEARCH_PILL_WIDTH = 316.dp
