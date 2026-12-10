package com.mytube.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.shell.pressableLiquidGlass
import com.mytube.app.ui.theme.Tokens

/**
 * The filter chips above the feed.
 *
 * Height 32, radius 8, padding 0 12 — from the design system, like everything
 * else. The selected chip inverts (`--invert-bg` on `--invert-text`), which is
 * the one place in this app where a light surface appears on purpose.
 */
@Composable
fun ChipRow(
    chips: List<Chip>,
    selected: Chip,
    onSelect: (Chip) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    ChipStrip(
        chips = chips,
        selected = selected,
        onSelect = onSelect,
        key = { it.key },
        label = {
            when (it) {
                Chip.All -> strings.chipAll
                Chip.Missed -> strings.chipMissed
                Chip.Live -> strings.chipLive
                Chip.More -> strings.chipMore
                is Chip.Category -> it.label
            }
        },
        modifier = modifier,
        leading = { chip ->
            if (chip == Chip.Live) {
                // A red dot, not an animated one. The web app's note on this
                // is worth keeping: a blinking dot "takes the word beside it
                // with it and reads as a fault light, in a row that is
                // scanned rather than stared at."
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Tokens.brand),
                )
                Spacer(Modifier.width(6.dp))
            }
        },
    )
}

/**
 * A row of chips with one lit, for any list of choices: Home's feeds, the
 * Charts page's charts.
 */
@Composable
fun <T : Any> ChipStrip(
    chips: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    key: (T) -> Any,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    leading: @Composable (T) -> Unit = {},
) {
    // The chips are a row of positions with one lit, which is what a selection
    // tick is for — the same feedback the seek bar gives crossing a notch, and
    // the same generator the system's own pickers use.
    val tick = rememberSelectionTick()

    // The row follows the selection. Swiping the pager moves the lit chip, and a
    // lit chip off the right edge is one nobody can see they are on — so the row
    // scrolls to centre it (or as near as its ends allow). Centred rather than
    // left-aligned so the chips either side stay in reach, the way YouTube's own
    // row rests.
    val rowState = rememberLazyListState()
    val selectedIndex = chips.indexOf(selected)
    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val info = rowState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        if (item == null) {
            rowState.animateScrollToItem(selectedIndex)
        } else {
            val viewportCentre = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            rowState.animateScrollBy(item.offset + item.size / 2f - viewportCentre)
        }
    }

    LazyRow(
        state = rowState,
        modifier = modifier,
        // Vertical room for the bloom, not decoration.
        //
        // A `LazyRow` clips to its viewport, and the viewport was exactly one
        // chip tall — so a pressed chip grew and had its rounded top and bottom
        // sliced flat. Measured on the emulator by holding a touch: the changed
        // box reached the chip's own top and bottom edges and no further, while
        // the sides had the 16dp of `contentPadding` to grow into and did.
        // `PRESS_INSET` is the distance the press blooms by, so it is the
        // distance that has to be there.
        contentPadding = PaddingValues(horizontal = Space.md, vertical = PRESS_INSET),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        items(chips, key = key) { chip ->
            val isSelected = chip == selected
            Row(
                modifier = Modifier
                    .height(Size.chip)
                    .pressableLiquidGlass(GlassRadius.control, selected = isSelected) {
                        // Only when the selection actually moves. Pressing the
                        // chip that is already lit scrolls the feed to the top
                        // and changes nothing about what is selected, and a
                        // tick there would say something happened that did not.
                        if (!isSelected) tick()
                        onSelect(chip)
                    }
                    .padding(horizontal = Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading(chip)
                Text(
                    text = label(chip),
                    color = if (isSelected) Tokens.invertText else Tokens.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
