package com.mytube.app.ui

import kotlin.time.Clock
import androidx.compose.runtime.rememberUpdatedState
import com.mytube.app.domain.model.AgentAbout
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.ui.agent.AgentActions
import com.mytube.app.ui.agent.AgentOpening
import com.mytube.app.ui.agent.AgentOverlay
import com.mytube.app.ui.agent.AgentViewModel
import com.mytube.app.ui.agent.VideoAgentPane
import com.mytube.app.ui.watch.AskAction
import com.mytube.app.ui.agent.PlaylistSave
import com.mytube.app.ui.agent.rememberDictation
import com.mytube.app.ui.agent.vietnamHour
import com.mytube.app.ui.shell.LocalPageEntry
import com.mytube.app.ui.shell.claimFocus
import com.mytube.app.ui.shell.FocusTrail
import com.mytube.app.ui.playlist.ConfirmAlert
import com.mytube.app.ui.playlist.saveTargetOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import com.mytube.app.ui.shell.awaitPlaced
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import com.mytube.app.ui.films.filmPageKey
import com.mytube.app.ui.films.pageKept
import com.mytube.app.ui.films.genreChipLabel
import com.mytube.app.ui.films.FilmsState
import com.mytube.app.ui.films.FilmGenrePage
import com.mytube.app.ui.home.ChipStrip
import com.mytube.app.domain.model.GenreRow
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.mytube.app.ui.shell.BackdropRecordings
import com.mytube.app.AppContainer
import com.mytube.app.domain.model.isFilmId
import com.mytube.app.ui.films.FilmDetailScreen
import com.mytube.app.ui.films.FilmDetailViewModel
import com.mytube.app.ui.films.FilmShelfScreen
import com.mytube.app.ui.films.FilmShelfViewModel
import com.mytube.app.ui.films.FilmsScreen
import com.mytube.app.ui.films.FilmsViewModel
import com.mytube.app.ui.films.posterPress
import com.mytube.app.ui.films.PosterPress
import com.mytube.app.ui.films.FilmAsk
import com.mytube.app.ui.films.filmMenu
import com.mytube.app.ui.films.LocalFilmDelete
import com.mytube.app.ui.films.LocalFilmMenus
import com.mytube.app.ui.films.FilmMenus
import com.mytube.app.ui.films.FilmMenuLabels
import com.mytube.app.ui.films.FilmEditsViewModel
import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.model.Profile
import com.mytube.app.ui.channel.ChannelScreen
import com.mytube.app.ui.channel.ChannelViewModel
import com.mytube.app.ui.channel.PlaylistVideosScreen
import com.mytube.app.ui.channel.PlaylistVideosViewModel
import com.mytube.app.ui.history.HistoryScreen
import com.mytube.app.ui.history.HistoryViewModel
import com.mytube.app.ui.home.Chip
import com.mytube.app.ui.home.ChipRow
import com.mytube.app.ui.home.HomeChips
import com.mytube.app.ui.home.HomeScreen
import com.mytube.app.ui.home.HomeViewModel
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.more.ChartScreen
import com.mytube.app.ui.more.ChartsViewModel
import com.mytube.app.ui.more.MoreContent
import com.mytube.app.ui.shell.LocalGlassVisible
import com.mytube.app.ui.cast.yieldsToSpeaker
import com.mytube.app.ui.cast.CastNotice
import com.mytube.app.domain.model.CastDevice
import com.mytube.app.domain.model.CastHandback
import com.mytube.app.domain.model.CastState
import com.mytube.app.ui.cast.CastArtwork
import com.mytube.app.ui.cast.FollowVolume
import com.mytube.app.ui.queue.QueueDrag
import com.mytube.app.domain.model.CastItem
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.ui.cast.CastMiniPlayer
import com.mytube.app.ui.cast.CastStage
import com.mytube.app.ui.cast.CastVolume
import com.mytube.app.ui.cast.castQueueItems
import com.mytube.app.ui.cast.CastPickerSheet
import com.mytube.app.ui.cast.CastRemote
import com.mytube.app.ui.cast.CastStore
import com.mytube.app.ui.cast.castNoticeText
import com.mytube.app.ui.shell.GlassAlert
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.home.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import com.mytube.app.ui.i18n.Language
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.deviceLanguage
import com.mytube.app.ui.playlist.PlaylistNameAlert
import com.mytube.app.ui.playlist.PlaylistScreen
import com.mytube.app.ui.playlist.PlaylistViewModel
import com.mytube.app.ui.playlist.PlaylistsScreen
import com.mytube.app.ui.playlist.PlaylistsState
import com.mytube.app.ui.playlist.PlaylistsViewModel
import com.mytube.app.ui.playlist.PlaylistEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import com.mytube.app.ui.shell.shellTabs
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.ui.settings.PlexViewModel
import com.mytube.app.ui.update.AppUpdateViewModel
import com.mytube.app.ui.update.ReleaseSummary
import com.mytube.app.ui.update.UpdateScreen
import com.mytube.app.ui.update.asksToUpdate
import com.mytube.app.ui.update.updateRowLine
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mytube.app.ui.settings.PlexScreen
import com.mytube.app.ui.playlist.SavePlaylistSheet
import com.mytube.app.ui.playlist.SavePlaylistViewModel
import com.mytube.app.ui.playlist.SaveTarget
import com.mytube.app.ui.saved.SavedScreen
import com.mytube.app.ui.saved.SavedViewModel
import com.mytube.app.ui.search.SEARCH_FIELD_ROW
import com.mytube.app.ui.search.SearchScreen
import com.mytube.app.ui.search.SearchViewModel
import com.mytube.app.ui.settings.LanguageScreen
import com.mytube.app.ui.settings.ProfileScreen
import com.mytube.app.ui.settings.ServerSetupScreen
import com.mytube.app.ui.settings.ServerSetupViewModel
import com.mytube.app.ui.settings.SettingsScreen
import com.mytube.app.ui.shell.LocalEffects
import com.mytube.app.ui.shell.effectsOf
import com.mytube.app.ui.shell.effectsSupported
import com.mytube.app.ui.shell.on
import com.mytube.app.ui.settings.VoiceScreen
import com.mytube.app.ui.settings.VoiceSheet
import com.mytube.app.ui.settings.VoicePickerViewModel
import com.mytube.app.ui.settings.rememberClipPlayer
import kotlinx.coroutines.flow.collectLatest
import com.mytube.app.ui.tv.LocalPageMargins
import com.mytube.app.ui.tv.PageMargins
import com.mytube.app.ui.tv.AssistantCues
import com.mytube.app.ui.tv.rememberAssistantSounds
import com.mytube.app.ui.tv.TightSpeech
import com.mytube.app.ui.tv.rememberSpeechOut
import com.mytube.app.ui.tv.rememberRemoteListener
import com.mytube.app.ui.tv.TvAgentOverlay
import com.mytube.app.ui.watch.MomentStill
import com.mytube.app.ui.tv.TvAgentVideo
import com.mytube.app.ui.tv.TvPlaying
import com.mytube.app.ui.shell.AppShell
import com.mytube.app.ui.shell.GlassMenu
import com.mytube.app.ui.shell.LocalBackdrop
import com.mytube.app.ui.shell.LocalGlassSourceActive
import com.mytube.app.ui.shell.LocalMiniPlayerRoom
import com.mytube.app.ui.shell.LocalNativeGlass
import com.mytube.app.ui.shell.FocusMemory
import com.mytube.app.ui.shell.LocalFocusMemory
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.shell.NativeGlassBridge
import com.mytube.app.ui.shell.NativeGlassRegistry
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.shell.MenuHost
import com.mytube.app.ui.shell.dismissMenuOnOutsidePress
import com.mytube.app.ui.shell.TabTopBar
import com.mytube.app.ui.shell.seekBack
import com.mytube.app.ui.shell.swipePages
import com.mytube.app.ui.shell.PageSide
import com.mytube.app.ui.shell.restingPage
import com.mytube.app.ui.shell.swipePaging
import com.mytube.app.ui.shell.edgeSwipeIsBack
import com.mytube.app.ui.shell.TabPress
import com.mytube.app.ui.shell.barTravel
import com.mytube.app.ui.shell.miniPlayerBottomInset
import com.mytube.app.ui.shell.tabPress
import com.mytube.app.ui.shell.rememberBarsVisible
import com.mytube.app.ui.shell.rememberLandingKnock
import com.mytube.app.ui.subscriptions.SubscriptionsScreen
import com.mytube.app.ui.subscriptions.SubscriptionsViewModel
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.tv.TvFilmsScreen
import com.mytube.app.ui.tv.TvFilmPageScreen
import com.mytube.app.ui.tv.TvHomeScreen
import com.mytube.app.ui.tv.TvLibraryActions
import com.mytube.app.ui.tv.TvLibraryScreen
import com.mytube.app.ui.tv.TvLibraryViewModel
import com.mytube.app.ui.tv.TvHomeViewModel
import com.mytube.app.ui.tv.TvSearchScreen
import com.mytube.app.ui.tv.TvShell
import com.mytube.app.ui.tv.TvBareTab
import com.mytube.app.ui.tv.TvClipPages
import com.mytube.app.ui.tv.ClipCorner
import com.mytube.app.ui.tv.TvClipCorner
import com.mytube.app.ui.tv.TvClipsScreen
import com.mytube.app.ui.tv.room
import com.mytube.app.ui.tv.TvSavedClipsScreen
import com.mytube.app.ui.tv.HeldOk
import com.mytube.app.ui.tv.LocalHeldOk
import com.mytube.app.ui.tv.TV_MINI_ROOM
import com.mytube.app.ui.tv.TvCornerVideo
import com.mytube.app.ui.tv.TvMiniPlayer
import com.mytube.app.ui.tv.hearsHeldOk
import com.mytube.app.ui.tv.onHeldOk
import com.mytube.app.ui.tv.fitsTheCorner
import com.mytube.app.ui.tv.TvWatchScreen
import com.mytube.app.ui.tv.WhoIsWatchingScreen
import com.mytube.app.ui.tv.asksWhoIsWatching
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.MiniPlayer
import com.mytube.app.ui.watch.PHONE_MAX_HEIGHT
import com.mytube.app.ui.watch.QueueItem
import com.mytube.app.domain.model.StartAt
import com.mytube.app.ui.watch.TV_MAX_HEIGHT
import com.mytube.app.ui.watch.WatchCast
import com.mytube.app.ui.watch.WatchLayer
import com.mytube.app.domain.model.asCastSong
import com.mytube.app.domain.player.SoundOwner
import com.mytube.app.domain.player.clipsArePlaying
import com.mytube.app.domain.repository.everySaved
import com.mytube.app.ui.clips.ClipGenresScreen
import com.mytube.app.ui.clips.ClipRegionsScreen
import com.mytube.app.ui.clips.ClipListViewModel
import com.mytube.app.ui.clips.ClipRelay
import com.mytube.app.ui.clips.ClipSource
import com.mytube.app.ui.clips.clipsMenu
import com.mytube.app.ui.clips.ClipsScreen
import com.mytube.app.ui.clips.ClipsViewModel
import com.mytube.app.ui.clips.FollowedClipChannelsScreen
import com.mytube.app.ui.clips.SavedClipsScreen
import com.mytube.app.ui.shell.tabBarFoot
import com.mytube.app.ui.watch.castQueueOf
import com.mytube.app.ui.watch.playedFrom
import com.mytube.app.ui.watch.WatchScreen
import com.mytube.app.ui.watch.WatchState
import com.mytube.app.ui.watch.refusalOf
import com.mytube.app.ui.watch.Refusal
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.watch.switchProfile
import com.mytube.app.ui.watch.WatchViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Which screen is showing.
 *
 * Four of them so far, and no navigation library. Compose Navigation earns its
 * keep with a back stack, deep links and state saved across several levels; none
 * of that exists yet, and choosing it now would be picking a dependency before
 * the shape it serves is known.
 *
 * The watch screen is the case that would normally force the decision, and it
 * argues the other way. Per the server charter it is *a layer over the tab
 * underneath*, dismissed by dragging down — so it is not a destination that
 * replaces what came before, and expressing it as one would mean fighting the
 * library to keep the tab composed while the layer is dragged off it.
 */
internal sealed interface Route {
    data object Deciding : Route
    data object Setup : Route
    /** The household's Plex, a row in Settings under the server's address. */
    data object Plex : Route
    /**
     * The television's "who's watching?", asked before Home on every launch.
     * See `WhoIsWatchingScreen` for why a phone never asks.
     */
    data object WhoIsWatching : Route
    data object Home : Route
    data object Search : Route
    data object Saved : Route
    /** The whole watch history as a page: the television's Library tile. On the phone History is a tab. */
    data object History : Route
    /** The channels this household follows, reached from Settings. */
    data object Subscriptions : Route
    data class Playlist(val playlistId: String) : Route
    data object Profile : Route
    /** The Vietnamese voice's levels and name, opened from Settings. */
    data object Voice : Route
    /** Which language the app reads in, opened from Settings. */
    data object Language : Route
    /** This app's own version, and the newer one when there is one. */
    data object Update : Route
    data class Channel(val channelId: String) : Route
    /**
     * One of a channel's own playlists, opened from its Playlists tab.
     *
     * The title travels so the page draws its header at once rather than after
     * the first page lands; the server sends it too, and the two agree.
     */
    data class ChannelPlaylist(
        val channelId: String,
        val playlistId: String,
        val title: String,
    ) : Route
    /** The News & Politics feed, reached from the More page (a chip page). */
    data object News : Route
    /** On-air broadcasts, a feed reached from the More page (a chip page). */
    data object Live : Route
    /** YouTube's music charts, reached from the More page (a chip page). */
    data object Chart : Route
    /** A shelf's grid; a library's is a section per genre. */
    data class FilmShelf(val key: String) : Route
    /** The household's playlists and Saved, a row in Settings. */
    data object Playlists : Route
    data class Film(val id: String) : Route
    /** The clips on a television, opened from a cover on Home's shelf. The tab is the same ones. */
    data object Clips : Route
    /** Behind the TikTok tab's corner button. */
    data object SavedClips : Route
    data class SavedClip(val clips: List<Clip>, val at: Int) : Route
    data object ClipChannels : Route
    data object ClipGenres : Route
    data object ClipRegions : Route
}

/**
 * The video being watched, and whether it is collapsed to the miniplayer.
 *
 * Not a route. A route is somewhere you are, and this is something that keeps
 * playing while you go elsewhere — modelling it as a destination is what made
 * leaving the screen the same act as stopping the video.
 */
/**
 * One more than the last, and nothing else is asked of it.
 *
 * Not a timestamp: two sessions opened in the same millisecond would share one,
 * and the whole point of this number is that two sittings never do. Not a UUID
 * either — this never leaves the process.
 */
private var sittings = 0L

private fun nextSittingId(): Long = ++sittings

private data class WatchSession(
    val videoId: String,
    /**
     * The sitting this video belongs to, and what the player is keyed on.
     *
     * A sitting outlives the video in it. Autoplay moves `videoId` on while the
     * same `WatchViewModel` keeps the same connection to the same player, which
     * is what lets a video advance with the screen off — building a new one is
     * `remember`, and `remember` is composition, and composition stops when the
     * app leaves the foreground.
     *
     * Generated once per `WatchSession(...)` and carried through `copy`, so
     * "open this video" starts a new sitting and "the last one finished" does
     * not.
     */
    val sittingId: Long = nextSittingId(),
    val minimised: Boolean = false,
    /** Where it opens: resumed, at zero when arrived at by pressing next, or at a passage's second. */
    val start: StartAt,
    /**
     * Whether opening this session should start the sound.
     *
     * True everywhere except the video restored from the last run of the app —
     * see `WatchViewModel.autoPlay`.
     */
    val autoPlay: Boolean = true,
    /**
     * Opening the miniplayer starts the sound: only the video put back at
     * launch, and only until it has first been opened or played. Paused and
     * collapsed after that, it opens paused, like any other.
     */
    val resumesWhenOpened: Boolean = false,
    /**
     * The ordered list this video was opened from, or empty.
     *
     * Carried through the whole run of videos rather than looked up again:
     * pressing next builds the following session from this one, so a channel
     * page sorted by Popular stays in that order for as long as it is being
     * played through. The web app carries the same thing in the URL; here there
     * is no URL, and the session is the equivalent.
     */
    val queue: List<QueueItem> = emptyList(),
)

private val WatchSession?.place: VideoPlace
    get() = when {
        this == null -> VideoPlace.None
        minimised -> VideoPlace.Small
        else -> VideoPlace.Full
    }

/**
 * How long a screen takes to arrive, in milliseconds.
 *
 * 260, inside the 150–300ms band where movement is read as movement rather than
 * as a wait. Below it the slide is a flicker that says nothing; above it the app
 * feels like it is thinking.
 */
private const val ROUTE_MILLIS = 260

/**
 * How deep a route sits, which is all the transition needs to know.
 *
 * Home is the ground. Everything opened from it is one level in, so it slides in
 * from the right and back out to the right — the direction every phone uses to
 * mean "this is on top of what you were looking at". Setup is the ground too:
 * it is where the app starts before there is a library, not somewhere you step
 * into from one.
 */
/**
 * Whether moving between two pages cross-fades rather than slides. Search
 * fades: it is a mode flipped into from the bar, not a page pushed onto a
 * stack, and a push/pop read as travel it is not. A shelf's See-all grid
 * fades with it, closed by its filter box's X rather than a back arrow. A
 * show's page is pushed and popped like any page ("sửa lại là push pop").
 */
internal fun fadesBetween(from: Route, to: Route): Boolean =
    listOf(from, to).any { it is Route.Search || it is Route.FilmShelf }

/**
 * Whether one page takes the other's place in a single frame, on a television.
 * A clip is black at its sides: slid and faded in, the cards it covers showed
 * through them, a flash either side of the clip.
 */
internal fun cutsBetween(from: Route, to: Route, television: Boolean): Boolean =
    television && listOf(from, to).any { it is Route.Clips || it is Route.SavedClip }

private fun depth(route: Route): Int = when (route) {
    // Ground, with Home: it is where a television's evening starts, and Home
    // arriving from it should slide in as a step forward, not back.
    is Route.Deciding, is Route.Home, is Route.WhoIsWatching -> 0
    // One level in, like every other row in Settings. It was ground with Home,
    // on the reasoning that it is where the app starts before there is a
    // library — and the consequence was that leaving it slid the wrong way, the
    // one screen in the menu whose animation disagreed with its neighbours. A
    // fresh install now slides in from the right on first launch, which is what
    // arriving somewhere looks like.
    is Route.Setup, is Route.Plex -> 1
    is Route.Search -> 1
    is Route.Subscriptions -> 1
    /**
     * Two, with [Route.Playlist], and for the same reason.
     *
     * The shelf used to be reached from Settings and was ground-plus-one like
     * every other row there. It is a row on the playlists page now — equal
     * depth, and `forward` is `target >= initial`, so leaving it slid the wrong
     * way. Reported the day it moved.
     */
    is Route.Saved -> 2
    is Route.History -> 2
    /**
     * Two, like [Route.Channel], and for that entry's reason.
     *
     * A playlist is reached *from* the playlists page, which is itself one level
     * in. At equal depths `forward` is `target >= initial`, so leaving one would
     * animate as another step inward.
     */
    is Route.Playlist -> 2
    /**
     * Two, and it is the only route that is.
     *
     * A channel is the one page reached *from* another page at depth 1 — from a
     * search result, from the saved shelf, from watch history — as well as from
     * Home. With it at 1 those pairs had equal depth, and `forward` is
     * `target >= initial`: leaving a channel for the history page it was opened
     * from counted as going *deeper*, so back slid the wrong way. Reported
     * exactly that way.
     *
     * Depth is what the direction is read from, so the fix belongs here rather
     * than in the transition: the channel genuinely is one level under whatever
     * listed it.
     */
    is Route.Channel -> 2
    // Three: reached from a channel's Playlists tab, which is itself at two.
    // Leaving it for the channel must slide back, so it sits one deeper.
    is Route.ChannelPlaylist -> 3
    // One: News, Live and Charts open over Home from the More page (itself a
    // chip page of Home, not a route), so they slide back onto Home.
    is Route.News, is Route.Live, is Route.Chart -> 1
    // A shelf opens from the Films tab; a film's page opens from it, or from
    // the tab itself, so it sits one deeper.
    is Route.FilmShelf -> 1
    is Route.Film -> 2
    is Route.Clips, is Route.ClipChannels, is Route.ClipGenres, is Route.ClipRegions -> 1
    is Route.SavedClips -> 2
    is Route.SavedClip -> 3
    // Opened from Settings.
    is Route.Profile, is Route.Playlists -> 1
    // Opened from Settings, which is a tab — so one level in, the same as the
    // saved shelf beside them in that menu.
    is Route.Voice, is Route.Language, is Route.Update -> 1
}

/**
 * The root.
 *
 * Takes the container rather than reaching for a global: every dependency any
 * screen has arrives through this one argument, which is what makes the graph
 * something a reader can follow and a test can replace.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun App(
    container: AppContainer,
    /**
     * Whether the platform draws the tab bar rather than Compose.
     *
     * True only from `MainViewController` on iOS 26, where the bar is a SwiftUI
     * view carrying the system's Liquid Glass. `MainActivity` does not pass it,
     * so the Android shell is the one it always was — the parameter exists so
     * that is provable from one line rather than argued about.
     *
     * See [ShellBridge] for what crosses, and for why the Compose tree is *not*
     * split into one controller per tab the way JetBrains' guide does it.
     */
    /**
     * Whether a platform layer over this scene draws the glass on the player.
     *
     * True on iOS 26 alone. It used to be `nativeTabBar` and to mean two things
     * — a SwiftUI tab bar *and* the player's panes — and the two came apart: the
     * bar went back to Compose because its three siblings could never leave it,
     * while the player's controls have to stay platform-drawn because they sit
     * over a video Compose cannot sample.
     */
    nativeGlass: Boolean = false,
    /**
     * Whether this is a television, decided by the entry point from what the
     * platform says the device is — see [LocalTelevision].
     *
     * **No default.** The rare value is the one that matters: a defaulted
     * `false` would be right on every phone and would put the phone's shell on
     * the one television, which is the call site nobody remembers.
     */
    television: Boolean,
) {
    // Null until the stored choice has been read. Nothing is drawn before then:
    // showing English for a frame to somebody who chose Vietnamese is the exact
    // flicker the web app avoided by reading its preference at module load.
    var language: Language? by remember { mutableStateOf(null) }

    LaunchedEffect(Unit) {
        val stored = container.serverRepository.language()
        // Empty means "follow the device", and it stays empty rather than being
        // resolved and written back. Storing what the phone happened to be set
        // to on the first launch freezes it there for ever.
        language = if (stored.isEmpty()) deviceLanguage() else Language.forTag(stored)
    }

    // Read with the language, before the first frame, for the same reason: the
    // glass must not draw for a frame on a device that turned it off.
    var wantsEffects: Boolean? by remember { mutableStateOf(null) }
    LaunchedEffect(Unit) { wantsEffects = container.preferencesRepository.effects() }

    val chosen = language ?: return
    val wanted = wantsEffects ?: return
    val effects = effectsOf(effectsSupported, television, wanted)

    CompositionLocalProvider(
        LocalStrings provides chosen.strings,
        LocalEffects provides effects,
        // The same flag, read where the glass is rather than passed to it. It is
        // one fact about the shell — whether a platform layer is drawing over
        // this scene — and the entry point is the only thing that knows it.
        LocalNativeGlass provides (nativeGlass && effects.on),
        LocalTelevision provides television,
        // Where focus goes back to when the player is put away — on a
        // television only; see `FocusMemory`.
        LocalFocusMemory provides remember(television) { if (television) FocusMemory() else null },
    ) {
        MytubeTheme {
            var route: Route by remember { mutableStateOf(Route.Deciding) }
            var history by remember { mutableStateOf(BackStack()) }
            var tab by remember { mutableStateOf(Tab.Home) }
            // This time on the current page (`Place.visit`), counted up from
            // [visits]; and the other page of the transition, whose state is
            // kept under its own visit while it leaves or arrives.
            var visits by remember { mutableLongStateOf(0L) }
            var visit by remember { mutableLongStateOf(0L) }
            var otherPage: Place? by remember { mutableStateOf(null) }
            // Each visited page's saved state (its lists' scroll above all),
            // so a page opens again by back or forward where it was read to.
            val pageStates = rememberSaveableStateHolder()
            var baseUrl by remember { mutableStateOf("") }
            // The household's Plex as the server last said, asked when the
            // address is known and told again by the Plex page. Films is on
            // the bar only while it answers; it is not asked again while the
            // app is open, so a Plex that drops for a moment does not take
            // the tab away from under somebody.
            var plexServer by remember { mutableStateOf(PlexServer.None) }
            // Null when nothing is playing. Held above the routes so that
            // changing tab, or stepping into settings, does not take the video
            // with it.
            var watching: WatchSession? by remember { mutableStateOf(null) }
            // What the save sheet was opened for, or null when it is shut.
            //
            // Hoisted here because six screens open the same sheet — Home,
            // history, a channel, the saved shelf, search and the watch layer —
            // and because a `GlassSheet` is an ordinary child of the root `Box`
            // rather than a popup: where it is written is where it sits, so it
            // has to be written last, once, above everything.
            var savingTarget: SaveTarget? by remember { mutableStateOf(null) }
            // Kept while the sheet plays its exit, so the rows do not vanish
            // mid-slide. `visible` is what the sheet animates on; this is what
            // it draws.
            var sheetOpen by remember { mutableStateOf(false) }
            // The voice picker: a new one each time it opens, so it reads the
            // list and this device's choice afresh, kept while it slides shut.
            var voicePickerSession by remember { mutableStateOf(0) }
            var voicePickerOpen by remember { mutableStateOf(false) }
            val clipPlayer = rememberClipPlayer()
            // Who wants to hear what the sheet applied, if anybody does.
            //
            // Only the watch screen does: its Save pill is lit from
            // `video.saved`, so it has to be told. A card's menu row reads
            // "Lưu vào playlist" whatever the answer, and has nothing to redraw.
            var savedSink: ((Boolean) -> Unit)? by remember { mutableStateOf(null) }
            // Every page that lists playlists asks again when this moves. They
            // are composed under the watch layer, so a save made there reaches
            // them by no arrival of their own.
            var playlistEdits by remember { mutableIntStateOf(0) }
            // The search agent's overlay, over whatever page is showing.
            var agentOpen by remember { mutableStateOf(false) }
            // Counts the taps that opened it: each puts the cursor in its field.
            var agentFocus by remember { mutableIntStateOf(0) }
            // Words for the plain search page, from the agent's See more.
            var searchSeed by remember { mutableStateOf("") }
            // Whether search is the agent on this device: the agent until turned off.
            var agentSearch by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { agentSearch = container.preferencesRepository.agentSearch() }
            // Whether Back on a television keeps the video in the corner.
            var tvMiniPlayer by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { tvMiniPlayer = container.preferencesRepository.tvMiniPlayer() }
            // This app's own updates, looked for only while it is on the screen.
            val updates = viewModel(key = "app-update") { AppUpdateViewModel(container.appUpdateRepository, container.updater) }
            val update by updates.state.collectAsStateWithLifecycle()
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            LaunchedEffect(updates, lifecycle) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { updates.checkWhileOpen() }
            }
            // Whether the TikTok tab is on this device's bar, or its rail.
            var clipsTab by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { clipsTab = container.preferencesRepository.clipsTab() }
            val openSaveSheet: (SaveTarget) -> Unit = { target ->
                savingTarget = target
                sheetOpen = true
                savedSink = null
            }
            // What has been watched this sitting, oldest first.
            //
            // Held here rather than in the watch ViewModel because it is a fact
            // about the *sitting*: a ViewModel is rebuilt for every video and
            // could not remember what came before it. Not persisted — "previous"
            // means previous in this sitting, and offering to go back to
            // something watched last week is not what the button says.
            val trail = remember { mutableStateListOf<String>() }
            // One scroll position per tab, owned here because a tab that is not
            // showing is not composed — and a `rememberLazyListState` inside a
            // screen dies with it, which is why every trip to another tab and
            // back put the feed at the top again.
            val tabScroll = Tab.entries.associateWith { rememberLazyListState() }
            // Kept above the route, so a playlist opened from the page comes back to where it was.
            val playlistsScroll = rememberLazyListState()
            // Home is a horizontal pager over the fixed chip row (More is its
            // last page, like YouTube's), so its state and one scroll position
            // per chip are owned here for the same reason the tab scrolls are: a
            // page swiped away is disposed, and a state remembered inside it would
            // reset to the top. Opens on Missed, the leftmost chip, which is the
            // household's catch-up feed and the one they asked to land on.
            val homePager = rememberPagerState(initialPage = HomeChips.row.indexOf(Chip.Missed).coerceAtLeast(0)) {
                HomeChips.row.size
            }
            val homePaging = swipePaging(homePager)
            val homeFeedScroll = remember { HomeChips.row.associate { it.key to LazyListState() } }
            // The Films tab is a pager on the phone too: All (the shelves), then
            // a page per genre of the library ([genrePages]). The genres arrive
            // with the films' ViewModel, made further down, and are copied here
            // so the bars and the tab press can reach the page on screen; each
            // genre's grid keeps its scroll here for Home's reason.
            var filmGenres by remember { mutableStateOf(emptyList<GenreRow>()) }
            val filmPageKeys = remember(filmGenres) { listOf("") + filmGenres.map { filmPageKey(it) } }
            val filmsPager = rememberPagerState { filmPageKeys.size }
            val filmsPaging = swipePaging(filmsPager)
            val filmGenreScroll = remember { mutableMapOf<String, LazyGridState>() }
            val filmGenreGrid = { key: String -> filmGenreScroll.getOrPut(key) { LazyGridState() } }
            // To the top of the Films page on screen: a second press on its
            // chip, or on the tab.
            suspend fun filmsPageTop(key: String) {
                filmGenreGrid(key).animateScrollToItem(0)
            }
            // The genre being read, by name: a refresh that moves its chip, or
            // takes it away, puts the pager on it, or back on All.
            var filmPageShown by remember { mutableStateOf("") }
            LaunchedEffect(filmsPager) {
                snapshotFlow { filmsPager.settledPage }.collect { page ->
                    filmPageShown = filmPageKeys.getOrElse(page) { "" }
                }
            }
            LaunchedEffect(filmPageKeys) {
                val page = pageKept(filmPageKeys, filmPageShown)
                if (page != filmsPager.currentPage) filmsPager.scrollToPage(page)
            }
            // The subscriptions page's scroll, for the tabs' reason: it is a
            // route, so it is not composed while anything else is, and a state
            // remembered inside it would die there.
            val subscriptionsScroll = rememberLazyListState()
            // How far the shell's bars have slid away, animated here rather than
            // inside the shell.
            //
            // The miniplayer is a *sibling* of the shell, not a child of it, and
            // it sits on the tab bar — so when the bar leaves, the bar's height
            // is no longer there to sit on and the player has to come down with
            // it. Animating this inside AppShell left the two disagreeing: the
            // bar slid away and the miniplayer stayed where the bar had been,
            // floating in the middle of the feed.
            //
            // 220ms: inside the 150–300ms band where motion reads as movement
            // rather than as a delay.
            // On Home the list that scrolls is the current chip's page, not a
            // per-tab list; elsewhere it is the tab's own. `rememberBarsVisible`
            // re-keys on the state it is handed, so a swipe to another chip hands
            // it that page's scroll.
            val bars = rememberBarsVisible(
                if (route is Route.Home && tab == Tab.Home) {
                    homeFeedScroll.getValue(HomeChips.row[homePager.currentPage].key)
                } else if (route is Route.Home && tab == Tab.Films) {
                    filmGenreGrid(filmPageKeys.getOrElse(filmsPager.currentPage) { "" })
                } else {
                    tabScroll.getValue(tab)
                },
            )
            val barsShowing = bars.showing

            /**
             * The one way to put an open video down on the bar.
             *
             * **It reveals the bars first, and that is the whole function.**
             * Without it the player lands on a bar that is still hidden-by-
             * scroll, so `collapsing` turns true in the same frame and the
             * capsule springs shut *underneath* the picture that has just
             * arrived — reported as *"ban đầu nó sẽ nằm lên trên sau đó auto
             * move xuống tabbar"*. The drag's landing point is computed from a
             * whole bar as well (see `landingFromBottomPx`), so a bar that
             * narrows on arrival puts the picture down beside itself.
             *
             * A function rather than four `copy(minimised = true)` calls: the
             * back gesture, the chevron, the drag and opening a channel all
             * collapse a video, and three of them would have forgotten the
             * reveal. `openChannel` is here for that reason too.
             */
            // **Changing screens puts the bars back.**
            //
            // The narrowed capsule exists to open a berth in the *tab bar* for
            // the miniplayer to walk into, and there is no tab bar on a channel,
            // a playlist or search. The player kept the narrowed geometry there
            // anyway — it reads the same `collapse` — so it sat on those pages
            // as a half-width bar with nothing beside it. Reported that way, with
            // the second half of the request being the part that decides where
            // this goes: *"nếu quay về lại home vẫn expand"*.
            //
            // So it is the **bars** that are put back rather than `collapse`
            // being forced to zero off Home: forcing it would leave `hidden`
            // still true underneath, and coming back to Home would snap the
            // capsule shut again. Revealing means the state is genuinely open,
            // and the next scroll is what closes it.
            //
            // Keyed on the route, so no call site has to remember — and four of
            // them would have.
            LaunchedEffect(route) { bars.reveal() }

            fun collapseWatch() {
                val open = watching ?: return
                bars.reveal()
                watching = open.copy(minimised = true)
            }
            // The close button's act, for the television's back. Held here
            // rather than in the handler because the ViewModel is built further
            // down and this has to reach it: see `stopWatch`, set where it is.
            var stopWatch: () -> Job? by remember { mutableStateOf({ null }) }
            fun closeWatch() {
                stopWatch()
                watching = null
                trail.clear()
            }
            // The video playing on the television, for its agent and its Back;
            // null with none.
            var playingOnTv: TvPlaying? by remember { mutableStateOf(null) }
            // The television's player into the corner; false where Settings or
            // the video itself keeps nothing there.
            fun shrinkToCorner(): Boolean {
                val fits = tvMiniPlayer && playingOnTv?.fitsTheCorner() == true
                if (fits) collapseWatch()
                return fits
            }
            // Off the whole screen, closed where it has no corner to go to.
            fun putTvPlayerDown() {
                if (!shrinkToCorner()) closeWatch()
            }
            // A page sliding over the expanded watch screen, or off it, as iOS
            // pushes onto a player: the pages are drawn above the watch layer
            // while it happens, and the route under the video ([coverRoute])
            // is not drawn at all. Without it the video vanished in one frame
            // and the page it had covered slid away under the new one.
            var overWatch by remember { mutableStateOf(false) }
            // Which way the pages slide: set by the act, `navigate` or `goBack`.
            var goingBack by remember { mutableStateOf(false) }
            var coverRoute: Route? by remember { mutableStateOf(null) }
            // Put the video down once the page has covered it, not before.
            var collapseWhenCovered by remember { mutableStateOf(false) }
            // Expanded under a page about to slide off it: already in place,
            // with no rise from the bottom.
            var riseQuietly by remember { mutableStateOf(false) }

            fun forgetPages(pages: List<Place>) = pages.forEach { pageStates.removeState(pageKey(it.route, it.visit)) }
            // The visit a page of the transition is drawn as: the current one,
            // the other one, or (a third, mid-way) the nearest kept.
            fun visitOf(page: Route): Long = when {
                page == route -> visit
                otherPage?.route == page -> otherPage!!.visit
                else -> (history.places + history.ahead).lastOrNull { it.route == page }?.visit ?: -1L
            }

            // The one way to open a page: where it was opened from is kept, the
            // video expanded over it included.
            fun navigate(to: Route) {
                // A page over the television's player puts it down first: there
                // is no page sliding over a video there, and back from the page
                // is the one it was opened from, the video still in the corner.
                if (television && watching.place == VideoPlace.Full) putTvPlayerDown()
                val expanded = watching?.takeIf { !it.minimised }
                if (to == route && expanded == null) return
                goingBack = false
                val here = Place(route, tab, expanded?.videoId.orEmpty(), visit)
                forgetPages(history.ahead)
                history = history.push(here)
                if (to != route) {
                    otherPage = here
                    visit = ++visits
                }
                when {
                    expanded == null -> Unit
                    // The page is already under the video: nothing to slide in.
                    to == route -> collapseWatch()
                    else -> {
                        coverRoute = route
                        overWatch = true
                        collapseWhenCovered = true
                    }
                }
                route = to
            }
            // Expand the video a page was opened over, under that page, so the
            // page can slide off it. False when that video is no longer playing.
            fun uncoverWatch(place: Place): Boolean {
                val open = watching ?: return false
                if (open.videoId != place.watched) return false
                if (open.minimised) {
                    riseQuietly = true
                    watching = open.copy(minimised = false)
                }
                coverRoute = place.route
                overWatch = true
                return true
            }
            // The page settled: the video put down if a page now covers it, and
            // the pages back under the watch layer.
            fun settle() {
                if (collapseWhenCovered) collapseWatch()
                collapseWhenCovered = false
                overWatch = false
                coverRoute = null
                riseQuietly = false
            }
            // The one way back from a page, by its arrow, the edge or the system:
            // the place it was opened from, and the video it was opened over if
            // that video is still the one playing. One opened since is not brought
            // back up; back has already put it down once.
            fun goBack() {
                val here = Place(route, tab, "", visit)
                val (place, rest) = history.pop(here) ?: run {
                    route = Route.Home
                    return
                }
                // The video brought back up over this very page leaves no
                // page to go forward to.
                history = if (place.route == route) rest.copy(ahead = history.ahead) else rest
                goingBack = true
                if (place.route == route) {
                    // The video was opened over this very page: expand it.
                    watching?.takeIf { it.videoId == place.watched }?.let { watching = it.copy(minimised = false) }
                } else {
                    uncoverWatch(place)
                }
                if (place.route != route) otherPage = here
                route = place.route
                tab = place.tab
                visit = place.visit
            }
            // A swipe left, as in Slack: the page just gone back from, opened
            // again where it was read to, its video left down.
            fun goForward() {
                val here = Place(route, tab, "", visit)
                val (place, rest) = history.forward(here) ?: return
                history = rest
                goingBack = false
                otherPage = here
                route = place.route
                tab = place.tab
                visit = place.visit
            }
            // A new start: the profile question answered, or another profile.
            fun startOver() {
                forgetPages(history.ahead)
                history = BackStack()
                goingBack = false
                visit = ++visits
                route = Route.Home
            }
            // Another tab: the way forward from the last one is forgotten.
            LaunchedEffect(tab) {
                val left = history.leftFor(tab)
                if (left != history) {
                    forgetPages(history.ahead)
                    history = left
                }
            }
            val openChannel: (String) -> Unit = { navigate(Route.Channel(it)) }

            // The pages' transition, seekable so the back swipe can hold it
            // partway: the page under is composed and drawn arriving as the
            // finger moves, not only once back is decided.
            val routes = remember { SeekableTransitionState<Route>(Route.Deciding) }
            val transition = rememberTransition(routes, label = "route")
            var swiping by remember { mutableStateOf(false) }
            LaunchedEffect(route) {
                routes.animateTo(route)
                settle()
            }
            // A page swipe's moves and its release, handled one at a time in
            // the order they happened. Handled concurrently, a move that arrived
            // late seeked the transition after the release had started it back,
            // which stopped it there: the page held a few points off the edge
            // with the one under it showing, for good.
            val swipes = remember { Channel<PageSwipe>(Channel.UNLIMITED) }
            LaunchedEffect(Unit) {
                var target: Route = Route.Home
                var side = PageSide.Back
                var toWatch = false
                while (true) {
                    var event = swipes.receive()
                    // Only the latest of a run of moves matters.
                    while (event is PageSwipe.Move) event = swipes.tryReceive().getOrNull() ?: break
                    when (event) {
                        is PageSwipe.Move -> {
                            if (!swiping) {
                                side = event.side
                                if (side == PageSide.Back) {
                                    val place = history.places.lastOrNull()
                                    target = place?.route ?: Route.Home
                                    otherPage = place
                                    toWatch = place != null && place.route != route && uncoverWatch(place)
                                } else {
                                    val place = history.aheadOn(tab) ?: continue
                                    target = place.route
                                    otherPage = place
                                }
                                swiping = true
                                goingBack = side == PageSide.Back
                            }
                            routes.seekTo(event.fraction, target)
                        }
                        is PageSwipe.Release -> {
                            if (!swiping) continue
                            if (event.commit) {
                                if (side == PageSide.Back) goBack() else goForward()
                            } else {
                                routes.seekBack(target, ROUTE_MILLIS)
                                if (toWatch) collapseWhenCovered = true
                                settle()
                            }
                            swiping = false
                            toWatch = false
                        }
                    }
                }
            }
            // The voice picker's two reaches into the playing video, set the
            // same way: a sample pauses it, and a chosen voice reads it again.
            var pauseWatch: () -> Unit by remember { mutableStateOf({}) }
            // The playing sitting's `openAgain`, false when nothing plays here.
            var openWatchAgain: (List<QueueItem>, StartAt) -> Boolean by remember { mutableStateOf({ _, _ -> false }) }
            var voiceToWatch: (String) -> Unit by remember { mutableStateOf({}) }
            var switchesToWatch: () -> Unit by remember { mutableStateOf({}) }
            // The clips are what is on the screen: the video on the bar is
            // paused and put out of sight for as long as they are, and there
            // again, still paused, once they are left.
            val clipsPage = route is Route.Clips || route is Route.SavedClip || route is Route.Home && tab == Tab.Clips
            val clipsFront = watching?.minimised != false && clipsPage
            // The clip in a television's corner, over every page but the clips'
            // own; it and the video there take each other's place.
            var clipCorner: ClipCorner? by remember { mutableStateOf(null) }
            val clipRelay = remember { ClipRelay() }
            DisposableEffect(clipRelay) { onDispose { clipRelay.drop() } }
            // The one the clips' page was opened on from there: its page plays
            // on with it, and the way to it on the rail stays for Back.
            var expandedClip: ClipCorner? by remember { mutableStateOf(null) }
            LaunchedEffect(clipsPage) { if (clipsPage) clipCorner = null }
            val clipsHaveSound = clipsFront || clipCorner != null
            LaunchedEffect(clipsHaveSound) {
                if (clipsHaveSound) {
                    SoundOwner.giveToClips()
                    pauseWatch()
                } else {
                    SoundOwner.giveToVideo()
                    switchesToWatch()
                }
            }
            // The tab bar goes with everything else over a clip. Written and
            // read outside composition: it changes under a swipe.
            val clipsBare = remember { mutableStateOf(false) }
            // The household's speakers. The store outlives every screen — a
            // speaker plays on whatever page is open — and stops asking while
            // the app is in the background. The two acts below reach the watch
            // ViewModel the way `stopWatch` does: set where it is built.
            val castScope = rememberCoroutineScope()
            val cast = remember {
                CastStore(container.castRepository, container.preferencesRepository, castScope, upNext = { id ->
                    container.videoRepository.upNext(id).videos.map { it.asCastSong() }
                }) }
            val castState by cast.state.collectAsStateWithLifecycle()
            var castFromWatch: (CastDevice) -> Unit by remember { mutableStateOf({}) }
            // Anything of the cast's over the page. The player's own controls
            // are drawn by the platform above every Compose pixel on iOS 26, so
            // they are switched off while one is up, or they float over it.
            val yieldsToSpeaker = yieldsToSpeaker(castState.casting, television)
            val castCovering = castState.pickerOpen || castState.asking || castState.notice != CastNotice.None
            // Whether this phone is playing a video itself. A speaker started
            // from another phone is then that phone's business: this one keeps
            // its own player and only lights the cast button.
            var playingHere by remember { mutableStateOf(false) }
            // The speaker this phone's watch screen and miniplayer stand for, or
            // null. While there is one the watch screen follows its song and is
            // the remote; the phone's own player sits paused underneath.
            // A film is no exception: opening one ends the casts, and a film
            // only put back as the miniplayer at launch gives way to a
            // speaker found playing, as any video does.
            val castSpeaker = castState.speaker.takeIf { !television && !playingHere }
            // The queue row held by its handle, above the list so every row reads it.
            val queueDrag = remember { QueueDrag<CastItem>() }
            // The song the screen should be on: the one just sent, until the
            // speaker answers, and then the speaker's own.
            val castVideo = castState.pending.ifEmpty { castSpeaker?.current?.videoId.orEmpty() }
            val castRemoteOpen = castState.remote != CastRemote.Closed
            // The watch screen follows the speaker onto each song, and opens
            // when the store does — a cast just started, a song just picked, or
            // the app reopened mid-cast — so it is never the page of a song the
            // speaker left.
            LaunchedEffect(castVideo, castRemoteOpen) {
                if (castVideo.isEmpty()) return@LaunchedEffect
                val open = watching
                watching = when {
                    open == null -> WatchSession(castVideo, minimised = !castRemoteOpen, autoPlay = false, start = StartAt.Resume)
                    open.videoId != castVideo || (castRemoteOpen && open.minimised) -> open.copy(
                        videoId = castVideo,
                        start = StartAt.Resume,
                        minimised = open.minimised && !castRemoteOpen,
                    )
                    else -> open
                }
            }
            // The phone's volume buttons are the speaker's while it plays.
            FollowVolume(castSpeaker?.volume.takeUnless { clipsFront }, cast::volume)
            // And the other way: the watch screen open is the remote open, which
            // is asked about every second; collapsed, every five.
            LaunchedEffect(castSpeaker != null, watching?.minimised) {
                if (castSpeaker == null) return@LaunchedEffect
                if (watching?.minimised == false) cast.showSpeaker() else cast.closeRemote()
            }
            // Every "open this video" in the app. While a speaker plays, the
            // video goes to the speaker and the watch screen opens on it — the
            // remote; otherwise it plays here.
            // The video already playing, opened again: the same sitting,
            // expanded, playing on where it is. A new one loaded it again
            // and went back to the second the server last kept.
            fun playOnIfOpen(id: String, queue: List<QueueItem>, start: StartAt): Boolean {
                val open = watching?.takeIf { it.videoId == id } ?: return false
                if (!openWatchAgain(queue, start)) return false
                watching = open.copy(minimised = false, queue = queue, resumesWhenOpened = false)
                return true
            }
            fun playFrom(id: String, queue: List<QueueItem>, start: StartAt) {
                clipCorner = null
                // Before its player is there, which is at once.
                SoundOwner.giveToVideo()
                // A film plays here, and only here: the speakers are for music,
                // and the server casts nothing of Plex's. Opening one ends the
                // phone's casts (`filmOpened`); a television casts nothing.
                if (isFilmId(id)) {
                    if (!television) cast.filmOpened()
                    if (!playOnIfOpen(id, queue, start)) watching = WatchSession(id, queue = queue, start = start)
                    return
                }
                if (!television && !playingHere && cast.pick(castQueueOf(id, queue), listed = queue.mapTo(HashSet()) { it.id })) {
                    watching = watching?.copy(videoId = id, queue = queue, start = StartAt.Resume, minimised = false)
                        ?: WatchSession(id, queue = queue, autoPlay = false, start = StartAt.Resume)
                    return
                }
                if (!playOnIfOpen(id, queue, start)) watching = WatchSession(id, queue = queue, start = start)
            }
            // Whichever row of a list is pressed, the whole list plays. A
            // film's is its own: the episodes after it.
            fun openVideo(id: String, queue: List<QueueItem> = emptyList(), start: StartAt) =
                playFrom(id, if (isFilmId(id)) queue else queue.playedFrom(id), start)
            var resumeFromSpeaker: (CastHandback) -> Unit by remember {
                mutableStateOf({ back: CastHandback -> watching = WatchSession(back.videoId, start = StartAt.Resume) })
            }
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) { cast.setForeground(false) }
            LifecycleEventEffect(Lifecycle.Event.ON_START) { cast.setForeground(true) }
            // Home opens on Missed every time the app is brought up, not wherever
            // the pager was last left. The `initialPage` alone is not enough,
            // because `rememberPagerState` restores its saved page across a
            // relaunch and overrides it, so the catch-up feed is asked for again
            // here. `requestScrollToPage` rather than a suspend scroll: it is
            // instant and works before the pager has been laid out, which is the
            // case the moment the app comes up.
            LifecycleEventEffect(Lifecycle.Event.ON_START) {
                homePager.requestScrollToPage(HomeChips.row.indexOf(Chip.Missed).coerceAtLeast(0))
            }
            // The television player's half of back: takes away what is over the
            // picture and says whether there was anything. See `TvWatchContent`.
            var tvWatchBackStep: () -> Boolean by remember { mutableStateOf({ false }) }
            // The same for the clips, while they are what is on the screen.
            var tvClipsBackStep: () -> Boolean by remember { mutableStateOf({ false }) }
            val tvBareTab = remember { TvBareTab() }
            // Focus handed back to the page the player was opened from, on a
            // television. Marked as the player opens — before anything in it
            // takes focus — and restored once it has gone and the page under it
            // is drawn again: two frames, one to remove the player and one to
            // place what it covered.
            //
            // Never to the clips: they take focus themselves whenever they are
            // on the screen, having most of the time no control to hand it to.
            val focusMemory = LocalFocusMemory.current
            // The television's player is up. One predicate for every rule that
            // depends on it — the page under it hidden, nothing under it
            // focusable, focus marked and handed back — so they cannot disagree.
            val tvPlayerUp = television && watching.place == VideoPlace.Full
            var playerMark by remember { mutableStateOf(FocusTrail.None) }
            LaunchedEffect(tvPlayerUp) {
                if (focusMemory == null) return@LaunchedEffect
                if (tvPlayerUp) {
                    playerMark = focusMemory.mark()
                } else {
                    awaitPlaced()
                    if (!clipsPage) playerMark.restore()
                    playerMark = FocusTrail.None
                }
            }
            // The same for a page opened from the tabs, which stay composed
            // underneath it on a television: marked as Home is left, restored as
            // it is come back to. A page arriving is handed focus — nothing on
            // it asks, and focus left on the covered tabs would drive them
            // unseen.
            val pageFocus = remember { FocusRequester() }
            // The control a page names as its first, when the first in its
            // tree is not it — see [LocalPageEntry].
            val pageEntry = remember { FocusRequester() }
            val focusManager = LocalFocusManager.current
            var lastRoute: Route by remember { mutableStateOf(Route.Deciding) }
            var tabsMark by remember { mutableStateOf(FocusTrail.None) }
            LaunchedEffect(route) {
                if (focusMemory == null) return@LaunchedEffect
                val from = lastRoute
                lastRoute = route
                if (from is Route.Home && route !is Route.Home) {
                    // Opened from the player, the last controls focused were
                    // the player's, gone with it: the tab's are the ones the
                    // player was opened over.
                    tabsMark = playerMark.takeIf { it !== FocusTrail.None } ?: focusMemory.mark()
                }
                // Off what it covers: focus comes with the page at rest.
                // Unforced first, for [claimFocus]'s reason: the saved page keeps its cover.
                if (route is Route.Clips || route is Route.SavedClip) {
                    focusManager.clearFocus(force = false)
                    focusManager.clearFocus(force = true)
                }
                awaitPlaced()
                when {
                    // One brought back from the corner goes back to where that was asked.
                    clipsPage -> if (expandedClip == null) tabsMark = FocusTrail.None
                    // Off the covered tabs at once, and onto the page when it
                    // has something to hold focus — see [claimFocus].
                    //
                    // A page reached from a page is composed again when it is
                    // come back to — only the tabs stay composed under what
                    // they open. Its state is kept with its visit, scroll
                    // included, so its first control is the one on show.
                    route !is Route.Home -> claimFocus(focusManager, pageEntry, pageFocus)
                    // Nothing is marked for a clip opened from its cover: Home
                    // puts focus on that shelf itself.
                    from !is Route.Home -> {
                        tabsMark.restore()
                        tabsMark = FocusTrail.None
                    }
                }
            }
            // Two answers to "get out of the way", and which one applies is
            // decided by whether there is anything to keep on screen.
            //
            // With the miniplayer up the bar **collapses**: the tab capsule
            // narrows to the selected glyph and the player moves down into the
            // room that opens beside it. Sliding it away instead would take the
            // player with it — it rests on the bar — and the one thing saying
            // something is still playing would leave the screen.
            //
            // With nothing playing there is nothing to keep, so the bar slides
            // off the bottom as it always has.
            // Only once the player *is* a bar.
            //
            // While the video is expanded the watch layer covers the shell, and
            // the drag that collapses it has to land where a whole bar is — the
            // landing point is computed from the same terms, so a bar that had
            // already narrowed would put the picture down beside itself.
            val travel = barTravel(
                barsShowing = barsShowing,
                playerRestsOnBar = watching?.minimised == true && !clipsFront,
            )
            val collapsing = travel.bottomCollapsed
            // **Two numbers, because the two bars answer different questions.**
            //
            // It was one, `if (barsShowing || collapsing) 0f else 1f`, handed to
            // both — so anything playing pinned the top bar and the chip row as
            // well, and neither ever left again. The bottom bar is the one the
            // miniplayer rests on; the top bar has nothing on it. See
            // [barTravel], which holds the rule where a test can read it.
            // Kept as a number rather than deleted: the miniplayer's offset and
            // the drag's landing point are both built from it, and the day the
            // tab bar earns a reason to leave again it is one value to change
            // rather than four call sites to find.
            val barsHidden = 0f
            val topHidden by animateFloatAsState(
                targetValue = if (travel.topHidden) 1f else 0f,
                animationSpec = tween(220),
                label = "top-bar",
            )
            // A spring, where the slide is a tween.
            //
            // The slide is a thing leaving; this is a thing changing shape, and
            // a shape that arrives with a little overshoot reads as a pane
            // settling rather than as a value being animated. No bounce —
            // `DampingRatioNoBouncy` — because three pieces move together and a
            // bounce on a row of them reads as wobble.
            val collapse by animateFloatAsState(
                targetValue = if (collapsing) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "collapse",
            )
            val scope = rememberCoroutineScope()
            // How the Vietnamese voice sounds. Held here rather than inside the
            // watch screen because Settings is where it is now edited and the
            // watch screen is where it takes effect — two tabs apart, so the
            // value has to live above both of them.
            //
            // All three are this device's. The voice is its TTS voice, empty
            // for the household's default.
            var voiceLevel by remember { mutableStateOf(DEFAULT_VOICE_LEVEL) }
            var duckLevel by remember { mutableStateOf(DEFAULT_DUCK_LEVEL) }
            // One level, dragged in Settings and in the captions menu over a
            // video and over a clip.
            val onDuckLevel: (Float) -> Unit = { level ->
                duckLevel = level
                scope.launch { container.preferencesRepository.setDuckLevel(level) }
            }
            var voice by remember { mutableStateOf("") }
            // What was open when the app was last closed, put back as the
            // miniplayer.
            //
            // Restored **stopped**, and only once: `Unit` rather than `baseUrl`,
            // because this must not reach back for a video every time the
            // address is re-read — somebody who closed the bar deliberately
            // would find it back a moment later.
            LaunchedEffect(Unit) {
                // Not on a television: its corner is for a video somebody has
                // just put down, and one there at launch was put down by nobody.
                if (television) return@LaunchedEffect
                val last = container.preferencesRepository.lastVideoId()
                // Not over a speaker's song, if one was found first.
                if (last.isNotEmpty() && watching == null) {
                    watching = WatchSession(
                        last, minimised = true, autoPlay = false, resumesWhenOpened = true, start = StartAt.Resume,
                        queue = container.preferencesRepository.lastList().map { QueueItem(it) },
                    )
                }
            }
            // Written whenever what is open changes, and cleared when the
            // miniplayer's X is pressed. Closing is a statement — "I am done
            // with this" — and an app that puts it back on the next launch has
            // not listened.
            LaunchedEffect(watching?.videoId) {
                runCatching {
                    container.preferencesRepository
                        .setLastVideoId(watching?.videoId.orEmpty())
                }
            }
            LaunchedEffect(baseUrl) {
                voiceLevel = container.preferencesRepository.voiceLevel()
                duckLevel = container.preferencesRepository.duckLevel()
                voice = container.preferencesRepository.ttsVoice()
            }
            // The household, and who this device is. Read once the address is
            // known; an empty list is the honest answer for a server that is not
            // answering, and for a house of one there is nothing to pick.
            var profiles: List<Profile> by remember { mutableStateOf(emptyList()) }
            var profileId by remember { mutableStateOf("") }
            val clipsViewModel: (ClipSource) -> ClipsViewModel = { source ->
                ClipsViewModel(container.clipRepository, container.narrationRepository, container.preferencesRepository, source, profileId, television)
            }
            // The tab's own, wherever it is asked for: the countries page changes what comes next on it.
            val clipsForYou: @Composable () -> ClipsViewModel = {
                viewModel(key = "clips-$baseUrl-$profileId") { clipsViewModel(ClipSource.ForYou) }
            }
            // The pages behind the tab's menu, each with its own list.
            val savedClips: @Composable () -> ClipListViewModel<Clip> = {
                viewModel(key = "clips-saved-$baseUrl-$profileId") { ClipListViewModel(container.clipRepository::everySaved) }
            }
            val clipChannels: @Composable () -> ClipListViewModel<ClipChannel> = {
                viewModel(key = "clips-channels-$baseUrl-$profileId") { ClipListViewModel(container.clipRepository::followed) }
            }
            val clipGenres: @Composable () -> ClipListViewModel<ClipChoice> = {
                viewModel(key = "clips-genres-$baseUrl-$profileId") { ClipListViewModel(container.clipRepository::genres) }
            }
            val clipRegions: @Composable () -> ClipListViewModel<ClipChoice> = {
                viewModel(key = "clips-regions-$baseUrl-$profileId") { ClipListViewModel(container.clipRepository::regions) }
            }
            val tvClipPages: @Composable () -> TvClipPages = {
                val clips = clipsForYou()
                TvClipPages(
                    channels = clipChannels(),
                    genres = clipGenres(),
                    regions = clipRegions(),
                    onChooseGenres = container.clipRepository::chooseGenres,
                    onChooseRegions = {
                        container.clipRepository.chooseRegions(it)
                        clips.chooseAgain()
                    },
                    onOpenSaved = { navigate(Route.SavedClips) },
                )
            }
            // Everything playing belongs to the person who was watching: their
            // history, their rail, their saved shelf. Left up, the video would
            // be one member's evening carried into another's.
            fun openAs(profile: Profile) {
                val lastPlace = stopWatch()
                watching = null
                clipCorner = null
                trail.clear()
                scope.launch {
                    switchProfile(lastPlace) { container.serverRepository.setProfileId(profile.id) }
                    // After the write: every list asked again is the new profile's.
                    cast.profileChanged()
                    profileId = profile.id
                    tab = Tab.Home
                    startOver()
                }
            }
            // Hoisted out of the route, because two screens act on one list: the
            // page shows it, and a playlist deleted from *inside* a collection
            // has to leave it. Held in the activity's store by `viewModel()`, it
            // outlives the route — so without being told, the deleted row stayed
            // on the page, opened nothing, and was gone only after a restart.
            // Reported exactly that way.
            val films = viewModel(key = "films-$baseUrl-$profileId-${chosen.code}") { FilmsViewModel(container.filmRepository) }
            // The search agent's conversation, kept in the activity's store so
            // the overlay closed and opened again finds it as it was left.
            val agent = viewModel(key = "agent-$baseUrl-$profileId-${chosen.code}") {
                AgentViewModel(container.agentRepository, container.videoRepository)
            }
            // The agent asked about the video being watched: a conversation of
            // its own per video, in a panel under the picture. Its own
            // instance, so the search agent's conversation is not disturbed.
            val videoAgent = viewModel(key = "video-agent-$baseUrl-$profileId-${chosen.code}") {
                AgentViewModel(container.agentRepository, container.videoRepository)
            }
            var videoAgentOpen by remember { mutableStateOf(false) }
            var videoAgentFocus by remember { mutableIntStateOf(0) }
            // The panel belongs to the expanded player: it goes with it.
            LaunchedEffect(watching?.minimised, watching == null) {
                if (watching == null || watching?.minimised == true) videoAgentOpen = false
            }
            val dictation = if (television) null else rememberDictation(chosen.code)
            // Opened over a playing video, the television's overlay pauses it
            // while it listens and speaks, and plays it on as it closes.
            var resumeUnderTvAgent by remember { mutableStateOf(false) }
            fun closeAgent(resume: Boolean) {
                agentOpen = false
                if (resume && resumeUnderTvAgent) playingOnTv?.play()
                resumeUnderTvAgent = false
            }
            // Off a television's clips, by Back or a held OK: into the corner,
            // where a video that was there gives it its place, and to the page
            // they were opened from; the tab goes Home.
            fun leaveClips(viewModel: ClipsViewModel, page: Route, paused: Boolean) {
                val clip = viewModel.state.value.current
                if (tvMiniPlayer && clip != null) {
                    closeWatch()
                    clipRelay.pass()
                    clipCorner = ClipCorner(viewModel, clip, page, paused)
                }
                expandedClip = null
                if (route is Route.Home) tab = Tab.Home else goBack()
            }
            // The corner's video or clip, on the whole screen again: false with none.
            fun expandCorner(): Boolean {
                clipCorner?.let {
                    closeAgent(resume = false)
                    clipRelay.pass()
                    expandedClip = it
                    navigate(it.page)
                    return true
                }
                if (watching.place != VideoPlace.Small) return false
                closeAgent(resume = true)
                watching = watching?.copy(minimised = false)
                return true
            }
            val heldOk = remember { HeldOk() }
            val cornerVideo = remember { TvCornerVideo(expand = { expandCorner() }, turnOff = { closeWatch(); clipCorner = null }) }
            // A card opens where any of its kind opens: a YouTube row written
            // into the library first, a film by the rule its poster follows.
            // The overlay goes once the video is on its way.
            fun openAgentCard(card: AgentCard, cards: List<AgentCard>, continuing: Boolean) {
                when (card) {
                    is AgentCard.OfFilm -> {
                        val beside = cards.filterIsInstance<AgentCard.OfFilm>().map { it.film }
                        when (val press = posterPress(card.film, beside, continuing)) {
                            is PosterPress.Play -> {
                                closeAgent(resume = false)
                                openVideo(press.id, press.queue, start = StartAt.Resume)
                            }
                            is PosterPress.OpenPage -> {
                                closeAgent(resume = true)
                                navigate(Route.Film(press.id))
                            }
                        }
                    }
                    is AgentCard.OfChannel -> {
                        closeAgent(resume = true)
                        navigate(Route.Channel(card.channel.id))
                    }
                    is AgentCard.OfVideo -> agent.openVideo(card.video, cards) { id, queue ->
                        closeAgent(resume = false)
                        // A passage found in the captions opens where it is said.
                        openVideo(id, queue, card.start)
                    }
                }
            }
            // "Mở luôn": the one card the agent is sure of opens by itself, and
            // a film plays rather than showing its page.
            val autoOpen by rememberUpdatedState { opening: AgentOpening ->
                openAgentCard(opening.card, opening.cards, continuing = true)
            }
            LaunchedEffect(agent) { agent.opens.collect { autoOpen(it) } }
            LaunchedEffect(videoAgent) {
                videoAgent.opens.collect {
                    videoAgentOpen = false
                    autoOpen(it)
                }
            }
            // The overlay never covers the expanded player, and does not come
            // back over it once collapsed.
            LaunchedEffect(watching?.minimised) { if (!television && watching?.minimised == false) agentOpen = false }
            fun startListening() {
                val listener = dictation ?: return
                pauseWatch()
                agent.listeningStarted()
                listener.start(onHeard = agent::heard, onRefused = agent::micRefused)
            }
            fun stopListening() {
                if (agent.state.value.listening) dictation?.finish { agent.listeningEnded(it, AgentAbout.Anything) }
            }
            // The television listens through the remote: its recording is made
            // out by the gateway, and the answer to a spoken question is said
            // in this device's narration voice.
            val remoteListener = if (television) rememberRemoteListener() else null
            val assistantSounds = if (television) rememberAssistantSounds() else null
            val speechOut = if (television) rememberSpeechOut() else null
            val cues = remember(clipPlayer, speechOut, assistantSounds) {
                if (speechOut == null || assistantSounds == null) null else AssistantCues(clipPlayer, speechOut, assistantSounds)
            }
            // Opened over the full-screen video, the overlay asks about it (the
            // gateway still finds anything else asked). With the video in the
            // corner somebody is looking for something else.
            var tvAgentOverVideo by remember { mutableStateOf(false) }
            fun tvAbout(): AgentAbout = playingOnTv?.takeIf { tvAgentOverVideo }?.about?.invoke() ?: AgentAbout.Anything
            fun listenOnTv() {
                val listener = remoteListener ?: return
                val cue = cues ?: return
                val about = tvAbout()
                pauseWatch()
                agent.listeningStarted()
                cue.listening()
                listener.start { wav ->
                    cue.recorded(heldSomething = wav != null)
                    agent.recorded(wav, about)
                }
            }
            fun openTvAgent() {
                // A press while it is open listens again, about what it was opened over.
                if (!agentOpen) {
                    val playing = playingOnTv
                    tvAgentOverVideo = playing != null && tvPlayerUp
                    resumeUnderTvAgent = playing?.isPlaying() == true
                }
                val about = tvAbout()
                if (about is AgentAbout.Video) agent.watching(about.id)
                agent.opened(about)
                agentOpen = true
                listenOnTv()
            }
            // Over the shelves, the overlay hands focus back to the card it
            // covered, as the player does. Left to the focus search, it went
            // to the first control on the page: the header's microphone
            // (seen on the Chromecast). Over the player, `covered` does it.
            var agentMark by remember { mutableStateOf(FocusTrail.None) }
            LaunchedEffect(agentOpen) {
                if (focusMemory == null || tvPlayerUp || clipsFront) return@LaunchedEffect
                if (agentOpen) {
                    agentMark = focusMemory.mark()
                } else {
                    awaitPlaced()
                    agentMark.restore()
                    agentMark = FocusTrail.None
                }
            }
            // A confident answer takes the video to its moment; it plays from
            // there once the overlay closes.
            LaunchedEffect(agent, television) {
                if (!television) return@LaunchedEffect
                agent.seeks.collect { seconds ->
                    val playing = playingOnTv?.takeIf { tvAgentOverVideo } ?: return@collect
                    playing.seekTo(seconds)
                    resumeUnderTvAgent = true
                }
            }
            LaunchedEffect(agent) {
                agent.says.collectLatest { pieces ->
                    val cue = cues ?: return@collectLatest
                    val voice = container.preferencesRepository.ttsVoice()
                    // Every piece is read as fast as the gateway makes it, in
                    // turn, into one queue the voice plays from: heard as it
                    // arrives, the next piece straight after, the gateway never
                    // held by a voice still being heard.
                    coroutineScope {
                        val heard = Channel<Pair<ShortArray, Int>>(Channel.UNLIMITED)
                        val making = launch {
                            pieces.collect { piece ->
                                val speech = TightSpeech()
                                try {
                                    container.serverRepository.speech(piece, voice).collect { bytes ->
                                        heard.send(speech.push(bytes) to speech.rate)
                                    }
                                    heard.send(speech.finish() to speech.rate)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                }
                            }
                            heard.close()
                        }
                        for ((samples, rate) in heard) {
                            val asking = agent.state.value.let { it.listening || it.hearing }
                            if (!agentOpen || asking) break
                            if (samples.isNotEmpty()) cue.say(samples, rate)
                        }
                        making.cancel()
                        cue.answered()
                    }
                }
            }
            // Closed any way (a card opened, Back, Type instead), it stops
            // listening: a card opened mid-question left the recording running,
            // and its thinking sound looped over the video it opened.
            LaunchedEffect(agentOpen) {
                if (agentOpen) return@LaunchedEffect
                remoteListener?.cancel()
                agent.listeningCancelled()
                cues?.stop()
                clipPlayer.stop()
            }
            // A question the gateway made nothing of ends with the R1's end
            // sound; one heard goes on thinking until its answer speaks.
            LaunchedEffect(agent, cues) {
                val cue = cues ?: return@LaunchedEffect
                agent.state.map { it.notHeard }.distinctUntilChanged().collect { if (it && agentOpen) cue.notHeard() }
            }
            // The remote's microphone (Mytube as the television's assistant).
            // A press that started the app waits until the server and the
            // profile are read: the agent is a new one once they are, and a
            // recording handed to the first was answered on no screen.
            val deciding = route is Route.Deciding
            LaunchedEffect(agent, deciding) {
                if (deciding) return@LaunchedEffect
                container.remoteMicrophone.pressesSeen.collect {
                    if (television) openTvAgent() else if (agentSearch) {
                        agent.opened(AgentAbout.Anything)
                        agentFocus++
                        agentOpen = true
                    }
                }
            }
            val openSearch: () -> Unit = {
                if (television) {
                    openTvAgent()
                } else if (agentSearch) {
                    agent.opened(AgentAbout.Anything)
                    agentFocus++
                    agentOpen = true
                } else {
                    navigate(Route.Search)
                }
            }
            val holdSearch: (() -> Unit)? = if (agentSearch && dictation != null) ({
                agent.opened(AgentAbout.Anything)
                agentOpen = true
                startListening()
            }) else null
            val genresNow by films.genres.collectAsStateWithLifecycle()
            LaunchedEffect(genresNow) { filmGenres = genresNow }
            // A film held anywhere opens one menu, and a delete asks through
            // one alert at the root; every page showing films reads them
            // again when the count of edits moves.
            val filmEdits = viewModel(key = "film-edits-$baseUrl-$profileId") { FilmEditsViewModel(container.filmRepository) }
            val filmEdit by filmEdits.edits.collectAsStateWithLifecycle()
            val filmAsk by filmEdits.ask.collectAsStateWithLifecycle()
            LaunchedEffect(filmEdit.count) { if (filmEdit.count > 0) films.reread() }
            val playlists = viewModel(key = "playlists-$baseUrl-$profileId") {
                PlaylistsViewModel(container.videoRepository)
            }
            LaunchedEffect(baseUrl) {
                if (baseUrl.isNotBlank()) {
                    // Guarded. An unguarded throw here cancels the effect and
                    // takes `profileId` with it — so a server that was asleep
                    // for the two seconds after launch left the household with
                    // no members and an avatar that did nothing, for the rest of
                    // the run.
                    runCatching { container.serverRepository.profiles() }
                        .onSuccess { profiles = it }
                    profileId = runCatching { container.serverRepository.profileId() }
                        .getOrDefault(profileId)
                }
            }
            // Who this device actually is, which is not always who it has
            // *chosen* to be.
            //
            // Nobody has chosen on a fresh install, so `profileId` is empty —
            // and empty must stay empty on the wire, because the gateway falls
            // back to its own default when `X-User-Id` is absent and that
            // fallback is what makes a new install work at all. But it means the
            // avatar had no name to draw and sat as an empty grey disc in the
            // most-looked-at corner of the app, for ever.
            //
            // The fallback here is not a guess: `router.go` answers an
            // unidentified request as `devUserID`, and `profiles.go` lists that
            // account first. The first profile *is* who the server thinks this
            // device is.
            val currentProfile = profiles.firstOrNull { it.id == profileId }
                ?: profiles.firstOrNull()

            LaunchedEffect(baseUrl) {
                plexServer = if (baseUrl.isBlank()) PlexServer.None else try {
                    container.filmRepository.plexServer()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    PlexServer.None
                }
            }
            val tabs = shellTabs(filmsShown = plexServer.connected, clipsShown = clipsTab, television = television)
            LaunchedEffect(tabs) { if (tab !in tabs) tab = Tab.Home }

            // The tabs as one pager around the chip pagers: a chip pager that
            // has run out of pages hands the swipe on to the next tab (Compose
            // nests pagers so), and History and Settings swipe as pages of
            // their own. The tab is the page it settles on; a tap moves the
            // pager without a slide, as a tab press always did. A tab swiped
            // back into sight is on the chip it was left on.
            val tabsPager = rememberPagerState(initialPage = tabs.indexOf(tab).coerceAtLeast(0)) { tabs.size }
            val tabsPaging = swipePaging(tabsPager)
            val tabsMoving by remember(tabsPager) { derivedStateOf { tabsPager.restingPage == null } }
            LaunchedEffect(tabsPager, tabs) {
                snapshotFlow { tabsPager.restingPage }.filterNotNull().collect { page -> tabs.getOrNull(page)?.let { tab = it } }
            }
            LaunchedEffect(tab, tabs) {
                val index = tabs.indexOf(tab)
                if (index >= 0 && index != tabsPager.currentPage) tabsPager.requestScrollToPage(index)
            }

            // Which screen opens is a question for the settings store, and that
            // cannot be answered during composition. Nothing is drawn until it is:
            // showing the setup form for one frame to somebody who configured this
            // months ago reads as the app having forgotten.
            LaunchedEffect(route) {
                baseUrl = container.serverRepository.baseUrl()
                if (route is Route.Deciding) {
                    route = when {
                        baseUrl.isBlank() -> Route.Setup
                        // Asked here rather than left to the fetch below: the
                        // first route depends on the answer, and drawing Home
                        // for the moment it takes would show one member's
                        // shelves to whoever is about to say they are someone
                        // else.
                        television -> {
                            val household = runCatching { container.serverRepository.profiles() }
                                .getOrDefault(emptyList())
                            profiles = household
                            profileId = runCatching { container.serverRepository.profileId() }
                                .getOrDefault(profileId)
                            if (asksWhoIsWatching(television, household, profileId)) Route.WhoIsWatching else Route.Home
                        }
                        else -> Route.Home
                    }
                }
            }

            // What the system back gesture means, decided in one place.
            //
            // One handler rather than one per screen, because "back" is a
            // question about the *whole* navigation state and every screen only
            // knows its own part: the watch layer sits over a tab, the tab sits
            // inside a route, and a handler on any of them would have to guess
            // about the others. Ordered from the most recently opened thing
            // outwards, which is what somebody pressing back means.
            //
            // Disabled at the last step rather than doing nothing: a handler
            // that swallows back on Home would trap the app open, and leaving it
            // to the system is what makes the gesture close it as every other
            // app does.
            // Enabled and answered by the same [backAct]: enabled with nothing
            // to do, the handler swallowed the gesture and trapped the app
            // open, for one build.
            fun nextBack(): BackAct? = backAct(
                video = if (clipCorner != null) VideoPlace.Small else watching.place,
                onPage = history.places.isNotEmpty() || (route !is Route.Home && route !is Route.WhoIsWatching),
                onHomeTab = tab == Tab.Home,
                television = television,
            )
            val backable = offersBack(
                watchExpanded = watching.place == VideoPlace.Full && !television,
                somewhereToGo = nextBack() != null,
                edgeSwipeIsBack = edgeSwipeIsBack,
            )
            // The glass over the picture, pushed to the same platform layer
                // that draws the tab bar.
                //
                // Watched here rather than in `GlassPane` because the platform
                // wants the whole collection at once: several panes appear and
                // disappear together when the controls fade, and pushing one at
                // a time would send the layer through states no frame of the app
                // is ever in.
                val panes = NativeGlassRegistry.panes.values.sortedBy { it.id }
            LaunchedEffect(panes) { NativeGlassBridge.onPanes?.invoke(panes) }

            BackHandler(backable) {
                if (tvClipsBackStep()) return@BackHandler
                when (nextBack()) {
                    // A television's player first gives up what is over the
                    // picture, one layer at a time.
                    BackAct.PutVideoDown -> when {
                        !television -> collapseWatch()
                        !tvWatchBackStep() -> putTvPlayerDown()
                    }
                    BackAct.PreviousPage -> {
                        // Pressed before the clips' page answers for itself: the
                        // clip goes back to the corner it was opened from.
                        if (clipsPage) {
                            clipCorner = expandedClip
                            expandedClip = null
                        }
                        goBack()
                    }
                    BackAct.HomeTab -> tab = Tab.Home
                    BackAct.CloseVideo -> cornerVideo.turnOff()
                    null -> Unit
                }
            }

            // Everything stacks in one Box so the player can sit over whichever
            // screen is showing. It is the miniplayer that needs this, not the
            // watch screen: the video keeps playing while somebody searches or
            // opens a channel, and the bar has to be reachable from there.
            // Every scrolling screen has to leave room for the miniplayer, and
            // it is an ambient fact rather than something to thread through
            // seven signatures. See `tabContentPadding`.
            // The blur every floating surface reads: the two bars, the feed's
            // chip row and the miniplayer. Owned here because the miniplayer is
            // drawn beside the shell rather than inside it, so a state created
            // in the shell would not reach it.
            // The app's own page, recorded once so every floating surface can
            // sample it: the two bars, the chip row, the miniplayer and the
            // sheets. Owned here because the miniplayer is drawn beside the
            // shell rather than inside it, so one created in the shell would not
            // reach it.
            //
            // The background is drawn *into* the backdrop before the content.
            // Without it the recording has transparent pixels wherever a screen
            // does not paint, and the glass shows them as holes — which is the
            // first thing the library's own guide warns about.
            //
            // **None with effects off, and always none on a television**:
            // every glass falls back to its painted form when there is nothing
            // to sample — see the decision recorded in `TvShell` — and a sheet
            // drawn from here that forgot a per-call guard would sample on the
            // TV's GPU. The switch can change while the app runs, which a
            // conditional `remember` allows: the `if` is its own group.
            val backdrop: LayerBackdrop? = if (!effects.on) {
                null
            } else {
                rememberLayerBackdrop {
                    BackdropRecordings.recorded()
                    drawRect(Tokens.bg)
                    drawContent()
                }
            }

            val filmLabels = LocalStrings.current.let { FilmMenuLabels(it.filmMarkWatched, it.filmMarkUnwatched, it.filmDelete) }
            CompositionLocalProvider(
                LocalMiniPlayerRoom provides when {
                    clipCorner != null -> clipCorner?.room ?: 0.dp
                    watching.place != VideoPlace.Small -> 0.dp
                    television -> TV_MINI_ROOM
                    else -> Size.miniPlayer
                },
                LocalHeldOk provides heldOk,
                // The platform draws its glass above every Compose pixel, a
                // speaker's sheet and its notices included.
                LocalGlassVisible provides !castCovering,
                LocalBackdrop provides backdrop,
                LocalFilmMenus provides FilmMenus { id, title, deletable ->
                    // No card on a television has a menu: a held OK is the
                    // way to the video in the corner (`HeldOk`).
                    if (television) emptyList() else filmMenu(id, title, deletable, filmLabels, filmEdits)
                },
                LocalFilmDelete provides if (television) null else filmEdits::askDelete,
            ) {
            // The TikTok tab is what is on the screen, at rest, with nothing over it.
            val clipsAtRest = clipsArePlaying(
                onTab = clipsFront && route is Route.Home,
                tabsMoving = tabsMoving,
                covered = agentOpen,
            )
            // The tabs, as one piece, so the route switch below can draw them
            // where each platform needs them: inside the transition on a phone,
            // and on a television underneath every page reached from them —
            // see where it is called there.
            val homeRoute: @Composable () -> Unit = {
                    // The two tabs a television draws exactly as a phone does —
                    // they are lists of rows, which a remote moves through like
                    // any other list. Only Home is drawn differently there.
                    val historyTab: @Composable () -> Unit = {
                        HistoryScreen(
                            viewModel = viewModel(key = "history-$baseUrl-$profileId") {
                                HistoryViewModel(container.videoRepository)
                            },
                            mediaBaseUrl = baseUrl,
                            listState = tabScroll.getValue(Tab.History),
                            onOpenSettings = { navigate(Route.Setup) },
                            onOpenVideo = { openVideo(it.id, listOf(QueueItem(it)), start = StartAt.Resume) },
                            onOpenChannel = openChannel,
                            onSaveToPlaylist = { openSaveSheet(saveTargetOf(it)) },
                            // A tab, so no back arrow — see `HistoryScreen`.
                        )
                    }
                    val filmsTab: @Composable () -> Unit = {
                        // Continue watching has the film just put away.
                        LaunchedEffect(watching?.minimised, watching == null) {
                            if (watching?.minimised != false) films.reread()
                        }
                        FilmsScreen(
                            viewModel = films,
                            mediaBaseUrl = baseUrl,
                            gridState = filmGenreGrid(""),
                            onOpenSettings = { navigate(Route.Setup) },
                            onPlay = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                            onOpenPage = { navigate(Route.Film(it)) },
                            onOpenShelf = { navigate(Route.FilmShelf(it.key)) },
                        )
                    }
                    val settingsTab: @Composable () -> Unit = {
                        SettingsScreen(
                            baseUrl = baseUrl,
                            language = chosen,
                            onOpenServer = { navigate(Route.Setup) },
                            plexUrl = plexServer.url,
                            onOpenPlex = if (television) null else ({ navigate(Route.Plex) }),
                            onOpenProfile = { navigate(Route.Profile) },
                            onOpenPlaylists = { navigate(Route.Playlists) },
                            onOpenSubscriptions = { navigate(Route.Subscriptions) },
                            profileName = currentProfile?.name.orEmpty(),
                            voice = voice,
                            onOpenVoice = { navigate(Route.Voice) },
                            onOpenLanguage = { navigate(Route.Language) },
                            effects = effects,
                            onEffectsChange = {
                                wantsEffects = it
                                scope.launch { container.preferencesRepository.setEffects(it) }
                            },
                            agentSearch = if (television) null else agentSearch,
                            onAgentSearchChange = {
                                agentSearch = it
                                scope.launch { container.preferencesRepository.setAgentSearch(it) }
                            },
                            clipsTab = clipsTab,
                            onClipsTabChange = {
                                clipsTab = it
                                scope.launch { container.preferencesRepository.setClipsTab(it) }
                            },
                            miniPlayer = if (television) tvMiniPlayer else null,
                            onMiniPlayerChange = {
                                tvMiniPlayer = it
                                if (!it && (clipCorner != null || watching.place == VideoPlace.Small)) cornerVideo.turnOff()
                                scope.launch { container.preferencesRepository.setTvMiniPlayer(it) }
                            },
                            update = updateRowLine(update, chosen.strings),
                            updateWaits = update.release != null,
                            onOpenUpdate = { navigate(Route.Update) },
                        )
                    }

                    if (television) {
                        val tvHome = viewModel(key = "tv-home-$baseUrl-$profileId") {
                            TvHomeViewModel(
                                videos = container.videoRepository,
                                charts = container.chartRepository,
                                seenCards = container.seenCardsRepository,
                                clips = { count, keep ->
                                    if (container.preferencesRepository.clipsTab()) container.clipRepository.covers(count, keep) else emptyList()
                                },
                                profileId = profileId,
                            )
                        }
                        // Home stays composed under the player, so what was
                        // just watched is asked again as the video is put in
                        // the corner or closed: Continue watching only, since
                        // Home is mixed only when somebody asks for a fresh one.
                        var videoWas by remember { mutableStateOf(VideoPlace.None) }
                        LaunchedEffect(watching.place) {
                            if (watching.place < videoWas) tvHome.catchUp()
                            videoWas = watching.place
                        }
                        TvShell(
                            current = tab,
                            tabs = tabs,
                            onSelect = { tab = it },
                            onSearch = openSearch,
                            profileName = currentProfile?.name.orEmpty(),
                            onOpenProfile = { navigate(Route.Profile) },
                            // Under the whole screen too, where nobody sees it: gone while
                            // the video it opened was up, it could not be given focus back.
                            corner = cornerVideo.takeIf { watching.place != VideoPlace.None || clipCorner != null || expandedClip != null },
                            updateWaits = update.release != null,
                            bare = tvBareTab.takeIf { tab == Tab.Clips },
                        ) {
                            when (tab) {
                                Tab.Clips -> {
                                    val clips = clipsForYou()
                                    TvClipsScreen(
                                        viewModel = clips,
                                        pages = tvClipPages(),
                                        relay = clipRelay,
                                        playersFactory = container.clipPlayers,
                                        mediaBaseUrl = baseUrl,
                                        active = clipsAtRest,
                                        // It stays composed under a saved clip, which plays on players of its own.
                                        dropped = tvPlayerUp || route is Route.SavedClip,
                                        rail = tvBareTab,
                                        onBackStep = { tvClipsBackStep = it },
                                        onLeave = { paused -> leaveClips(clips, Route.Clips, paused) },
                                        keepsPlaying = tvMiniPlayer,
                                    )
                                }

                                Tab.Home -> {
                                    val clips = clipsForYou()
                                    TvHomeScreen(
                                    viewModel = tvHome,
                                    mediaBaseUrl = baseUrl,
                                    onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                                    onOpenChannel = openChannel,
                                    onOpenSettings = { navigate(Route.Setup) },
                                    onListen = openSearch,
                                    onSearch = { navigate(Route.Search) },
                                    front = route is Route.Home,
                                    seenClips = clips.seen,
                                    onOpenClip = { clip, covers ->
                                        expandedClip = null
                                        clips.startFrom(clip, covers)
                                        navigate(Route.Clips)
                                    },
                                )
                                }

                                // The watch-history shelf. Its own grid on the
                                // TV (see `HistoryScreen`), inside the overscan
                                // margin like the two tabs below it.
                                // Never on the rail: History is inside Library there.
                                Tab.History -> {}

                                // Its shelves run off the screen's edge, as Home's do.
                                Tab.Library -> TvLibraryScreen(
                                    viewModel = viewModel(key = "library-$baseUrl-$profileId") {
                                        TvLibraryViewModel(container.videoRepository)
                                    },
                                    mediaBaseUrl = baseUrl,
                                    actions = TvLibraryActions(
                                        onOpenHistory = { navigate(Route.History) },
                                        onOpenSaved = { navigate(Route.Saved) },
                                        onOpenPlaylists = { navigate(Route.Playlists) },
                                        onOpenPlaylist = { navigate(Route.Playlist(it)) },
                                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                                    ),
                                )

                                Tab.Subscriptions -> Box(Modifier.padding(end = TV_SAFE_HORIZONTAL)) {
                                    SubscriptionsScreen(
                                        listState = tabScroll.getValue(Tab.Subscriptions),
                                        viewModel = viewModel(key = "subs-$baseUrl-$profileId") {
                                            SubscriptionsViewModel(container.videoRepository)
                                        },
                                        mediaBaseUrl = baseUrl,
                                        onOpenSettings = { navigate(Route.Setup) },
                                        onOpenChannel = openChannel,
                                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                                    )
                                }

                                Tab.Settings -> Box(Modifier.padding(end = TV_SAFE_HORIZONTAL)) {
                                    settingsTab()
                                }

                                Tab.Films -> {
                                    // Continue watching has the film just put away.
                                    LaunchedEffect(watching.place) { if (!tvPlayerUp) films.reread() }
                                    TvFilmsScreen(
                                        viewModel = films,
                                        mediaBaseUrl = baseUrl,
                                        onPlay = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                                        onOpenPage = { navigate(Route.Film(it)) },
                                        onOpenSettings = { navigate(Route.Setup) },
                                        onListen = openSearch,
                                        onSearch = { navigate(Route.Search) },
                                    )
                                }
                            }
                        }
                    } else {
                    AppShell(
                        current = tab,
                        tabs = tabs,
                        barLeaves = { clipsFront && clipsBare.value },
                        platformBar = clipsAtRest,
                        topHidden = topHidden,
                        collapse = collapse,
                        paintsBars = tab == Tab.Clips,
                        // Only the Home tab has anything to pin under the bar.
                        // The chip row is a fixed set now, so it is always known
                        // and does not wait on the feed; the selected chip is
                        // whichever page the pager rests on, and tapping any chip
                        // — More included, it is the last page — scrolls to it.
                        position = { tabsPager.currentPage + tabsPager.currentPageOffsetFraction },
                        underTopBar = { rowTab ->
                            if (rowTab == Tab.Home) {
                                ChipRow(
                                    chips = HomeChips.row,
                                    selected = HomeChips.row[homePager.currentPage],
                                    onSelect = { chip ->
                                        val index = HomeChips.row.indexOf(chip)
                                        if (index >= 0) scope.launch {
                                            if (index == homePager.currentPage) {
                                                // Already on it: a second press
                                                // lifts the feed to the top, the
                                                // same as pressing the tab you are
                                                // on.
                                                homeFeedScroll.getValue(chip.key).animateScrollToItem(0)
                                            } else {
                                                homePager.animateScrollToPage(index)
                                            }
                                        }
                                    },
                                    modifier = Modifier.padding(bottom = Space.md),
                                )
                            }
                            // Only with a genre to choose: a row of one chip
                            // is a control with nothing to change.
                            if (rowTab == Tab.Films && filmPageKeys.size > 1) {
                                val strings = LocalStrings.current
                                ChipStrip(
                                    chips = filmPageKeys,
                                    selected = filmPageKeys.getOrElse(filmsPager.currentPage) { "" },
                                    onSelect = { key ->
                                        val index = filmPageKeys.indexOf(key)
                                        if (index >= 0) scope.launch {
                                            if (index == filmsPager.currentPage) {
                                                filmsPageTop(key)
                                            } else {
                                                filmsPager.animateScrollToPage(index)
                                            }
                                        }
                                    },
                                    key = { it },
                                    label = { if (it.isEmpty()) strings.chipAll else genreChipLabel(it) },
                                    modifier = Modifier.padding(bottom = Space.md),
                                )
                            }
                        },
                        onSelect = { picked ->
                            // What a press means depends on what the bar is
                            // doing when it lands — see [tabPress], which holds
                            // the rule where a test can read it.
                            when (tabPress(travel.bottomCollapsed, picked == tab)) {
                                // Collapsed, the bar is a single circle and this
                                // press is the one that opens it. Reaching for
                                // it is reaching for the bar, not for the top of
                                // the feed.
                                TabPress.Reveal -> bars.reveal()

                                // Pressing the tab you are already on goes back
                                // to the top. Every phone app does this, and
                                // without it the only way back up a long feed is
                                // to swipe until your thumb aches. Deliberately
                                // *not* a refresh: pull-to-refresh already means
                                // that, and one gesture must not mean two
                                // things.
                                TabPress.ScrollToTop -> scope.launch {
                                    // On Home the list to lift is the current
                                    // chip's page, not a per-tab list.
                                    if (picked == Tab.Home) {
                                        homeFeedScroll.getValue(HomeChips.row[homePager.currentPage].key)
                                            .animateScrollToItem(0)
                                    } else if (picked == Tab.Films) {
                                        filmsPageTop(filmPageKeys.getOrElse(filmsPager.currentPage) { "" })
                                    } else if (picked != Tab.Clips) {
                                        // The clips have no top: what was swiped past was seen.
                                        tabScroll.getValue(picked).animateScrollToItem(0)
                                    }
                                }

                                TabPress.Switch -> Unit
                            }
                            tab = picked
                        },
                        // One search on every tab: the agent, or the library's
                        // films first, then YouTube.
                        onSearch = openSearch,
                        onSearchHold = holdSearch,
                        onSearchRelease = { stopListening() },
                    ) {
                            HorizontalPager(
                                state = tabsPager,
                                modifier = Modifier.fillMaxSize().then(tabsPaging.fingers),
                                beyondViewportPageCount = 0,
                                flingBehavior = tabsPaging.fling,
                                key = { tabs.getOrElse(it) { Tab.Home } },
                            ) { tabPage ->
                            val pageTab = tabs.getOrElse(tabPage) { Tab.Home }
                            TabTopBar(pageTab) {
                            when (pageTab) {
                                // A horizontal pager over the fixed chip feeds:
                                // swipe between them, or tap a chip above. Each
                                // page is one chip's feed, with its own ViewModel
                                // and its own hoisted scroll, so a page swiped
                                // away and back is where it was left. The
                                // neighbours are not held composed, so a chip's
                                // feed is not fetched until it is first reached.
                                Tab.Home -> HorizontalPager(
                                    state = homePager,
                                    modifier = Modifier.fillMaxSize().then(homePaging.fingers),
                                    beyondViewportPageCount = 0,
                                    flingBehavior = homePaging.fling,
                                ) { page ->
                                    val chip = HomeChips.row[page]
                                    if (chip == Chip.More) {
                                        // The last page is the More menu, not a
                                        // feed; its rows open their own pages.
                                        MoreContent(
                                            listState = homeFeedScroll.getValue(chip.key),
                                            onOpenNews = { navigate(Route.News) },
                                            onOpenLive = { navigate(Route.Live) },
                                            onOpenCharts = { navigate(Route.Chart) },
                                        )
                                    } else {
                                        val feed = viewModel(key = "home-${chip.key}-$baseUrl-$profileId") {
                                            HomeViewModel(container.videoRepository, chip)
                                        }
                                        HomeScreen(
                                            listState = homeFeedScroll.getValue(chip.key),
                                            viewModel = feed,
                                            mediaBaseUrl = baseUrl,
                                            onOpenVideo = { openVideo(it, start = StartAt.Resume) },
                                            onOpenChannel = openChannel,
                                            onOpenServer = { navigate(Route.Setup) },
                                            onSaveToPlaylist = {
                                                openSaveSheet(saveTargetOf(it))
                                            },
                                        )
                                    }
                                }

                                Tab.Clips -> ClipsScreen(
                                    name = "clips",
                                    viewModel = clipsForYou(),
                                    playersFactory = container.clipPlayers,
                                    mediaBaseUrl = baseUrl,
                                    active = clipsAtRest,
                                    videoOpen = watching?.minimised == false,
                                    bottomInset = tabBarFoot(),
                                    menu = clipsMenu(
                                        LocalStrings.current,
                                        onSaved = { navigate(Route.SavedClips) },
                                        onFollowed = { navigate(Route.ClipChannels) },
                                        onGenres = { navigate(Route.ClipGenres) },
                                        onRegions = { navigate(Route.ClipRegions) },
                                    ),
                                    onBare = { clipsBare.value = it },
                                    onVideoLevel = onDuckLevel,
                                )

                                // The watch-history shelf, a tab again — the one
                                // the household opens most after Home. No back
                                // arrow: a tab is reached from nowhere.
                                // The household's Plex, as shelves.
                                // All, then a page per genre, swiped or
                                // chosen from the chips above, as Home is.
                                Tab.Films -> HorizontalPager(
                                    state = filmsPager,
                                    modifier = Modifier.fillMaxSize().then(filmsPaging.fingers),
                                    beyondViewportPageCount = 0,
                                    flingBehavior = filmsPaging.fling,
                                    key = { filmPageKeys.getOrElse(it) { "" } },
                                ) { page ->
                                    val row = filmGenres.getOrNull(page - 1)
                                    if (page == 0 || row == null) {
                                        filmsTab()
                                    } else {
                                        val filmsNow by films.state.collectAsStateWithLifecycle()
                                        FilmGenrePage(
                                            row = row,
                                            mediaBaseUrl = baseUrl,
                                            gridState = filmGenreGrid(filmPageKey(row)),
                                            refreshing = (filmsNow as? FilmsState.Ready)?.refreshing == true,
                                            onRefresh = films::refresh,
                                            onPlay = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                                            onOpenPage = { navigate(Route.Film(it)) },
                                        )
                                    }
                                }

                                Tab.History -> historyTab()

                                Tab.Settings -> settingsTab()

                                // A television's only.
                                Tab.Subscriptions, Tab.Library -> {}
                            }
                            }
                            }
                        }
                    }
            }

            // Not under a menu or the voice sheet, which would be left open
            // over the player.
            val heldOkAnywhere = if (!television) Modifier else Modifier
                .hearsHeldOk(heldOk)
                .onHeldOk(heldOk) { !MenuHost.open && !voicePickerOpen && expandCorner() }
            // The one place a touch can be seen before anything acts on it, which
            // is what closing a menu without swallowing the gesture needs.
            Box(Modifier.fillMaxSize().dismissMenuOnOutsidePress().then(heldOkAnywhere)) {
                // Screens arrive and leave the way they do on the platforms this
                // runs on: a page pushed on slides in from the right over the one
                // it covers, and the one underneath drifts a little to the left
                // rather than sitting still — the parallax that says the two are
                // stacked. Going back reverses it.
                //
                // There was no transition at all before this: the whole window
                // was replaced between frames, which reads as the app having
                // jumped rather than moved, and leaves nothing to say *where*
                // the screen that was there has gone.
                //
                // `depth` rather than a boolean about which route is which: the
                // direction is a fact about the pair, and asking "is this deeper
                // than that" is one comparison instead of a matrix that grows
                // with every route added.
                // On a television the player covers the whole screen, and the
                // page under it is kept composed — it is where closing returns
                // to, with focus on the card that was pressed — but not drawn:
                // a page of shelves redrawn under every frame of a film is GPU
                // a Chromecast does not have to spare. Alpha zero skips the draw
                // and keeps the state.
                // **On a television the tabs stay composed under every page
                // opened from them**, the way they stay under the player — so
                // coming back is uncovering, and focus is handed back to the row
                // that was pressed (see `FocusMemory`). Built afresh on the way
                // back, Settings put focus on its first row whichever one had
                // been opened. Pages slide in over it, opaque. Nothing covered
                // may take focus: the remote would wander into a page that is
                // not on screen.
                if (television && route !is Route.Deciding && route !is Route.WhoIsWatching) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (tvPlayerUp) 0f else 1f }
                            .focusProperties {
                                onEnter = { if (route !is Route.Home || tvPlayerUp) cancelFocusChange() }
                            }
                            .focusGroup(),
                    ) { homeRoute() }
                }
                transition.AnimatedContent(
                    // Over the watch layer, a sibling further down this Box,
                    // while a page slides on or off the expanded video.
                    modifier = Modifier
                        .zIndex(if (overWatch) 1f else 0f)
                        .graphicsLayer { alpha = if (tvPlayerUp) 0f else 1f }
                        .focusProperties { onEnter = { if (tvPlayerUp) cancelFocusChange() } }
                        .focusGroup(),
                    transitionSpec = {
                        // Search and a See-all grid fade when opened and closed by
                        // a button, and slide under a back swipe like any page.
                        if (cutsBetween(initialState, targetState, television)) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else if (fadesBetween(initialState, targetState) && !swiping) {
                            fadeIn(tween(ROUTE_MILLIS)) togetherWith fadeOut(tween(ROUTE_MILLIS))
                        } else {
                            // From what was done, not from the pages: back between
                            // two pages of one depth slid the way forward does.
                            val forward = !goingBack
                            // Linear under a finger, so the page stays where the
                            // finger is rather than where an easing curve puts it.
                            val easing = if (swiping) LinearEasing else FastOutSlowInEasing
                            val spec = tween<IntOffset>(ROUTE_MILLIS, easing = easing)
                            // Slides only, as on iOS: every page paints its own
                            // ground, and faded, two pages under a finger read as
                            // one grey wash. The television keeps its fade.
                            val enter = slideInHorizontally(spec) { width -> if (forward) width else -width / 4 } +
                                if (television) fadeIn(tween(ROUTE_MILLIS)) else EnterTransition.None
                            val exit = slideOutHorizontally(spec) { width -> if (forward) -width / 4 else width } +
                                if (television) fadeOut(tween(ROUTE_MILLIS)) else ExitTransition.None
                            // The page arriving is drawn on top by default; going
                            // back it is the one underneath, uncovered as the page
                            // on top slides away.
                            (enter togetherWith exit).apply { if (!forward) targetContentZIndex = -1f }
                        }
                    },
                ) { current ->
                // Only the page arriving records. Every page shares one
                // backdrop, and a page's recording node clears that backdrop's
                // position when it detaches — which, for the page leaving, is
                // after its exit animation, so *after* the arriving page had
                // registered. Measured: Home → Search → close left every pane on
                // Home sampling nothing, flat grey for good. Withdrawing the
                // leaving page's recording as the transition starts puts its
                // detach before the arriving page is placed.
                val margins = if (television && depth(current) > 0 && current !is Route.Film && current !is Route.Clips && current !is Route.SavedClip) {
                    PageMargins(TV_SAFE_HORIZONTAL, TV_SAFE_HORIZONTAL)
                } else {
                    PageMargins.None
                }
                CompositionLocalProvider(
                    LocalGlassSourceActive provides (current == route),
                    LocalPageEntry provides (if (television && current == route) pageEntry else null),
                    LocalPageMargins provides margins,
                ) {
                // Back only on the screens that *have* a back. On Home the swipe
                // would be a gesture that does nothing, which is worse than none:
                // a reader who finds it once expects it everywhere. Forward only
                // while there is a page gone back from on this tab.
                Box(
                    // The arriving page is the one handed focus as it opens.
                    // The page under an expanded video is not drawn while pages
                    // slide over that video: the video stands in for it.
                    Modifier.graphicsLayer { alpha = if (overWatch && current == coverRoute) 0f else 1f }
                        .then(if (television && current == route) Modifier.focusRequester(pageFocus) else Modifier)
                        .then(
                    when {
                        // No edge to swipe from on a television, and its pages
                        // keep inside the overscan margins — at the sides and
                        // the top. Not the bottom: a page's list runs off it, as
                        // Home's shelves do, and a margin there drew every grid
                        // cut short above the screen's edge. Home, the
                        // profile question and a film's page (its picture
                        // runs to the edges) lay out their own margins.
                        television -> if (margins != PageMargins.None) {
                            Modifier
                                .fillMaxSize()
                                .background(Tokens.bg)
                                .padding(start = margins.start, end = margins.end, top = TV_SAFE_VERTICAL)
                        } else {
                            Modifier.fillMaxSize()
                        }
                        // Its own ground: a swipe holds the page half off
                        // the one under it, which showed through. Forward
                        // only from the page on show, with no video over it.
                        else -> Modifier.fillMaxSize()
                            .then(if (depth(current) > 0) Modifier.background(Tokens.bg) else Modifier)
                            .swipePages(
                                sides = buildSet {
                                    if (depth(current) > 0) add(PageSide.Back)
                                    if (current == route && watching?.minimised != false && history.aheadOn(tab) != null) add(PageSide.Forward)
                                },
                                onDrag = { side, fraction -> swipes.trySend(PageSwipe.Move(side, fraction)) },
                                onRelease = { swipes.trySend(PageSwipe.Release(it)) },
                            )
                    },
                        ),
                ) {
                // The page's state under this visit to it: back (and forward,
                // on a phone) opens it again where it was read to.
                pageStates.SaveableStateProvider(pageKey(current, visitOf(current))) {
                when (current) {
                    is Route.Deciding -> Unit

                    is Route.WhoIsWatching -> WhoIsWatchingScreen(
                        profiles = profiles,
                        currentId = currentProfile?.id.orEmpty(),
                        onPick = { picked ->
                            if (picked.id != profileId) openAs(picked) else startOver()
                        },
                    )

                    is Route.Plex -> PlexScreen(
                        viewModel = viewModel(key = "plex-$baseUrl") {
                            PlexViewModel(container.filmRepository) { plexServer = it }
                        },
                    )

                    is Route.Setup -> ServerSetupScreen(
                        viewModel = viewModel { ServerSetupViewModel(container.serverRepository) },
                        onDone = { goBack() },
                        // A way out only once there is a library to go back to.
                        // On a fresh install this screen *is* the app, and an
                        // arrow there would lead nowhere.
                    )

                    // The four tabs and the watch screen are one branch. The
                    // watch screen is a layer *over* the tab, so the tab has to be
                    // composed underneath it — otherwise dragging down reveals an
                    // empty background and the feed snaps in at the end. The
                    // miniplayer needs the same thing for a different reason: it
                    // sits on the tab bar while somebody browses another tab.
                    is Route.Home -> if (!television) homeRoute()

                    is Route.Voice -> VoiceScreen(
                        voiceLevel = voiceLevel,
                        duckLevel = duckLevel,
                        voice = voice,
                        // Drawn immediately, written after. A slider that
                        // waits for a write before it moves is one somebody
                        // drags twice.
                        onVoiceLevel = { level ->
                            voiceLevel = level
                            scope.launch { container.preferencesRepository.setVoiceLevel(level) }
                        },
                        onDuckLevel = onDuckLevel,
                        onOpenVoices = {
                            voicePickerSession++
                            voicePickerOpen = true
                        },
                    )

                    is Route.Language -> LanguageScreen(
                        language = chosen,
                        onPick = { picked ->
                            language = picked
                            scope.launch { container.serverRepository.setLanguage(picked.code) }
                        },
                    )

                    is Route.Update -> UpdateScreen(update, onUpdate = updates::update, onCheck = updates::checkNow)

                    is Route.Profile -> {
                        // Asked again on arrival rather than trusting the fetch
                        // at launch.
                        //
                        // That one is unguarded and runs while the app is
                        // starting, so a server still waking up leaves the
                        // household with no members — which used to leave the
                        // avatar in the bar doing nothing for the rest of the
                        // run. A page cannot shrug like that: opening it is
                        // asking the question, so it asks the server too.
                        LaunchedEffect(baseUrl) {
                            runCatching { container.serverRepository.profiles() }
                                .onSuccess { profiles = it }
                        }
                        ProfileScreen(
                            profiles = profiles,
                            currentId = currentProfile?.id.orEmpty(),
                            onPick = { picked ->
                                if (picked.id != profileId) openAs(picked) else goBack()
                            },
                        )
                    }

                    is Route.Subscriptions -> SubscriptionsScreen(
                        listState = subscriptionsScroll,
                        viewModel = viewModel(key = "subs-$baseUrl-$profileId") {
                            SubscriptionsViewModel(container.videoRepository)
                        },
                        mediaBaseUrl = baseUrl,
                        onOpenSettings = { navigate(Route.Setup) },
                        onOpenChannel = openChannel,
                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                    )

                    is Route.Playlist -> PlaylistScreen(
                        viewModel = viewModel(key = "playlist-${current.playlistId}") {
                            PlaylistViewModel(current.playlistId, container.videoRepository)
                        },
                        mediaBaseUrl = baseUrl,
                        onOpenSettings = { navigate(Route.Setup) },
                        // The whole page becomes the queue, so next and autoplay
                        // stay inside the playlist. `WatchSession.queue` already
                        // carries this for the channel page; nothing in the
                        // player had to change.
                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                        onOpenChannel = openChannel,
                        edits = playlistEdits,
                    )

                    is Route.Playlists -> PlaylistsScreen(
                        viewModel = playlists,
                        mediaBaseUrl = baseUrl,
                        listState = playlistsScroll,
                        onBack = { goBack() },
                        onOpenSettings = { navigate(Route.Setup) },
                        onOpenSaved = { navigate(Route.Saved) },
                        onOpenPlaylist = { navigate(Route.Playlist(it)) },
                        edits = playlistEdits,
                    )

                    is Route.History -> HistoryScreen(
                        viewModel = viewModel(key = "history-$baseUrl-$profileId") {
                            HistoryViewModel(container.videoRepository)
                        },
                        mediaBaseUrl = baseUrl,
                        listState = rememberLazyListState(),
                        onOpenSettings = { navigate(Route.Setup) },
                        onOpenVideo = { openVideo(it.id, listOf(QueueItem(it)), start = StartAt.Resume) },
                        onOpenChannel = openChannel,
                        onSaveToPlaylist = { openSaveSheet(saveTargetOf(it)) },
                        onBack = { goBack() },
                    )

                    is Route.Saved -> SavedScreen(
                    viewModel = viewModel(key = "saved-$baseUrl-$profileId") {
                        SavedViewModel(container.videoRepository)
                    },
                    mediaBaseUrl = baseUrl,
                    // The shelf is the first row on the playlists tab now, so
                    // that is where leaving it returns to — the rule every other
                    // page here follows: back goes to whatever listed you.
                    onOpenSettings = { navigate(Route.Setup) },
                    onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                    onOpenChannel = openChannel,
                )

                // The pages the More chip page points at. News and Live are
                // ordinary feeds with a back arrow, so they reuse the home feed
                // screen in its standalone shape; Charts is its own pager of
                // three charts.
                is Route.News -> HomeScreen(
                    viewModel = viewModel(key = "news-$baseUrl-$profileId") {
                        HomeViewModel(container.videoRepository, HomeChips.news)
                    },
                    mediaBaseUrl = baseUrl,
                    listState = rememberLazyListState(),
                    onOpenVideo = { openVideo(it, start = StartAt.Resume) },
                    onOpenChannel = openChannel,
                    onOpenServer = { navigate(Route.Setup) },
                    onBack = { goBack() },
                    title = LocalStrings.current.newsTitle,
                    onSaveToPlaylist = { openSaveSheet(saveTargetOf(it)) },
                )

                is Route.Live -> HomeScreen(
                    viewModel = viewModel(key = "live-$baseUrl-$profileId") {
                        HomeViewModel(container.videoRepository, Chip.Live)
                    },
                    mediaBaseUrl = baseUrl,
                    listState = rememberLazyListState(),
                    onOpenVideo = { openVideo(it, start = StartAt.Resume) },
                    onOpenChannel = openChannel,
                    onOpenServer = { navigate(Route.Setup) },
                    onBack = { goBack() },
                    title = LocalStrings.current.liveTitle,
                    onSaveToPlaylist = { openSaveSheet(saveTargetOf(it)) },
                )

                is Route.Clips -> {
                    val clips = clipsForYou()
                    TvClipsScreen(
                        viewModel = clips,
                        pages = tvClipPages(),
                        relay = clipRelay,
                        playersFactory = container.clipPlayers,
                        mediaBaseUrl = baseUrl,
                        active = clipsArePlaying(
                            onTab = clipsFront && route == current,
                            tabsMoving = transition.isRunning,
                            covered = agentOpen,
                        ),
                        dropped = tvPlayerUp,
                        rail = null,
                        onBackStep = { tvClipsBackStep = it },
                        onLeave = { paused -> leaveClips(clips, current, paused) },
                        keepsPlaying = tvMiniPlayer,
                    )
                }
                is Route.SavedClips -> if (television) {
                    TvSavedClipsScreen(
                        viewModel = savedClips(),
                        mediaBaseUrl = baseUrl,
                        onOpenSettings = { navigate(Route.Setup) },
                        onOpen = { clips, at ->
                            expandedClip = null
                            navigate(Route.SavedClip(clips, at))
                        },
                    )
                } else {
                    SavedClipsScreen(
                        viewModel = savedClips(),
                        mediaBaseUrl = baseUrl,
                        onOpenSettings = { navigate(Route.Setup) },
                        onOpen = { clips, at -> navigate(Route.SavedClip(clips, at)) },
                    )
                }
                is Route.SavedClip -> {
                    val saved = remember(current) {
                        expandedClip?.takeIf { it.page == current }?.viewModel
                            ?: clipsViewModel(ClipSource.Saved(current.clips, current.at))
                    }
                    val active = clipsArePlaying(
                        onTab = clipsFront && route == current,
                        tabsMoving = transition.isRunning,
                        covered = agentOpen,
                    )
                    if (television) {
                        TvClipsScreen(
                            viewModel = saved,
                            pages = null,
                            relay = clipRelay,
                            playersFactory = container.clipPlayers,
                            mediaBaseUrl = baseUrl,
                            active = active,
                            dropped = tvPlayerUp,
                            rail = null,
                            onBackStep = { tvClipsBackStep = it },
                            onLeave = { paused -> leaveClips(saved, current, paused) },
                            keepsPlaying = tvMiniPlayer,
                        )
                    } else {
                        ClipsScreen(
                            name = "saved-clip",
                            viewModel = saved,
                            playersFactory = container.clipPlayers,
                            mediaBaseUrl = baseUrl,
                            active = active,
                            videoOpen = watching?.minimised == false,
                            bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                            menu = emptyList(),
                            onBare = {},
                            onVideoLevel = onDuckLevel,
                        )
                    }
                }
                is Route.ClipChannels -> FollowedClipChannelsScreen(
                    viewModel = clipChannels(),
                    onOpenSettings = { navigate(Route.Setup) },
                    onUnfollow = { container.clipRepository.follow(it.handle, false) },
                )
                is Route.ClipGenres -> ClipGenresScreen(
                    viewModel = clipGenres(),
                    onOpenSettings = { navigate(Route.Setup) },
                    onChoose = container.clipRepository::chooseGenres,
                )
                is Route.ClipRegions -> {
                    val clips = clipsForYou()
                    ClipRegionsScreen(
                        viewModel = clipRegions(),
                        onOpenSettings = { navigate(Route.Setup) },
                        onChoose = {
                            container.clipRepository.chooseRegions(it)
                            clips.chooseAgain()
                        },
                    )
                }

                is Route.FilmShelf -> FilmShelfScreen(
                    viewModel = viewModel(key = "film-shelf-${current.key}-$baseUrl-$profileId-${chosen.code}") {
                        FilmShelfViewModel(container.filmRepository, current.key)
                    }.also { shelf -> LaunchedEffect(filmEdit.count) { if (filmEdit.count > 0) shelf.reread() } },
                    mediaBaseUrl = baseUrl,
                    onBack = { goBack() },
                    onOpenSettings = { navigate(Route.Setup) },
                    onPlay = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                    onOpenPage = { navigate(Route.Film(it)) },
                )

                is Route.Film -> {
                    val film = viewModel(key = "film-${current.id}-$baseUrl-$profileId-${chosen.code}") {
                        FilmDetailViewModel(container.filmRepository, current.id)
                    }
                    // Where it was left moves while it plays: read again as
                    // the player is put away.
                    LaunchedEffect(watching?.minimised, watching == null, filmEdit.count) {
                        if (watching?.minimised != false || filmEdit.count > 0) film.reread()
                    }
                    if (television) {
                        TvFilmPageScreen(
                            viewModel = film,
                            mediaBaseUrl = baseUrl,
                            onOpenSettings = { navigate(Route.Setup) },
                            onPlay = { openVideo(it, start = StartAt.Resume) },
                        )
                    } else {
                        FilmDetailScreen(
                            viewModel = film,
                            mediaBaseUrl = baseUrl,
                            onOpenSettings = { navigate(Route.Setup) },
                            onPlay = { openVideo(it, start = StartAt.Resume) },
                        )
                    }
                }

                is Route.Chart -> ChartScreen(
                    viewModel = viewModel(key = "charts-$baseUrl-$profileId") {
                        ChartsViewModel(
                            container.chartRepository,
                            container.preferencesRepository,
                            container.videoRepository,
                        )
                    },
                    mediaBaseUrl = baseUrl,
                    onOpenSettings = { navigate(Route.Setup) },
                    // The chart is the queue, so next is the next rank down.
                    onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                )

                // A keyboard on the page beside the results, on a television —
                // see `TvSearchScreen`. The same ViewModel either way.
                is Route.Search -> {
                    val search = viewModel(key = "search-$baseUrl-$profileId-${chosen.code}") {
                        SearchViewModel(container.videoRepository, container.filmRepository)
                    }
                    if (television) TvSearchScreen(
                        viewModel = search,
                        mediaBaseUrl = baseUrl,
                        languageCode = chosen.code,
                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                        onOpenChannel = openChannel,
                        onOpenFilm = { card, beside ->
                            when (val press = posterPress(card, beside, continuing = false)) {
                                is PosterPress.Play -> openVideo(press.id, press.queue, start = StartAt.Resume)
                                is PosterPress.OpenPage -> navigate(Route.Film(press.id))
                            }
                        },
                    )
                    else {
                    // The agent's See more: its words, searched plainly.
                    LaunchedEffect(search, searchSeed) {
                        if (searchSeed.isNotEmpty()) {
                            search.type(searchSeed)
                            searchSeed = ""
                        }
                    }
                    SearchScreen(
                        viewModel = search,
                        mediaBaseUrl = baseUrl,
                        onBack = { goBack() },
                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                        onOpenChannel = openChannel,
                        onSaveToPlaylist = openSaveSheet,
                        onOpenFilm = { card, beside ->
                            when (val press = posterPress(card, beside, continuing = false)) {
                                is PosterPress.Play -> openVideo(press.id, press.queue, start = StartAt.Resume)
                                is PosterPress.OpenPage -> navigate(Route.Film(press.id))
                            }
                        },
                    )
                    }
                }

                    is Route.Channel -> ChannelScreen(
                        viewModel = viewModel(key = "channel-${current.channelId}") {
                            ChannelViewModel(current.channelId, container.videoRepository)
                        },
                        mediaBaseUrl = baseUrl,
                        onOpenSettings = { navigate(Route.Setup) },
                        // The channel's own order comes with the video, so next
                        // stays inside the list that was being read.
                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                        onSaveToPlaylist = {
                            openSaveSheet(saveTargetOf(it))
                        },
                        onOpenPlaylist = { playlist ->
                            navigate(Route.ChannelPlaylist(current.channelId, playlist.id, playlist.title))
                        },
                    )

                    is Route.ChannelPlaylist -> PlaylistVideosScreen(
                        viewModel = viewModel(key = "channel-playlist-${current.playlistId}") {
                            PlaylistVideosViewModel(
                                current.channelId,
                                current.playlistId,
                                current.title,
                                container.videoRepository,
                            )
                        },
                        mediaBaseUrl = baseUrl,
                        onOpenSettings = { navigate(Route.Setup) },
                        onOpenVideo = { id, queue -> openVideo(id, queue, start = StartAt.Resume) },
                        onSaveToPlaylist = {
                            openSaveSheet(saveTargetOf(it))
                        },
                    )
                }
                }
                }
                                }
}

            // The chrome the miniplayer sits on, in pixels. Read once: the drag
            // gesture and the bar itself must be built from the same numbers, or
            // the video lands somewhere the bar is not.
            val density = LocalDensity.current
            val navigationInset =
                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val navigationInsetPx = with(density) { navigationInset.toPx() }
            val statusInsetPx = with(density) {
                WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
            }
            val tabBarPx = with(density) { Size.topBar.toPx() }
            val miniPlayerPx = with(density) { Size.miniPlayer.toPx() }
            val miniGapPx = with(density) { Size.miniGap.toPx() }
            // Reserved only where there is a tab bar to reserve for: search and
            // the channel page have none.
            // How much of the bar the player still has to rest on top of.
            //
            // It goes to nothing as the bar collapses, because the player is no
            // longer sitting above the bar by then — it has moved down into the
            // row beside the tab circle. One term, read by the padding, by the
            // drag's landing point and by nothing else, so the three cannot
            // drift apart.
            val tabBarReserved =
                if (route is Route.Home) lerp(Size.topBar, 0.dp, collapse) else 0.dp
            val tabBarReservedPx = with(density) { tabBarReserved.toPx() }
            // The margin the tab bar keeps under itself, where there is one.
            //
            // Unlike the term above it does not lerp away: the bar narrows, it
            // does not descend, so the six units below it are there whatever
            // `collapse` says. Without this the player would land 6dp low and
            // sit on the bar it is supposed to rest above.
            val tabBarGapPx = with(density) {
                (if (route is Route.Home) Size.miniGap else 0.dp).toPx()
            }

            // Where the miniplayer's row begins, measured up from the bottom.
            //
            // The search screen's field owns its bottom edge the way the tab bar
            // owns Home's, so the term differs by route — and both the bar's
            // padding and the drag's landing point are built from this one
            // value. See [miniPlayerBottomInset].
            val fieldRow = if (route is Route.Search || route is Route.FilmShelf) SEARCH_FIELD_ROW else 0.dp
            val miniBottomInset = with(density) {
                miniPlayerBottomInset(
                    navigationInset = navigationInsetPx,
                    tabBarGap = tabBarGapPx,
                    tabBarReserved = tabBarReservedPx,
                    fieldRow = fieldRow.toPx(),
                ).toDp()
            }
            val miniBottomInsetPx = with(density) { miniBottomInset.toPx() }
            // What the bar leaves either side of the player once it has
            // narrowed: the tab circle on the left, the search circle on the
            // right, each with the row's own gap beside it.
            val miniSideInset = lerp(0.dp, Size.topBar + Space.sm, collapse)
            val session = watching
            // Not on the setup screen. Somebody typing an address is fixing the
            // connection this video came through, and a bar playing over that
            // form is in the way of the one thing that screen is for.
            // Everywhere but the setup form. Somebody typing an address is
            // fixing the connection this video came through, and a bar playing
            // over that form is in the way of the one thing that screen is for.
            // The settings details are not that: they are pages, and the sound
            // carrying on across them is the whole point of holding the session
            // above the routes.
            val browsing = route is Route.Home || route is Route.Search ||
                route is Route.Channel || route is Route.ChannelPlaylist ||
                route is Route.News || route is Route.Live || route is Route.Chart ||
                route is Route.FilmShelf || route is Route.Film ||
                route is Route.Saved || route is Route.History || route is Route.Playlists ||
                route is Route.Subscriptions || route is Route.Playlist ||
                route is Route.Voice || route is Route.Language ||
                route is Route.Profile || route is Route.Plex || route is Route.Update ||
                // Its corner video can be brought back from there by a held OK.
                television && (clipsPage || route is Route.SavedClips)

            // The ViewModel is held whenever something is playing; `browsing`
            // only decides whether it is *drawn*. Both lived under one `if`, so
            // opening the server address from Settings disposed the ViewModel —
            // on iOS `release()` pauses — and coming back reloaded the video from
            // its last report. Not drawing the bar over that form is right; ending
            // the video somebody is listening to is not.
            // Where the miniplayer rests, built once for its two call sites.
            val miniPlayerModifier = Modifier
                .align(Alignment.BottomCenter)
                // Follows the tab bar down as it leaves. The padding
                // below reserves the bar's height; when the bar is
                // gone that reservation is a gap, and the player was
                // left hanging in the middle of the feed.
                //
                // `offset`, not `graphicsLayer { translationY }`.
                //
                // Haze samples from the node's **layout** position and knows
                // nothing about a draw-time transform, so a translated
                // surface drew its glass at the place it would have been —
                // which on a moving miniplayer meant no background at all,
                // and the tab bar showing straight through it. `offset`
                // moves the node at placement, so the position Haze reads is
                // the position it is drawn at.
                .offset {
                    IntOffset(
                        x = 0,
                        // The tab bar's *whole* height, inset
                        // included — that is what slides away, and
                        // matching only the 56dp row left the player
                        // hanging 34dp short of the screen edge.
                        y = if (route is Route.Home) {
                            (
                                barsHidden * (tabBarPx + navigationInsetPx) +
                                    // The player's own gap above the bar,
                                    // given back as it lands *in* the row.
                                    // It is inside `MiniPlayer`, where an
                                    // outer padding cannot reach it, so the
                                    // last few pixels are travelled here.
                                    miniGapPx * collapse
                                ).roundToInt()
                        } else {
                            0
                        },
                    )
                }
                // It sits *on* the tab bar, not over it — the bar is
                // how somebody leaves for another tab while this
                // keeps playing. Search and the channel page have no
                // tab bar, so there is nothing to clear there.
                //
                // The navigation inset **and** the tab bar's row.
                //
                // Both, because the tab bar's own row sits *above*
                // the inset: it runs from 34dp to 90dp off the
                // bottom of a phone with a home indicator. Resting
                // the player at 56dp put it straight over that row's
                // icons, which is why they vanished and the bar
                // looked covered. It rests on top of the whole
                // thing, and slides down by the whole thing.
                // Narrowing from the sides as the bar makes room: the
                // player walks into the berth `BottomBar` opens for it,
                // rather than appearing there.
                .padding(start = miniSideInset, end = miniSideInset)
                // One term, and the drag's landing point reads the same
                // one — see [miniPlayerBottomInset] for what it cost when
                // only this half knew about the search screen.
                .padding(bottom = miniBottomInset)

            clipCorner?.takeIf { browsing && !clipsPage }?.let { corner ->
                TvClipCorner(
                    corner,
                    clipRelay,
                    playersFactory = container.clipPlayers,
                    mediaBaseUrl = baseUrl,
                    active = !agentOpen,
                    onGone = { clipCorner = null },
                    Modifier.align(Alignment.BottomEnd),
                )
            }

            if (session != null) {
                // `remember` and a DisposableEffect, not `viewModel()`. That
                // helper stores a ViewModel in the *activity's* store, where it
                // outlives the screen entirely: every video opened would leave
                // another instance behind, each holding a live connection to the
                // playback service, and none of them would ever run `close()`.
                // This is only correct because the activity declares
                // `configChanges` for rotation and so is never recreated under
                // it.
                val watch = remember(session.sittingId) {
                    WatchViewModel(
                        videoId = session.videoId,
                        start = session.start,
                        // Not while a speaker plays: the song goes there instead.
                        autoPlay = session.autoPlay && !yieldsToSpeaker,
                        mediaBaseUrl = baseUrl,
                        videos = container.videoRepository,
                        streams = container.streamRepository,
                        storyboards = container.storyboardRepository,
                        narration = container.narrationRepository,
                        films = container.filmRepository,
                        preferences = container.preferencesRepository,
                        openedFrom = session.queue,
                        // Told after the fact: the ViewModel has already loaded
                        // the next video by the time this runs — see
                        // `advanceTo` — and this is the route catching up with
                        // it. `copy`, not a new session, or the key above would
                        // change and the player would be torn down and rebuilt
                        // mid-song.
                        onFinished = { next ->
                            trail.add(watching?.videoId ?: session.videoId)
                            watching = watching?.copy(
                                videoId = next,
                                start = StartAt.Beginning,
                            )
                        },
                        maxHeight = if (television) TV_MAX_HEIGHT else PHONE_MAX_HEIGHT,
                        playerFactory = container.playerFactory,
                    )
                }
                DisposableEffect(watch) { onDispose { watch.close() } }
                // The close button's act, reachable from the back handler above.
                // Set as state in composition, so the handler always stops the
                // ViewModel that is actually playing.
                stopWatch = { watch.stop() }
                pauseWatch = { watch.pause() }
                openWatchAgain = { list, start -> watch.openAgain(list, start) }
                voiceToWatch = { chosen -> watch.chooseTtsVoice(chosen) }
                switchesToWatch = watch::readSwitches
                if (television) {
                    val tvPlaying = remember(watch) {
                        TvPlaying(
                            about = {
                                val now = watch.state.value as? WatchState.Playing
                                AgentAbout.Video(now?.video?.id ?: session.videoId, now?.playback?.positionSeconds?.toInt() ?: 0)
                            },
                            isPlaying = { (watch.state.value as? WatchState.Playing)?.playback?.isPlaying == true },
                            play = { watch.play() },
                            seekTo = { watch.seekTo(it.toDouble()) },
                            playFrom = { watch.playFrom(it.toDouble()) },
                            still = { seconds, modifier ->
                                val now by watch.state.collectAsStateWithLifecycle()
                                (now as? WatchState.Playing)?.let { MomentStill(it.storyboard, it.video, seconds, baseUrl, modifier) }
                            },
                            fitsTheCorner = { watch.state.value.fitsTheCorner() },
                        )
                    }
                    DisposableEffect(tvPlaying) {
                        playingOnTv = tvPlaying
                        onDispose { if (playingOnTv === tvPlaying) playingOnTv = null }
                    }
                }
                DisposableEffect(watch) {
                    onDispose {
                        pauseWatch = {}
                        openWatchAgain = { _, _ -> false }
                        voiceToWatch = {}
                        switchesToWatch = {}
                    }
                }
                // Casting is the phone's: the television is the screen the
                // household watches on, not a remote for a speaker.
                if (!television) {
                    castFromWatch = { device ->
                        // Narrated as the phone's switch says: the speaker plays
                        // the song as it is until the server has mixed the voice
                        // in, and then moves onto it.
                        cast.closePicker()
                        scope.launch {
                            cast.start(
                                device, watch.castQueue(), watch.handOverToSpeaker(),
                                narrateFirst = watch.narrationPressedOn,
                            )
                        }
                    }
                    resumeFromSpeaker = { back ->
                        if (back.videoId == watching?.videoId) {
                            watch.resumeFromSpeaker(back.positionSeconds.toDouble())
                        } else {
                            // Opens from the position the cast service has just
                            // written to history.
                            watching = WatchSession(back.videoId, queue = watch.list, start = StartAt.Resume)
                        }
                    }
                    // The speaker's queue is this sitting's list too: arranged
                    // there, or found playing as the app opens, it is up next
                    // here once the cast ends.
                    LaunchedEffect(watch, castSpeaker?.queue, session.videoId) {
                        val there = castSpeaker?.queue.orEmpty()
                        // A video just picked is not in the queue the speaker
                        // is still answering with.
                        if (there.any { it.videoId == session.videoId }) watch.followList(there)
                    }
                    LaunchedEffect(watch) { cast.loadDevices() }
                    watch.playsElsewhere = yieldsToSpeaker && !isFilmId(watching?.videoId.orEmpty())
                    // Only a change of playing or not, never the playhead: read
                    // here, every tick would recompose the app.
                    LaunchedEffect(watch) {
                        watch.player.state.map { it.isPlaying }.distinctUntilChanged().collect { playingHere = it }
                    }
                    DisposableEffect(watch) { onDispose { playingHere = false } }

                }

                // The television's Home button pauses. There is no screen to
                // turn off on a TV, so the sound carrying on behind the
                // launcher is not background audio — it is a video somebody
                // walked away from still talking. Pause, never toggle: Home on
                // a paused video must not start it.
                if (television) {
                    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { watch.pause() }
                }

                // The session is the truth and the ViewModel follows it.
                //
                // Two things move `session.videoId`: pressing next or picking
                // from the rail, which happen while the app is on screen, and
                // autoplay, which may happen while it is not. `advanceTo`
                // checks the id first, so the second case — where the ViewModel
                // moved first and told the route afterwards — costs nothing
                // here.
                LaunchedEffect(session.videoId) {
                    watch.advanceTo(session.videoId, session.start)
                }

                // A collapsed video that plays to its end closes itself.
                //
                // Reported: a finished video left its miniplayer resting on the
                // bar with nothing left to play — a dead capsule that only the X
                // cleared. Autoplay with a rail advances instead (see
                // `advanceIfFinished`), so this only ever fires when the end is
                // genuinely the end: autoplay off, or the queue run out. Collapsed
                // only, so the end of an expanded video keeps the watch layer up
                // with its up-next, where the end is a choice to make, not a bar in
                // the way.
                LaunchedEffect(watch, session.minimised) {
                    if (!session.minimised) return@LaunchedEffect
                    watch.state
                        .map { (it as? WatchState.Playing)?.playback?.hasEnded == true }
                        .distinctUntilChanged()
                        .collect { if (it) closeWatch() }
                }

                // Settings is a tab, so the sliders can be moved while this is
                // still playing in the miniplayer. Without this the player keeps
                // the levels it was handed when the video opened and the change
                // appears to do nothing until the next one.
                LaunchedEffect(watch, voiceLevel, duckLevel) {
                    watch.applyNarrationLevels(voiceLevel, duckLevel)
                }
                // Moving between videos within the sitting, for both players.
                //
                // Picked from the rail: the same sitting, resumed rather than
                // restarted. Advancing starts the next video at the beginning;
                // choosing one resumes it — two different acts, and the
                // difference is what stops "next" dropping somebody into the
                // middle of a track. Previous resumes too: going back means
                // returning to where you were. `copy`, so the sitting — and with
                // it the player and its connection — survives moving between
                // videos; a new `WatchSession` would rebuild the ViewModel and
                // tear the sound down between two tracks meant to run on.
                //
                // Written once: the television's player and the phone's had a
                // copy each, and `start` is the flag the charter says
                // a call site forgets.
                val openFromRail: (String) -> Unit = {
                    if (castSpeaker != null) {
                        // Pressed further down the same list: the rows
                        // between are passed over.
                        playFrom(it, watch.list, start = StartAt.Resume)
                    } else {
                        trail.add(session.videoId)
                        watching = session.copy(videoId = it, start = StartAt.Resume)
                    }
                }
                val advanceTo: (String) -> Unit = {
                    trail.add(session.videoId)
                    watching = session.copy(videoId = it, start = StartAt.Beginning)
                }
                val playPrevious: () -> Unit = {
                    val previous = trail.removeLastOrNull()
                    if (previous != null) {
                        watching = session.copy(videoId = previous, start = StartAt.Resume)
                    }
                }

                if (television && browsing && session.minimised) {
                    if (!clipsFront) TvMiniPlayer(watch, baseUrl, Modifier.align(Alignment.BottomEnd))
                } else if (television && browsing) {
                    // The whole screen, always, and nothing to drag: see
                    // `TvWatchScreen`. Drawn over the route, which stays
                    // composed underneath so closing returns to the card that
                    // was pressed.
                    TvWatchScreen(
                        viewModel = watch,
                        mediaBaseUrl = baseUrl,
                        onOpenVideo = openFromRail,
                        onAdvanceTo = advanceTo,
                        onPlayPrevious = playPrevious,
                        hasPrevious = trail.isNotEmpty(),
                        onOpenChannel = openChannel,
                        onSaveToPlaylist = { saved ->
                            openSaveSheet(SaveTarget(session.videoId, saved = saved))
                            savedSink = watch::markSaved
                        },
                        onBackStep = { tvWatchBackStep = it },
                        onHeldOk = ::shrinkToCorner,
                        covered = agentOpen,
                    )
                } else if (browsing) {

                // How far the drag toward the bar has got, reported by the
                // watch layer. It lives here because the bar the picture is
                // travelling to is drawn here — only this scope knows where that
                // bar lands, which it already computes as `landingFromBottomPx`.
                //
                // Keyed so it cannot survive into a state where it is a lie: a
                // new video starts at zero, and so does a session that has just
                // collapsed.
                var dragProgress by remember(session.videoId, session.minimised) {
                    mutableFloatStateOf(0f)
                }
                // Whether a drag is live at all, which is the only thing this
                // scope's composition asks. The progress itself is read in the
                // draw phase; read here, it recomposed the app on every frame
                // of the gesture.
                val dragging by remember(session.videoId, session.minimised) {
                    derivedStateOf { dragProgress > 0f }
                }
                val knock = rememberLandingKnock()

                // One modifier, two call sites — the bar drawn under the drag
                // and the bar left behind by it. They have to land on the same
                // pixel: `landingFromBottomPx` below is built from these same
                // three terms, so a placement that differed between them would
                // put the picture down somewhere the bar is not.

                // One bar, two call sites — the bar left behind by a drag and the
                // bar drawn under it — and built once, so they can differ only
                // in the three things that do.
                val miniPlayer: @Composable (Boolean, Float, Modifier) -> Unit =
                    miniPlayer@{ showSurface, collapse, modifier ->
                        // While a speaker plays, the same bar shows its song:
                        // pressed, it opens the watch screen, which is the remote.
                        if (castSpeaker != null) {
                            CastMiniPlayer(
                                session = castSpeaker,
                                mediaBaseUrl = baseUrl,
                                onExpand = { watching = session.copy(minimised = false) },
                                onPlayPause = { if (castSpeaker.state == CastState.Paused) cast.resume() else cast.pause() },
                                // Ends everything, as the phone's own bar does:
                                // the speaker and the paused video under it.
                                // Stopping only the speaker left that video as
                                // the bar, and X had to be pressed twice.
                                onClose = {
                                    cast.stop()
                                    closeWatch()
                                },
                                collapse = collapse,
                                bottomInset = navigationInset * barsHidden,
                                modifier = modifier,
                            )
                            return@miniPlayer
                        }
                        // Collected inside the bar, not above it. The playhead
                        // moves four times a second, and read in this scope it
                        // recomposed the whole app with it, for as long as
                        // anything played.
                        val playing = watch.state.collectAsStateWithLifecycle().value
                            as? WatchState.Playing
                        MiniPlayer(
                            player = watch.player,
                            title = playing?.video?.title.orEmpty(),
                            channel = playing?.video?.channel?.name.orEmpty(),
                            progress = playing?.playback?.progress ?: 0f,
                            isPlaying = playing?.playback?.isPlaying == true,
                            onExpand = {
                                if (session.resumesWhenOpened) watch.play()
                                watching = session.copy(minimised = false, resumesWhenOpened = false)
                            },
                            onPlayPause = {
                                watch.playPause()
                                if (session.resumesWhenOpened) watching = session.copy(resumesWhenOpened = false)
                            },
                            mediaBaseUrl = baseUrl,
                            thumbnailPath = playing?.video?.thumbnailPath.orEmpty(),
                            hasPicture = playing?.hasPicture == true,
                            loading = playing?.playback?.isBuffering == true,
                            // Nothing while the tab bar is under it; the full
                            // navigation inset once that bar has gone, so the
                            // glass still reaches the bottom of the screen.
                            bottomInset = navigationInset * barsHidden,
                            // Stop first, then let go. The disposal that
                            // follows only releases the connection.
                            onClose = ::closeWatch,
                            showSurface = showSurface,
                            collapse = collapse,
                            modifier = modifier,
                        )
                    }

                if (session.minimised) {
                    if (!clipsFront) miniPlayer(true, collapse, miniPlayerModifier)
                } else {
                    // Started at `false` and flipped on the first frame, which
                    // is what makes the rise actually play: an AnimatedVisibility
                    // composed already visible has nothing to animate *from*, so
                    // the player would appear whole and instantly — the very
                    // thing this exists to replace.
                    //
                    // This is the other half of "tap a video and it plays": the
                    // card is pressed, the player rises from the bottom of the
                    // screen over the feed, and the feed stays where it was
                    // underneath. Reversed, it is the same movement the drag
                    // gesture makes by hand.
                    val rise = remember { MutableTransitionState(riseQuietly) }
                    rise.targetState = true

                    // The bar the picture is being dragged into, drawn from the
                    // first pixel of the gesture and fading in with it.
                    //
                    // Before this the bar did not exist until the drag had
                    // committed: what a finger uncovered was the watch layer's
                    // own ground losing its blur, and the miniplayer appeared at
                    // the end from nowhere. Reported as "kéo xuống thì nó không
                    // show background của mini player" — accurately, because
                    // there was no miniplayer to show a background for.
                    //
                    // Drawn *before* the layer, so it is underneath it: the
                    // layer takes every touch while the drag is running, which
                    // is also why the buttons here cannot be pressed by accident
                    // on the way down. They are wired to the real callbacks
                    // anyway, so the two call sites stay identical.
                    //
                    // Composed only while the drag is live — at rest this would
                    // be a whole invisible bar laid out on every frame.
                    if (dragging) {
                        miniPlayer(
                            // The watch screen is holding the player's one
                            // surface, and the real picture is travelling down
                            // into this very box — see the flag's own comment.
                            false,
                            0f,
                            // Linear across the whole gesture. Filling in early
                            // would leave the glass solid while the video is
                            // still twice the width of the box it is heading
                            // for, which is the moment the mismatch is most
                            // visible.
                            miniPlayerModifier.graphicsLayer { alpha = dragProgress },
                        )
                    }

                    // A film's page fades in and out, as Search does: asked
                    // for, a poster opening its page rather than a video rising.
                    val fades = isFilmId(session.videoId)
                    AnimatedVisibility(
                        visibleState = rise,
                        enter = if (fades) {
                            fadeIn(tween(ROUTE_MILLIS))
                        } else {
                            slideInVertically(tween(ROUTE_MILLIS)) { it } + fadeIn(tween(ROUTE_MILLIS))
                        },
                        exit = if (fades) {
                            fadeOut(tween(ROUTE_MILLIS))
                        } else {
                            slideOutVertically(tween(ROUTE_MILLIS)) { it } + fadeOut(tween(ROUTE_MILLIS))
                        },
                    ) {
                    WatchLayer(
                        onMinimise = {
                            // The one knock in the app, and it is an impact
                            // rather than a selection tick: the picture has been
                            // travelling under a finger for the whole gesture
                            // and this is it arriving. Here rather than on every
                            // route into `minimised = true` — the back gesture
                            // and opening a channel also collapse the video, and
                            // neither is a thing landing anywhere.
                            knock()
                            collapseWatch()
                        },
                        // Exactly where the miniplayer's own bar will be — the
                        // same three terms its padding and its translation are
                        // built from, so the picture arrives at the bar rather
                        // than past it.
                        // The same inset the bar's own padding uses, plus the
                        // bar's height — which is what makes the picture arrive
                        // *in* the round window rather than near it.
                        landingFromBottomPx = miniBottomInsetPx + miniPlayerPx,
                        topInsetPx = statusInsetPx,
                        onDragProgress = { dragProgress = it },
                    ) {
                        CompositionLocalProvider(
                            // The save sheet too: in fullscreen it opens over the
                            // controls, and on iOS 26 their platform glass is
                            // drawn above every Compose pixel, the sheet's included.
                            LocalGlassVisible provides (LocalGlassVisible.current && !sheetOpen),
                        ) {
                            // A film deleted while it plays is closed; any other
                            // edit may have ticked one of its episodes.
                            LaunchedEffect(filmEdit.count) {
                                if (filmEdit.count == 0) return@LaunchedEffect
                                if (session.videoId in filmEdit.deleted) closeWatch() else watch.rereadFilmPage()
                            }
                            val videoAgentState by videoAgent.state.collectAsStateWithLifecycle()
                            val videoAgentOpening by videoAgent.opening.collectAsStateWithLifecycle()
                            val watchNow by watch.state.collectAsStateWithLifecycle()
                            val playingId = (watchNow as? WatchState.Playing)?.video?.id.orEmpty()
                            // Read at each press: the question carries the
                            // second the video had reached: the speaker's while
                            // one plays it, the phone's player being paused.
                            fun videoPlayhead(): Int = castSpeaker?.positionSeconds
                                ?: (watch.state.value as? WatchState.Playing)?.playback?.positionSeconds?.toInt()
                                ?: 0
                            fun videoAbout(): AgentAbout = AgentAbout.Video(
                                (watch.state.value as? WatchState.Playing)?.video?.id ?: session.videoId,
                                videoPlayhead(),
                            )
                            val askOver = agentSearch && !television
                            LaunchedEffect(playingId, askOver) {
                                if (!askOver || playingId.isEmpty()) return@LaunchedEffect
                                videoAgent.watching(playingId)
                                // Autoplay moved on with the panel open: the next
                                // video's conversation is the one shown.
                                if (videoAgentOpen) videoAgent.opened(videoAbout())
                            }
                            var resumeAfterListening by remember { mutableStateOf(false) }
                            val videoAgentPane = if (askOver) VideoAgentPane(
                                state = videoAgentState,
                                open = videoAgentOpen,
                                opening = videoAgentOpening,
                                focusRequest = videoAgentFocus,
                                seeks = videoAgent.seeks,
                                ask = AskAction(
                                    onAsk = {
                                        videoAgent.opened(videoAbout())
                                        videoAgentFocus++
                                        videoAgentOpen = true
                                    },
                                    // Held, it listens: the video pauses so the
                                    // microphone hears the question, and plays
                                    // on once it is asked.
                                    onHold = dictation?.let { listener ->
                                        {
                                            videoAgent.opened(videoAbout())
                                            videoAgentOpen = true
                                            resumeAfterListening = (watch.state.value as? WatchState.Playing)?.playback?.isPlaying == true
                                            watch.pause()
                                            videoAgent.listeningStarted()
                                            listener.start(onHeard = videoAgent::heard, onRefused = videoAgent::micRefused)
                                        }
                                    },
                                    onRelease = {
                                        if (videoAgent.state.value.listening) dictation?.finish { heard ->
                                            videoAgent.listeningEnded(heard, videoAbout())
                                            if (resumeAfterListening) watch.play()
                                            resumeAfterListening = false
                                        }
                                    },
                                ),
                                actions = AgentActions(
                                    onInput = videoAgent::inputChanged,
                                    onSend = { videoAgent.send(videoAbout()) },
                                    onAsk = { videoAgent.ask(it, videoAbout()) },
                                    onRetry = { videoAgent.retry(it, videoAbout()) },
                                    onOpenCard = { card, cards ->
                                        videoAgentOpen = false
                                        openAgentCard(card, cards, continuing = false)
                                    },
                                    onPlayAll = { cards ->
                                        videoAgentOpen = false
                                        cards.firstOrNull()?.let { openAgentCard(it, cards, continuing = true) }
                                    },
                                    onSave = { number -> videoAgent.savePlaylist(number, title = "") },
                                    onSeeMore = { query ->
                                        videoAgentOpen = false
                                        searchSeed = query
                                        collapseWatch()
                                        navigate(Route.Search)
                                    },
                                    onOpenVideo = { video ->
                                        videoAgentOpen = false
                                        openVideo(video.id, start = StartAt.Resume)
                                    },
                                    onDismiss = {
                                        if (videoAgent.state.value.listening) {
                                            dictation?.cancel()
                                            videoAgent.listeningEnded("", videoAbout())
                                            if (resumeAfterListening) watch.play()
                                            resumeAfterListening = false
                                        }
                                        videoAgentOpen = false
                                    },
                                ),
                                seek = { seconds -> if (castSpeaker != null) cast.playFrom(seconds) else watch.playFrom(seconds.toDouble()) },
                            ) else null
                            WatchScreen(
                                viewModel = watch,
                                videoAgent = videoAgentPane,
                                onVideoLevel = onDuckLevel,
                                mediaBaseUrl = baseUrl,
                                onBack = { collapseWatch() },
                                onOpenVideo = openFromRail,
                                onAdvanceTo = advanceTo,
                                onPlayPrevious = playPrevious,
                                hasPrevious = trail.isNotEmpty(),
                                // The video keeps playing, collapsed by
                                // `navigate`, and back expands it again.
                                onOpenChannel = openChannel,
                                onSaveToPlaylist = { saved ->
                                    openSaveSheet(SaveTarget(session.videoId, saved = saved))
                                    // The pill redraws from what the sheet applied.
                                    // `markSaved` sends nothing: the request has
                                    // already happened by then, and two writers of
                                    // one fact is how they come to disagree.
                                    savedSink = watch::markSaved
                                },
                                onCast = when {
                                    castState.casting -> cast::askAboutCasting
                                    castState.devices.isNotEmpty() -> cast::openPicker
                                    else -> null
                                },
                                casting = castState.casting,
                                cast = castSpeaker?.let { speaker ->
                                    WatchCast(
                                        artwork = { CastArtwork(speaker, baseUrl) },
                                        stage = {
                                            // The watch screen is on the
                                            // speaker's song, so its answer
                                            // about captions is that song's.
                                            val canNarrate = (watch.state.collectAsStateWithLifecycle().value
                                                as? WatchState.Playing)?.canNarrate == true
                                            CastStage(
                                                session = speaker,
                                                onBack = { collapseWatch() },
                                                onCast = cast::askAboutCasting,
                                                onPlayPause = {
                                                    if (speaker.state == CastState.Paused) cast.resume() else cast.pause()
                                                },
                                                onPrevious = { cast.jump(speaker.currentIndex - 1) },
                                                onNext = cast::next,
                                                onSeek = cast::seek,
                                                // The phone's player follows the
                                                // speaker's song, so it keeps the
                                                // press for a hand-back.
                                                onNarration = { on: Boolean ->
                                                    cast.narration(on)
                                                    watch.pressedAtSpeaker(on)
                                                }.takeIf { canNarrate || speaker.narration.asked },
                                            )
                                        },
                                        queue = { list ->
                                            castQueueItems(
                                                session = speaker,
                                                mediaBaseUrl = baseUrl,
                                                onJump = cast::jump,
                                                drag = queueDrag,
                                                list = list,
                                                onMove = cast::move,
                                                onRemove = cast::remove,
                                            )
                                        },
                                    )
                                },
                            )
                        }
                    }
                    }
                }

                }
                // A video that cannot be watched is said so in an alert whose
                // OK leaves it: back to the video before it, or out of the
                // player. Drawn here, after the watch layer and outside every
                // recording, and only over the expanded phone player that is
                // playing here; a dismissal is the same act as OK.
                //
                // Held once shown, until it is answered or the video plays: the
                // player retries a failed load on its own, and between its
                // tries the failure is not there to read, so the alert came and
                // went under the finger reaching for OK.
                val watchState by watch.state.collectAsStateWithLifecycle()
                val refusalNow = refusalOf(watchState, LocalStrings.current)
                var refusal by remember(session.sittingId) { mutableStateOf<Refusal?>(null) }
                val playsAfterAll = (watchState as? WatchState.Playing)?.playback?.isPlaying == true
                LaunchedEffect(refusalNow, playsAfterAll) {
                    if (refusalNow != null) refusal = refusalNow else if (playsAfterAll) refusal = null
                }
                val shown = refusal
                val leaveRefused = { if (trail.isNotEmpty()) playPrevious() else closeWatch() }
                GlassAlert(
                    visible = shown != null && !television && !session.minimised && !castState.casting,
                    title = shown?.title.orEmpty(),
                    backdrop = backdrop,
                    onDismiss = leaveRefused,
                    content = { Text(shown?.detail.orEmpty(), color = Tokens.text2, fontSize = 14.sp) },
                    buttons = {
                        if (shown?.retries == true) {
                            GlassButton(LocalStrings.current.tryAgain, {
                                refusal = null
                                watch.retry()
                            })
                        }
                        GlassButton(LocalStrings.current.refusalOk, leaveRefused, primary = true)
                    },
                )
            }

            // The save sheet, drawn last and therefore on top.
            //
            // A **sibling** of the watch session's block, not a child of it.
            // It lived inside `if (session != null && browsing)` and that is
            // the whole of the fault reported from the phone: with nothing
            // playing, a card's menu set the target and the sheet had no
            // parent to be drawn by, so the press did nothing — and opening a
            // video afterwards composed that branch with the target still set,
            // so the sheet rose on its own. Six screens open this one sheet,
            // and none of them is about a video that happens to be playing.
            //
            // Keyed on the video it was opened for, so opening it from a
            // second card asks the server again rather than showing the
            // first card's ticks. It stays composed while it shuts — the
            // target is held until the exit has played, or the rows would
            // vanish mid-slide.
            // The overflow menus, drawn here for the reason the sheets are: a
            // popup cannot sample a backdrop and a child of the recording cannot
            // either. Before the sheet, so a menu row that opens one is covered
            // by what it opened rather than left standing over it.
            GlassMenu()

            // Naming a new collection, drawn here rather than by the tab that
            // opens it. A tab is composed inside `AppShell`'s recording, so an
            // alert of sampled glass there samples the layer it is drawn into
            // and the app dies in Skia's image-filter bounds walk. The screen's
            // own `glassSource` is a no-op under a shell, which is why the two
            // boxes it used to wrap this in did not help.
            val playlistsState by playlists.state.collectAsStateWithLifecycle()
            val playlistStrings = LocalStrings.current
            PlaylistNameAlert(
                visible = (playlistsState as? PlaylistsState.Ready)?.creating == true,
                title = playlistStrings.newPlaylist,
                name = (playlistsState as? PlaylistsState.Ready)?.newName.orEmpty(),
                backdrop = backdrop,
                confirmLabel = playlistStrings.createPlaylist,
                onNameChanged = playlists::nameChanged,
                onDismiss = playlists::cancelCreating,
                onConfirm = playlists::create,
            )
            // A held row's rename and delete, drawn here for the same reason.
            val playlistEdit = (playlistsState as? PlaylistsState.Ready)?.editing ?: PlaylistEdit.None
            PlaylistNameAlert(
                visible = playlistEdit is PlaylistEdit.Renaming,
                title = playlistStrings.renamePlaylist,
                name = (playlistEdit as? PlaylistEdit.Renaming)?.name.orEmpty(),
                backdrop = backdrop,
                confirmLabel = playlistStrings.savePlaylist,
                onNameChanged = playlists::renameChanged,
                onDismiss = playlists::stopEditing,
                onConfirm = playlists::rename,
            )
            ConfirmAlert(
                visible = playlistEdit is PlaylistEdit.Deleting,
                title = playlistStrings.deletePlaylist,
                detail = playlistStrings.deletePlaylistConfirm,
                confirmLabel = playlistStrings.deletePlaylist,
                backdrop = backdrop,
                onDismiss = playlists::stopEditing,
                onConfirm = playlists::delete,
            )

            if (voicePickerSession > 0) {
                val picker = remember(voicePickerSession) {
                    VoicePickerViewModel(container.serverRepository, container.preferencesRepository, clipPlayer)
                }
                DisposableEffect(picker) { onDispose { picker.stopSample() } }
                val pickerState by picker.state.collectAsStateWithLifecycle()
                val pauseWhatPlays = {
                    pauseWatch()
                    clipCorner = clipCorner?.copy(paused = true)
                }
                VoiceSheet(
                    state = pickerState,
                    visible = voicePickerOpen,
                    backdrop = backdrop,
                    onChoose = { chosen ->
                        picker.choose(chosen)
                        voice = chosen.trim()
                        voiceToWatch(chosen.trim())
                        cast.ttsVoiceChanged(chosen.trim())
                    },
                    onToggleSample = { sampled -> picker.toggleSample(sampled, beforeSound = pauseWhatPlays) },
                    onPlaySample = { sampled -> picker.playSample(sampled, beforeSound = pauseWhatPlays) },
                    onDismiss = {
                        picker.stopSample()
                        voicePickerOpen = false
                    },
                )
            }

            if (television) {
                val agentState by agent.state.collectAsStateWithLifecycle()
                val agentOpening by agent.opening.collectAsStateWithLifecycle()
                val overVideo = playingOnTv?.takeIf { tvAgentOverVideo }
                TvAgentOverlay(
                    state = agentState,
                    visible = agentOpen,
                    mediaBaseUrl = baseUrl,
                    video = overVideo?.let { playing ->
                        TvAgentVideo(still = playing.still) { seconds ->
                            closeAgent(resume = false)
                            playing.playFrom(seconds)
                        }
                    },
                    opening = agentOpening,
                    onListen = if (remoteListener != null) ({ listenOnTv() }) else null,
                    onAsk = { agent.ask(it, tvAbout()) },
                    onType = {
                        closeAgent(resume = true)
                        navigate(Route.Search)
                    },
                    onRetry = { agent.retry(it, tvAbout()) },
                    onOpenCard = { card, cards -> openAgentCard(card, cards, continuing = false) },
                    onDismiss = { closeAgent(resume = true) },
                )
            }
            // The search agent, drawn with the sheets for their reason: its
            // glass samples the page, and nothing that records holds it.
            if (!television) {
                val agentState by agent.state.collectAsStateWithLifecycle()
                val agentOpening by agent.opening.collectAsStateWithLifecycle()
                LaunchedEffect(agentState.save) { if (agentState.save is PlaylistSave.Saved) playlistEdits++ }
                AgentOverlay(
                    state = agentState,
                    visible = agentOpen && watching?.minimised != false,
                    // A clip is the platform's own view: no recording holds it to frost.
                    backdrop = backdrop.takeUnless { clipsFront },
                    mediaBaseUrl = baseUrl,
                    focusRequest = agentFocus,
                    hour = remember(agentOpen) { vietnamHour(Clock.System.now().epochSeconds) },
                    opening = agentOpening,
                    actions = AgentActions(
                        onInput = agent::inputChanged,
                        onSend = { agent.send(AgentAbout.Anything) },
                        onAsk = { agent.ask(it, AgentAbout.Anything) },
                        onRetry = { agent.retry(it, AgentAbout.Anything) },
                        onOpenCard = { card, cards -> openAgentCard(card, cards, continuing = false) },
                        onPlayAll = { cards -> cards.firstOrNull()?.let { openAgentCard(it, cards, continuing = true) } },
                        onSave = { number -> agent.savePlaylist(number, title = "") },
                        onSeeMore = { query ->
                            agentOpen = false
                            searchSeed = query
                            navigate(Route.Search)
                        },
                        onOpenVideo = { video ->
                            agentOpen = false
                            openVideo(video.id, start = StartAt.Resume)
                        },
                        onDismiss = {
                            dictation?.cancel()
                            agent.listeningEnded("", AgentAbout.Anything)
                            agentOpen = false
                        },
                    ),
                )
            }

            val savingFor = savingTarget
            if (savingFor != null) {
                SavePlaylistSheet(
                    viewModel = remember(savingFor) {
                        SavePlaylistViewModel(savingFor, container.videoRepository)
                    },
                    visible = sheetOpen,
                    mediaBaseUrl = baseUrl,
                    backdrop = backdrop,
                    onDismiss = { sheetOpen = false },
                    onSaved = { saved ->
                        savedSink?.invoke(saved)
                        playlistEdits++
                        sheetOpen = false
                    },
                )
            }

            // The speakers, drawn last with the other sheets: outside every
            // recording, never a popup. Composed always and told whether to show.
            if (!television) {
                CastPickerSheet(
                    devices = castState.devices,
                    loading = castState.devicesLoading,
                    visible = castState.pickerOpen,
                    backdrop = backdrop,
                    onPick = castFromWatch,
                    onDismiss = cast::closePicker,
                )
                val asked = filmAsk as? FilmAsk.Delete
                ConfirmAlert(
                    visible = asked != null,
                    title = asked?.let { LocalStrings.current.filmDeleteTitle(it.title) }.orEmpty(),
                    detail = LocalStrings.current.filmDeleteDetail,
                    confirmLabel = LocalStrings.current.filmDelete,
                    backdrop = backdrop,
                    onDismiss = filmEdits::dismiss,
                    onConfirm = filmEdits::confirmDelete,
                )
                GlassAlert(
                    visible = filmAsk == FilmAsk.DeleteFailed,
                    title = LocalStrings.current.filmDeleteFailed,
                    backdrop = backdrop,
                    onDismiss = filmEdits::dismiss,
                    buttons = { GlassButton(LocalStrings.current.castClose, filmEdits::dismiss) },
                )
                val castingOn = castState.speaker
                GlassAlert(
                    visible = castState.asking,
                    title = castingOn?.let { LocalStrings.current.castPlayingOn(it.device.name) }.orEmpty(),
                    backdrop = backdrop,
                    onDismiss = cast::dismissAsking,
                    // The speaker's volume lives here, with the other things
                    // done to the speaker as a whole, not on its screen.
                    content = { castingOn?.let { CastVolume(it, cast::volume) } },
                    buttons = {
                        // One act. "Stop" and "Stop casting" read as the same thing,
                        // and carrying on is a tap outside, as for every alert.
                        GlassButton(
                            LocalStrings.current.castHandoff,
                            { cast.stopCasting(resumeFromSpeaker) },
                            modifier = Modifier.fillMaxWidth(),
                            primary = true,
                        )
                    },
                )
                val news = asksToUpdate(update, television, watching = watching?.minimised == false || clipsFront)
                GlassAlert(
                    visible = news,
                    title = update.release?.let { LocalStrings.current.updateReady(it.version) }.orEmpty(),
                    backdrop = backdrop,
                    onDismiss = updates::later,
                    content = { update.release?.let { ReleaseSummary(it, update.installsItself) } },
                    buttons = {
                        GlassButton(LocalStrings.current.updateLater, updates::later)
                        GlassButton(
                            LocalStrings.current.updateNow,
                            {
                                updates.update()
                                // Where the download is seen.
                                if (route !is Route.Update) navigate(Route.Update)
                            },
                            primary = true,
                        )
                    },
                )
                val castNotice = castNoticeText(castState.notice, LocalStrings.current)
                GlassAlert(
                    visible = castNotice.isNotEmpty(),
                    title = castNotice,
                    backdrop = backdrop,
                    onDismiss = cast::noticeShown,
                    buttons = { GlassButton(LocalStrings.current.castClose, cast::noticeShown) },
                )
            }
            }

        }
    }
    }
}

