package com.mytube.app.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.Reaction
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.GlassPill
import com.mytube.app.ui.shell.glassControl
import com.mytube.app.ui.shell.LocalPressHost
import com.mytube.app.ui.shell.pressHost
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.theme.Tokens

/**
 * Ask · Like · Dislike · Share · Save, under the video.
 *
 * ## What is deliberately not here
 *
 * **Narration moved to the gear on the control bar**, where the web app keeps
 * it. As a pill its label had to carry the pass's progress, and a label that
 * grows in a row that scrolls is a label that runs off the edge of the phone.
 *
 * **Watch later** is absent for a different reason — it is a read-only mirror of
 * the member's YouTube account, and nothing in this system writes to it.
 *
 * The row scrolls sideways because it will grow, and a fourth pill on a narrow
 * phone otherwise clips silently.
 */
@Composable
fun WatchActions(
    video: Video,
    onReact: (Reaction) -> Unit,
    onToggleSaved: () -> Unit,
    onShare: () -> Unit,
    /** Asks the agent about the video; null (the agent switched off) draws no pill. */
    ask: AskAction?,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.lg),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        // Ask leads the row: it opens what this page is for while the agent
        // is on, where Like is a press made once.
        if (ask != null) AskPill(ask)

        // Like and dislike are **one pill with a divider**. Two separate pills
        // is what this was, and beside the web app it reads as two unrelated
        // opinions rather than one control with two directions — which is what
        // they are: pressing either clears the other.
        //
        // **No count.** It carried the like count, because the web app's does
        // and because an empty space where a number belongs reads as a number
        // that failed to load. On a phone that reasoning loses to the row it is
        // in: this row scrolls sideways, and the widest thing in it was a figure
        // nobody presses. The count is a fact about *other people*, and it is
        // still on the page — under the title, beside the date — where facts
        // about the video live. What is left here is two thumbs, which is what
        // the control is for.
        // The pill is the button, so the pill is what blooms.
        //
        // Each half draws a thumb and nothing else — this Row owns the pane and
        // the rounding, which is what makes the two read as one control — so a
        // press on a half could only ever move the glyph. Reported exactly
        // that way, and measured on the emulator: the box that changed under a
        // held finger was 55x55, the icon's own bounds to the pixel, against
        // 277x117 for the Share pill beside it which draws its own pane.
        val pillPress = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .pressHost(pillPress)
                .glassControl(RoundedCornerShape(percent = 50)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalPressHost provides pillPress) {
            PillHalf(
                icon = if (video.reaction == Reaction.Like) ThumbFilledIcon else ThumbIcon,
                label = strings.like,
                onClick = { onReact(Reaction.Like) },
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(Tokens.line),
            )
            PillHalf(
                icon = if (video.reaction == Reaction.Dislike) ThumbFilledIcon else ThumbIcon,
                label = strings.dislike,
                flipped = true,
                onClick = { onReact(Reaction.Dislike) },
            )
            }
        }

        ActionPill(
            icon = ShareIcon,
            label = strings.share,
            active = false,
            onClick = onShare,
        )

        ActionPill(
            icon = if (video.saved) SaveFilledIcon else SaveIcon,
            // The label states what the button *did*, not what it will do:
            // "Saved" beside a filled bookmark. A control whose label flips to
            // the opposite verb makes people read it twice to work out which
            // state they are in.
            label = if (video.saved) strings.savedVideo else strings.saveVideo,
            active = video.saved,
            onClick = onToggleSaved,
        )
    }
}

/**
 * Save alone, for a film: its reactions would be a signal for YouTube's
 * recommendations, which films never reach, and its link opens nothing
 * outside the house.
 */
@Composable
fun SaveAction(video: Video, onToggleSaved: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Row(modifier) {
        ActionPill(
            icon = if (video.saved) SaveFilledIcon else SaveIcon,
            label = if (video.saved) strings.savedVideo else strings.saveVideo,
            active = video.saved,
            onClick = onToggleSaved,
        )
    }
}

/** A movie marked watched or not, beside Save: the lit pill when it is, pressed again to take it back. */
@Composable
fun WatchedAction(watched: Boolean, onToggle: () -> Unit) {
    val strings = LocalStrings.current
    ActionPill(
        icon = com.mytube.app.ui.settings.TickIcon,
        label = if (watched) strings.filmWatched else strings.filmMarkWatched,
        active = watched,
        onClick = onToggle,
    )
}

/** A movie or an episode deleted from the library and the disk, after the alert asks. */
@Composable
fun DeleteAction(onClick: () -> Unit) {
    ActionPill(icon = TrashIcon, label = LocalStrings.current.filmDelete, active = false, onClick = onClick)
}

private val TrashIcon: ImageVector by lazy {
    com.mytube.app.ui.home.stroke("Trash") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
        moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
        moveTo(10f, 11f); lineTo(10f, 16f)
        moveTo(14f, 11f); lineTo(14f, 16f)
    }
}

/**
 * One end of the like/dislike pill.
 *
 * Its own composable rather than a flag on [ActionPill], because it has no
 * background and no rounding of its own — the pill around it owns both, which is
 * what makes the two halves read as one control.
 */
@Composable
private fun PillHalf(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    flipped: Boolean = false,
) {
    Row(
        modifier = Modifier
            // The same movement every other control has. It was a bare
            // `clickable` — one half of a joined pill, which has no pane of its
            // own and so was never given the press the pill beside it had.
            .pressable(onClick = onClick)
            // 16 rather than 14, now that there is only a glyph between them.
            // The padding *is* the target here: a 20dp thumb with 14dp either
            // side was a 48dp half only because the count was making up the
            // width on one of them, and the two halves were different sizes.
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Tokens.text,
            modifier = Modifier
                .size(20.dp)
                .scale(scaleX = 1f, scaleY = if (flipped) -1f else 1f),
        )
    }
}

/**
 * Subscribe, on the channel row.
 *
 * Filled while not subscribed and quiet once subscribed, which is the way round
 * every app draws it: the loud state is the invitation, not the confirmation.
 */
@Composable
fun SubscribeButton(subscribed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current

    Text(
        text = if (subscribed) strings.subscribed else strings.subscribe,
        color = if (subscribed) Tokens.text else Tokens.bg,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .pressableGlassControl(
                RoundedCornerShape(percent = 50),
                selected = !subscribed,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    flipped: Boolean = false,
) {
    // The design system's pill. It used to be written out here, and the
    // playlist page needed the same one — two copies of a control is how one
    // row of them comes to disagree with another about its padding.
    GlassPill(
        icon = icon,
        label = label,
        onClick = onClick,
        selected = active,
        flipped = flipped,
    )
}

/**
 * The agent's pill on the watch page: a tap opens the panel under the
 * picture, a hold asks aloud until the finger lifts.
 */
class AskAction(
    val onAsk: () -> Unit,
    /** Null where nothing listens. */
    val onHold: (() -> Unit)?,
    val onRelease: () -> Unit,
)

@Composable
private fun AskPill(ask: AskAction) {
    var holding by remember { mutableStateOf(false) }
    val release by rememberUpdatedState(ask.onRelease)
    GlassPill(
        icon = com.mytube.app.ui.agent.SparkIcon,
        label = LocalStrings.current.agentAskVideo,
        onClick = ask.onAsk,
        onLongClick = ask.onHold?.let { hold ->
            {
                holding = true
                hold()
            }
        },
        modifier = Modifier.pointerInput(Unit) {
            // focus-guard: a hold is the microphone's; OK on a keyboard is the tap, which opens the panel with its field.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
                if (holding) {
                    holding = false
                    release()
                }
            }
        },
    )
}
