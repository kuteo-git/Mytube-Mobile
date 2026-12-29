package com.mytube.app.ui.clips

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.player.ClipDeck
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.ClipPlayersFactory
import com.mytube.app.domain.player.DECK_PICTURES
import com.mytube.app.domain.player.DeckClip
import com.mytube.app.domain.player.Narrator
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.watch.KeepScreenOn
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun clipUrl(baseUrl: String, clip: Clip, what: String) = "${baseUrl.trimEnd('/')}/api/clips/${clip.id}/$what"

/** The clip's own first frame, cut by the server. */
internal fun coverUrl(baseUrl: String, clip: Clip) = clipUrl(baseUrl, clip, "cover")

private fun deckClip(baseUrl: String, clip: Clip) =
    DeckClip(clip.id, clipUrl(baseUrl, clip, "file"), clip.aspect)

/** The clips as one screen plays them, whatever turns them and whatever is drawn over them. */
@Stable
internal class ClipSitting(val pager: PagerState, val paging: ClipPaging, paused: Boolean, internal val taken: ClipHandover?) {
    var paused by mutableStateOf(paused)

    /** Clips whose own picture is up. */
    var framed by mutableStateOf(taken?.framed.orEmpty())
        internal set
    var players by mutableStateOf(taken?.players)
        internal set
    internal var deck by mutableStateOf<ClipDeck?>(null)

    /** The current clip has been without its picture long enough for the screen to say so. */
    var isLate by mutableStateOf(false)
        internal set

    val positionSeconds: Double get() = deck?.positionSeconds ?: 0.0
    fun seekTo(seconds: Double) {
        deck?.seekTo(seconds)
    }
}

/**
 * Plays [viewModel]'s clips as its [ClipSitting.paging] turns them, reads their
 * translation out, and tells the server what was watched.
 *
 * The players exist only once this is at rest on the screen ([active] for the
 * first time) and go when a video takes the picture ([dropped]) or this
 * leaves: built as the page was still arriving, they would cost its way in.
 *
 * With [alone] it is one clip, never turned from, its neighbours not opened.
 *
 * What [relay] holds for these clips it plays on with, from its first frame.
 */
@Composable
internal fun rememberClipSitting(
    viewModel: ClipsViewModel,
    playersFactory: ClipPlayersFactory,
    mediaBaseUrl: String,
    active: Boolean,
    dropped: Boolean,
    alone: ClipAlone?,
    /** Where the players come from and go to when these clips change place; null where they never do. */
    relay: ClipRelay?,
): ClipSitting {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Not rememberPagerState, which outlives the process: the clips it counted do not.
    val pager = remember(viewModel) { PagerState(currentPage = state.page) { state.clips.size + 1 } }
    val paging = clipPaging(pager)
    val sitting = remember(paging) { ClipSitting(pager, paging, paused = alone?.startsPaused == true, relay?.take(viewModel)) }
    val givenUp by rememberUpdatedState(alone?.onGivenUp)
    val scope = rememberCoroutineScope()
    val television = LocalTelevision.current

    LifecycleStartEffect(viewModel, active) {
        // Said only by the one that was showing: leaving the screen for the
        // corner, one is taken down after the other has begun.
        if (active) viewModel.setShowing(true)
        onStopOrDispose { if (active) viewModel.setShowing(false) }
    }
    val dealt = remember(state.clips, mediaBaseUrl) { state.clips.map { deckClip(mediaBaseUrl, it) } }
    LaunchedEffect(sitting, active, dropped) {
        if (dropped) sitting.players = null else if (active && (sitting.players == null || sitting.deck?.isHandedOver == true)) sitting.players = playersFactory.create()
    }

    sitting.players?.let { current ->
        val deck = remember(current) {
            ClipDeck(
                pictures = current.pictures,
                scope = scope,
                leftAt = { viewModel.leftAt(it.id) },
                onGivenUp = { page -> givenUp?.invoke() ?: scope.launch { paging.goTo(page + 1) } },
                neighbours = when {
                    alone != null -> emptyList()
                    current.twoAtMost -> listOf(+1)
                    else -> listOf(+1, -1)
                },
                open = sitting.taken?.takeIf { it.players === current }?.open ?: List(DECK_PICTURES) { null },
            )
        }
        val narrator = remember(deck) { Narrator(current.narrationHost(deck), scope) }
        DisposableEffect(deck) {
            sitting.deck = deck
            current.onSilenced = { sitting.paused = true }
            val passOn = {
                narrator.release()
                viewModel.leave(deck.clipId, deck.watchedSeconds, deck.positionSeconds)
                ClipHandover(viewModel, current, deck.framed.value, deck.handOver())
            }
            relay?.holds(passOn)
            onDispose {
                relay?.letGoOf(passOn)
                sitting.deck = null
                if (deck.isHandedOver) return@onDispose
                narrator.release()
                deck.close()
                current.release()
                sitting.framed = emptySet()
            }
        }
        LaunchedEffect(deck) { deck.framed.collect { sitting.framed = it } }
        LaunchedEffect(deck, dealt) {
            deck.deal(dealt)
            if (!pager.isScrollInProgress) deck.openNeighbours()
        }
        LaunchedEffect(deck) {
            var keepsPause = alone != null
            snapshotFlow { paging.heading }.collect { page ->
                // Before the deck turns: it puts back the volume of the clip it spoke over.
                narrator.setClips(emptyList())
                val watched = deck.watchedSeconds
                if (!keepsPause) sitting.paused = false
                keepsPause = false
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
        LifecycleStartEffect(deck, active, sitting.paused) {
            val play = active && !sitting.paused
            if (play && !current.takeSound()) sitting.paused = true else deck.setPlaying(play)
            if (active) deck.reopen()
            onStopOrDispose {
                if (deck.isHandedOver) return@onStopOrDispose
                deck.setPlaying(false)
                current.leaveSound()
                if (active) viewModel.leave(deck.clipId, deck.watchedSeconds, deck.positionSeconds)
                // A television has few decoders, and the app now on it wants them.
                if (television && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) deck.letGo()
            }
        }
    }
    KeepScreenOn(active && !sitting.paused && state.current != null)

    val current = state.current?.id
    val drawn = current in sitting.framed
    LaunchedEffect(sitting, current, drawn) {
        sitting.isLate = false
        if (drawn) return@LaunchedEffect
        delay(LATE_MILLIS.milliseconds)
        sitting.isLate = true
    }
    return sitting
}

/** A clip in the television's corner. */
internal class ClipAlone(val startsPaused: Boolean, /** It will not play. */ val onGivenUp: () -> Unit)

/** How long a clip may be without its picture before the screen says so. */
private const val LATE_MILLIS = 2_000L
