package com.mytube.app.ui.clips

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.player.ClipDeck
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.ClipPlayersFactory
import com.mytube.app.domain.player.DeckClip
import com.mytube.app.domain.player.fillsTheScreen
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.KeepScreenOn
import com.mytube.app.ui.watch.PlayIcon
import com.mytube.app.ui.watch.SaveFilledIcon
import com.mytube.app.ui.watch.SaveIcon
import com.mytube.app.ui.watch.ShareIcon
import com.mytube.app.ui.watch.ThumbFilledIcon
import com.mytube.app.ui.watch.ThumbIcon
import com.mytube.app.ui.watch.rememberShare
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

private fun clipUrl(baseUrl: String, clip: Clip, what: String) = "${baseUrl.trimEnd('/')}/api/clips/${clip.id}/$what"

/** The clip's own first frame, cut by the server. */
internal fun coverUrl(baseUrl: String, clip: Clip) = clipUrl(baseUrl, clip, "cover")

private fun deckClip(baseUrl: String, clip: Clip) =
    DeckClip(clip.id, clipUrl(baseUrl, clip, "file"), fillsTheScreen(clip.aspect))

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
    viewModel: ClipsViewModel,
    playersFactory: ClipPlayersFactory,
    mediaBaseUrl: String,
    active: Boolean,
    videoOpen: Boolean,
    /** What of the screen's foot is the tab bar's. */
    bottomInset: Dp,
    corner: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Not rememberPagerState, which outlives the process: the clips it counted do not.
    val pager = remember(viewModel) { PagerState(currentPage = state.page) { state.clips.size + 1 } }
    val paging = clipPaging(pager)
    val scope = rememberCoroutineScope()
    var paused by remember { mutableStateOf(false) }
    var framed by remember { mutableStateOf(emptySet<String>()) }
    var players by remember { mutableStateOf<ClipPlayers?>(null) }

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
        DisposableEffect(deck) {
            current.onSilenced = { paused = true }
            onDispose {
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
                viewModel.turnTo(page, deck.watchedSeconds)
                paused = false
                deck.turnTo(page)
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

    val share = rememberShare()
    ClipsContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        framed = framed,
        paused = paused,
        bottomInset = bottomInset,
        stage = { modifier ->
            players?.let { ClipStage(it, { pager.currentPage + pager.currentPageOffsetFraction }, modifier) }
        },
        pages = { modifier, page ->
            VerticalPager(
                state = pager,
                modifier = modifier,
                beyondViewportPageCount = 1,
                flingBehavior = paging.fling,
                // No key: the list only grows, and by one the last page would be
                // followed down it as clips arrive in its place.
            ) { page(it) }
        },
        corner = corner,
        onTap = { paused = !paused },
        onReact = { clip, reaction ->
            viewModel.react(clip, reaction)
            if (reaction == ClipReaction.Dislike) scope.launch { paging.goTo(paging.heading + 1) }
        },
        onSave = { viewModel.save(it, !it.saved) },
        onFollow = { viewModel.follow(it, !it.followed) },
        onShare = { share(it.originalUrl) },
        onRetry = viewModel::retry,
    )
}

@Composable
private fun ClipsContent(
    state: ClipsState,
    mediaBaseUrl: String,
    framed: Set<String>,
    paused: Boolean,
    bottomInset: Dp,
    stage: @Composable (Modifier) -> Unit,
    pages: @Composable (Modifier, @Composable (Int) -> Unit) -> Unit,
    corner: @Composable () -> Unit,
    onTap: () -> Unit,
    onReact: (Clip, ClipReaction) -> Unit,
    onSave: (Clip) -> Unit,
    onFollow: (Clip) -> Unit,
    onShare: (Clip) -> Unit,
    onRetry: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxSize().padding(bottom = bottomInset)) {
            stage(Modifier.fillMaxSize())
            pages(Modifier.fillMaxSize()) { page ->
                val clip = state.clips.getOrNull(page)
                if (clip == null) {
                    EndPage(state.end, onRetry)
                } else {
                    ClipPage(
                        clip = clip,
                        coverUrl = coverUrl(mediaBaseUrl, clip),
                        covered = clip.id !in framed,
                        paused = paused && page == state.page,
                        onTap = onTap,
                        onReact = { onReact(clip, it) },
                        onSave = { onSave(clip) },
                        onFollow = { onFollow(clip) },
                        onShare = { onShare(clip) },
                    )
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(WindowInsets.statusBars.asPaddingValues())
                .padding(end = Space.md, top = Space.xs),
        ) { corner() }
    }
}

@Composable
private fun ClipPage(
    clip: Clip,
    coverUrl: String,
    covered: Boolean,
    paused: Boolean,
    onTap: () -> Unit,
    onReact: (ClipReaction) -> Unit,
    onSave: () -> Unit,
    onFollow: () -> Unit,
    onShare: () -> Unit,
) {
    val strings = LocalStrings.current
    Box(
        Modifier.fillMaxSize().clickable(
            // press-guard: the whole screen is the picture, and it stops or starts as the answer.
            // haptic-guard: as a tap on a playing picture is anywhere else.
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onTap,
        ),
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = null,
            contentScale = if (fillsTheScreen(clip.aspect)) ContentScale.Crop else ContentScale.Fit,
            // Kept composed: taken away and put back it would be read again.
            modifier = Modifier.fillMaxSize().alpha(if (covered) 1f else 0f),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))),
        )
        if (paused) {
            Icon(
                PlayIcon,
                contentDescription = strings.play,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.Center).size(72.dp),
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = Space.lg, end = Space.md, bottom = Space.lg),
            verticalAlignment = Alignment.Bottom,
        ) {
            ClipWords(clip, onFollow, Modifier.weight(1f).padding(end = Space.lg))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                val liked = clip.reaction == ClipReaction.Like
                val disliked = clip.reaction == ClipReaction.Dislike
                ClipButton(
                    if (liked) ThumbFilledIcon else ThumbIcon,
                    label = strings.like,
                    selected = liked,
                    under = formatCount(clip.likes + if (liked) 1 else 0, strings),
                ) { onReact(if (liked) ClipReaction.None else ClipReaction.Like) }
                ClipButton(
                    if (disliked) ThumbFilledIcon else ThumbIcon,
                    label = strings.dislike,
                    selected = disliked,
                    flipped = true,
                ) { onReact(if (disliked) ClipReaction.None else ClipReaction.Dislike) }
                ClipButton(
                    if (clip.saved) SaveFilledIcon else SaveIcon,
                    label = strings.save,
                    selected = clip.saved,
                    onClick = onSave,
                )
                ClipButton(ShareIcon, label = strings.share, onClick = onShare)
            }
        }
    }
}

/** White is lost on a white shirt: what stands on a clip brings its own dark. */
internal fun Modifier.darkOverPicture(shape: Shape, selected: Boolean = false) =
    if (selected) this else background(Color.Black.copy(alpha = 0.35f), shape)

private val wordsOverPicture = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.7f), blurRadius = 8f))

@Composable
private fun ClipWords(clip: Clip, onFollow: () -> Unit, modifier: Modifier) {
    val strings = LocalStrings.current
    var whole by remember(clip.id) { mutableStateOf(false) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = clip.channelName,
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                style = wordsOverPicture,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = if (clip.followed) strings.following else strings.follow,
                color = if (clip.followed) Tokens.invertText else Color.White,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .padding(start = Space.md)
                    .pressableGlassControl(GlassRadius.control, selected = clip.followed, onClick = onFollow)
                    .darkOverPicture(GlassRadius.control, selected = clip.followed)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
        if (clip.text.isNotBlank()) {
            Text(
                text = clip.text,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                style = wordsOverPicture,
                maxLines = if (whole) 12 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = Space.sm)
                    .clickable(
                        // press-guard: words that open where they are.
                        // haptic-guard: nothing is chosen.
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { whole = !whole },
            )
        }
    }
}

@Composable
private fun ClipButton(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    flipped: Boolean = false,
    under: String = "",
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(48.dp)
                .pressableGlassControl(CircleShape, selected = selected, onClick = onClick)
                .darkOverPicture(CircleShape, selected),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) Tokens.invertText else Color.White,
                modifier = Modifier.size(24.dp).scale(scaleX = 1f, scaleY = if (flipped) -1f else 1f),
            )
        }
        if (under.isNotEmpty()) {
            Text(
                under,
                color = Color.White,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                style = wordsOverPicture,
                modifier = Modifier.padding(top = Space.xs),
            )
        }
    }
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
)

@Composable
private fun PreviewOf(state: ClipsState, paused: Boolean = false) = MytubeTheme {
    ClipsContent(
        state = state,
        mediaBaseUrl = "",
        framed = emptySet(),
        paused = paused,
        bottomInset = 64.dp,
        stage = {},
        pages = { modifier, page -> Box(modifier) { page(state.page) } },
        corner = { ClipsCorner({}, {}, {}) },
        onTap = {},
        onReact = { _, _ -> },
        onSave = {},
        onFollow = {},
        onShare = {},
        onRetry = {},
    )
}

@Preview
@Composable
private fun ClipsPreview() = PreviewOf(ClipsState(listOf(previewClip)))

@Preview
@Composable
private fun ClipsPausedVietnamesePreview() =
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        PreviewOf(
            ClipsState(listOf(previewClip.copy(saved = true, followed = true, reaction = ClipReaction.Like))),
            paused = true,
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
