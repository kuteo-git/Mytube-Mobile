package com.mytube.app.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.theme.Tokens
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * A bottom sheet made of the same glass as the bars.
 *
 * # Why this is written by hand instead of `ModalBottomSheet`
 *
 * Because Material's sheet **cannot** be frosted here, and a file used to exist
 * saying so — `SheetBackdrop.kt`, now folded into this comment so the knowledge
 * survives the thing it was explaining.
 *
 * `ModalBottomSheet` renders into its own popup layer with its own coordinate
 * space. Haze positions its effect from the node's `positionInRoot`, which
 * inside that layer starts at zero — so the effect drew the slice of the app
 * from the *top of the screen* into the sheet's place. On the watch screen that
 * is the video: the picture appeared blurred in its own frame while the sheet's
 * rows floated transparent over the comments underneath. That is not a tuning
 * problem and no parameter fixes it; **the sheet is not in the scene Haze
 * recorded.** So this one is in the scene — an ordinary child of the caller's
 * full-screen `Box`, at real coordinates, which is the whole difference.
 *
 * The cost is that everything the platform sheet gave away has to be built:
 * the rise, tap-outside, drag-down, and back. All four are here, because a sheet
 * missing any one of them is a trap rather than a sheet.
 *
 * # Why the back handler is local, against the rule
 *
 * `App.kt` holds one `BackHandler` for the whole app, deliberately: back is a
 * question about the navigation state and each screen knows only its own part.
 * A sheet is the exception that proves it. Whether one is open is not navigation
 * — `settingsOpen` is a `remember` inside `WatchScreen` and does not exist
 * anywhere the central handler can see it — and `ModalBottomSheet` handled its
 * own back for the same reason. The innermost enabled handler wins, so an open
 * sheet takes the gesture and the video underneath is left alone.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun BoxScope.GlassSheet(
    visible: Boolean,
    /**
     * What to blur, or null to fall back to the wash.
     *
     * Passed rather than read from [LocalHaze] because the two sheets blur two
     * different scenes: the profile sheet opens over the shell's tab content,
     * which is what the shell registers; the player's opens over the watch page,
     * which is a sibling of the shell and registers its own. A sheet that read
     * the ambient one would frost the feed hiding behind the video.
     */
    backdrop: LayerBackdrop?,
    /**
     * What sits between the sheet and the app.
     *
     * A parameter, not a constant: the player's settings are about the video
     * playing above them, and dimming that video is dimming the thing being
     * adjusted — so that one passes [Color.Transparent]. The profile sheet
     * covers a feed it has no relationship with and dims it like any modal.
     * Same material, different answer to what is behind.
     */
    scrim: Color,
    onDismiss: () -> Unit,
    /**
     * How much of a portrait screen this sheet may take.
     *
     * A parameter because the two sheets hold different things: the player's is
     * two switches and a row of chips over a video that must stay the subject,
     * and the save sheet is a *list* somebody scans — at the player's share it
     * showed three rows of a dozen.
     */
    maxHeightFraction: Float = MAX_HEIGHT_FRACTION,
    /** Who clears the home indicator under the content. See [SheetFoot]. */
    foot: SheetFoot,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Driven by a transition state rather than by `visible` directly, so both
    // halves of the movement actually play. An `AnimatedVisibility` composed
    // already visible has nothing to animate *from* — the sheet would appear
    // whole and instantly — and one removed by an `if` above it has nothing to
    // animate *to*, so it would vanish rather than slide away. The composable
    // stays until the exit has finished, which is what the second half of this
    // condition waits for.
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = visible
    if (!shown.targetState && !shown.currentState) return

    BackHandler(visible) { onDismiss() }

    // The scrim, and the tap target that closes on a press outside.
    //
    // `indication = null`: a ripple spreading across the whole screen from
    // wherever a finger landed is not what dismissing looks like anywhere.
    AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(scrim)
                // press-guard: the scrim. The touch is swallowed to dismiss, not answered.
                // haptic-guard: the scrim; tapping off a sheet leaves it, nothing is pressed
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                ),
        )
    }

    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var sheetHeight by remember { mutableStateOf(0f) }
    // A fraction of whatever the app is drawn into: the sheet is as tall as
    // its content up to it, and scrolls only past it.
    //
    // **Two fractions, because a landscape phone has no height to give.** A
    // share of a phone turned sideways is little, and the settings sheet came
    // up with most of itself below the fold — reported from fullscreen, where
    // the player is the one place this app ever *is* landscape.
    val navigationInset =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val keyboardInset = WindowInsets.ime
    val homeInset = WindowInsets.navigationBars
    val statusInset = WindowInsets.statusBars
    val density = LocalDensity.current
    // The root's own size: `LocalWindowInfo` lagged a rotation on the phone
    // (see `GlassMenu`).
    BoxWithConstraints(Modifier.matchParentSize()) {
    val container = IntSize(constraints.maxWidth, constraints.maxHeight)
    val fraction =
        if (container.width > container.height) LANDSCAPE_FRACTION else maxHeightFraction
    val maxHeight = with(LocalDensity.current) { (container.height * fraction).toDp() }
    val margin = with(density) { SHEET_MARGIN.roundToPx() }
    val lift = {
        keyboardLift(
            keyboard = keyboardInset.getBottom(density),
            homeIndicator = homeInset.getBottom(density),
            statusBar = statusInset.getTop(density),
            container = container.height,
            sheetHeight = sheetHeight.roundToInt(),
            margin = margin,
        )
    }
    // Only what changes the content is composed: the lift itself is placement.
    val covered by remember(container.height) { derivedStateOf { lift().covered } }

    // Reset each time it opens. The `Animatable` lives in the caller's
    // composition, so a sheet dragged shut and reopened would otherwise come
    // back sitting exactly where it was let go of.
    LaunchedEffect(visible) { if (visible) offset.snapTo(0f) }

    // Under the cap the sheet no longer fills the width, so it needs a full-width
    // row to be centred in — `AnimatedVisibility` sizes itself to its content.
    AnimatedVisibility(
        visibleState = shown,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        // A modal for the remote on a television — see [tvModal].
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().tvModal(visible),
    ) {
      Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                // Bounded on both axes, and they are two different problems.
                //
                // **Width**, because a landscape phone is 844dp across and this
                // sheet holds two switches and a row of chips. Spanning that is
                // a band of empty glass with a control at each end, which reads
                // as the sheet having been stretched rather than laid out. A
                // portrait phone is under this cap, so nothing changes there.
                //
                // **Height**, because landscape is only 390dp tall and content
                // sized for portrait then covers two thirds of the screen — the
                // video these settings are about. `fillMaxWidth` and a wrapped
                // height are correct in portrait and wrong the moment the phone
                // turns, which is exactly how it was reported.
                // The margin that makes it float.
                //
                // The three bars are capsules inset by [GLASS_MARGIN] with the
                // page running underneath them, and a sheet welded to the
                // bottom edge was the one pane of glass in the app still
                // touching the screen. Same margin, so the panes read as one
                // set rather than as one that happens to be adjacent.
                //
                // **[SHEET_MARGIN], even on all three sides**, measured off
                // iOS's own share sheet rather than guessed.
                //
                // It used to be [GLASS_MARGIN] at the sides and the navigation
                // inset below, on the reasoning that a margin under the home
                // indicator's strip is a margin nobody can see. Beside the
                // platform's sheet that produced 34dp below against 16 at the
                // sides, and an uneven frame is what the eye actually reads.
                //
                // The indicator is cleared *inside* the pane instead — see the
                // content's own padding below — so nothing sits under it while
                // the glass still reaches down to the same margin as its edges.
                .padding(
                    start = SHEET_MARGIN,
                    end = SHEET_MARGIN,
                    bottom = SHEET_MARGIN,
                )
                .widthIn(max = MAX_WIDTH)
                .heightIn(max = maxHeight)
                .align(Alignment.BottomCenter)
                // Over the keyboard, its height kept: an offset rather than
                // padding, which would squeeze what it holds. Read here, in
                // placement, so the keyboard's travel moves the sheet without
                // composing it again. See [keyboardLift].
                .offset { IntOffset(0, offset.value.roundToInt() - lift().lift) }
                .onSizeChanged { sheetHeight = it.height.toFloat() }
                .clip(GlassRadius.sheet),
        ) {
            // The glass, sized by the sheet rather than sizing it — the same
            // `matchParentSize` rule [BarBackdrop] records: a backdrop that
            // applies `fillMaxSize` inside is measured against the incoming
            // constraints and grows to the whole screen.
            GlassBackdrop(
                Modifier.matchParentSize(),
                backdrop,
                fromTop = true,
                shape = GlassRadius.sheet,
                tint = TINT_MODAL,
            )

            Column(Modifier.fillMaxWidth()) {
                // The drag handle, and the only place the drag is read.
                //
                // Not the whole sheet: the panel below holds a horizontally
                // scrolling row of subtitle chips and a switch, and a vertical
                // detector over all of it competes with every one of them.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(sheetHeight) {
                            // focus-guard: the drag down is one way to shut a sheet; Back is the other, and a remote has it.
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (offset.value >= sheetHeight * DISMISS_FRACTION) {
                                        onDismiss()
                                    } else {
                                        scope.launch { offset.animateTo(0f) }
                                    }
                                },
                                onDragCancel = { scope.launch { offset.animateTo(0f) } },
                                onVerticalDrag = { _, delta ->
                                    // Down only. Dragging a bottom sheet upward
                                    // has nowhere to go, and letting it move
                                    // makes it look detachable.
                                    scope.launch {
                                        offset.snapTo(
                                            (offset.value + delta).coerceAtLeast(0f),
                                        )
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 32.dp, height = 4.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(Tokens.text2),
                    )
                }

                // Scrolls only when the cap bites. A video with six subtitle
                // tracks in landscape is the case that overflows; in portrait
                // nothing here has ever been tall enough to move, and a scroll
                // container that never scrolls costs nothing.
                //
                // Below the handle, deliberately: the handle owns the vertical
                // drag that dismisses, and a scrolling container over it would
                // take that gesture first.
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        // The home indicator, cleared here rather than by each
                        // sheet: it is a property of the phone, not of what a
                        // sheet happens to hold, and a caller that forgot it
                        // would put its last row under the strip a swipe uses.
                        // A list that ends the sheet clears it itself, inside
                        // its own scroll ([SheetFoot.InList]).
                        .padding(bottom = if (foot == SheetFoot.Padded) navigationInset else 0.dp),
                ) {
                    CompositionLocalProvider(
                        LocalKeyboardCover provides with(density) { covered.toDp() },
                        LocalSheetFoot provides if (foot == SheetFoot.InList) navigationInset else 0.dp,
                    ) { content() }
                }
            }
        }
      }
    }
    }
}

/**
 * How far down the sheet has to be dragged before letting go closes it.
 *
 * A third, and distance only — the same shape of rule as the drag that puts the
 * video away, and its own constant rather than an import from `ui.watch`: the
 * shell does not depend on a screen. A fraction rather than a number of pixels
 * because a thumb's idea of "most of the way down" scales with the sheet, and
 * these two sheets are not the same height.
 */
private const val DISMISS_FRACTION = 0.33f

/**
 * How wide the sheet is allowed to be.
 *
 * Wider than any phone in portrait, so that orientation is untouched; narrower
 * than one in landscape, which is the case this exists for. A number rather than
 * a fraction because what it is protecting is a *reading width* — a row of two
 * words and a switch does not become easier to use at 844dp.
 */
private val MAX_WIDTH = 480.dp

/**
 * How much of a portrait screen the sheet may take: all its content, up to
 * the status bar's neighbourhood. It was 45%, and a film's settings (quality,
 * audio, subtitles, voice, autoplay) scrolled inside a sheet with the screen
 * above it to spare; the household asked for the sheet to be as tall as
 * what it holds.
 */
private const val MAX_HEIGHT_FRACTION = 0.9f

/** And of a landscape one, where the same content needs a bigger share. */
private const val LANDSCAPE_FRACTION = 0.8f

/**
 * How far a sheet sits in from the screen's edges.
 *
 * **Measured, not chosen.** A screenshot of iOS's share sheet on this
 * household's phone (591×1280, so 1.5 px per point) puts the pane's left edge at
 * x=14 and its right at x=577 of 591 — 9.3pt on both sides — and its bottom edge
 * 16px, or 10.6pt, above the screen. So ten, and the same number below as
 * beside: what the platform does is an even frame, and the home indicator is
 * something the *content* clears rather than something the pane stands off from.
 *
 * Its own constant rather than [GLASS_MARGIN]. That one is 16dp and belongs to
 * the three bars, which are stacked up the same two edges of the screen and must
 * agree with each other; a sheet appears alone, over everything, and is measured
 * against the platform's own.
 */
private val SHEET_MARGIN = 10.dp

/**
 * How far up a sheet goes for the keyboard, and how much of its foot the
 * keyboard still covers, in pixels.
 *
 * Over the keyboard whole, less the home indicator, whose room under the
 * keyboard the sheet already keeps; but its top stops a margin under the
 * status bar. A sheet too tall for both keeps its height and leaves its foot
 * under the keyboard: a list in it makes room for that much, so its last row
 * can still be brought above the keyboard ([LocalKeyboardCover]). Raised
 * whole on an iPhone 16e, the voice sheet's title sat under the clock.
 */
fun keyboardLift(
    keyboard: Int,
    homeIndicator: Int,
    statusBar: Int,
    container: Int,
    sheetHeight: Int,
    margin: Int,
): KeyboardLift {
    val wanted = (keyboard - homeIndicator).coerceAtLeast(0)
    val room = (container - margin - sheetHeight - statusBar - margin).coerceAtLeast(0)
    val lift = minOf(wanted, room)
    return KeyboardLift(lift = lift, covered = wanted - lift)
}

data class KeyboardLift(val lift: Int, val covered: Int)

/**
 * Who clears the home indicator under a sheet's content.
 *
 * [Padded]: the sheet, under everything it holds. [InList]: the content's
 * last child is a list with its own scroll, which adds [LocalSheetFoot] to
 * its bottom content padding, so its rows scroll down to the glass's edge
 * and its last row still stops above the indicator. Padded under such a
 * list, the rows were cut 34pt above the edge on an iPhone.
 */
enum class SheetFoot { Padded, InList }

/** The home indicator's room an [SheetFoot.InList] list pads at its end; zero otherwise. */
val LocalSheetFoot = compositionLocalOf { 0.dp }

/**
 * How much of the sheet the content is drawn in is under the keyboard: zero
 * unless the sheet is too tall to rise over it whole. See [keyboardLift].
 */
val LocalKeyboardCover = compositionLocalOf { 0.dp }
