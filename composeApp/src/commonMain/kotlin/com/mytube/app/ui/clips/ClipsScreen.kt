package com.mytube.app.ui.clips

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.player.ClipDeck
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.ClipPlayersFactory
import com.mytube.app.domain.player.DeckClip
import com.mytube.app.domain.player.Narrator
import com.mytube.app.domain.player.clipScale
import com.mytube.app.domain.player.mayFillTheScreen
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.CONTROLS_FADE_MILLIS
import com.mytube.app.ui.watch.KeepScreenOn
import com.mytube.app.ui.watch.PictureFill
import com.mytube.app.ui.watch.PlayIcon
import com.mytube.app.ui.watch.SeekRippleOverlay
import com.mytube.app.ui.watch.SubtitleOverlay
import com.mytube.app.ui.watch.pinchToFill
import com.mytube.app.ui.watch.rememberSeekTaps
import com.mytube.app.ui.watch.rememberShare
import com.mytube.app.ui.watch.seekTaps
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

internal fun clipUrl(baseUrl: String, clip: Clip, what: String) = "${baseUrl.trimEnd('/')}/api/clips/${clip.id}/$what"

/** The clip's own first frame, cut by the server. */
internal fun coverUrl(baseUrl: String, clip: Clip) = clipUrl(baseUrl, clip, "cover")

private fun deckClip(baseUrl: String, clip: Clip) =
    DeckClip(clip.id, clipUrl(baseUrl, clip, "file"))

/**
 * Short clips, one to a screen, a swipe apart, each round and round until it
 * is swiped away.
 *
 * The players exist only once this is at rest on the screen ([active] for the
 * first time) and go when a video takes the picture ([videoOpen]) or this
 * leaves: built as the tab was still arriving, they would cost the swipe.
 */
@Composable
fun ClipsScreen(
    /** Tells its glass from that of another of these composed under it. */
    name: String,
    viewModel: ClipsViewModel,
    playersFactory: ClipPlayersFactory,
    mediaBaseUrl: String,
    active: Boolean,
    videoOpen: Boolean,
    /** What of the screen's foot is the tab bar's. */
    bottomInset: Dp,
    /** The rows of the menu in its corner; none draws no menu. */
    menu: List<MenuAction>,
    /** Told when nothing but the clip is on the screen, and when there is again. */
    onBare: (Boolean) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reading by viewModel.reading.collectAsStateWithLifecycle()
    // Not rememberPagerState, which outlives the process: the clips it counted do not.
    val pager = remember(viewModel) { PagerState(currentPage = state.page) { state.clips.size + 1 } }
    val paging = clipPaging(pager)
    val scope = rememberCoroutineScope()
    var paused by remember { mutableStateOf(false) }
    var framed by remember { mutableStateOf(emptySet<String>()) }
    var players by remember { mutableStateOf<ClipPlayers?>(null) }
    var playing by remember { mutableStateOf<ClipDeck?>(null) }
    val slop = with(LocalDensity.current) { 12.dp.toPx() }
    val chrome = remember(viewModel, slop) { ClipChrome(slop) }
    val fills by viewModel.fills.collectAsStateWithLifecycle()
    val fill = remember(viewModel) { PictureFill(fills, scope) }
    LaunchedEffect(fill, fills) { fill.set(fills) }

    LifecycleStartEffect(viewModel, active) {
        viewModel.setShowing(active)
        onStopOrDispose { viewModel.setShowing(false) }
    }
    val dealt = remember(state.clips, mediaBaseUrl) { state.clips.map { deckClip(mediaBaseUrl, it) } }
    LaunchedEffect(active, videoOpen) {
        if (videoOpen) players = null else if (active && players == null) players = playersFactory.create()
    }

    players?.let { current ->
        val deck = remember(current) {
            ClipDeck(
                pictures = current.pictures,
                scope = scope,
                onGivenUp = { page -> scope.launch { paging.goTo(page + 1) } },
            )
        }
        val narrator = remember(deck) { Narrator(current.narrationHost(deck), scope) }
        DisposableEffect(deck) {
            playing = deck
            current.onSilenced = { paused = true }
            onDispose {
                playing = null
                narrator.release()
                deck.close()
                current.release()
                framed = emptySet()
            }
        }
        LaunchedEffect(deck) { deck.framed.collect { framed = it } }
        LaunchedEffect(deck, dealt) {
            deck.deal(dealt)
            if (!pager.isScrollInProgress) deck.openNeighbours()
        }
        LaunchedEffect(deck) {
            snapshotFlow { paging.heading }.collect { page ->
                // Before the deck turns: it puts back the volume of the clip it spoke over.
                narrator.setClips(emptyList())
                val watched = deck.watchedSeconds
                paused = false
                deck.turnTo(page)
                // What is said of a clip a frame after its picture: in one, they
                // take three frames' time with the controls up.
                withFrameNanos {}
                viewModel.turnTo(page, watched)
            }
        }
        LaunchedEffect(narrator) {
            viewModel.reading.collect {
                narrator.setLevels(it.voiceLevel, it.duckLevel)
                narrator.setClips(it.lines)
            }
        }
        LaunchedEffect(deck) {
            snapshotFlow { paging.arriving }.collect { arriving -> if (arriving) deck.openNext() }
        }
        LaunchedEffect(deck) {
            snapshotFlow { pager.isScrollInProgress }.collect { moving -> if (!moving) deck.openNeighbours() }
        }
        // By the lifecycle, not by a state it sets: composition stops with the app on iOS.
        LifecycleStartEffect(deck, active, paused) {
            val play = active && !paused
            if (play && !current.takeSound()) paused = true else deck.setPlaying(play)
            onStopOrDispose {
                deck.setPlaying(false)
                current.leaveSound()
                viewModel.leave(deck.watchedSeconds)
            }
        }
    }
    KeepScreenOn(active && !paused && state.current != null)

    LaunchedEffect(chrome) {
        var from = paging.heading
        launch {
            paging.finger.interactions.collect {
                if (it is DragInteraction.Start) {
                    from = paging.heading
                    chrome.grabbed()
                }
            }
        }
        snapshotFlow { pager.isScrollInProgress }.collect { moving -> if (!moving) chrome.rested(paging.heading != from) }
    }
    LaunchedEffect(chrome, active) { if (active) chrome.show(true) }
    val current = state.current?.id
    val drawn = current in framed
    var late by remember(current, drawn) { mutableStateOf(false) }
    LaunchedEffect(current, drawn) {
        if (drawn) return@LaunchedEffect
        delay(LATE_MILLIS.milliseconds)
        late = true
    }
    val still = paused || late || current == null
    LaunchedEffect(chrome, still) { chrome.stand(still) }
    val tell by rememberUpdatedState(onBare)
    LaunchedEffect(chrome) { snapshotFlow { chrome.shown }.collect { tell(!it) } }

    val share = rememberShare()
    val position = { playing?.positionSeconds ?: 0.0 }
    ClipsContent(
        name = name,
        state = state,
        reading = reading,
        chrome = chrome,
        mediaBaseUrl = mediaBaseUrl,
        framed = framed,
        fill = fill,
        mayPinch = { !pager.isScrollInProgress },
        active = active,
        paused = paused,
        position = position,
        menu = menu,
        bottomInset = bottomInset,
        turns = Modifier.nestedScroll(chrome).turnsClips(pager, paging),
        offset = { state.page - pager.currentPage - pager.currentPageOffsetFraction },
        stage = { zoom, modifier ->
            players?.let { ClipStage(it, { pager.currentPage + pager.currentPageOffsetFraction }, zoom, modifier) }
        },
        pages = { modifier, page ->
            VerticalPager(
                state = pager,
                modifier = modifier,
                beyondViewportPageCount = 1,
                userScrollEnabled = false,
                // No key: the list only grows, and by one the last page would be
                // followed down it as clips arrive in its place.
            ) { page(it) }
        },
        onRetry = viewModel::retry,
        actions = ClipActions(
            onPlayPause = { paused = !paused },
            onFill = viewModel::keepFill,
            onSeek = { playing?.seekTo(it) },
            onReact = { clip, reaction ->
                viewModel.react(clip, reaction)
                if (reaction == ClipReaction.Dislike) scope.launch { paging.goTo(paging.heading + 1) }
            },
            onSave = { viewModel.save(it, !it.saved) },
            onFollow = { viewModel.follow(it, !it.followed) },
            onShare = { share(it.originalUrl) },
            onNarrate = viewModel::toggleNarration,
            onSubtitles = viewModel::chooseSubtitles,
            onStyle = viewModel::chooseStyle,
        ),
    )
}

/** How long a clip may be without its picture before the screen says so. */
private const val LATE_MILLIS = 2_000L

/** What a double tap on either side of a clip moves it by; a video, longer, by twice this. */
private const val STEP_SECONDS = 5.0

/** Where a clip's subtitles stand, clear of the time and the seek line whether or not those are up. */
private val SUBTITLES_LIFT = 76.dp

@Composable
internal fun ClipsContent(
    name: String,
    state: ClipsState,
    reading: ClipReading,
    chrome: ClipChrome,
    mediaBaseUrl: String,
    framed: Set<String>,
    fill: PictureFill,
    /** Not while the clips are being turned: a second finger then is no pinch. */
    mayPinch: () -> Boolean,
    active: Boolean,
    paused: Boolean,
    position: () -> Double,
    menu: List<MenuAction>,
    bottomInset: Dp,
    /** Turns the clips by a finger on what this is put on. */
    turns: Modifier,
    /** How far below the screen the current clip is, in screens. */
    offset: () -> Float,
    stage: @Composable (zoom: (page: Int) -> Float, Modifier) -> Unit,
    pages: @Composable (Modifier, @Composable (Int) -> Unit) -> Unit,
    onRetry: () -> Unit,
    actions: ClipActions,
) {
    val taps = rememberSeekTaps()
    val length by rememberUpdatedState(state.current?.durationSeconds ?: 0.0)
    var screen by remember { mutableStateOf(IntSize.Zero) }
    val clips by rememberUpdatedState(state.clips)
    val zoom: (Int) -> Float = remember(fill) {
        { page ->
            val filled = fill.fraction
            val screenAspect = if (screen.height > 0) screen.width.toFloat() / screen.height else 0f
            clipScale(clips.getOrNull(page)?.aspect ?: 0f, screenAspect, filled)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { screen = it }
            .background(Color.Black)
            .then(turns)
            .seekTaps(
                taps,
                step = STEP_SECONDS,
                onToggle = { if (state.current != null) chrome.toggle() },
                // As in the player: the controls stay as they are under a finger still tapping.
                onJump = {
                    chrome.touched()
                    actions.onSeek((position() + it).coerceIn(0.0, length))
                },
            )
            .pinchToFill(
                fill,
                mayPinch = mayPinch,
                fills = { state.current?.let { mayFillTheScreen(it.aspect) } == true },
                onFilled = actions.onFill,
            ),
    ) {
        stage(zoom, Modifier.fillMaxSize())
        pages(Modifier.fillMaxSize()) { page ->
            val clip = state.clips.getOrNull(page)
            if (clip == null) EndPage(state.end, onRetry) else {
                Cover(coverUrl(mediaBaseUrl, clip), shown = clip.id !in framed) { zoom(page) }
                AvatarAhead(mediaBaseUrl, clip)
            }
        }
        SeekRippleOverlay(taps.ripple, Modifier.matchParentSize())
        PausedMark(state.current != null && paused, Modifier.align(Alignment.Center))
        // Not during a run of double taps, whose next may land in the middle.
        if (state.current != null && !taps.ripple.visible) {
            PlayPauseZone(paused, actions.onPlayPause, Modifier.align(Alignment.Center))
        }
        state.current?.let { clip ->
            ClipWords(
                clip.id, reading.cues, active, position,
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomInset + SUBTITLES_LIFT)
                    // With its picture, as that is dragged away.
                    .graphicsLayer { translationY = offset() * screen.height },
            )
        }
        ClipControls(
            name = name,
            chrome = chrome,
            clip = state.current,
            reading = reading,
            mediaBaseUrl = mediaBaseUrl,
            active = active,
            position = position,
            menu = menu,
            bottomInset = bottomInset,
            actions = actions,
        )
    }
}

/**
 * The middle of the screen: a tap pauses the clip or plays it, where one to
 * either side brings the controls or puts them away.
 */
@Composable
private fun PlayPauseZone(paused: Boolean, onPlayPause: () -> Unit, modifier: Modifier) {
    val strings = LocalStrings.current
    Box(
        modifier
            .fillMaxWidth(1f / 3f)
            .fillMaxHeight(0.5f)
            .semantics { contentDescription = if (paused) strings.play else strings.pause }
            // press-guard: the picture itself, with nothing painted to bloom.
            // haptic-guard: the clip stopping under the finger says it, as a tap for the controls does.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onPlayPause,
            ),
    )
}

/** What says a clip was stopped, by a tap or by a call: a mark, and no button. */
@Composable
private fun PausedMark(shown: Boolean, modifier: Modifier) {
    val seen by animateFloatAsState(if (shown) 1f else 0f, tween(CONTROLS_FADE_MILLIS), label = "paused")
    Box(modifier.graphicsLayer { alpha = seen }, contentAlignment = Alignment.Center) {
        // Its own shadow, or it is lost over a white picture.
        Icon(PlayIcon, contentDescription = null, tint = Color.Black.copy(alpha = 0.25f), modifier = Modifier.size(84.dp))
        Icon(PlayIcon, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(76.dp))
    }
}

/** A clip's first frame, until its picture has one of its own, and as large as that is. */
@Composable
private fun Cover(url: String, shown: Boolean, zoom: () -> Float) = AsyncImage(
    model = url,
    contentDescription = null,
    contentScale = ContentScale.Fit,
    modifier = Modifier
        .fillMaxSize()
        .clipToBounds()
        .graphicsLayer {
            scaleX = zoom()
            scaleY = scaleX
            // Kept composed: taken away and put back it would be read again.
            alpha = if (shown) 1f else 0f
        },
)

@Composable
private fun ClipWords(clipId: String, cues: List<SubtitleCue>, active: Boolean, position: () -> Double, modifier: Modifier) {
    if (cues.isEmpty()) return
    val place by rememberPlace(clipId, follows = active, position)
    SubtitleOverlay(cues, place, modifier)
}

@Composable
private fun EndPage(end: ClipsEnd, onRetry: () -> Unit) {
    val strings = LocalStrings.current
    Column(
        Modifier.fillMaxSize().background(Color.Black).padding(Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.md, Alignment.CenterVertically),
    ) {
        if (end == ClipsEnd.Asking || end == ClipsEnd.AllSeen) {
            CircularProgressIndicator(color = Tokens.text, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        Text(
            text = when (end) {
                ClipsEnd.Asking -> strings.clipsAsking
                ClipsEnd.AllSeen -> strings.clipsAllSeen
                ClipsEnd.ThatIsAll -> strings.clipsThatIsAll
                ClipsEnd.Unreachable -> strings.couldNotReach
            },
            color = Tokens.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        if (end == ClipsEnd.AllSeen) {
            Text(strings.clipsAllSeenDetail, color = Tokens.text2, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        if (end == ClipsEnd.Unreachable) GlassButton(strings.tryAgain, onRetry)
    }
}

private val previewClip = Clip(
    id = "7",
    handle = "kenhkhoahoc",
    channelName = "Kênh Khoa Học",
    text = "Vì sao bầu trời màu xanh? Câu trả lời ngắn trong một phút #khoahoc #khampha",
    aspect = 9f / 16f,
    durationSeconds = 58.0,
    likes = 128_400,
    captions = ClipCaptions.Spoken("en", "clip-7", "/7.en.vtt", "/7.vi-mt.vtt"),
)

@Composable
private fun PreviewOf(state: ClipsState, paused: Boolean = false, reading: ClipReading = ClipReading()) = MytubeTheme {
    val scope = rememberCoroutineScope()
    ClipsContent(
        name = "preview",
        state = state,
        reading = reading,
        chrome = remember { ClipChrome(slop = 1f) },
        mediaBaseUrl = "",
        framed = emptySet(),
        fill = remember(scope) { PictureFill(filled = true, scope) },
        mayPinch = { true },
        active = true,
        paused = paused,
        position = { 21.0 },
        menu = clipsMenu(LocalStrings.current, {}, {}, {}, {}),
        bottomInset = 64.dp,
        turns = Modifier,
        offset = { 0f },
        stage = { _, _ -> },
        pages = { modifier, page -> Box(modifier) { page(state.page) } },
        onRetry = {},
        actions = ClipActions({}, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}),
    )
}

@Preview
@Composable
private fun ClipsPreview() = PreviewOf(ClipsState(listOf(previewClip)))

@Preview
@Composable
private fun ClipsWithNobodySpeakingPreview() = PreviewOf(ClipsState(listOf(previewClip.copy(captions = ClipCaptions.None))))

@Preview
@Composable
private fun ClipsPausedVietnamesePreview() =
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        PreviewOf(
            ClipsState(listOf(previewClip.copy(saved = true, followed = true, reaction = ClipReaction.Like))),
            paused = true,
            reading = ClipReading(subtitleLanguage = "vi", cues = listOf(SubtitleCue(0.0, 58.0, "Ánh sáng xanh bị tán xạ nhiều nhất"))),
        )
    }

@Preview
@Composable
private fun ClipsLoadingPreview() = PreviewOf(ClipsState())

@Preview
@Composable
private fun ClipsAllSeenPreview() = PreviewOf(ClipsState(end = ClipsEnd.AllSeen))

@Preview
@Composable
private fun ClipsUnreachablePreview() = PreviewOf(ClipsState(end = ClipsEnd.Unreachable))
