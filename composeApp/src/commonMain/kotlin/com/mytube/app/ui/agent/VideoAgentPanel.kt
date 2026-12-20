package com.mytube.app.ui.agent

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.TextFieldValue
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.VideoGuide
import com.mytube.app.ui.home.ChipStrip
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.GlassPill
import com.mytube.app.ui.shell.LocalBackdrop
import kotlinx.coroutines.flow.Flow

/**
 * The agent asked about the video being watched, as the watch page holds it:
 * the conversation over this video, and what the panel does. Built by the
 * app, which owns the agent; the page only places it and seeks.
 */
class VideoAgentPane(
    val state: AgentState,
    val open: Boolean,
    val opening: String,
    /** Counts the presses that opened it: each one puts the cursor in the field. */
    val focusRequest: Int,
    /** The one moment an answer asked to go to, once each. */
    val seeks: Flow<Int>,
    /** The pill under the picture; its tap opens the panel. */
    val ask: com.mytube.app.ui.watch.AskAction,
    /** What the conversation does, with where the video is read at each press. */
    val actions: AgentActions,
    /** Where the video is, in seconds: on the speaker while one plays it. */
    val playhead: () -> Int,
    /** Takes the video to a second: the speaker's while one plays it. */
    val seek: (Int) -> Unit,
)

/** No moment to go back to. */
const val NO_SEEK_BACK = -1

/**
 * The agent's panel over the watch page, under the picture, which stays in
 * sight and playing: the conversation over this video resting on its chips
 * and the field, the keyboard pushing it up between the two. Drawn after the
 * page, outside its recording, so its frost samples the page.
 */
@Composable
fun VideoAgentPanel(
    pane: VideoAgentPane,
    backdrop: LayerBackdrop?,
    mediaBaseUrl: String,
    moments: MomentActions,
    /** Where the video was before the agent took it to a moment, or [NO_SEEK_BACK]. */
    seekBack: Int,
    onSeekBack: () -> Unit,
    modifier: Modifier,
) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(pane.open) { if (!pane.open) focusManager.clearFocus() }
    val shown = remember { MutableTransitionState(pane.open) }
    shown.targetState = pane.open
    if (!shown.targetState && !shown.currentState) return
    val strings = LocalStrings.current
    AnimatedVisibility(
        shown,
        enter = fadeIn() + slideInVertically { it / 6 },
        exit = fadeOut() + slideOutVertically { it / 6 },
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize()) {
            Frost(backdrop, Modifier.matchParentSize())
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                Conversation(
                    pane.state,
                    mediaBaseUrl,
                    pane.opening,
                    pane.actions,
                    moments = moments,
                    topFade = Space.sm,
                    modifier = Modifier.weight(1f),
                )
                if (seekBack != NO_SEEK_BACK) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.xs)) {
                        GlassPill(icon = com.mytube.app.ui.watch.BackIcon, label = strings.agentBackTo(clockOf(seekBack)), onClick = onSeekBack)
                    }
                }
                CompositionLocalProvider(LocalBackdrop provides null) {
                    ChipStrip(
                        chips = videoChips(strings, pane.state.guide),
                        selected = NO_CHIP,
                        onSelect = pane.actions.onAsk,
                        key = { it },
                        label = { it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                InputRow(pane.state, pane.focusRequest, strings.agentVideoHint, pane.actions)
            }
        }
    }
}

/** The chips over a video: the questions for any video around this one's own. */
fun videoChips(strings: Strings, guide: VideoGuide): List<String> =
    (strings.agentVideoFirstChips + guide.questions + strings.agentVideoLastChips).distinct()

/** Actions that do nothing, for previews. */
internal fun previewActions(onDismiss: () -> Unit = {}) = AgentActions(
    onInput = { _: TextFieldValue -> },
    onSend = {},
    onAsk = {},
    onRetry = {},
    onOpenCard = { _: AgentCard, _: List<AgentCard> -> },
    onPlayAll = {},
    onSave = {},
    onSeeMore = {},
    onOpenVideo = {},
    onDismiss = onDismiss,
)
