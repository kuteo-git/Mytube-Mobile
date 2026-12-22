package com.mytube.app.ui.watch

import com.mytube.app.ui.queue.QueueDrag
import com.mytube.app.domain.model.FilmQuality
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import com.mytube.app.domain.model.StoryboardState
import com.mytube.app.ui.agent.MomentActions
import com.mytube.app.ui.agent.VideoAgentPane
import com.mytube.app.ui.agent.VideoAgentPanel
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import com.mytube.app.ui.home.formatDuration
import com.mytube.app.ui.shell.pressableCard
import com.mytube.app.ui.shell.rememberSelectionTick
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.border
import com.mytube.app.domain.model.VideoChapter
import com.mytube.app.domain.model.chapterAt
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.mytube.app.ui.films.LocalFilmDelete
import com.mytube.app.ui.shell.BackdropRecordings
import com.mohamedrejeb.calf.ui.progress.AdaptiveCircularProgressIndicator
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.Reaction
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.ui.home.ChannelAvatar
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.VideoCard
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.home.todayISO
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.edgeSwipeIsBack
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.LocalEffects
import com.mytube.app.ui.shell.LocalGlassVisible
import com.mytube.app.ui.shell.LocalPictureBackdrop
import com.mytube.app.ui.shell.WatchSkeleton
import com.mytube.app.ui.shell.on
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * How much faster the page under the picture fades than the finger moves.
 *
 * 2.2, so it is gone by 45% of the journey — which is where the picture has
 * narrowed enough for the miniplayer's own title to take over. Chosen from where
 * the two need to hand over, not tuned by eye.
 */
private const val CONTENT_FADE_RATE = 2.2f

/**
 * How much of the page under the picture shows at [drag] of the way to the
 * miniplayer. The agent's panel stands on the page and fades with it: drawn
 * beside the page rather than in it, it once stayed whole while the page went.
 */
internal fun pageFade(drag: Float): Float = (1f - drag * CONTENT_FADE_RATE).coerceAtLeast(0f)

/** How long a released pinch takes to carry the picture to fit or fill. */
private const val FILL_SETTLE_MILLIS = 250

/** How long a turn asked for may take before the sideways layout is drawn anyway. */
private const val TURN_WAIT_MILLIS = 1000L

/**
 * How much faster the controls over the picture fade than the finger moves.
 *
 * 6, so they are gone within a sixth of the drag — near enough to instant that
 * the gesture reads as "the video is being put away", while still a fade rather
 * than a disappearance.
 */
private const val OVERLAY_FADE_RATE = 6f

/**
 * The watch screen while a speaker plays the song: the speaker's controls where
 * the player is, its queue where up next is. Its volume is the phone's own
 * buttons (`FollowVolume`), as a Cast app's is. The rest — the description, the comments — is the song's page as ever.
 */
class WatchCast(
    /** The song's picture, where the video is: it shrinks with the drag as the video does. */
    val artwork: @Composable () -> Unit,
    /** The speaker's controls over it: they fade with the drag as the player's do. */
    val stage: @Composable () -> Unit,
    /** Given the screen's list, which it scrolls while a row is dragged near an edge. */
    val queue: LazyListScope.(LazyListState) -> Unit,
)

@Composable
fun WatchScreen(
    viewModel: WatchViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    /**
     * Open a video by *advancing* to it, which starts it at the beginning.
     *
     * Distinct from [onOpenVideo] deliberately: advancing means "play me the
     * next thing", and dropping somebody into the middle of a track they did
     * not pick reads as a glitch.
     */
    onAdvanceTo: (String) -> Unit,
    /**
     * Go back to the video watched before this one.
     *
     * The trail lives above this screen, in the app: it is a fact about the
     * sitting rather than about one video, and a ViewModel rebuilt for every
     * video could not hold it.
     */
    onPlayPrevious: () -> Unit,
    hasPrevious: Boolean,
    onOpenChannel: (String) -> Unit,
    /**
     * Opens the sheet asking which collections this video belongs in.
     *
     * The Save pill used to write the pinned bit directly. It now asks the
     * question that bit was standing in for; the sheet lives in `App.kt`
     * because six screens open the same one.
     */
    onSaveToPlaylist: (saved: Boolean) -> Unit,
    /**
     * Plays this video on a speaker in the house, or null when no speaker is
     * answering: a null draws no button. Left out for a broadcast below, which
     * has no end for a speaker to play to.
     */
    onCast: (() -> Unit)?,
    /** A speaker is playing; the cast item is drawn lit. */
    casting: Boolean,
    /** What a speaker playing this sitting puts in place of the player, or null. */
    cast: WatchCast?,
    /** The device's equaliser is on; read only with [onToggleEqualizer]. */
    equalizer: Boolean,
    /**
     * Switches the equaliser, or null where this device has none (Android, the
     * TV): a null draws no row. Its curve is set in Settings → Sound.
     */
    onToggleEqualizer: (() -> Unit)?,
    /** The agent asked about this video; null (switched off) draws no pill and no panel. */
    videoAgent: VideoAgentPane?,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    WatchContent(
        state = state,
        videoAgent = videoAgent,
        equalizer = equalizer,
        onToggleEqualizer = onToggleEqualizer,
        onCast = onCast,
        casting = casting,
        cast = cast,
        player = viewModel.player,
        mediaBaseUrl = mediaBaseUrl,
        onBack = onBack,
        onPlayPause = viewModel::playPause,
        onSeek = viewModel::seekTo,
        onSkip = viewModel::skip,
        onRetry = viewModel::retry,
        onReact = viewModel::react,
        // The pill carries the pinned bit outward rather than the sheet asking
        // for it: the screen already has it, and a request for a fact in hand
        // is a slower sheet for nothing.
        onToggleSaved = {
            onSaveToPlaylist((state as? WatchState.Playing)?.video?.saved == true)
        },
        onToggleSubscribed = viewModel::toggleSubscribed,
        onPickFilmQuality = viewModel::pickFilmQuality,
        onPickFilmAudio = viewModel::pickFilmAudio,
        onSetFilmWatched = viewModel::setFilmWatched,
        onToggleNarration = viewModel::toggleNarration,
        onChooseTranslationStyle = viewModel::chooseTranslationStyle,
        onTranslationMenu = viewModel::refreshTranslation,
        onToggleAutoplay = viewModel::toggleAutoplay,
        onSelectSubtitles = viewModel::selectSubtitles,
        // The ViewModel decides what next is, because the answer depends on the
        // list this video was opened from — see `WatchViewModel.nextId`. The
        // screen used to take the rail's first entry, which was wrong the moment
        // a channel page sorted by Popular played through.
        onPlayNext = {
            val next = (state as? WatchState.Playing)?.nextId.orEmpty()
            if (next.isNotEmpty()) onAdvanceTo(next)
        },
        onPlayPrevious = onPlayPrevious,
        hasPrevious = hasPrevious,
        onToggleRail = viewModel::toggleRail,
        onFilterRail = viewModel::filterRail,
        onMoreUpNext = viewModel::loadMoreUpNext,
        onMoveUpNext = viewModel::moveUpNext,
        onRemoveUpNext = viewModel::removeUpNext,
        onLoadComments = viewModel::loadComments,
        onMoreComments = viewModel::loadMoreComments,
        onOpenVideo = onOpenVideo,
        onOpenChannel = onOpenChannel,
    )
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun WatchContent(
    state: WatchState,
    /** The agent asked about this video; null draws no pill and no panel. */
    videoAgent: VideoAgentPane?,
    equalizer: Boolean,
    onToggleEqualizer: (() -> Unit)?,
    player: VideoPlayer?,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Double) -> Unit,
    onSkip: (Double) -> Unit,
    onRetry: () -> Unit,
    onReact: (Reaction) -> Unit,
    onToggleSaved: () -> Unit,
    onToggleSubscribed: () -> Unit,
    onPickFilmQuality: (FilmQuality) -> Unit,
    onPickFilmAudio: (position: Int) -> Unit,
    onSetFilmWatched: (Boolean) -> Unit,
    onToggleNarration: () -> Unit,
    onChooseTranslationStyle: (TranslationStyle) -> Unit,
    onTranslationMenu: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onSelectSubtitles: (String) -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    /** Whether anything was watched before this in the current sitting. */
    hasPrevious: Boolean,
    onToggleRail: () -> Unit,
    onFilterRail: (Boolean) -> Unit,
    /** The rail has been scrolled to its end: its next page, if it has one. */
    onMoreUpNext: () -> Unit,
    /** A row of up next dragged to another place; autoplay follows. */
    onMoveUpNext: (from: Int, to: Int) -> Unit,
    /** A row of up next taken away, for this video. */
    onRemoveUpNext: (Int) -> Unit,
    /** Asked once, when the comments section is opened for the first time. */
    onLoadComments: () -> Unit,
    onMoreComments: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    /** Plays on a speaker; null draws no button. */
    onCast: (() -> Unit)?,
    casting: Boolean,
    cast: WatchCast? = null,
) {
    val strings = LocalStrings.current
    val askFilmDelete = LocalFilmDelete.current
    // Today, so the rail's "New" badge can be decided without a clock inside a
    // pure function. Read once per composition rather than per row.
    val today = remember { todayISO() }
    // What the window is asked for, and what the screen draws: they differ
    // while the window turns. See `turningLayout`.
    var asked by remember { mutableStateOf(Fullscreen.Off) }
    var screenWide by remember { mutableStateOf(false) }
    var turnWaited by remember { mutableStateOf(false) }
    LaunchedEffect(asked) {
        turnWaited = false
        if (asked == Fullscreen.Landscape) {
            delay(TURN_WAIT_MILLIS)
            turnWaited = true
        }
    }
    val fullscreen = turningLayout(asked, screenWide, turnWaited)
    // The page under the picture, as last laid out beside it: upright
    // fullscreen keeps it composed at this height.
    var pageHeightPx by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // A pull starts only over a video playing here: a speaker's song has no
    // picture to carry, and a page still loading has nothing to carry it to.
    val pullEnabled by rememberUpdatedState(state is WatchState.Playing && player != null && cast == null)
    val flingPx = with(LocalDensity.current) { PULL_FLING.toPx() }
    val leavePx = with(LocalDensity.current) { LEAVE_DRAG.toPx() }
    val pull = remember(flingPx) {
        FullscreenPull(enabled = { pullEnabled }, flingVelocity = flingPx) { commit ->
            scope.launch {
                settle(commit)
                if (commit) {
                    asked = Fullscreen.Portrait
                    reset()
                }
            }
        }
    }
    // Read in composition only for when a pull starts and ends; every frame in
    // between is read in drawing, where it costs no recomposition.
    val pulling by remember { derivedStateOf { pull.offset > 0f } }
    // Leaving upright fullscreen is the pull played backwards: the page is laid
    // out again with the picture still in the middle, and carried back up.
    val leaveFullscreen: () -> Unit = {
        if (fullscreen == Fullscreen.Portrait) {
            pull.atCentre()
            scope.launch { pull.settle(commit = false) }
        }
        asked = Fullscreen.Off
    }
    // Whether the picture has been pinched out to cover the whole screen.
    //
    // A fact about this sitting rather than a device preference. The three that
    // are preferences — subtitles, narration, autoplay — are answers somebody
    // gives once and means for every video; this one is about *this* film on
    // *this* phone held sideways, and a 2.39:1 film cropped to a handset throws
    // away a third of every shot. Remembering it would mean a choice made for
    // one video quietly cutting the edges off the next.
    var zoomedToFill by remember { mutableStateOf(false) }
    // And it is given back on the way out of fullscreen, in one place.
    //
    // Two call sites leave fullscreen — the chevron and the back arrow — and
    // resetting at each is the shape of fault this charter has paid for
    // repeatedly: the second one forgets. Keyed on the state itself, so
    // whatever turns fullscreen off, this follows.
    // How far the picture fills the screen sideways: under the fingers while
    // they pinch, then carried to where the pinch settled.
    val landscapeFill = remember { Animatable(0f) }
    LaunchedEffect(fullscreen) {
        if (fullscreen != Fullscreen.Landscape) {
            zoomedToFill = false
            landscapeFill.snapTo(0f)
        }
    }
    var settingsOpen by remember { mutableStateOf(false) }
    val videoId = (state as? WatchState.Playing)?.video?.id.orEmpty()
    val agentOpen = videoAgent?.open == true && state is WatchState.Playing
    // The pane's, so a time seeks the speaker while one plays the video.
    val seekFor by rememberUpdatedState(videoAgent?.seek ?: { seconds: Int -> onSeek(seconds.toDouble()) })
    val goToMoment: (Int) -> Unit = remember { { seconds -> seekFor(seconds) } }
    LaunchedEffect(videoAgent?.seeks) { videoAgent?.seeks?.collect { goToMoment(it) } }
    // The chapters the gateway kept for this video (or read from its
    // description); only with the agent switched on, which is what writes them.
    val chapters = videoAgent?.state?.guide?.chapters.orEmpty()
    // Where the finger is on the seek bar, or -1: written by the controls,
    // read by them and by the reflection. Never read here, or every frame of
    // a scrub would recompose the whole page.
    val scrub = remember(videoId) { mutableFloatStateOf(-1f) }
    // What the controls over the picture blur: the frame itself, or the song's
    // artwork at a speaker. Here rather than in the picture's box because the
    // reflection under it draws the same recording.
    // Not recorded with effects off: no pictureGlass samples it and no
    // reflection draws it.
    val picture = rememberPictureBackdrop().takeIf { LocalEffects.current.on }

    // Which comments have their replies showing.
    //
    // Here rather than inside the row, because the comments are one item each
    // and an item scrolled off the screen is disposed — unfolding a thread, then
    // scrolling past it and back, would find it folded again. Keyed on the
    // video, so the answers belong to the video they were opened on; and
    // `rememberSaveable`, so a turn of the phone does not fold them either.
    var expandedReplies by rememberSaveable(
        videoId,
        saver = listSaver<MutableState<Set<String>>, String>(
            save = { it.value.toList() },
            restore = { mutableStateOf(it.toSet()) },
        ),
    ) { mutableStateOf(emptySet()) }

    // Folded when the video opens, and nothing is fetched until it is not: the
    // gateway sends no comment count with a video, so there is no number to show
    // in the heading and no reason to ask for two thousand rows nobody has
    // scrolled to.
    var commentsOpen by rememberSaveable(videoId) { mutableStateOf(false) }

    // Here rather than inside `DescriptionBox`, for the reason the two lines
    // above are here: that box is an item of the list below, and a `remember`
    // in a lazy item dies when the item scrolls out of the viewport.
    var descriptionOpen by rememberSaveable(videoId) { mutableStateOf(false) }
    // The season an episode's list shows, once another is picked; zero until
    // then, which shows the one playing.
    var filmSeason by rememberSaveable(videoId) { mutableIntStateOf(0) }

    // Hoisted, and keyed on the video: without a key this state outlives the
    // video it belongs to, and opening another one from the rail drops the
    // viewer into the middle of the previous video's comments. It is hoisted
    // rather than left inside the list because [holdPosition] has to read it.
    val listState = rememberSaveable(videoId, saver = LazyListState.Saver) { LazyListState() }

    // Where the list is to come back to after the content under it shrinks.
    //
    // Switching the rail's channel replaces its rows with a skeleton in a single
    // frame, and a `LazyColumn` answers a page that suddenly got shorter by
    // clamping its scroll — so the chip that was just pressed jumps up the
    // screen. Recording a position and restoring it is the whole fix.
    //
    // Only that one press needs it. Everything else that shrinks this page now
    // shrinks over several frames, which the list follows on its own.
    var anchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(anchor) {
        val (index, offset) = anchor ?: return@LaunchedEffect
        // Two frames: the first is the recomposition that removes the rows, the
        // second is the layout pass that clamps the scroll. Restoring before
        // that pass is restoring something it is about to undo.
        withFrameNanos {}
        withFrameNanos {}
        listState.scrollToItem(index, offset)
        anchor = null
    }
    // How far through the drag-to-miniplayer gesture this screen is, and how
    // many pixels the picture has to cross to reach the bar.
    val drag = LocalDragProgress.current
    val travel = LocalDragTravel.current
    // Where the picture has to arrive across the screen, in this layer's own
    // pixels. Measured rather than assumed — see the picture's modifier below.
    val density = LocalDensity.current
    var pictureBoxWidth by remember { mutableStateOf(0f) }
    val miniThumbWidthPx = with(density) { MINI_THUMB_HEIGHT.toPx() }
    // The window is inset from the capsule's top edge, and `travel` ends at that
    // edge. Without this the picture stopped a thumb's padding short of the
    // circle it was heading for and jumped the last 8dp in one frame.
    val miniThumbTopPx = with(density) { MINI_THUMB_PAD.toPx() }
    val miniThumbLeftPx = with(density) { MINI_THUMB_LEFT.toPx() }
    val miniThumbFraction =
        if (pictureBoxWidth > 0f) (miniThumbWidthPx / pictureBoxWidth).coerceIn(0f, 1f) else 0.3f
    var screenHeight by remember { mutableStateOf(0f) }
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    SideEffect { pull.distance = pullDistance(screenHeight, pictureBoxWidth * 9f / 16f, statusTop) }

    val openShare = rememberShare()
    // The id, not the state: a lambda that captured the state was a new one on
    // every tick, and the action row it is handed could never skip.
    val shareId = (state as? WatchState.Playing)?.video?.id.orEmpty()
    val share: () -> Unit = {
        if (shareId.isNotEmpty()) openShare("https://www.youtube.com/watch?v=$shareId")
    }

    // Read by the root's drag, which outlives every recomposition of this screen.
    val fullscreenNow by rememberUpdatedState(fullscreen)

    // Told the platform as state, not as an event: a screen disposed while
    // fullscreen must not leave the phone sideways with no system bars.
    ApplyFullscreen(asked)
    // Back leaves fullscreen before it leaves the video, as the chevron does.
    // Local, the way a sheet's is: fullscreen is a state of this screen, not a place.
    BackHandler(fullscreen.on && !edgeSwipeIsBack) { leaveFullscreen() }

    // A video nobody is touching is still being watched.
    //
    // Neither platform can tell that the picture is moving, so the display
    // timeout fires over a film somebody is half an hour into. Playing rather
    // than open, and only here rather than under the miniplayer too — the
    // reasons are on [KeepScreenOn], where somebody changing this would look.
    KeepScreenOn((state as? WatchState.Playing)?.playback?.isPlaying == true)

    // What the settings sheet blurs.
    //
    // Its own state, not the shell's `LocalHaze`. That one is registered on the
    // tab content, and the watch screen is a sibling drawn *over* it — a sheet
    // reading it would frost the feed hiding behind this page rather than the
    // page itself. Everything above the sheet in this screen is inside it.
    val sheetBackdrop = rememberLayerBackdrop {
        BackdropRecordings.recorded()
        drawRect(Tokens.bg)
        drawContent()
    }

    // A Box, so the sheet can be a full-screen overlay of this screen.
    //
    // It was a `ModalBottomSheet`, which portals to the window and therefore sat
    // over the picture even in fullscreen, wherever it happened to be written.
    // In the scene it has to be a sibling of the whole page and drawn last, or
    // it opens underneath the thing it belongs to.
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged {
                screenHeight = it.height.toFloat()
                screenWide = it.width > it.height
            }
            // Upright, a drag up brings the page back under the finger, as on
            // YouTube, and a drag down carries the picture off it with the
            // page showing through, as iOS's own player does. See
            // `fullscreenDrag`.
            .fullscreenDrag(
                active = { fullscreenNow == Fullscreen.Portrait },
                onStart = {
                    pull.startDrag()
                    asked = Fullscreen.Off
                },
                onDrag = { pull.dragBy(it) },
                onEnd = { velocity ->
                    val home = pull.returnsHome(velocity, leavePx)
                    scope.launch {
                        pull.letGo(home)
                        if (!home) asked = Fullscreen.Portrait
                        pull.reset()
                    }
                },
            ),
    ) {
    Column(
        Modifier
            .fillMaxSize()
            // No ground of its own: `WatchLayer` draws the page's, black.
            .layerBackdrop(sheetBackdrop),
    ) {
        // No status-bar gap in fullscreen — there is no status bar, and the gap
        // would be a black band where the picture should be.
        if (!fullscreen.on) {
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars),
            )
        }

        // Two boxes, and the outer one never changes size.
        //
        // That separation is the fix for a plain fault: the picture shrank by
        // *layout*, so the space it gave up was taken by whatever was below it
        // — the title and the channel row slid up under the video as it was
        // being dragged away, and ended up printed across it. The outer box
        // holds the full 16:9 slot open for the whole gesture, so nothing under
        // the picture moves at all; the inner one is what actually shrinks and
        // travels.
        //
        // The inner box resizes for real rather than being scaled by a
        // `graphicsLayer`. On iOS the surface is a `UIKitView`, and a scaled
        // interop layer is not a resized one — the video would be drawn at the
        // wrong size inside a correctly sized frame. Only `translationY` is a
        // transform, and it moves the whole thing without re-laying anything out
        // on the frames where that would be felt.
        Box(
            if (fullscreen.on) {
                // Sideways with the agent's panel open, the picture keeps the
                // left of the screen and the panel the right: neither covers
                // the other.
                val share = if (agentOpen && fullscreen == Fullscreen.Landscape) AGENT_SIDE_PICTURE else 1f
                Modifier.fillMaxHeight().fillMaxWidth(share).background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .onSizeChanged { pictureBoxWidth = it.width.toFloat() }
                    .graphicsLayer { translationY = pull.pictureY }
                    // Over the page that comes in behind it when upright
                    // fullscreen is dragged down: the page is the later sibling.
                    .zIndex(if (pull.pageInPlace) 1f else 0f)
            },
        ) {
        Box(
            if (fullscreen.on) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    // On the picture's own box rather than on the layer: this is
                    // a gesture about the video, and the layer wraps the whole
                    // page. It is also a descendant of the layer, which is what
                    // lets it take the pinch — the main pointer pass runs from
                    // the innermost node outward, so consuming here is what
                    // stops the collapse drag reading the same fingers.
                    .pinchToFill(
                        // Sideways only: upright, filling the screen would crop
                        // a 16:9 picture to a sliver of its middle.
                        enabled = fullscreen == Fullscreen.Landscape,
                        filled = zoomedToFill,
                        onPinch = { scope.launch { landscapeFill.snapTo(it) } },
                        onFilled = {
                            zoomedToFill = it
                            scope.launch { landscapeFill.animateTo(if (it) 1f else 0f, tween(FILL_SETTLE_MILLIS)) }
                        },
                    )
            } else {
                Modifier
                    .align(Alignment.TopStart)
                    // translationY rather than padding: this runs on every frame
                    // of a finger drag, and a layout pass per frame is the one
                    // thing that makes a gesture feel heavy.
                    .graphicsLayer {
                        translationY = drag * (travel + miniThumbTopPx)
                        // And sideways, because the bar is a floating capsule
                        // now: its picture starts a margin plus a padding in
                        // from the screen's edge, not at zero. Without this the
                        // video lands to the left of the box it is heading for
                        // and snaps across at the end.
                        translationX = drag * miniThumbLeftPx
                    }
                    // `drag` is 0 whenever nothing is being dragged, so this is
                    // the ordinary 16:9 box the rest of the time.
                    //
                    // The end fraction is measured, not guessed: it is the
                    // capsule's own window against this layer's actual width, so
                    // it is right on a phone and on a tablet without a second
                    // constant to keep in step.
                    .fillMaxWidth(lerp(1f, miniThumbFraction, drag))
                    // And the shape travels too, 16:9 to square, because what it
                    // is landing in is a circle. Without this the picture
                    // arrives as a wide frame and is replaced by a round one in
                    // a single frame — the handover the whole gesture exists to
                    // hide. The surface crops from the moment the drag starts,
                    // for the same reason.
                    .aspectRatio(lerp(16f / 9f, 1f, drag))
                    // And the corners round as it goes, 0 to a circle.
                    //
                    // The box is square by the end — that is what the aspect
                    // ratio above does — so a 50% corner is a circle exactly
                    // when it arrives, and anything less than the whole journey
                    // means the last frame swaps a rounded rectangle for a round
                    // window. `percent` rather than a radius in dp for the same
                    // reason: the box is shrinking, and a fixed radius would be
                    // a different proportion of it in every frame.
                    .clip(RoundedCornerShape(percent = (50f * drag).roundToInt()))
                    .background(Color.Black)
            },
            contentAlignment = Alignment.Center,
        ) {
            // Recorded here, under the controls and never around them, so a disc
            // never samples itself.
            val recordsPicture = picture?.let { Modifier.layerBackdrop(it) } ?: Modifier
            if (cast != null) {
                Box(Modifier.fillMaxSize().then(recordsPicture)) { cast.artwork() }
                CompositionLocalProvider(
                    LocalGlassVisible provides (LocalGlassVisible.current && drag == 0f),
                    LocalPictureBackdrop provides picture,
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = (1f - drag * OVERLAY_FADE_RATE).coerceAtLeast(0f) },
                    ) {
                        cast.stage()
                    }
                }
            } else when (state) {
                is WatchState.Playing -> if (player != null) {
                    // Two different questions, and reading one number for both
                    // is what shipped a fault.
                    //
                    // Outside fullscreen the crop belongs to the *journey*: the
                    // picture is travelling into a round window, and a 16:9
                    // frame fitted inside a circle is a stripe with two black
                    // caps. So `drag > 0f` is exactly right there.
                    //
                    // In fullscreen there is no journey — the box is
                    // `fillMaxSize` and never shrinks — so the same expression
                    // meant *any* drag cropped the picture to the whole screen,
                    // and the spring back to zero handed it straight back.
                    // Reported as the video filling the device under a pan and
                    // returning to its original size the moment the finger
                    // lifted, and measured on the emulator: 240px of letterbox
                    // at each side, 0 while the finger was down, 240 again two
                    // seconds after it lifted.
                    //
                    // Filling the screen there is a thing somebody asks for and
                    // expects to keep, so it is its own state and its own
                    // gesture. See `pinchToFill`.
                    //
                    // Upright, the picture keeps the page's 16:9 box, in the
                    // middle, with the reflection under it. The box rather
                    // than the screen, because the reflection is a recording
                    // of the box: recorded whole, the band would mirror the
                    // black under the picture.
                    //
                    // One surface for every layout, changed by its modifier
                    // only. Called from two branches it was two surfaces, and
                    // the pull's switch built a new view and player layer
                    // that held the picture still until its first frame.
                    val upright = fullscreen == Fullscreen.Portrait
                    Box(
                        if (upright) {
                            Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(16f / 9f)
                        } else {
                            Modifier.fillMaxSize()
                        }.then(recordsPicture),
                    ) {
                        VideoSurface(
                            player,
                            Modifier.fillMaxSize(),
                            fill = {
                                when (fullscreen) {
                                    Fullscreen.Portrait -> 0f
                                    Fullscreen.Landscape -> landscapeFill.value
                                    Fullscreen.Off -> if (drag > 0f) 1f else 0f
                                }
                            },
                        )
                        PictureCover(
                            mediaBaseUrl = mediaBaseUrl,
                            thumbnailPath = state.video.thumbnailPath,
                            shown = !state.hasPicture,
                            scale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Everything drawn *on* the picture goes as soon as the drag
                    // starts, and quickly — gone by a sixth of the journey.
                    //
                    // They are sized for a full-width player and none of them
                    // scales with it: a caption set for a phone's width is
                    // printed across a thumbnail three tenths as wide, and the
                    // transport discs end up larger than the picture they are
                    // over. What a dragging finger should see is the video
                    // travelling, not a control bar riding it down.
                    // The same disappearance, said again for the panes the
                    // platform draws.
                    //
                    // `graphicsLayer` fades what *Compose* renders, and on iOS 26
                    // the controls over the picture are not that — they are drawn
                    // above the whole scene by SwiftUI, where an alpha set here
                    // cannot reach them. Reported from the phone: the video shrank
                    // away and the buttons rode down over it at full strength.
                    // And with whatever is outside: a sheet or an alert of the
                    // app's over this screen switches the platform's glass off
                    // too, or iOS 26 draws it over the sheet.
                    CompositionLocalProvider(
                        LocalGlassVisible provides (LocalGlassVisible.current && drag == 0f && !pulling),
                        LocalPictureBackdrop provides picture,
                    ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (1f - maxOf(drag, pull.progress) * OVERLAY_FADE_RATE)
                                    .coerceAtLeast(0f)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                    // Between the picture and the control bar: the bar covers
                    // the bottom of the frame, which is where captions go, and
                    // it wins the overlap for the few seconds it is visible.
                    SubtitleOverlay(
                        cues = state.subtitleCues,
                        positionSeconds = state.playback.positionSeconds,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                    // Not a bare spinner. A ring alone over a black rectangle is
                    // the same picture as a video that has failed, and telling
                    // those two apart with no words is something a viewer cannot
                    // do — so it says which one it is. YouTube's own player does
                    // the same thing for the same reason.
                    if (state.playback.isBuffering) BufferingBadge(strings.loadingVideo)
                    // In place of the controls, not over them: on iOS 26 the
                    // transport discs are drawn by SwiftUI above the whole scene,
                    // so anything Compose put on top would sit under them. The
                    // drag down still collapses the video, and back still works.
                    if (state.playback.failed) PlaybackFailed(
                        title = strings.couldNotPlay,
                        detail = state.playback.error,
                        actionLabel = strings.tryAgain,
                        onRetry = onRetry,
                    ) else PlayerControls(
                        playback = state.playback,
                        isLive = state.isLive,
                        fullscreen = fullscreen.on,
                        storyboard = state.storyboard,
                        scrubState = scrub,
                        zoomedToFill = zoomedToFill,
                        mediaBaseUrl = mediaBaseUrl,
                        title = state.video.title,
                        channel = state.video.channel.name,
                        titled = fullscreen == Fullscreen.Landscape,
                        onPlayPause = onPlayPause,
                        onSeek = onSeek,
                        onSkip = onSkip,
                        // In fullscreen the back arrow leaves fullscreen rather
                        // than the video. Somebody who filled the screen wants
                        // out of *that* first, and taking the video away instead
                        // is the reading nobody intends.
                        onBack = { if (fullscreen.on) leaveFullscreen() else onBack() },
                        onToggleFullscreen = {
                            if (asked.on) leaveFullscreen() else asked = Fullscreen.Landscape
                        },
                        onOpenSettings = { settingsOpen = !settingsOpen },
                        settingsOpen = settingsOpen,
                        onPlayNext = onPlayNext,
                        onPlayPrevious = onPlayPrevious,
                        // A shortcut beside the gear, not a replacement for
                        // the sheet: the sheet still holds narration with
                        // captions and autoplay. The rule for when it can be
                        // offered is the sheet's own.
                        onToggleNarration = onToggleNarration,
                        // Offered while the translation is in use, and once
                        // the server has said there is something to translate.
                        onChooseTranslationStyle = if (state.readsTranslation && state.translation.translates) {
                            onChooseTranslationStyle
                        } else {
                            null
                        },
                        onTranslationMenu = onTranslationMenu,
                        translation = state.translation,
                        restyling = state.restyling,
                        hasNext = state.nextId.isNotEmpty(),
                        hasPrevious = hasPrevious,
                        canNarrate = state.canNarrate,
                        narrating = state.narrating,
                        // Nor for a film: the speakers play music, and the
                        // server casts nothing of Plex's.
                        onCast = if (state.isLive || state.film is FilmPlaying.Film) null else onCast,
                        onAsk = videoAgent?.ask?.onAsk?.takeIf { fullscreen == Fullscreen.Landscape && !agentOpen },
                        chapters = chapters,
                        casting = casting,
                        arrival = pictureArrival(state.video.id, fullscreen.on, drag),
                        actions = if (fullscreen == Fullscreen.Portrait) {
                            { touched ->
                                PortraitActions(
                                    video = state.video,
                                    onReact = onReact,
                                    onToggleSaved = onToggleSaved,
                                    onShare = share,
                                    touched = touched,
                                )
                            }
                        } else {
                            null
                        },
                    )
                    }
                    }
                }

                // The badge the player shows while it buffers, in the same
                // place, so it stays put from the tap to the first frame. The
                // skeleton below draws no picture (see `WatchSkeleton`), and
                // with nothing here the slot was black for as long as the
                // stream took to resolve — measured on the simulator, 1.5s.
                is WatchState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BufferingBadge(strings.loadingVideo)
                }

                // Every other state still gets the back arrow. Without it a
                // video that will not play is a screen with no way out but the
                // system gesture — and on a members-only video that is exactly
                // where somebody lands.
                else -> BackOnly(onBack, strings.back)
            }
        }

        // The band under the picture, in the picture's outer box rather than
        // on the page: that box moves with the pull and the page fades, and
        // one call here is one band through the pull and upright fullscreen.
        // Two calls, one on the page and one upright, hid it for the pull and
        // built a new one after letting go, a second late on the phone.
        // Before the page in the column, so the title still scrolls over it.
        if (cast == null && state is WatchState.Playing && player != null &&
            showsReflection(LocalEffects.current.on, playing = true, casting = false, fullscreen, drag)
        ) {
            PictureReflection(
                scrub = scrub,
                storyboard = state.storyboard,
                durationSeconds = state.playback.durationSeconds,
                mediaBaseUrl = mediaBaseUrl,
                // Gone as the page comes in behind a picture dragged down,
                // where it would shade the page rather than the black.
                modifier = Modifier
                    .graphicsLayer { alpha = if (pull.pageInPlace) 1f - pull.pageShown else 1f }
                    .underCentredPicture(),
            )
        }

        // The title and the channel used to travel with the picture here — a
        // row whose left edge tracked the shrinking thumbnail's right edge all
        // the way down. It is gone: the miniplayer's own bar is now drawn from
        // the first pixel of the drag and carries that text itself, so keeping
        // this would print the same title twice, one copy sliding over the
        // other. Text that is already in its final place does not need a second
        // copy flying to meet it.

        }

        if (fullscreen == Fullscreen.Landscape) return@Column

        // Everything under the picture fades out through the drag, and faster
        // than the drag itself.
        //
        // `1f - drag` was too slow to watch: a third of the way down, the page
        // was still two-thirds opaque and the picture had travelled onto it, so
        // the video was printed across its own title. The page has to be gone by
        // the time the picture reaches it, not when the gesture ends.
        //
        // Upright, the page stays composed at the height it had, below the
        // screen and unseen: removed, it was composed again in the frame the
        // finger began carrying it back, 150 ms or more on the Android phone,
        // and the picture stood still and then leapt to the finger.
        //
        // Below the screen in its placement, not only in its alpha: a node at
        // alpha 0 still takes touches, and left where it was the hidden page
        // took the drag back up off the black, its buttons answered stray
        // taps, and it lay over the seek bar (2026-12-18).
        val upright = fullscreen == Fullscreen.Portrait
        Box(
            Modifier
                .then(
                    if (upright) {
                        Modifier
                            .offset { IntOffset(0, screenHeight.roundToInt()) }
                            .requiredHeight(with(LocalDensity.current) { pageHeightPx.toDp() })
                            .clearAndSetSemantics {}
                    } else {
                        Modifier.onSizeChanged { pageHeightPx = it.height }
                    },
                )
                .graphicsLayer {
                    translationY = pull.pageY
                    alpha = if (upright) {
                        0f
                    } else {
                        pageFade(drag) * pull.pageShown
                    }
                }
                .nestedScroll(pull.connection),
        ) {
        // A speaker is playing and this video's page is still on its way, or
        // could not come: the speaker's controls and queue do not wait for it.
        if (cast != null && state !is WatchState.Playing) {
            val castList = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize(), state = castList) { cast.queue(this, castList) }
        } else when (state) {
            is WatchState.Loading -> WatchSkeleton()

            is WatchState.Failed -> Message(
                title = strings.couldNotPlay,
                detail = state.message,
                actionLabel = strings.tryAgain,
                onAction = onRetry,
            )

            // Nothing is wrong and the answer changes on its own, so there is no
            // retry: saying "try again" about a broadcast that has not started
            // would be asking somebody to keep pressing a button until the world
            // catches up.
            is WatchState.Upcoming -> Message(
                title = strings.upcomingTitle,
                detail = strings.upcomingDetail,
                actionLabel = "",
                onAction = {},
            )

            // Permanent, so the reason is named and no retry is offered.
            //
            // The reason is *translated*, not the wire token. It used to print
            // `state.reason` straight through, so a members-only video said
            // "members_only" — a word that reports a fault and explains
            // nothing. See [unavailableCopy].
            is WatchState.Unavailable -> Message(
                title = strings.unavailableTitle,
                detail = unavailableCopy(state.reason, strings),
                actionLabel = "",
                onAction = {},
            )

            // One scroller for everything below the picture, in the web app's
            // order: title, channel and actions, description, comments, then
            // what plays next. It is lazy because the comments and the rail are
            // both lists of unknown length, and a Column would compose every
            // thumbnail and every comment before the viewer had scrolled to any.
            is WatchState.Playing -> {
                // Read out of the state here, and captured by the list instead
                // of it. The state is a new object on every tick of the
                // playhead; these are the same objects from one tick to the
                // next, so the list and its rows skip the ticks rather than
                // re-running and re-measuring four times a second.
                val video = state.video
                val comments = state.comments
                val loadingComments = state.loadingComments
                val commentsLoaded = state.commentsLoaded
                val moreComments = commentsMore(state.hasMoreComments, state.moreCommentsRefused)
                val upNext = state.upNext
                val railCollapsed = state.railCollapsed
                val loadingUpNext = state.loadingUpNext
                val loadingMoreUpNext = state.loadingMoreUpNext
                val railChannelOnly = state.railChannelOnly
                // The rail is the list's last item, so its end is the list's:
                // reaching it asks for the next page, the way YouTube's own
                // column keeps going. Read from the list state live, not from a
                // value captured when this was composed.
                val atEnd by remember(listState) { derivedStateOf { !listState.canScrollForward } }
                val railDrag = remember(video.id) { QueueDrag<Video>() }
                LaunchedEffect(atEnd, upNext.size, railCollapsed, cast == null) {
                    if (atEnd && upNext.isNotEmpty() && !railCollapsed && cast == null) onMoreUpNext()
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(
                        bottom = WindowInsets.navigationBars.asPaddingValues()
                            .calculateBottomPadding() + Space.lg,
                    ),
                ) {
                    item(key = "title") {
                        Text(
                            text = video.title,
                            color = Tokens.text,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            // The whole title, however long: the page scrolls,
                            // and three lines cut a concert's name mid-word.
                            modifier = Modifier.padding(
                                start = Space.lg,
                                end = Space.lg,
                                top = Space.md,
                            ),
                        )
                    }

                    val film = state.film
                    if (film is FilmPlaying.Film) {
                        filmSection(
                            video = video,
                            film = film,
                            strings = strings,
                            mediaBaseUrl = mediaBaseUrl,
                            summaryOpen = descriptionOpen,
                            onToggleSummary = { descriptionOpen = !descriptionOpen },
                            onToggleSaved = onToggleSaved,
                            onSetWatched = onSetFilmWatched,
                            onDelete = askFilmDelete?.let { ask -> { ask(video.id, video.title) } },
                            season = filmSeason,
                            onPickSeason = { filmSeason = it },
                            onPlayEpisode = onOpenVideo,
                        )
                    } else {
                    item(key = "channel") {
                        ChannelRow(
                            video = video,
                            mediaBaseUrl = mediaBaseUrl,
                            onToggleSubscribed = onToggleSubscribed,
                            onOpenChannel = { onOpenChannel(video.channel.id) },
                        )
                    }

                    item(key = "actions") {
                        Spacer(Modifier.height(Space.md))
                        WatchActions(
                            video = video,
                            onReact = onReact,
                            onToggleSaved = onToggleSaved,
                            onShare = share,
                            ask = videoAgent?.ask,
                        )
                    }

                    item(key = "description") {
                        Spacer(Modifier.height(Space.md))
                        DescriptionBox(
                            video = video,
                            expanded = descriptionOpen,
                            onToggleExpanded = { descriptionOpen = !descriptionOpen },
                            modifier = Modifier.padding(horizontal = Space.lg),
                        )
                    }

                    if (chapters.isNotEmpty()) {
                        item(key = "chapters") {
                            ChapterRow(
                                chapters = chapters,
                                current = chapterAt(chapters, state.playback.positionSeconds),
                                still = { seconds, modifier -> MomentStill(state.storyboard, video, seconds, mediaBaseUrl, modifier) },
                                onSeek = seekFor,
                            )
                        }
                    }

                    // The break between the video's own facts and the sections
                    // under them, and it is `lg` rather than `xl` so that it equals
                    // the one above the up-next rail.
                    //
                    // Both gaps carry 8dp of their own from `CommentsHeading`'s
                    // padding, which sits *outside* its pane — so this spacer made
                    // 32dp on screen against the rail's 24, measured at 96px and
                    // 72px on a 3x phone. Two sections one under the other,
                    // separated by different amounts, is the fault the comment
                    // inside `CommentSection` already names for the space these
                    // sections open into.
                    item(key = "comments-gap") { Spacer(Modifier.height(Space.lg)) }

                    commentSection(
                        comments = comments,
                        loading = loadingComments,
                        loaded = commentsLoaded,
                        open = commentsOpen,
                        onToggleOpen = {
                            // No anchor here, deliberately. The section shrinks over
                            // several frames now, so the list's own clamping follows
                            // it down smoothly; a scroll restored two frames in
                            // would land in the middle of that and be clamped again
                            // on every frame after it.
                            if (!commentsOpen) onLoadComments()
                            commentsOpen = !commentsOpen
                        },
                        expanded = expandedReplies,
                        onToggleReplies = { id ->
                            expandedReplies = if (id in expandedReplies) {
                                expandedReplies - id
                            } else {
                                expandedReplies + id
                            }
                        },
                        more = moreComments,
                        onMore = onMoreComments,
                    )
                    }

                    if (cast != null) {
                        cast.queue(this, listState)
                    } else {
                        upNextItems(
                            key = UP_NEXT,
                            current = video,
                            videos = upNext,
                            collapsed = railCollapsed,
                            loading = loadingUpNext,
                            loadingMore = loadingMoreUpNext,
                            channelOnly = railChannelOnly,
                            mediaBaseUrl = mediaBaseUrl,
                            onToggleCollapsed = onToggleRail,
                            onSelectFilter = {
                                anchor = listState.holdPosition(UP_NEXT)
                                onFilterRail(it)
                            },
                            onOpenVideo = onOpenVideo,
                            drag = railDrag,
                            list = listState,
                            onMove = onMoveUpNext,
                            onRemove = onRemoveUpNext,
                            today = today,
                        )
                    }
                }
            }
        }
        }
    }

    // The agent's panel: under the picture upright, beside it sideways, never
    // over it. Upright fullscreen is left for the page the panel stands on.
    if (videoAgent != null && state is WatchState.Playing) {
        LaunchedEffect(agentOpen) { if (agentOpen && fullscreen == Fullscreen.Portrait) leaveFullscreen() }
        // The keyboard cannot fade with the panel, so it goes as the drag begins.
        val focusManager = LocalFocusManager.current
        val dragging = drag > 0f
        LaunchedEffect(dragging) { if (dragging) focusManager.clearFocus() }
        val sideways = fullscreen == Fullscreen.Landscape
        val pictureBottom = with(LocalDensity.current) {
            WindowInsets.statusBars.getTop(this).toDp() + (pictureBoxWidth * 9f / 16f).toDp()
        }
        VideoAgentPanel(
            pane = videoAgent,
            backdrop = sheetBackdrop,
            mediaBaseUrl = mediaBaseUrl,
            moments = MomentActions(
                onMoment = goToMoment,
                still = { seconds, modifier -> MomentStill(state.storyboard, state.video, seconds, mediaBaseUrl, modifier) },
            ),
            modifier = if (sideways) {
                Modifier.align(Alignment.TopEnd).fillMaxHeight().fillMaxWidth(1f - AGENT_SIDE_PICTURE)
            } else {
                Modifier.fillMaxSize().padding(top = pictureBottom)
            }.graphicsLayer { alpha = pageFade(drag) * pull.pageShown },
        )
    }

    // Drawn last, over the whole page, so it is on top of it.
    //
    // Shown in fullscreen too. It was suppressed there once, which left the gear
    // on the control bar doing nothing at all as soon as the video filled the
    // screen — a dead button, and the one thing §5 of the server charter forbids
    // outright. In fullscreen there is no Compose-drawn content behind it, so
    // its glass falls back to the wash, which is the same thing that happens in
    // a Preview.
    if (state is WatchState.Playing) {
        PlayerSettingsPanel(
                visible = settingsOpen,
                backdrop = sheetBackdrop,
                subtitles = state.video.subtitles,
                subtitleLanguage = state.subtitleLanguage,
                onSelectSubtitles = onSelectSubtitles,
                // Never for a broadcast, and for a recorded video only when it
                // has a track to read. Both halves are measured rather than
                // assumed: the gateway answers a pass over a video with no
                // captions by finishing it immediately with nothing — `if
                // len(cues) == 0 { finishNarration(narrationDone) }` — so the
                // switch on such a video turns on, does nothing, and turns
                // itself off, which is the dead control §5 of the server
                // charter refuses.
                canNarrate = state.canNarrate,
                narrating = state.narrating,
                narration = state.narration,
                autoplay = state.autoplay,
                onToggleAutoplay = onToggleAutoplay,
                equalizer = equalizer,
                onToggleEqualizer = onToggleEqualizer,
                film = state.film,
                onPickQuality = onPickFilmQuality,
                onPickAudio = onPickFilmAudio,
                onDismiss = { settingsOpen = false },
                onToggleNarration = onToggleNarration,
        )
    }
    }
}

/**
 * Avatar, name, subscriber count, Subscribe.
 *
 * The subscriber line was missing and it is not decoration: without it the row
 * is a name and a button, and the button is the only thing with any weight — so
 * the eye goes to Subscribe rather than to whose channel this is.
 */
@Composable
private fun ChannelRow(
    video: Video,
    mediaBaseUrl: String,
    onToggleSubscribed: () -> Unit,
    onOpenChannel: () -> Unit,
) {
    val strings = LocalStrings.current

    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 40 on the watch page, against 36 in a card and 24 on a comment. From
        // the design system, and the differences are deliberate there.
        ChannelAvatar(
            name = video.channel.name,
            mediaBaseUrl = mediaBaseUrl,
            path = video.channel.avatarPath,
            size = 40.dp,
            modifier = Modifier.pressable(onClick = onOpenChannel),
        )
        Spacer(Modifier.width(Space.md))
        // The name opens the channel too, which is what the web does and what a
        // thumb aiming at a 40dp circle needs — the avatar alone is a small
        // target for the one thing on this row that is not a button.
        Column(Modifier.weight(1f).pressable(onClick = onOpenChannel)) {
            Text(
                text = video.channel.name,
                color = Tokens.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (video.channel.subscriberCount > 0) {
                Text(
                    text = formatCount(video.channel.subscriberCount, strings) + " " +
                        strings.subscribersShort,
                    color = Tokens.text2,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.width(Space.sm))
        SubscribeButton(video.channel.subscribed, onToggleSubscribed)
    }
}

/**
 * "Loading video…" on a disc, over the picture.
 *
 * Centred rather than in a corner: while this is up there is nothing else on
 * the frame to look at, and a message in the corner of a black rectangle reads
 * as a stray label rather than as the state of the thing.
 */
/**
 * The player stopped because something broke and is not fixing itself.
 *
 * A decoder that cannot play the file, a source that answered with something
 * that is not video: both platforms report it in `PlaybackState.error` and,
 * before this, nothing read it — a still frame with no word and no way back
 * except closing the video. Retry reloads the stream, which is also what clears
 * a stale address.
 */
@Composable
private fun PlaybackFailed(title: String, detail: String, actionLabel: String, onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (detail.isNotEmpty()) {
            Text(detail, color = Tokens.text2, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(Space.md))
        GlassButton(label = actionLabel, onClick = onRetry, primary = true)
    }
}

@Composable
private fun BufferingBadge(label: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = Space.md, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AdaptiveCircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(Space.sm))
        Text(label, color = Color.White, fontSize = 13.sp)
    }
}

@Composable
private fun BackOnly(onBack: () -> Unit, label: String) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(Space.sm)
                .size(48.dp)
                .clip(CircleShape)
                .pressable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                imageVector = BackIcon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun Message(title: String, detail: String, actionLabel: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Tokens.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        if (detail.isNotEmpty()) {
            Spacer(Modifier.height(Space.xs))
            Text(detail, color = Tokens.text2, fontSize = 12.sp)
        }
        if (actionLabel.isNotEmpty()) {
            Spacer(Modifier.height(Space.md))
            GlassButton(actionLabel, onAction, primary = true)
        }
    }
}

/**
 * The scroll position to restore once the rows below [key] have gone.
 *
 * `scrollToItem` places an item's start at the top of the viewport and then
 * scrolls `offset` pixels further into it, so both numbers it takes are
 * distances forward — neither may be negative. That is what decides which item
 * is anchored on: when the row named by [key] is at or above the top of the
 * screen, the distance back to it is positive and it can be the anchor itself;
 * when it is further down, the rows above it are on screen and unchanged, so the
 * first visible one is both a valid anchor and a non-negative one.
 *
 * Null when the row is not on screen at all — which cannot happen for a row that
 * was just pressed, and is the honest answer if it ever does.
 */
private fun LazyListState.holdPosition(key: Any): Pair<Int, Int>? {
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    val fromTop = row.offset - layoutInfo.viewportStartOffset
    return if (fromTop <= 0) {
        row.index to -fromTop
    } else {
        firstVisibleItemIndex to firstVisibleItemScrollOffset
    }
}

/** The key of the up-next row, so the list can be held still against it. */
private const val UP_NEXT = "up-next"

// --- previews ---------------------------------------------------------------
//
// `player = null` throughout: a Preview has no decoder, and the surface is the
// one part of this screen that cannot be drawn without a device. Everything the
// previews exist to check — the controls, the pills, the subscribe state, the
// rail — sits outside it.

private fun sample(id: String, title: String, subscribed: Boolean = false) = Video(
    id = id,
    title = title,
    channel = Channel(
        id = "c",
        name = "CBC News",
        handle = "@CBCNews",
        avatarPath = "channels/c/avatar.jpg",
        subscribed = subscribed,
    ),
    durationSeconds = 1397,
    viewCount = 78_200,
    publishedAt = "2026-08-28T05:35:52Z",
    thumbnailPath = "thumbnails/$id.jpg",
)

private fun playing(
    video: Video,
    upNext: List<Video> = emptyList(),
    loadingComments: Boolean = false,
    loadingUpNext: Boolean = false,
) = WatchState.Playing(
    video = video,
    playback = PlaybackState(isPlaying = true, positionSeconds = 312.0, durationSeconds = 1397.0),
    upNext = upNext,
    loadingComments = loadingComments,
    loadingUpNext = loadingUpNext,
)

@Composable
private fun preview(state: WatchState) {
    MytubeTheme {
        WatchContent(
            state = state,
            videoAgent = null,
            equalizer = false,
            onToggleEqualizer = null,
            onCast = null,
            casting = false,
            player = null,
            mediaBaseUrl = "",
            onBack = {},
            onPlayPause = {},
            onSeek = {},
            onSkip = {},
            onRetry = {},
            onReact = {},
            onToggleSaved = {},
            onToggleSubscribed = {},
            onPickFilmQuality = {},
            onPickFilmAudio = {},
            onSetFilmWatched = {},
            onToggleNarration = {},
            onChooseTranslationStyle = {},
            onTranslationMenu = {},
            onToggleAutoplay = {},
            onSelectSubtitles = {},
            onPlayNext = {},
            onPlayPrevious = {},
            hasPrevious = false,
            onToggleRail = {},
            onFilterRail = {},
            onMoreUpNext = {},
            onMoveUpNext = { _, _ -> },
            onRemoveUpNext = {},
            onLoadComments = {},
            onMoreComments = {},
            onOpenVideo = {},
            onOpenChannel = {},
        )
    }
}

@Preview
@Composable
private fun WatchPreview() {
    preview(
        playing(
            sample("a", "Has the Carney government lost trust in the Trump administration?"),
            upNext = listOf(sample("b", "The Chair of Theseus"), sample("c", "One Day Builds")),
        ),
    )
}

/** Liked, saved and subscribed — every control in its lit state at once. */
@Preview
@Composable
private fun WatchEngagedPreview() {
    preview(
        playing(
            sample("a", "Has the Carney government lost trust?", subscribed = true)
                .copy(reaction = Reaction.Like, saved = true),
        ),
    )
}

@Preview
@Composable
private fun WatchUnavailablePreview() {
    preview(WatchState.Unavailable(sample("a", "Members only"), "members_only"))
}

@Preview
@Composable
private fun WatchVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        preview(playing(sample("a", "Đánh giá Nothing Phone (4a) Pro")))
    }
}

/** Comments and the rail, both still on their way: two skeletons at once. */
@Preview
@Composable
private fun WatchLoadingBelowPreview() {
    preview(
        playing(
            sample("a", "Has the Carney government lost trust in the Trump administration?"),
            loadingComments = true,
            loadingUpNext = true,
        ),
    )
}


/**
 * The reflection's band, full width, placed directly under a 16:9 picture
 * centred in the same box. On the page that box is the picture, so the band
 * hangs below it; upright, it is the screen.
 */
private fun Modifier.underCentredPicture(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val pictureHeight = width * 9 / 16
    val band = measurable.measure(Constraints.fixed(width, (pictureHeight * REFLECTION_BAND).toInt()))
    layout(width, constraints.maxHeight) {
        band.place(0, (constraints.maxHeight + pictureHeight) / 2)
    }
}

/** How much of a sideways screen the picture keeps beside the agent's panel. */
private const val AGENT_SIDE_PICTURE = 0.6f

/**
 * A moment of the video as a still: its storyboard's frame, over the video's
 * own thumbnail for the many videos that have none.
 */
@Composable
internal fun MomentStill(storyboard: StoryboardState, video: Video, seconds: Int, mediaBaseUrl: String, modifier: Modifier) {
    Box(modifier) {
        AsyncImage(
            model = imageModel(mediaBaseUrl, video.thumbnailPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        ScrubPreview(storyboard, seconds.toDouble(), mediaBaseUrl, fill = true, modifier = Modifier.matchParentSize())
    }
}

/**
 * The video's chapters under its description, a still and a name each,
 * sideways; the one playing lit, a tap goes to its start.
 */
@Composable
private fun ChapterRow(
    chapters: List<VideoChapter>,
    current: Int,
    still: @Composable (Int, Modifier) -> Unit,
    onSeek: (Int) -> Unit,
) {
    val strings = LocalStrings.current
    val tick = rememberSelectionTick()
    Column(Modifier.fillMaxWidth().padding(top = Space.md)) {
        Text(
            strings.videoChapters,
            color = Tokens.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = Space.lg),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            itemsIndexed(chapters, key = { _, chapter -> chapter.startSeconds }) { index, chapter ->
                val lit = index == current
                Column(
                    Modifier
                        .width(CHAPTER_CARD_WIDTH)
                        .pressableCard(onLongClick = null, onClick = { tick(); onSeek(chapter.startSeconds) }),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp))
                            .then(if (lit) Modifier.border(2.dp, Tokens.brand, RoundedCornerShape(8.dp)) else Modifier),
                    ) {
                        // A few seconds in: a chapter's first frame is often
                        // a cut to black, and the video's first always is.
                        still(chapter.startSeconds + CHAPTER_STILL_INTO, Modifier.matchParentSize())
                        Text(
                            formatDuration(chapter.startSeconds),
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(Space.xs)
                                .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .padding(horizontal = Space.xs),
                        )
                    }
                    Text(
                        chapter.title,
                        color = if (lit) Tokens.text else Tokens.text2,
                        fontSize = 13.sp,
                        fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Normal,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                }
            }
        }
    }
}

private val CHAPTER_CARD_WIDTH = 148.dp
private const val CHAPTER_STILL_INTO = 3
