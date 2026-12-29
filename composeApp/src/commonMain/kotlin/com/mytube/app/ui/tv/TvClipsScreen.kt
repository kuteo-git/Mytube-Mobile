package com.mytube.app.ui.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.player.ClipPlayersFactory
import com.mytube.app.domain.player.mayFillTheScreen
import com.mytube.app.ui.clips.AvatarAhead
import com.mytube.app.ui.clips.ClipActions
import com.mytube.app.ui.clips.ClipReading
import com.mytube.app.ui.clips.ClipStage
import com.mytube.app.ui.clips.ClipWords
import com.mytube.app.ui.clips.ClipsEnd
import com.mytube.app.ui.clips.ClipsMenuIcon
import com.mytube.app.ui.clips.ClipsState
import com.mytube.app.ui.clips.ClipsViewModel
import com.mytube.app.ui.clips.Cover
import com.mytube.app.ui.clips.EndPage
import com.mytube.app.ui.clips.FollowedAvatar
import com.mytube.app.ui.clips.STEP_SECONDS
import com.mytube.app.ui.clips.coverUrl
import com.mytube.app.ui.clips.readsAnything
import com.mytube.app.ui.clips.rememberClipSitting
import com.mytube.app.ui.clips.rememberPlace
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.home.formatDuration
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.awaitPlaced
import com.mytube.app.ui.shell.claimFocus
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.CaptionsIcon
import com.mytube.app.ui.clips.CaptionsOnIcon
import com.mytube.app.ui.watch.PauseIcon
import com.mytube.app.ui.watch.PlayIcon
import com.mytube.app.ui.watch.SaveFilledIcon
import com.mytube.app.ui.watch.SaveIcon
import com.mytube.app.ui.watch.ThumbFilledIcon
import com.mytube.app.ui.watch.ThumbIcon
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * TikTok's clips on a television: one whole in the middle of the screen, the
 * remote's up and down turning them, its left and right moving five seconds,
 * OK stopping one and bringing its buttons.
 *
 * It asks for focus itself whenever it is [active] and hands it to nobody: the
 * clip has no control on the screen most of the time, so nothing outside could
 * know where focus was.
 */
@Composable
internal fun TvClipsScreen(
    viewModel: ClipsViewModel,
    /** The tab's own pages; null where the clips are the saved ones, which have none. */
    pages: TvClipPages?,
    playersFactory: ClipPlayersFactory,
    mediaBaseUrl: String,
    /** On the screen, at rest, with nothing over it. */
    active: Boolean,
    /** Another player has the picture. */
    dropped: Boolean,
    /** The way to the rail and back from it; null where there is no rail. */
    rail: TvBareTab?,
    /** Told what takes the newest layer away while this has the screen; it answers false with none left. */
    onBackStep: (() -> Boolean) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reading by viewModel.reading.collectAsStateWithLifecycle()
    // The rail over a clip stops it.
    val sitting = rememberClipSitting(viewModel, playersFactory, mediaBaseUrl, active && rail?.railOpen != true, dropped)
    val pager = sitting.pager
    val scope = rememberCoroutineScope()
    val layers = rememberTvClipLayers()
    val turn: (Int) -> Unit = turn@{ by ->
        val page = sitting.paging.heading + by
        if (page !in 0 until pager.pageCount) return@turn
        layers.clear()
        scope.launch { sitting.paging.goTo(page) }
    }
    val actions = ClipActions(
        onPlayPause = { sitting.paused = !sitting.paused },
        onFill = {},
        onSeek = sitting::seekTo,
        onReact = { clip, reaction ->
            viewModel.react(clip, reaction)
            if (reaction == ClipReaction.Dislike) turn(+1)
        },
        onSave = { viewModel.save(it, !it.saved) },
        onFollow = { viewModel.follow(it.handle, !it.followed, refused = {}) },
        onShare = {},
        onNarrate = viewModel::toggleNarration,
        onSubtitles = viewModel::chooseSubtitles,
        onStyle = viewModel::chooseStyle,
    )
    TvClipsContent(
        state = state,
        reading = reading,
        layers = layers,
        mediaBaseUrl = mediaBaseUrl,
        framed = sitting.framed,
        late = sitting.isLate,
        active = active,
        paused = sitting.paused,
        position = sitting::positionSeconds,
        offersMenu = pages != null,
        rail = rail,
        onBackStep = onBackStep,
        onTurn = turn,
        onRetry = viewModel::retry,
        actions = actions,
        offset = { state.page - pager.currentPage - pager.currentPageOffsetFraction },
        stage = { modifier ->
            sitting.players?.let { ClipStage(it, { pager.currentPage + pager.currentPageOffsetFraction }, { 1f }, modifier) }
        },
        pages = { modifier, page ->
            VerticalPager(state = pager, modifier = modifier, beyondViewportPageCount = 1, userScrollEnabled = false) { page(it) }
        },
        panel = { which, focus ->
            when (which) {
                TvClipPanel.None -> Unit
                TvClipPanel.Captions ->
                    (state.current?.captions as? ClipCaptions.Spoken)?.let { TvCaptionsPanel(reading, it, actions, focus) }
                else -> pages?.let { TvClipPagesPanel(it, which, layers, viewModel::follow, focus) }
            }
        },
    )
}

@Composable
internal fun TvClipsContent(
    state: ClipsState,
    reading: ClipReading,
    layers: TvClipLayers,
    mediaBaseUrl: String,
    framed: Set<String>,
    late: Boolean,
    active: Boolean,
    paused: Boolean,
    position: () -> Double,
    offersMenu: Boolean,
    rail: TvBareTab?,
    onBackStep: (() -> Boolean) -> Unit,
    onTurn: (by: Int) -> Unit,
    onRetry: () -> Unit,
    actions: ClipActions,
    /** How far below the screen the current clip is, in screens. */
    offset: () -> Float,
    stage: @Composable (Modifier) -> Unit,
    pages: @Composable (Modifier, @Composable (Int) -> Unit) -> Unit,
    /** The panel named, handed what to put on the row focus goes to. */
    panel: @Composable (TvClipPanel, FocusRequester) -> Unit,
) {
    val clip = state.current
    val controls = layers.controls && clip != null
    val open = layers.panel != TvClipPanel.None
    val shown = remember(clip?.captions, offersMenu) { buttonsOf(clip?.captions ?: ClipCaptions.None, offersMenu) }
    val buttons = remember { TvClipButton.entries.associateWith { FocusRequester() } }
    val surface = rail?.page ?: remember { FocusRequester() }
    val retry = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val heldOk = LocalHeldOk.current
    val onRail = rail?.railOpen == true
    // Each key press, so the wait before the controls leave starts again.
    var touched by remember { mutableIntStateOf(0) }
    var seeks by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    LaunchedEffect(seeks) {
        if (seeks == 0) return@LaunchedEffect
        seeking = true
        delay(SEEK_SHOWN_MILLIS.milliseconds)
        seeking = false
    }

    // Paused by anything, the headphones or another app included, it says so.
    LaunchedEffect(paused) { if (paused) layers.show() }
    LaunchedEffect(controls, open, touched, paused, active) {
        if (!controls || open || paused || !active) return@LaunchedEffect
        delay(HIDE_AFTER_MILLIS.milliseconds)
        layers.clear()
    }

    // Nobody goes to the rail while something covers the clip: focus on it as
    // the cover goes was dropped there, the assistant's by leaving the screen.
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        awaitPlaced()
        if (rail?.railOpen == true) surface.requestFocus()
    }

    val offersRetry = clip == null && state.end == ClipsEnd.Unreachable
    LaunchedEffect(active, onRail, controls, layers.panel, shown, offersRetry) {
        if (!active || onRail) return@LaunchedEffect
        if (layers.button !in shown) layers.button = TvClipButton.Play
        val target = when {
            open -> panelFocus
            controls -> buttons.getValue(layers.button)
            offersRetry -> retry
            else -> surface
        }
        awaitPlaced()
        if (!runCatching { target.requestFocus() }.getOrDefault(false)) target.claimFocus(focusManager)
    }

    val step by rememberUpdatedState {
        when {
            onRail -> false
            layers.back() -> true
            rail == null -> false
            else -> { rail.rail.requestFocus(); true }
        }
    }
    DisposableEffect(active) {
        if (active) onBackStep { step() }
        onDispose { if (active) onBackStep { false } }
    }

    val length = clip?.durationSeconds ?: 0.0
    val seek: (Int) -> Unit = {
        seeks++
        actions.onSeek((position() + it * STEP_SECONDS).coerceIn(0.0, length))
    }
    val playPause = {
        actions.onPlayPause()
        layers.show()
    }
    val go: (TvClipButton) -> Unit = {
        layers.button = it
        buttons.getValue(it).requestFocus()
    }
    val keys = remember { ClipKeys() }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Neither the corner nor a menu: a clip has no hold.
            .onHeldOk(heldOk) { true }
            .onPreviewKeyEvent { event ->
                val press = keys.hears(event)
                if (event.type == KeyEventType.KeyUp) {
                    if (press != ClipPress.PauseReleased) return@onPreviewKeyEvent false
                    playPause()
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                touched++
                val first = press == ClipPress.First
                if (clip != null && handleMediaKey(
                        event, !paused, { if (first) actions.onPlayPause() }, { if (first) seek(it) }, { if (first) onTurn(+1) }, { if (first) onTurn(-1) },
                    )
                ) {
                    return@onPreviewKeyEvent true
                }
                if (open) return@onPreviewKeyEvent when (event.key) {
                    Key.DirectionLeft -> { if (first) layers.back(); true }
                    Key.DirectionRight -> true
                    else -> false
                }
                // Between the buttons a held key runs on; the clips it would run through count as seen.
                when (event.key) {
                    Key.DirectionUp, Key.DirectionDown -> {
                        val by = if (event.key == Key.DirectionUp) -1 else +1
                        if (controls && layers.button != TvClipButton.Play) go(buttonBeside(layers.button, by, shown)) else if (first) onTurn(by)
                        true
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        val by = if (event.key == Key.DirectionLeft) -1 else +1
                        when {
                            !controls -> if (first && clip != null) seek(by)
                            by < 0 -> go(TvClipButton.Play)
                            layers.button == TvClipButton.Play -> go(TvClipButton.Like)
                        }
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> when {
                        controls || clip == null || heldOk.held -> false
                        else -> { keys.pausesOnRelease(); true }
                    }
                    else -> false
                }
            },
    ) {
        val clipWidth = maxHeight * 9 / 16
        val beside = maxWidth / 2 + clipWidth / 2 + Space.xl
        stage(Modifier.fillMaxSize())
        pages(Modifier.fillMaxSize()) { page ->
            val here = state.clips.getOrNull(page)
            if (here == null) EndPage(
                state.end,
                // The button goes while it asks, and focus on it would go to the rail.
                onRetry = { surface.requestFocus(); onRetry() },
                Modifier.focusRequester(retry),
            ) else {
                Cover(coverUrl(mediaBaseUrl, here), shown = here.id !in framed) { 1f }
                AvatarAhead(mediaBaseUrl, here)
            }
        }
        Box(Modifier.fillMaxSize().focusRequester(surface).focusable())

        if (clip == null) return@BoxWithConstraints
        var wordsUp by remember { mutableStateOf(false) }
        LaunchedEffect(clip.id, active) {
            wordsUp = true
            delay(HIDE_AFTER_MILLIS.milliseconds)
            wordsUp = false
        }
        val foot = controls || seeking
        // A clip as upright as the phone it was made for leaves room beside it; another lies under the words.
        val underWords = !mayFillTheScreen(clip.aspect)

        ClipWords(
            clip.id, reading.cues, active, position,
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = clipWidth)
                .padding(bottom = if (foot) FOOT_HEIGHT else Space.md)
                .graphicsLayer { translationY = offset() * size.height },
        )
        Fading(foot, Modifier.align(Alignment.BottomCenter)) {
            ClipFoot(clip, follows = foot && active, position, Modifier.width(clipWidth))
        }
        Fading((wordsUp || controls) && !onRail, Modifier.align(Alignment.BottomStart)) {
            Words(clip, underWords)
        }
        if (late && !controls) TvSpinner(Modifier.align(Alignment.Center))
        Fading(controls && !open, Modifier.fillMaxSize()) {
            if (underWords) Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(SIDE).scrim(FROM_END, ScrimAxis.Across))
            TvControl(
                icon = if (paused) PlayIcon else PauseIcon,
                label = if (paused) LocalStrings.current.play else LocalStrings.current.pause,
                onFocused = { layers.button = TvClipButton.Play },
                onClick = actions.onPlayPause,
                modifier = Modifier.align(Alignment.Center).focusRequester(buttons.getValue(TvClipButton.Play)),
                size = PLAY_DISC,
            )
            ClipColumn(
                clip, reading, shown, buttons, mediaBaseUrl, actions, layers,
                Modifier.align(Alignment.CenterStart).offset(x = beside),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = slideInHorizontally(tween(FADE)) { it } + fadeIn(tween(FADE)),
            exit = slideOutHorizontally(tween(FADE)) { it } + fadeOut(tween(FADE)),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            // The one closing keeps its rows on the way out.
            val last = remember { mutableStateOf(layers.panel) }
            if (open) last.value = layers.panel
            panel(last.value, panelFocus)
        }
    }
}

private fun buttonsOf(captions: ClipCaptions, offersMenu: Boolean): List<TvClipButton> = TvClipButton.entries.filter {
    when (it) {
        TvClipButton.Captions -> captions is ClipCaptions.Spoken
        TvClipButton.Menu -> offersMenu
        else -> true
    }
}

private enum class ClipPress { First, Repeat, PauseReleased, Nothing }

/** Tells a press from the repeats of a key held down, and an OK that began over the bare clip from any other. */
private class ClipKeys {
    private var down: Key? = null
    private var pauses = false

    fun hears(event: KeyEvent): ClipPress {
        if (event.type == KeyEventType.KeyUp) {
            down = null
            val released = pauses && event.isOk
            pauses = false
            return if (released) ClipPress.PauseReleased else ClipPress.Nothing
        }
        if (event.key == down) return ClipPress.Repeat
        down = event.key
        pauses = false
        return ClipPress.First
    }

    fun pausesOnRelease() {
        pauses = true
    }
}

@Composable
private fun Fading(shown: Boolean, modifier: Modifier, content: @Composable BoxScope.() -> Unit) =
    AnimatedVisibility(shown, modifier, enter = fadeIn(tween(FADE)), exit = fadeOut(tween(FADE))) { Box(content = content) }

/** Whose clip it is and what it says of itself, at the foot of the left side. */
@Composable
private fun Words(clip: Clip, underWords: Boolean) = Column(
    Modifier
        .then(if (underWords) Modifier.scrim(FROM_START, ScrimAxis.Across) else Modifier)
        .fillMaxHeight()
        .width(SIDE)
        .padding(start = TV_SAFE_HORIZONTAL, end = Space.xl, bottom = 40.dp),
    verticalArrangement = Arrangement.spacedBy(Space.sm, Alignment.Bottom),
) {
    Text(
        clip.channelName,
        color = if (underWords) Color.White else Tokens.text2,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (clip.text.isNotBlank()) Text(
        clip.text,
        color = Color.White,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The time and the line it moves along, in the width of an upright clip. */
@Composable
private fun ClipFoot(clip: Clip, follows: Boolean, position: () -> Double, modifier: Modifier) {
    val place = rememberPlace(clip.id, follows, position)
    val length = clip.durationSeconds
    Column(
        modifier.height(FOOT_HEIGHT).scrim(FROM_FOOT, ScrimAxis.Down).padding(horizontal = 14.dp).padding(bottom = 18.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(
            "${formatDuration(place.value.coerceAtMost(length).toInt())} / ${formatDuration(length.toInt())}",
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.3f))
                .drawBehind {
                    val gone = if (length > 0) (place.value / length).toFloat().coerceIn(0f, 1f) else 0f
                    drawRect(Tokens.brand, size = Size(size.width * gone, size.height))
                },
        )
    }
}

@Composable
private fun ClipColumn(
    clip: Clip,
    reading: ClipReading,
    shown: List<TvClipButton>,
    focus: Map<TvClipButton, FocusRequester>,
    mediaBaseUrl: String,
    actions: ClipActions,
    layers: TvClipLayers,
    modifier: Modifier,
) = Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    val strings = LocalStrings.current
    for (button in shown - TvClipButton.Play) {
        val target = Modifier.focusRequester(focus.getValue(button))
        when (button) {
            TvClipButton.Play -> Unit
            TvClipButton.Follow -> Named(button, layers, "${if (clip.followed) strings.following else strings.follow} · ${clip.channelName}") {
                FollowedAvatar(clip, mediaBaseUrl, target) { actions.onFollow(clip) }
            }
            TvClipButton.Like -> {
                val liked = clip.reaction == ClipReaction.Like
                val count = formatCount(clip.likes + if (liked) 1 else 0, strings)
                Named(button, layers, "$count · ${strings.like}", always = count) {
                    TvControl(
                        icon = if (liked) ThumbFilledIcon else ThumbIcon,
                        label = strings.like,
                        onFocused = {},
                        onClick = { actions.onReact(clip, if (liked) ClipReaction.None else ClipReaction.Like) },
                        modifier = target,
                        selected = liked,
                    )
                }
            }
            TvClipButton.Dislike -> Named(button, layers, strings.dislike) {
                val disliked = clip.reaction == ClipReaction.Dislike
                TvControl(
                    icon = if (disliked) ThumbFilledIcon else ThumbIcon,
                    label = strings.dislike,
                    onFocused = {},
                    onClick = { actions.onReact(clip, if (disliked) ClipReaction.None else ClipReaction.Dislike) },
                    modifier = target.scale(scaleX = 1f, scaleY = -1f),
                    selected = disliked,
                )
            }
            TvClipButton.Save -> Named(button, layers, if (clip.saved) strings.savedVideo else strings.saveVideo) {
                TvControl(
                    icon = if (clip.saved) SaveFilledIcon else SaveIcon,
                    label = if (clip.saved) strings.savedVideo else strings.saveVideo,
                    onFocused = {},
                    onClick = { actions.onSave(clip) },
                    modifier = target,
                    selected = clip.saved,
                )
            }
            TvClipButton.Captions -> Named(button, layers, strings.clipsCaptionsTitle) {
                val reads = (clip.captions as? ClipCaptions.Spoken)?.let { readsAnything(reading, it) } == true
                TvControl(
                    icon = if (reads) CaptionsOnIcon else CaptionsIcon,
                    label = strings.clipsCaptionsTitle,
                    onFocused = {},
                    onClick = { layers.open(TvClipPanel.Captions) },
                    modifier = target,
                    selected = reads,
                )
            }
            TvClipButton.Menu -> Named(button, layers, strings.clipsMenu) {
                TvControl(
                    icon = ClipsMenuIcon,
                    label = strings.clipsMenu,
                    onFocused = {},
                    onClick = { layers.open(TvClipPanel.Menu) },
                    modifier = target,
                )
            }
        }
    }
}

/** A button and, while the remote is on it, its name beside it; [always] is there without the remote. */
@Composable
private fun Named(
    button: TvClipButton,
    layers: TvClipLayers,
    name: String,
    always: String = "",
    content: @Composable () -> Unit,
) = Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { content() }
    val here = layers.button == button
    Text(
        text = if (here) name else always,
        color = if (here) Color.White else Tokens.text2,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 200.dp),
    )
}

/** Either side of an upright clip. */
private val SIDE: Dp = 320.dp
private val PLAY_DISC: Dp = 64.dp
private val FOOT_HEIGHT: Dp = 100.dp
private const val FADE = 200
private const val SEEK_SHOWN_MILLIS = 1_500L
private val FROM_START = Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.75f), 0.7f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent)
private val FROM_END = Brush.horizontalGradient(0f to Color.Transparent, 0.3f to Color.Black.copy(alpha = 0.6f), 1f to Color.Black.copy(alpha = 0.75f))
private val FROM_FOOT = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))

private val shownClip = previewClip("7", "Vì sao bầu trời màu xanh? Câu trả lời ngắn trong một phút #khoahoc #khampha")

@Composable
private fun PreviewOf(state: ClipsState, layers: TvClipLayers = TvClipLayers(), late: Boolean = false, reading: ClipReading = ClipReading()) =
    MytubeTheme {
        CompositionLocalProvider(LocalTelevision provides true) {
            TvClipsContent(
                state = state,
                reading = reading,
                layers = layers,
                mediaBaseUrl = "",
                framed = emptySet(),
                late = late,
                active = true,
                paused = layers.controls,
                position = { 21.0 },
                offersMenu = true,
                rail = null,
                onBackStep = {},
                onTurn = {},
                onRetry = {},
                actions = ClipActions({}, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}),
                offset = { 0f },
                stage = {},
                pages = { modifier, page -> Box(modifier) { page(state.page) } },
                panel = { _, _ -> },
            )
        }
    }

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsPreview() = PreviewOf(ClipsState(listOf(shownClip)))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsPausedVietnamesePreview() = CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
    PreviewOf(
        ClipsState(listOf(shownClip.copy(saved = true, followed = true, reaction = ClipReaction.Like))),
        TvClipLayers(controls = true),
        reading = ClipReading(subtitleLanguage = "vi", cues = listOf(SubtitleCue(0.0, 58.0, "Ánh sáng xanh bị tán xạ nhiều nhất"))),
    )
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsWidePreview() = PreviewOf(ClipsState(listOf(shownClip.copy(aspect = 16f / 9f))), TvClipLayers(controls = true))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsLatePreview() = PreviewOf(ClipsState(listOf(shownClip)), late = true)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsLoadingPreview() = PreviewOf(ClipsState())

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsAllSeenPreview() = PreviewOf(ClipsState(end = ClipsEnd.AllSeen))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvClipsUnreachablePreview() = PreviewOf(ClipsState(end = ClipsEnd.Unreachable))
