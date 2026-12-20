package com.mytube.app.ui.watch

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.toArgb
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.shell.MenuHost
import com.mytube.app.ui.shell.rememberMenuAnchor
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.widthIn
import com.mytube.app.domain.model.VideoChapter
import com.mytube.app.domain.model.chapterAt
import com.mytube.app.domain.model.chapterMarks
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.rememberAsyncImagePainter
import com.mytube.app.domain.model.StoryboardState
import com.mytube.app.domain.model.frameAt
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatDuration
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.cast.CastActiveIcon
import com.mytube.app.ui.cast.CastIcon
import com.mytube.app.ui.shell.GlassItem
import com.mytube.app.ui.shell.GlassPane
import com.mytube.app.ui.shell.GlassPaneShape
import com.mytube.app.ui.shell.LocalGlassVisible
import com.mytube.app.ui.shell.glassSurface
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.theme.Tokens
import kotlin.math.max
import kotlin.math.min

/**
 * How long the controls stay up after a touch, in milliseconds.
 *
 * Five seconds, from the server charter: *"Controls hide after 3s (mouse) / 5s
 * (finger)."* A finger gets longer because there is no pointer to re-summon them
 * with — on a mouse the controls come back the moment it moves, and on a phone
 * they come back only when somebody taps, which costs a tap.
 */
private const val HIDE_AFTER_MILLIS = 5_000L

/**
 * What the picture has just arrived as. The controls start hidden each time it
 * changes: a video opened, the miniplayer expanded, fullscreen entered or left.
 * At each of those somebody asked for the picture, and the buttons and the bar
 * coming up over it were in the way of exactly that. A tap still brings them.
 */
data class PictureArrival(
    val videoId: String,
    val fullscreen: Boolean,
    val expanded: Boolean,
)

/** Expanded only at rest: every frame of a drag is one arrival, not many. */
internal fun pictureArrival(videoId: String, fullscreen: Boolean, drag: Float) =
    PictureArrival(videoId, fullscreen, expanded = drag == 0f)

/**
 * Whether the controls go away on their own after [HIDE_AFTER_MILLIS].
 *
 * Not while paused (a still frame with no sign of the app), and not while a
 * menu opened from them stands open: on iOS 26 that menu is the system's,
 * drawn only while its pane is, so hiding the controls would close it under
 * somebody reading it.
 */
internal fun hidesOnItsOwn(visible: Boolean, playing: Boolean, menuOpen: Boolean) =
    visible && playing && !menuOpen

/**
 * How long the controls take to come and go.
 *
 * Explicit rather than the default spring, because **`PlayerGlass.swift` runs
 * the same fade for the panes it draws** and a spring has no duration to agree
 * with. It is the second number written down twice in this app for that reason,
 * the first being the bars' 220ms in `ShellBridge`, and like that one both
 * copies say so.
 *
 * What it fixes was reported from the phone: in fullscreen the seek bar faded
 * out and the buttons stayed a beat longer, because the platform pane left only
 * when Compose disposed it — after its own fade had finished.
 */
private const val CONTROLS_FADE_MILLIS = 200

/** How far the skip buttons jump. The number every player on the device uses. */
const val SKIP_SECONDS = 10.0

/**
 * The controls over the picture.
 *
 * ## Why a tap shows them rather than playing or pausing
 *
 * The charter draws the line: *"Mouse click = play/pause; touch tap = show/hide
 * controls."* A finger has no hover, so the tap has to do the job hovering does
 * on a desktop — and a phone where tapping the picture pauses is a phone where
 * every attempt to see how far through you are stops the video.
 *
 * ## Why the controls are drawn over the video rather than under it
 *
 * They were under it, as a static bar, and that is a different thing: a readout.
 * A readout cannot be dragged, so there was no way to move within a video except
 * to restart it. The bar here is the same shape but it takes a finger.
 */
@Composable
fun PlayerControls(
    playback: PlaybackState,
    /**
     * A broadcast on air.
     *
     * It has no length, so there is nothing to divide by and nothing honest to
     * draw in a bar. The charter records what happens when one is drawn anyway:
     * `position / duration` on a stream 26 minutes into a live video is
     * **155,700%** — a bar painted solid red from the first second, reading
     * "25:57 / 0:00" beside it.
     */
    isLive: Boolean,
    fullscreen: Boolean,
    /**
     * The stills to draw while a finger is on the bar.
     *
     * Passed in rather than fetched here: this is a composable that is rebuilt on
     * every frame of a drag, and the sheets are one answer per video that the
     * ViewModel already holds.
     */
    storyboard: StoryboardState,
    /**
     * Where the finger is on the bar while it is down, as a fraction, or -1.
     *
     * Owned by the watch screen because the whole screen answers to it: the
     * controls step out of the way, the time being aimed at is drawn in the
     * middle of the picture rather than in the corner where the clock lives,
     * and the reflection under the picture shows the still. The screen passes
     * the state and never reads it, so a scrub recomposes only what draws it.
     */
    scrubState: MutableFloatState,
    /**
     * Whether the picture has been pinched out to cover the screen.
     *
     * Only ever true in fullscreen — outside it the picture is a band at the top
     * of a page and there is nothing to fill. The scrub preview reads it so that
     * it is cropped exactly as the video is.
     */
    zoomedToFill: Boolean,
    /**
     * Where the library is, for turning a sheet's path into something loadable.
     *
     * The sheets are copied under the media root by the server, so they arrive as
     * paths relative to it — the same kind of reference as a thumbnail's, and
     * resolved by the same function.
     */
    mediaBaseUrl: String,
    /**
     * The video's title and channel, drawn **only in fullscreen**.
     *
     * Everywhere else they are already the first thing under the picture, and a
     * second copy over it is the same fault just removed from the miniplayer's
     * drag: one piece of text printed twice, in two places, disagreeing about
     * where it belongs. Fullscreen covers that page, so this is the only state
     * in which the screen cannot otherwise say what is playing.
     */
    title: String,
    channel: String,
    /**
     * Whether [title] and [channel] are drawn: sideways only. Upright, the
     * owner asked for the picture with nothing over its top but the controls.
     */
    titled: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Double) -> Unit,
    onSkip: (Double) -> Unit,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    /** Narration on or off — the Vietnamese voice, a press from the picture. */
    onToggleNarration: () -> Unit,
    /**
     * Read the translation in another voice, from here. Null draws no control:
     * offered only while a recorded video's translation is in use.
     */
    onChooseTranslationStyle: ((TranslationStyle) -> Unit)?,
    /** The menu is about to open: ask the server how far each voice has got. */
    onTranslationMenu: () -> Unit,
    /** The voice in use and each voice's progress: the menu's rows. */
    translation: VideoTranslation,
    /** A pass is translating into a newly chosen voice: the control is filled. */
    restyling: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    /**
     * Whether narration can be offered for what is playing: not a broadcast,
     * and only with a caption track to read. Absent rather than disabled
     * otherwise, the settings panel's rule.
     */
    canNarrate: Boolean,
    narrating: Boolean,
    /**
     * Whether the player's own settings sheet is up.
     *
     * Read for one thing only, and only where a platform layer draws the glass:
     * that layer is above everything Compose renders, so in fullscreen — the one
     * arrangement where the sheet overlaps the picture — the controls would
     * float on top of the sheet they opened. Reported from the phone exactly
     * that way. Nothing changes on Android, where the sheet is Compose and drawn
     * last, which is what puts it above them already.
     */
    settingsOpen: Boolean,
    /** Plays on a speaker in the house; null draws no button (no speaker answers, or a broadcast). */
    onCast: (() -> Unit)?,
    /** Opens the agent's panel beside the picture, sideways; null draws no button. */
    onAsk: (() -> Unit)?,
    /** The video's chapters: breaks in the seek bar, and a name under the scrubbed time. Empty for none. */
    chapters: List<VideoChapter>,
    /** A speaker is playing: the cast item is drawn lit, and pressing it asks. */
    casting: Boolean,
    /** Hides the controls whenever it changes; see [PictureArrival]. */
    arrival: PictureArrival,
    /**
     * A row along the bottom of the screen, under the seek bar, or null for none.
     * Upright fullscreen's like, dislike, save and share: the page that holds
     * them is out of sight there. Handed the timer's reset, so a press keeps the
     * controls up like any other.
     */
    actions: (@Composable (touched: () -> Unit) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    var visible by remember { mutableStateOf(false) }
    // A menu opened from the controls, standing open; see [hidesOnItsOwn].
    var menuOpen by remember { mutableStateOf(false) }
    // Hidden in the composition that sees the new arrival, not by an effect:
    // an effect runs after that frame, and in it the controls were still up —
    // on iOS 26 the platform's panes showed for one frame on arriving in
    // upright fullscreen. The same state objects throughout, because the tap
    // handler below (`pointerInput(Unit)`) holds on to the first ones.
    var arrivedAs by remember { mutableStateOf(arrival) }
    if (arrivedAs != arrival) {
        arrivedAs = arrival
        visible = false
        menuOpen = false
    }
    // Bumped on every interaction. The timer keys on it, so touching anything
    // restarts the countdown rather than letting the controls vanish under a
    // finger that is still using them.
    var lastTouch by remember { mutableStateOf(0) }
    val tick = rememberSelectionTick()
    var scrub by scrubState
    // Let go when the controls are, as the state did when it lived here: a
    // gesture torn down mid-drag would otherwise leave the reflection on a still.
    DisposableEffect(scrubState) { onDispose { scrubState.floatValue = -1f } }
    val scrubbing = scrub >= 0f
    // What the bar has to clear at the bottom of the screen in fullscreen. Zero
    // on a phone with hardware buttons, 34dp on one with a home indicator.
    val navigationInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    // What the seek bar and the row over it stand on: the navigation inset, and
    // the actions row when there is one.
    val bottomClear = navigationInset + if (actions != null) ACTIONS_ROW_HEIGHT + Space.sm else 0.dp
    // Upright, iOS keeps its status bar over the picture; the top row clears
    // it. Turned sideways, and on Android where fullscreen hides the bar, this is 0.
    val topClear = if (fullscreen) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }

    // And what everything has to clear at the *sides*.
    //
    // In portrait these are zero, which is why nothing needed them until the
    // player was turned: landscape on a phone with a Dynamic Island puts a real
    // inset on both edges, and the screen's corners are round on top of that. A
    // row padded with a flat 8dp then has its first and last control clipped —
    // reported from an iPhone 16e, and invisible on the simulator's flat
    // screenshot until you look for it.
    //
    // Added to the paddings rather than applied to the scrim: the scrim is the
    // darkening over the picture and has to reach the edges, while the controls
    // must not.
    val sides = WindowInsets.safeDrawing
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    val direction = LocalLayoutDirection.current
    val safeStart = sides.calculateStartPadding(direction)
    val safeEnd = sides.calculateEndPadding(direction)

    LaunchedEffect(visible, lastTouch, playback.isPlaying, menuOpen) {
        // A paused video keeps its controls. Hiding them leaves a still frame
        // with no sign the app is even running, and the one thing somebody
        // paused for is usually the button to start again.
        if (!hidesOnItsOwn(visible, playback.isPlaying, menuOpen)) return@LaunchedEffect
        kotlinx.coroutines.delay(HIDE_AFTER_MILLIS)
        visible = false
    }

    // The double-tap jump, and the badge that says what it did.
    //
    // `taps` accumulates so a run reads 10, 20, 30 rather than flashing "10"
    // three times, and it is cleared by a coroutine rather than by the fade:
    // how it looks and how long it may still be added to are two different
    // durations, and tying them together makes a badge that cannot be caught.
    var ripple by remember { mutableStateOf(SeekRipple()) }
    LaunchedEffect(ripple.taps) {
        if (!ripple.visible) return@LaunchedEffect
        kotlinx.coroutines.delay(RIPPLE_LINGER_MILLIS)
        // The side is carried over, not defaulted: it is what the fade-out is
        // still drawn on.
        ripple = ripple.copy(seconds = 0)
    }

    Box(
        modifier
            .fillMaxSize()
            // One `detectTapGestures` with both, not a clickable beside it.
            //
            // Two recognisers would each see the first tap and the toggle would
            // fire *and* the jump — which is the fault this screen already paid
            // for once on the seek bar, where a tap derived from a drag stopped
            // working. Here it costs the opposite: the single tap waits for the
            // double-tap window to expire before showing the controls, about
            // 300ms. That delay is the price of the two gestures never
            // disagreeing, and it is what the reference does too.
            .pointerInput(Unit) {
                // focus-guard: the phone's player. The television's is `TvWatchScreen`, which reads the remote itself.
                // Read when the finger comes down, not when the tap is
                // decided: a single tap is decided a double-tap window later,
                // and by then the run it belonged to may have closed.
                var running = false
                fun jumpOrToggle(offset: Offset, double: Boolean) {
                    val forward = offset.x >= size.width / 2f
                    val jump = tapJump(running, double, forward)
                    lastTouch++
                    if (jump == 0.0) {
                        visible = !visible
                        return
                    }
                    tick()
                    onSkip(jump)
                    // Only added to while the run is going the same way. A
                    // tap on the other side is a new intention, not twenty
                    // seconds less of this one.
                    val sofar = if (ripple.visible && ripple.forward == forward) ripple.seconds else 0
                    ripple = SeekRipple(sofar + jump.toInt(), forward, ripple.taps + 1)
                    // Deliberately not touching `visible`. Double-tapping a
                    // bare picture on the reference jumps and leaves it bare;
                    // showing the controls here would put the transport discs
                    // under a finger that is still tapping.
                }
                detectTapGestures(
                    onPress = { running = ripple.visible },
                    onTap = { jumpOrToggle(it, double = false) },
                    onDoubleTap = { jumpOrToggle(it, double = true) },
                )
            },
    ) {
        // Under the controls, over the picture. A finger doing this is often
        // still on the screen, so it must take no pointer events of its own —
        // see the note on `SeekRippleOverlay`.
        SeekRippleOverlay(ripple, Modifier.matchParentSize())
        // Out of the way while scrubbing. YouTube does this and the reason is
        // plain on a phone: the transport discs sit in the middle of the frame,
        // which is the half of the picture somebody dragging the bar is trying
        // to see.
        // Provided once, read by all seven panes. See [LocalGlassVisible].
        //
        // The outer value is *and*-ed rather than replaced: the watch screen
        // turns it off for the whole drag to the miniplayer, and this composable
        // knows nothing about that gesture. Replacing it would light the buttons
        // back up halfway down the screen.
        CompositionLocalProvider(
            LocalGlassVisible provides (
                LocalGlassVisible.current &&
                    visible &&
                    !scrubbing &&
                    !(fullscreen && settingsOpen)
                ),
        ) {
        AnimatedVisibility(
            visible && !scrubbing && !(fullscreen && settingsOpen),
            // **Above the seek bar, for touches as much as for paint.**
            //
            // The bar is written after this block, so without a `zIndex` it is
            // hit-tested first — and its target is 32dp tall while the line in
            // it is 3. The zoom button is 48dp and sits 8dp above that line, so
            // 24dp of it — its whole lower half — lay inside the bar's target
            // and answered nothing. Measured on the emulator before this line
            // existed: a tap at the button's own centre did nothing at all and
            // one 35px higher entered fullscreen.
            //
            // Nothing is painted over: the bar's line is below every pane here,
            // and the knob only exists while `scrubbing`, which is one of the
            // conditions that takes this block off the screen. What this buys
            // is that the two panes in the bottom row keep their targets while
            // the bar keeps everything between and around them — a `Box` and a
            // `Row` with no `clickable` consume nothing on their own.
            modifier = Modifier.zIndex(1f),
            enter = fadeIn(tween(CONTROLS_FADE_MILLIS)),
            exit = fadeOut(tween(CONTROLS_FADE_MILLIS)),
        ) {
            // No scrim.
            //
            // There was one — black at 0.4 over the whole frame — and the note
            // beside it already said what was wrong with it: *"white glyphs over
            // a bright frame are unreadable, and darkening the whole picture to
            // fix that is punishing the video for the controls."* It was the
            // answer available before the controls were made of glass. Now every
            // glyph on this screen sits on a pane of its own, so the pane can do
            // the work the scrim was doing and the picture is left alone.
            //
            // That is why the chevron and the fullscreen title gained panes in
            // the same change: they were the two things still floating bare, and
            // they were legible only because the whole frame was being dimmed
            // for them.
            Box(Modifier.fillMaxSize()) {

                // Top row: collapse on the left, subtitles and settings on the
                // right. This is the arrangement YouTube's own player uses, and
                // it is here because it was asked for by name — the previous
                // version copied the *web* app's single bottom bar, which is
                // right for a page and cramped on a phone, where six controls
                // shared one row and the clock sat between them.
                //
                // No cast button. There is nothing to cast to: the library is
                // reached over the house wifi by IP, and a Cast receiver would
                // be a second server this project does not have.
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(
                            start = Space.xs + safeStart,
                            end = Space.xs + safeEnd,
                            top = Space.xs + topClear,
                            bottom = Space.xs,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassPane("player-back", GlassPaneShape.Capsule) {
                        GlassItem(
                            id = "back",
                            symbol = "chevron.down",
                            onPress = onBack,
                        ) {
                            ControlButton(
                                // A chevron down, not a back arrow: this
                                // collapses the video to the miniplayer rather
                                // than closing it, and an arrow would promise
                                // the opposite.
                                icon = ChevronIcon,
                                label = strings.back,
                                width = 48.dp,
                                onClick = onBack,
                            )
                        }
                    }
                    if (titled) {
                        // `weight` on the text rather than on a Spacer, so a long
                        // title is truncated instead of pushing the cluster on the
                        // right off the edge of a landscape phone.
                        PlayerTitle(title, channel, Modifier.weight(1f).padding(horizontal = Space.sm))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    // The two on the right share one pill.
                    //
                    // Two glyphs side by side with nothing around them read as
                    // two unrelated marks on the picture; in a pill they read as
                    // one cluster of controls, which is what they are. The pill
                    // is also where the extra width comes from — the gear was
                    // reported as hard to hit, and each button inside is 56dp
                    // wide against the 48 it had.
                    //
                    // And it is the first pane whose glass the *platform* draws
                    // where it can — see [GlassPane]. The layout below is
                    // unchanged and still Compose's; on iOS 26 it is measured,
                    // placed, and painted by SwiftUI instead, which is the only
                    // arrangement in which this pane can actually blur the video
                    // behind it.
                    GlassPane("player-top-right", GlassPaneShape.Capsule) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onAsk != null) {
                        GlassItem(
                            id = "ask",
                            symbol = "sparkles",
                            onPress = { onAsk(); lastTouch++ },
                        ) {
                            ControlButton(
                                icon = com.mytube.app.ui.agent.SparkIcon,
                                label = strings.agentAskVideo,
                                onClick = { onAsk(); lastTouch++ },
                            )
                        }
                    }
                    if (onCast != null) {
                        GlassItem(
                            id = "cast",
                            symbol = if (casting) "hifispeaker.fill" else "hifispeaker",
                            onPress = { onCast(); lastTouch++ },
                        ) {
                            ControlButton(
                                icon = if (casting) CastActiveIcon else CastIcon,
                                label = strings.castButton,
                                onClick = { onCast(); lastTouch++ },
                            )
                        }
                    }
                    // Narration, where captions used to be — the household
                    // reaches for the voice far more than for captions, and it
                    // was two presses deep in the gear's sheet; captions stay in
                    // that sheet. On and off are a speaking head's two glyphs,
                    // filled and drawn in outline: a change of kind, the
                    // charter's rule for a state.
                    if (canNarrate) {
                        NarrationItem("narration", narrating, onToggle = { onToggleNarration(); lastTouch++ })
                    }
                    if (onChooseTranslationStyle != null) {
                        TranslationStyleItem(
                            translation = translation,
                            restyling = restyling,
                            onOpen = { onTranslationMenu(); menuOpen = true; lastTouch++ },
                            onClosed = { menuOpen = false; lastTouch++ },
                            onChoose = { onChooseTranslationStyle(it); lastTouch++ },
                        )
                    }
                    GlassItem(
                        id = "gear",
                        symbol = "gearshape",
                        onPress = { onOpenSettings(); lastTouch++ },
                    ) {
                        ControlButton(
                            icon = SettingsGearIcon,
                            label = strings.settingsInPlayer,
                            onClick = { onOpenSettings(); lastTouch++ },
                        )
                    }
                    }
                    }
                }

                // The three transport controls, in the middle, on discs.
                //
                // The discs are the point: over a moving picture a bare glyph
                // disappears against whatever happens to be behind it, and the
                // middle of the frame is the one place that cannot be relied on
                // to be dark.
                //
                // **Not while the player is buffering.** The loading badge sits
                // in the middle of the picture too, and the discs covered it:
                // on iOS 26 they are drawn by SwiftUI above every Compose pixel,
                // and on Android this composable is drawn after the badge.
                // Reported from the phone as the spinner hidden behind pause,
                // previous and next. The badge takes the middle, as the play
                // button's place is taken by the spinner on YouTube; the top
                // row stays, so there is still a way out of a video that never
                // starts.
                // Nor while a menu is open: on iOS 26 the discs are drawn
                // above every Compose pixel, and the translation menu hangs
                // from the top right into the middle of an upright picture.
                val showTransport = !playback.isBuffering && !MenuHost.open
                CompositionLocalProvider(
                    LocalGlassVisible provides (LocalGlassVisible.current && showTransport),
                ) {
                AnimatedVisibility(
                    showTransport,
                    modifier = Modifier.align(Alignment.Center),
                    enter = fadeIn(tween(CONTROLS_FADE_MILLIS)),
                    exit = fadeOut(tween(CONTROLS_FADE_MILLIS)),
                ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DiscButton(
                        id = "previous",
                        symbol = "backward.end.fill",
                        icon = PreviousIcon,
                        label = strings.playPrevious,
                        enabled = hasPrevious,
                        onClick = { onPlayPrevious(); lastTouch++ },
                    )
                    DiscButton(
                        id = "play",
                        symbol = if (playback.isPlaying) "pause.fill" else "play.fill",
                        icon = if (playback.isPlaying) PauseIcon else PlayIcon,
                        label = if (playback.isPlaying) strings.pause else strings.play,
                        enabled = true,
                        size = 64.dp,
                        onClick = { onPlayPause(); lastTouch++ },
                    )
                    DiscButton(
                        id = "next",
                        symbol = "forward.end.fill",
                        icon = NextIcon,
                        label = strings.playNext,
                        enabled = hasNext,
                        onClick = { onPlayNext(); lastTouch++ },
                    )
                }
                }
                }

                // The clock as a pill at the bottom left, fullscreen opposite.
                //
                // ## One margin, on all three sides
                //
                // This number has been 34, then 24, and is now `Space.sm` —
                // the same 8dp the row already keeps at its left and right.
                // Reported as the gap under the pair being too big, and
                // measured before it was changed: 8dp at the sides against
                // 24dp underneath, which is the row sitting in a box with one
                // edge three times deeper than the other two.
                //
                // The two numbers it replaces were each answering something
                // real, and neither answer needed this much room:
                //
                //  * **34 cleared the seek bar's 32dp target.** That was the
                //    wrong thing to clear: this pill takes no touches at all —
                //    no `clickable`, and on iOS it crosses as
                //    `GlassItem(interactive = false)` because a readout is not
                //    a button — so it cannot steal the bar's target. What it
                //    has to clear is the 2dp line that is *drawn*.
                //  * **24 bought room at the other end.** The discs are centred
                //    in the picture and are a fixed size while the picture's
                //    height is `width x 9 / 16`, so on a narrow phone the gap
                //    above this row closes: 27.7dp on a 411dp emulator against
                //    13.3dp on a 360dp phone. Moving the row *down* is what
                //    opens that gap, so 8 is better for it than 24 was.
                //
                // **And fullscreen now keeps the same 8dp**, which it did
                // not. It cleared the whole of the bar — `navigationInset +
                // Space.lg + SEEK_TARGET + Space.sm` — and `SEEK_TARGET` is
                // the bar's 32dp *touch target*, while the line is drawn along
                // that target's **bottom** edge. So the gap a viewer sees was
                // the target plus the margin. Measured through Compose's own
                // coordinates on a landscape emulator: row bottom 933px, line
                // 1038px, **40.0dp** against the 8.0dp the same row keeps
                // windowed. Reported as the gap being too tall in zoom mode.
                //
                // What fullscreen still owns is where the *line* is: there the
                // bar is not the picture's bottom edge but a floating control,
                // inset by the navigation inset and `Space.lg`. So the row
                // clears those two terms and then the one margin, and the
                // difference between the modes is down to what it should have
                // been all along — where the bottom of the picture is.
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = Space.sm + safeStart,
                            end = Space.sm + safeEnd,
                            bottom = controlRowBottom(fullscreen, bottomClear),
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassPane("player-clock", GlassPaneShape.Capsule) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isLive) {
                            // Rewound inside the window, the pill stops being a
                            // readout and becomes the way back: the dot goes
                            // grey, the label carries how far behind the picture
                            // is, and pressing it returns to the edge. At the
                            // edge there is nowhere to go, so it is a readout
                            // again — the web app's own arrangement, and the
                            // reason there is no separate button beside it.
                            val behind = playback.liveEndSeconds - playback.positionSeconds
                            val atEdge = playback.atLiveEdge || !playback.hasLiveWindow
                            val label = if (atEdge) {
                                strings.live
                            } else {
                                strings.live + " · −" + formatDuration(behind.toInt())
                            }
                            val goLive: () -> Unit = {
                                onSeek(playback.liveEdgeTarget)
                                lastTouch++
                            }
                            // The colour travels rather than being named on
                            // the far side: one definition, in `Tokens`. And it
                            // has to travel, because on iOS 26 this dot is drawn
                            // by SwiftUI — a Compose background here is what
                            // Android sees and the platform pane ignores, so
                            // setting only that left the dot red while the label
                            // beside it read "−50:34". Measured.
                            val dotColour = if (atEdge) {
                                Tokens.brand
                            } else {
                                Color.White.copy(alpha = 0.4f)
                            }
                            GlassItem(
                                id = "live-dot",
                                dot = true,
                                tintArgb = dotColour.value.toLong() ushr 32,
                            ) {
                            Box(
                                Modifier.size(8.dp).clip(CircleShape)
                                    .background(dotColour),
                            )
                            }
                            Spacer(Modifier.width(Space.sm))
                            GlassItem(
                                id = "live-label",
                                text = label,
                                pointSize = 13.0,
                                bold = true,
                                onPress = if (atEdge) null else goLive,
                            ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = if (atEdge) {
                                    Modifier
                                } else {
                                    Modifier.pressable(onClick = goLive)
                                },
                            )
                            }
                        } else {
                            val clock = formatDuration(playback.positionSeconds.toInt()) +
                                " / " + formatDuration(playback.durationSeconds.toInt())
                            GlassItem(id = "clock", text = clock, pointSize = 13.0) {
                            Text(text = clock, color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                    }
                    Spacer(Modifier.weight(1f))
                    GlassPane("player-zoom", GlassPaneShape.Capsule) {
                        GlassItem(
                            id = "zoom",
                            symbol = if (fullscreen) {
                                "arrow.down.right.and.arrow.up.left"
                            } else {
                                "arrow.up.left.and.arrow.down.right"
                            },
                            onPress = { onToggleFullscreen(); lastTouch++ },
                        ) {
                            ControlButton(
                                icon = if (fullscreen) ShrinkIcon else ExpandIcon,
                                label = if (fullscreen) {
                                    strings.exitFullscreen
                                } else {
                                    strings.fullscreen
                                },
                                width = 48.dp,
                                onClick = { onToggleFullscreen(); lastTouch++ },
                            )
                        }
                    }
                }

                if (actions != null) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = Space.sm + safeStart, bottom = navigationInset + Space.sm)
                            .height(ACTIONS_ROW_HEIGHT),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        actions { lastTouch++ }
                    }
                }
            }
        }
        }

        // Outside the picture the bar lives outside the scrim, so it is there
        // whether or not the controls are.
        //
        // That is what the platform does and it is the whole shape of this
        // control: at rest it is a hairline along the very bottom edge of the
        // *frame*, saying how far through the video is; touched, it grows and
        // takes a finger. It used to appear and disappear with the controls,
        // which left a playing video with nothing on screen to say where it was.
        //
        // **In fullscreen that reasoning has no subject.** There is no frame for
        // the hairline to be the edge of — it is a stripe floating across the
        // bottom of the screen with the buttons that explain it already faded
        // out, which is how it was reported. So in fullscreen it goes up and
        // down with everything else, and it moves in from the edges: at the very
        // bottom of an iPhone it shares its 32dp target with the home
        // indicator's swipe, and a finger seeking would leave the app.
        // Drawn for a broadcast too, once the player has reported a window.
        //
        // It used to be refused outright, and the reasoning was sound about the
        // arithmetic and wrong about the conclusion: a broadcast declares no
        // duration, so `position / duration` came to 155,700% on the web — a bar
        // solid red from the first second. What a live playlist *does* declare
        // is its rewindable window, which this server measured at 0..3605 on one
        // broadcast and 0..1285 on another. `progress` is measured against that
        // window, and until one has arrived `hasLiveWindow` is false and nothing
        // is drawn — which is what this screen did for every broadcast before.
        if (!isLive || playback.hasLiveWindow) {
            val seekBar: @Composable () -> Unit = {
                SeekBar(
                    progress = playback.progress,
                    marks = if (isLive) emptyList() else chapterMarks(chapters, playback.durationSeconds),
                    enabled = playback.hasLiveWindow || playback.durationSeconds > 0,
                    expanded = visible,
                    scrub = scrub,
                    onScrub = { scrub = it },
                    onSeekFraction = {
                        // A fraction of the window for a broadcast, of the
                        // length for a file — and clamped short of the window's
                        // very end, which a seek cannot land on. The arithmetic
                        // is on `PlaybackState` rather than here so it can be
                        // tested without a player, and so the bar and the LIVE
                        // pill cannot disagree about where the edge is.
                        onSeek(playback.seekTarget(it))
                        lastTouch++
                    },
                    onInteract = { lastTouch++ },
                    modifier = if (fullscreen) {
                        // The real inset, not 34dp: an iPhone with a home
                        // indicator reports 34 and a phone with buttons reports
                        // 0, and a constant is wrong on exactly one of them.
                        Modifier.padding(
                            start = Space.lg + safeStart,
                            end = Space.lg + safeEnd,
                            bottom = seekLineFromBottom(bottomClear),
                        )
                    } else {
                        Modifier
                    },
                )
            }

            if (fullscreen) {
                // Same condition as the controls, so the two cannot disagree
                // about whether the player is on screen.
                AnimatedVisibility(
                    visible = visible || scrubbing,
                    enter = fadeIn(tween(CONTROLS_FADE_MILLIS)),
                    exit = fadeOut(tween(CONTROLS_FADE_MILLIS)),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    seekBar()
                }
            } else {
                Box(Modifier.align(Alignment.BottomCenter)) { seekBar() }
            }
        }

        // The still being aimed at, over the whole picture, with the time on it.
        //
        // It covers the player rather than floating in a box on it, which is what
        // YouTube's own phone player does and what was asked for by name. The
        // first version drew a 90dp card in the middle and it reads as a
        // thumbnail *about* the video rather than as the video moving: the thing
        // somebody scrubbing is looking for is a scene, and a scene is easier to
        // recognise at the size the scene is normally watched.
        //
        // Only while a finger is down, because a phone has no hover. The picture
        // underneath keeps playing and is simply hidden — the sound carries on,
        // which is what makes letting go feel like arriving rather than starting.
        //
        if (scrubbing) {
            val aimedAt = scrub * playback.durationSeconds
            ScrubPreview(
                storyboard = storyboard,
                seconds = aimedAt,
                mediaBaseUrl = mediaBaseUrl,
                fill = zoomedToFill,
                // Under the bar, which is written *before* this block and would
                // otherwise be covered by a still that fills the picture. The
                // bar is the one control that must survive its own gesture: it
                // is what says where the finger is, and hiding it under the
                // answer would leave nothing to aim with.
                modifier = Modifier.matchParentSize().zIndex(-1f),
            )
            // The number at the foot of the picture, not in the middle of it.
            //
            // Centred was right while the middle was empty — the charter's own
            // reason, that it is where the eye already is. It is not empty any
            // more: the middle is now the still, and a pill over the middle of a
            // frame hides the subject of the one picture somebody is reading.
            // The same clearance as the control row, so the readout sits where
            // the corner clock sits and the two never disagree about the line.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = controlRowBottom(fullscreen, bottomClear))
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = Space.lg, vertical = Space.sm),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatDuration(aimedAt.toInt()),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    val chapter = chapters.getOrNull(chapterAt(chapters, aimedAt))
                    if (chapter != null) {
                        Text(
                            text = chapter.title,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 260.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One still from a sprite sheet, drawn while a finger is on the bar.
 *
 * ## How a grid becomes one frame, without touching a bitmap
 *
 * The sheet is a single image holding `rows x columns` stills and what has to
 * appear is one cell of it. So the sheet is drawn at full size inside a box the
 * size of one cell, shifted by a negative offset, and the box clips the rest —
 * the same trick a browser does with a background position, and the reason this
 * needs no access to the decoded bitmap. Cropping properly would mean an
 * `ImageBitmap` and `drawImage` with a source rectangle, which means getting a
 * bitmap out of an async loader, which means a second loading state on a control
 * that is already being dragged.
 *
 * It also means the loader holds **one** decoded sheet however many stills come
 * off it, so moving a thumb across the bar costs no fetch and no decode after the
 * first. Twenty-five stills per sheet, at the rung the server prefers.
 *
 * ## Why nothing is drawn rather than a placeholder
 *
 * Most of this library has no storyboard, and a grey rectangle over the picture
 * for every one of those videos would be worse than the bar as it was — it says
 * a picture is coming when none is. The clock under this is drawn either way, so
 * the gesture is always answered.
 */
@Composable
internal fun ScrubPreview(
    storyboard: StoryboardState,
    seconds: Double,
    mediaBaseUrl: String,
    /**
     * Whether the viewer has asked the picture to cover the screen.
     *
     * Passed in rather than decided here, because it is not a fact about the
     * still: it is the state of the *video* this is standing in for, and the
     * whole job of a preview is to be the same shape as what it replaced.
     */
    fill: Boolean,
    modifier: Modifier = Modifier,
) {
    val board = (storyboard as? StoryboardState.Ready)?.board ?: return
    val frame = board.frameAt(seconds) ?: return
    val painter = rememberAsyncImagePainter(imageModel(mediaBaseUrl, frame.sprite))

    Box(
        modifier
            // Opaque, because this replaces the picture rather than sitting on
            // it. A translucent still over a moving video is two frames of the
            // same film at once, which is unreadable in exactly the moment it
            // has to be read.
            .background(Color.Black)
            // The crop is a drawing instruction, not a layout.
            //
            // The obvious construction — the sheet as a child sized to the whole
            // grid, shifted by a negative offset, the way a browser moves a
            // background — was built first and measured, and it fails past a
            // distance: a one-tile shift drew the right still, and a five-tile
            // shift a moment later in the same video drew **black**, with the
            // node measured at its full size and the image reporting Success.
            // Whatever culls it lives below Compose, and a preview that works
            // for the first column of every sheet is worse than none.
            //
            // Translating inside a `DrawScope` has no such limit: there is no
            // layer to place and nothing to cull. It is also the cheaper of the
            // two for what this does — the still changes on every frame of a
            // drag, and this costs a redraw where a modifier carrying a new
            // offset costs a relayout.
            .drawBehind {
                // Whatever the video was asked to do, this does too.
                val scale = scrubPreviewScale(
                    boxWidth = size.width,
                    boxHeight = size.height,
                    tileWidth = board.tileWidth,
                    tileHeight = board.tileHeight,
                    fill = fill,
                )
                val width = board.tileWidth * scale
                val height = board.tileHeight * scale
                val left = (size.width - width) / 2f
                val top = (size.height - height) / 2f

                // The cell, and never past the picture's own edges.
                //
                // Two bounds in one rectangle, because the two cases need
                // opposite halves of it: fitted, the cell is smaller than the
                // box and the clip stops the tiles around it bleeding into the
                // letterbox; filled, the cell is larger and the clip stops it
                // spilling over the page below.
                clipRect(
                    left = max(left, 0f),
                    top = max(top, 0f),
                    right = min(left + width, size.width),
                    bottom = min(top + height, size.height),
                ) {
                    translate(left = left - frame.x * scale, top = top - frame.y * scale) {
                        with(painter) {
                            draw(
                                Size(
                                    width = board.columns * board.tileWidth * scale,
                                    height = board.rows * board.tileHeight * scale,
                                ),
                            )
                        }
                    }
                }
            },
    )
}


/**
 * How much to enlarge a still so it sits in the picture's box the way the video
 * does.
 *
 * Two answers, and which one is right is not a fact about the still: it is
 * whatever the viewer has asked the *video* to do. Fitted, both are letterboxed
 * to the same shape; filled, both are cropped to the same edges. A preview that
 * picks for itself is a preview that disagrees with the picture it replaced —
 * reported from a phone as *"khi drag timer thì nó ko khít như video"*, with the
 * video edge to edge and the still in a letterbox inside it.
 *
 * A named function with a test for the reason `barTravel` is one: `min` and `max` both compile, both draw a picture, and the wrong one
 * is only visible beside the frame it is standing in for.
 */
internal fun scrubPreviewScale(
    boxWidth: Float,
    boxHeight: Float,
    tileWidth: Int,
    tileHeight: Int,
    fill: Boolean,
): Float {
    if (tileWidth <= 0 || tileHeight <= 0) return 0f
    val byWidth = boxWidth / tileWidth
    val byHeight = boxHeight / tileHeight
    return if (fill) max(byWidth, byHeight) else min(byWidth, byHeight)
}

/**
 * A transport control on a translucent disc.
 *
 * Disabled means drawn faint and not pressable, rather than absent: previous and
 * next keep their places whether or not there is anywhere to go, so the play
 * button does not move under a thumb that is already reaching for it.
 */
@Composable
internal fun DiscButton(
    id: String,
    symbol: String,
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 52.dp,
) {
    // A pane each, rather than one pane behind all three. They are three
    // separate discs with 28dp of picture between them, which is the reference's
    // arrangement — a single pane would be a bar, and the video would stop
    // showing between the buttons.
    GlassPane("player-$id", GlassPaneShape.Capsule) {
        GlassItem(
            id = id,
            symbol = symbol,
            // The glyph inside a disc is proportional to it, which is how the
            // 64dp play button reads as the larger one rather than as a bigger
            // circle around the same mark.
            pointSize = (size.value * 0.46f).toDouble(),
            opacity = if (enabled) 1.0 else 0.35,
            // Faint *and* dead. A disabled control that still reported presses
            // would be the dead button §5 of the server charter forbids, in the
            // one shape nothing on screen distinguishes.
            onPress = if (enabled) onClick else null,
        ) {
            Box(
                Modifier
                    .size(size)
                    .then(if (enabled) Modifier.pressable(onClick = onClick) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                    modifier = Modifier.size(size * 0.46f),
                )
            }
        }
    }
}

/**
 * The bar, and the only thing here that takes a drag. It takes nothing else: a
 * tap on it is a tap on the picture.
 *
 * ## Three states, one control
 *
 * - **At rest**: a hairline along the very bottom edge of the picture. No thumb.
 *   It is a readout, and a thumb on a line nobody is touching is an invitation
 *   to a gesture that is already available anywhere along it.
 * - **Controls up**: still just the line. A knob on a bar nobody is touching is
 *   an invitation to a gesture that is already available anywhere along it.
 * - **Under a finger**: the track thickens and the knob grows, which is the only
 *   feedback a seek has before the picture catches up — and the picture does not
 *   catch up until the finger lifts.
 *
 * ## Why it is not disabled before the duration is known
 *
 * It is. A bar that can be dragged before the player knows how long the video is
 * computes a target from zero, which is a seek to zero — the video restarting is
 * what a viewer sees, and nothing explains it.
 *
 * ## The notches
 *
 * A tick of haptic feedback every hundredth of the bar. Not every second: on a
 * three-hour video a finger sweeping the width would cross ten thousand of them,
 * and a continuous buzz is not feedback. A hundred notches feels the same on a
 * two-minute clip and on a film, which is what makes the control feel like one
 * control.
 */
@Composable
internal fun SeekBar(
    progress: Float,
    /** Where chapters meet, 0..1: a short break in the line at each. */
    marks: List<Float>,
    enabled: Boolean,
    /** The controls are up, so the bar shows it can be grabbed. */
    expanded: Boolean,
    /** Where the finger is, 0..1, or -1 when nothing is touching it. */
    scrub: Float,
    onScrub: (Float) -> Unit,
    onSeekFraction: (Double) -> Unit,
    /**
     * Called on every movement of the finger.
     *
     * Without it the five-second timer kept running through a slow drag and the
     * whole control bar — the one being dragged — faded out from under the
     * thumb. That is most of "it is hard to seek while the video is playing":
     * the target was not small, it was disappearing.
     */
    onInteract: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var width by remember { mutableStateOf(1f) }
    val dragging = scrub >= 0f
    // The player's own progress keeps arriving during a drag and would fight it,
    // so the finger wins while it is down.
    val shown = if (dragging) scrub else progress

    val tick = rememberSelectionTick()
    // The notch last reported, so one is felt per crossing rather than per frame.
    var lastNotch by remember { mutableStateOf(-1) }

    // Where the finger is, kept *inside* the gesture as well as hoisted.
    //
    // `pointerInput` keys on `enabled`, so its block captures the values it was
    // composed with and keeps them for the life of the gesture detector. Reading
    // the hoisted `scrub` from inside `onDragEnd` therefore read -1 for ever —
    // the guard never passed, and letting go of the bar applied no seek at all.
    // The hoisted copy still exists because the rest of the screen draws from
    // it; this one is what the gesture decides with.
    val here = remember { mutableStateOf(-1f) }

    fun move(x: Float) {
        val fraction = (x / width).coerceIn(0f, 1f)
        here.value = fraction
        onScrub(fraction)
        onInteract()
        val notch = (fraction * NOTCHES).toInt()
        if (notch != lastNotch) {
            lastNotch = notch
            tick()
        }
    }

    val track by animateDpAsState(
        targetValue = when {
            dragging -> TRACK_DRAGGING
            expanded -> TRACK_EXPANDED
            else -> TRACK_RESTING
        },
        label = "seek-track",
    )
    // Nothing to grab until something grabs it. A knob sitting on a line nobody
    // is touching invites a gesture that is already available anywhere along the
    // bar, and it is one more thing over the picture.
    val knob by animateDpAsState(
        targetValue = if (dragging) KNOB_DRAGGING else 0.dp,
        label = "seek-knob",
    )

    Box(
        modifier
            .fillMaxWidth()
            // A 2dp line is nothing to aim at. The target is 32dp with the line
            // along its bottom edge — 24 was the number before, and on a moving
            // video with a thumb arriving at an angle it was measurably missable.
            //
            // Named, because the row above the bar has to keep clear of *this*
            // and not of the line: two copies of the number is how the shrink
            // button ended up drawn on top of the slider.
            .height(SEEK_TARGET)
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            // Only a drag seeks. The target sits along the bottom of the
            // picture, so a tap meant for the picture lands here often enough,
            // and it moved the video. A tap passes through to the picture's own
            // detector and shows or hides the controls instead.
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                // focus-guard: the phone's seek bar, dragged by a thumb. The television's moves with left and right in `TvWatchScreen`.
                detectHorizontalDragGestures(
                    onDragStart = { move(it.x) },
                    onDragEnd = {
                        if (here.value >= 0f) onSeekFraction(here.value.toDouble())
                        here.value = -1f
                        onScrub(-1f)
                        lastNotch = -1
                    },
                    onDragCancel = {
                        here.value = -1f
                        onScrub(-1f)
                        lastNotch = -1
                    },
                    onHorizontalDrag = { change, _ -> move(change.position.x) },
                )
            },
        // Along the bottom edge, not centred in the target. At rest the line is
        // the boundary of the picture, which is where every player draws it.
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(track)
                .background(Color.White.copy(alpha = 0.3f)),
        ) {
            Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(Tokens.brand))
            if (marks.isNotEmpty()) {
                Canvas(Modifier.matchParentSize()) {
                    val gap = CHAPTER_GAP.toPx()
                    marks.forEach { mark ->
                        drawRect(Color.Black, topLeft = Offset(size.width * mark - gap / 2, 0f), size = Size(gap, size.height))
                    }
                }
            }

            // The knob rides the filled portion's right edge, **inside the
            // track** so it is centred on the line rather than resting on it.
            //
            // It was a sibling of the track anchored to the bottom of the touch
            // target, which put its centre `knob/2` above the bottom while the
            // line's centre is `track/2` above it — eight points of daylight,
            // and the knob visibly floating over the bar. A Box does not clip,
            // so a 16dp circle inside a 4dp track overflows symmetrically, which
            // is exactly what centring means here.
            if (knob > 0.dp) {
                Box(
                    Modifier.fillMaxWidth(shown).fillMaxHeight(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(Modifier.size(knob).clip(CircleShape).background(Tokens.brand))
                }
            }
        }
    }
}

/**
 * Where the seek line is drawn in fullscreen, as a distance up from the bottom
 * of the screen.
 *
 * # Why this is a function rather than the same sum written twice
 *
 * Two things have to agree about it: the **bar**, which is padded by it, and the
 * **row above the bar**, which keeps one margin clear of it. They were two
 * expressions and they drifted — the row subtracted [SEEK_TARGET] as well, on
 * the reading that it had to clear the bar's 32dp *touch target* rather than the
 * 2dp line that is drawn inside it, so the gap a viewer saw in fullscreen was
 * 40dp against the 8dp the same row keeps windowed. Reported as the clock and
 * the zoom button sitting too far above the slider in zoom mode.
 *
 * This is the conclusion `miniPlayerBottomInset`, `barTravel` and `tabAt` each
 * reached after the same kind of drift: **when two places must agree about a
 * number, the number is a function.** A comment saying so was already here and
 * was not enough.
 *
 * `navigationInset` is the real one — 34dp on an iPhone with a home indicator, 0
 * on a phone with buttons — because a constant is wrong on exactly one of them.
 */
internal fun seekLineFromBottom(navigationInset: Dp): Dp = navigationInset + Space.lg

/**
 * The bottom padding under the clock pill and the zoom button.
 *
 * One margin in both modes, and the only difference is what the line it clears
 * is measured from: the bottom of the **picture** outside fullscreen, where the
 * bar *is* the picture's bottom edge, and the bottom of the **screen** inside
 * it, where the bar is a floating control inset by [seekLineFromBottom].
 */
internal fun controlRowBottom(fullscreen: Boolean, navigationInset: Dp): Dp =
    if (fullscreen) seekLineFromBottom(navigationInset) + Space.sm else Space.sm

/**
 * How tall the bar's touch target is — the line itself is [TRACK_RESTING].
 *
 * Read by the bar alone now. The row above it used to subtract this in
 * fullscreen, on the reading that it had to stay clear of the *target*; what it
 * has to stay clear of is the line that is drawn, and the controls win the
 * overlap through their `zIndex` rather than by standing 32dp off.
 */
private val SEEK_TARGET = 32.dp

/**
 * A hairline at rest; a line to grab when the controls are up; a bar under a finger.
 *
 * 2dp, 4dp and a 16dp knob, down from 3, 6 and 22: asked for thinner, and the
 * target around them is [SEEK_TARGET] whatever the line is (`SeekBarRenderTest`).
 */
private val TRACK_RESTING = 2.dp
private val TRACK_EXPANDED = 2.dp
private val TRACK_DRAGGING = 4.dp
private val KNOB_DRAGGING = 16.dp

/** The upright fullscreen's actions row: a 48dp control in its pane. */
internal val ACTIONS_ROW_HEIGHT = 48.dp

/** How many notches the width is divided into, for the feedback. */
private const val NOTCHES = 100

/**
 * The narration switch in a pill of the player's glass: the filled glyph
 * while narrating, the outline while not. The player's and the speaker's.
 */
@Composable
internal fun NarrationItem(id: String, narrating: Boolean, onToggle: () -> Unit, width: Dp = 56.dp) {
    GlassItem(id = id, symbol = if (narrating) "person.wave.2.fill" else "person.wave.2", onPress = onToggle) {
        ControlButton(
            icon = if (narrating) NarrationFilledIcon else NarrationIcon,
            label = LocalStrings.current.narration, width = width, onClick = onToggle,
        )
    }
}

/**
 * The translation control: a spark that opens a menu of the four voices, the
 * one in use ticked and one left half done saying how far it got. A red dot
 * marks a video still read in the draft, the local model's work.
 */
@Composable
internal fun TranslationStyleItem(
    translation: VideoTranslation,
    restyling: Boolean,
    onOpen: () -> Unit,
    /** The menu closed, however it closed. */
    onClosed: () -> Unit,
    onChoose: (TranslationStyle) -> Unit,
) {
    val strings = LocalStrings.current
    val (anchor, show) = rememberMenuAnchor()
    val draft = translation.style == TranslationStyle.Draft
    // Whether the menu standing open is this one: the answer the press asked
    // for lands after it opened, and its rows are a copy taken at the press.
    var showing by remember { mutableStateOf(false) }
    val open: () -> Unit = {
        onOpen()
        showing = true
        show(translationMenu(translation, strings, onChoose))
    }
    LaunchedEffect(translation, MenuHost.open) {
        if (!MenuHost.open && showing) {
            showing = false
            onClosed()
        } else if (showing) show(translationMenu(translation, strings, onChoose))
    }
    GlassItem(
        id = "translation-style",
        // The app's own glyph (`ImproveTranslationIcon`), from the iOS asset
        // catalog: no SF Symbol draws it.
        symbol = if (restyling) "asset:TranslateFilled" else "asset:Translate",
        // Where the platform draws this control (iOS 26), it draws the menu
        // too, and opening it presses the item: only the fresh rows are
        // asked for here, and [open]'s Compose menu is never shown.
        onPress = onOpen,
        modifier = anchor,
        badgeArgb = if (draft) Tokens.brand.toArgb().toLong() and 0xFFFFFFFFL else 0L,
        menu = translationMenu(translation, strings, onChoose),
        onMenuClosed = onClosed,
    ) {
        Box {
            ControlButton(
                icon = if (restyling) ImproveTranslationFilledIcon else ImproveTranslationIcon,
                label = strings.translationStyle,
                onClick = open,
            )
            if (draft) BadgeDot(Modifier.align(Alignment.Center))
        }
    }
}

/** The menu's rows, in the order the voices are listed everywhere. */
internal fun translationMenu(
    translation: VideoTranslation,
    strings: Strings,
    onChoose: (TranslationStyle) -> Unit,
): List<MenuAction> = TranslationStyle.entries.map { style ->
    MenuAction(
        label = styleRowLabel(style, translation.progressOf(style).partialPercent, strings),
        checked = style == translation.style,
        onClick = { onChoose(style) },
    )
}

/** "Lầy · 40%" for a voice left half done, the bare name otherwise. */
internal fun styleRowLabel(style: TranslationStyle, partialPercent: Int, strings: Strings): String {
    val name = styleName(style, strings)
    return if (partialPercent > 0) "$name · $partialPercent%" else name
}

internal fun styleName(style: TranslationStyle, strings: Strings): String = when (style) {
    TranslationStyle.Draft -> strings.styleDraft
    TranslationStyle.Standard -> strings.styleStandard
    TranslationStyle.Playful -> strings.stylePlayful
    TranslationStyle.Crude -> strings.styleCrude
}

/**
 * The draft's mark, beside the glyph rather than in it: a tint repaints every
 * path (§11), so a two-tone glyph is not an option. Placed where the iOS 26
 * glass draws its own (`PlayerGlass.swift`, `badgeArgb`).
 */
@Composable
private fun BadgeDot(modifier: Modifier) {
    Box(
        modifier
            .offset(x = 10.dp, y = (-9).dp)
            .size(7.dp)
            .clip(CircleShape)
            .background(Tokens.brand),
    )
}

/** How tall a player control is: its buttons, and the title's pane beside them. */
internal val CONTROL_HEIGHT = 48.dp

/**
 * The video's title over its channel, in fullscreen turned sideways: a pane
 * as tall as the buttons in its row. Each line is given its own height, or
 * the theme's 24sp line stood the pane 60dp tall beside 48dp buttons.
 */
@Composable
internal fun PlayerTitle(title: String, channel: String, modifier: Modifier = Modifier) {
    GlassPane(
        id = "player-title",
        shape = GlassPaneShape.Capsule,
        modifier = modifier.height(CONTROL_HEIGHT),
    ) {
        Column(
            Modifier.fillMaxHeight().padding(horizontal = Space.md),
            verticalArrangement = Arrangement.Center,
        ) {
            // Stacked on the channel below it, so the two have to start at
            // the same x. See `NativeGlassItem.alignStart`: on iOS the pane
            // is drawn by SwiftUI inside the rectangle measured here, and a
            // line centred in its own surplus drifts right by half of it,
            // which is a different amount for a title and for a channel name.
            GlassItem(
                id = "title",
                text = title,
                pointSize = 15.0,
                bold = true,
                alignStart = true,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (channel.isNotEmpty()) {
                GlassItem(
                    id = "title-channel",
                    text = channel,
                    pointSize = 13.0,
                    opacity = 0.7,
                    alignStart = true,
                ) {
                    Text(
                        text = channel,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ControlButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    /**
     * 56 by default, 48 for a button drawn inside a circle of its own.
     *
     * Wider than it is tall, and only wider: the gear was reported as hard to
     * hit, and the room to fix that is horizontal — the row runs across the top
     * of the picture with space to spare, while growing it downward would reach
     * into the frame and, at the bottom of the screen, into the seek bar's own
     * 32dp target. The glyph stays 24dp; what changed is what counts as a hit.
     */
    width: Dp = 56.dp,
) {
    Box(
        modifier
            .size(width = width, height = CONTROL_HEIGHT)
            .clip(CircleShape)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(size))
    }
}

/** The break in the seek line between two chapters. */
private val CHAPTER_GAP = 2.dp
