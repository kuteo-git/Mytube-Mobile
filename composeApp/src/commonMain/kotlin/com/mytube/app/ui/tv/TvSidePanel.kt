package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.theme.Tokens

/**
 * The panel down the right of a television's picture, over a video or a clip.
 *
 * Painted, not sampled: it opens over moving video, which nothing here can
 * blur on a television's GPU at sixty frames.
 */
@Composable
internal fun TvSidePanel(state: LazyListState, modifier: Modifier, rows: LazyListScope.() -> Unit) = Box(
    Modifier
        .fillMaxHeight()
        .width(PANEL_WIDTH)
        .background(Tokens.bg.copy(alpha = 0.94f)),
) {
    LazyColumn(
        modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(
            start = Space.xl,
            end = TV_SAFE_HORIZONTAL,
            top = TV_SAFE_VERTICAL,
            bottom = TV_SAFE_VERTICAL,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
        content = rows,
    )
}

internal fun LazyListScope.panelTitle(text: String) {
    item(key = "title") {
        Text(
            text = text,
            color = Tokens.text,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = Space.sm),
        )
    }
}

@Composable
internal fun TvPanelHeading(text: String) {
    Text(
        text = text,
        color = Tokens.text2,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = Space.sm, start = Space.sm),
    )
}

/** A row in the panel; on is the inverted surface, with the ink following it. */
@Composable
internal fun TvPanelRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** What the row is set to, at its end. */
    says: String = "",
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(PANEL_ROW)
            // The phone's track chips' material, so on and off look the same
            // in both players.
            .pressableGlassControl(RoundedCornerShape(percent = 50), selected = selected, onClick = onClick)
            .padding(horizontal = Space.lg),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) Tokens.invertText else Tokens.text,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (says.isNotEmpty()) Text(
            text = says,
            color = if (selected) Tokens.invertText else Tokens.text2,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp),
        )
    }
}

private val PANEL_WIDTH = 380.dp
private val PANEL_ROW = 48.dp
