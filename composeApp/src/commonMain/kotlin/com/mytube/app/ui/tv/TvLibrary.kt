package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.VideoRepository
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.playlist.BookmarkIcon
import com.mytube.app.ui.playlist.PlaylistIcon
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.tabIcon
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

sealed interface TvLibraryState {
    data object Loading : TvLibraryState

    /** A list that could not be read is empty here, and its shelf absent, as a Home shelf that fails is. */
    data class Ready(val history: List<Video>, val saved: List<Video>, val playlists: List<Playlist>) : TvLibraryState
}

/**
 * The television's Library: watch history, Saved and the playlists, each a
 * shelf, all asked for at once. Read again every time the tab is opened,
 * since a video watched since then belongs at the front of the history.
 */
class TvLibraryViewModel(private val videos: VideoRepository) : ViewModel() {

    private val _state = MutableStateFlow<TvLibraryState>(TvLibraryState.Loading)
    val state: StateFlow<TvLibraryState> = _state.asStateFlow()

    private var loading: Job? = null

    /** What is on screen stays until the new answer is in. */
    fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            _state.value = coroutineScope {
                val history = async { orEmpty { videos.history(LIBRARY_SHELF_SIZE) } }
                val saved = async { orEmpty { videos.saved() } }
                val playlists = async { orEmpty { videos.playlists() } }
                TvLibraryState.Ready(history.await(), saved.await(), playlists.await())
            }
        }
    }

    private suspend fun <T> orEmpty(read: suspend () -> List<T>): List<T> =
        try {
            read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
}

/** The Library's shelves, in YouTube's TV app's order; an empty list is no shelf. */
internal fun libraryShelves(state: TvLibraryState, mediaBaseUrl: String, strings: Strings): List<PageShelf> {
    if (state !is TvLibraryState.Ready) return emptyList()
    return listOfNotNull(
        PageShelf.Videos(HISTORY_KEY, strings.historyTitle, state.history).takeIf { state.history.isNotEmpty() },
        PageShelf.Videos(SAVED_KEY, strings.savedTitle, state.saved).takeIf { state.saved.isNotEmpty() },
        PageShelf.Links(
            key = PLAYLISTS_KEY,
            title = strings.playlists,
            links = state.playlists.map { playlist ->
                ShelfLink(
                    id = playlist.id,
                    thumbnail = playlist.thumbnailPaths.firstOrNull()?.let { imageModel(mediaBaseUrl, it) }.orEmpty(),
                    title = playlist.title,
                    meta = strings.playlistCount(playlist.itemCount),
                )
            },
        ).takeIf { state.playlists.isNotEmpty() },
    )
}

/** What plays from a card: Saved is a list, what was watched is not (as on the History page). */
internal fun libraryQueue(video: Video, shelf: PageShelf.Videos): List<QueueItem> =
    (if (shelf.key == HISTORY_KEY) listOf(video) else shelf.videos).map { QueueItem(it) }

/** Where the Library's tiles and cards lead. */
class TvLibraryActions(
    val onOpenHistory: () -> Unit,
    val onOpenSaved: () -> Unit,
    val onOpenPlaylists: () -> Unit,
    val onOpenPlaylist: (String) -> Unit,
    /** A video, and what plays through with it ([libraryQueue]). */
    val onOpenVideo: (String, List<QueueItem>) -> Unit,
    val onSaveToPlaylist: (Video) -> Unit,
)

@Composable
fun TvLibraryScreen(viewModel: TvLibraryViewModel, mediaBaseUrl: String, actions: TvLibraryActions) {
    LaunchedEffect(viewModel) { viewModel.load() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvLibraryContent(state, mediaBaseUrl, actions)
}

@Composable
fun TvLibraryContent(state: TvLibraryState, mediaBaseUrl: String, actions: TvLibraryActions) {
    val strings = LocalStrings.current
    TvShelfPage(
        shelves = libraryShelves(state, mediaBaseUrl, strings),
        mediaBaseUrl = mediaBaseUrl,
        strings = strings,
        opening = "",
        onOpenVideo = { video, shelf -> actions.onOpenVideo(video.id, libraryQueue(video, shelf)) },
        onOpenLink = { actions.onOpenPlaylist(it.id) },
        onSaveToPlaylist = actions.onSaveToPlaylist,
        onShelfEnd = {},
        linkPlaceholder = PlaylistIcon,
    ) {
        Column(Modifier.padding(start = FOCUS_MAX_OUTSET)) {
            ScreenTitle(strings.libraryTitle)
            Row(
                Modifier.padding(top = Space.md, bottom = Space.sm),
                horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
            ) {
                LibraryTile(strings.historyTitle, tabIcon(Tab.History), HISTORY_TINT, actions.onOpenHistory)
                LibraryTile(strings.savedTitle, BookmarkIcon, SAVED_TINT, actions.onOpenSaved)
                LibraryTile(strings.playlists, PlaylistIcon, PLAYLISTS_TINT, actions.onOpenPlaylists)
            }
        }
    }
}

/**
 * A tile at the top of the Library, opening the whole list: a coloured disc
 * with the list's glyph, its name under it, as YouTube's TV app's Library
 * has them.
 */
@Composable
private fun LibraryTile(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(TILE_WIDTH, TILE_HEIGHT)
            .pressable(onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(Tokens.surface)
            .padding(Space.md),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(tint).align(Alignment.TopStart),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Text(
            label,
            color = Tokens.text,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

private val TILE_WIDTH = 264.dp
private val TILE_HEIGHT = 128.dp
private val TILE_GAP = 18.dp
private val HISTORY_TINT = Color(0xFFD93025)
private val SAVED_TINT = Color(0xFF1A73E8)
private val PLAYLISTS_TINT = Color(0xFF188038)

/** How much of the history the Library's shelf shows; the tile opens the rest. */
private const val LIBRARY_SHELF_SIZE = 20
internal const val HISTORY_KEY = "history"
internal const val SAVED_KEY = "saved"
private const val PLAYLISTS_KEY = "playlists"

private fun previewVideo(id: String, title: String) = Video(
    id = id, title = title, channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
    durationSeconds = 420, viewCount = 12_000, publishedAt = "", thumbnailPath = "", inLibrary = true,
)

private val previewActions = TvLibraryActions({}, {}, {}, {}, { _, _ -> }, {})

private val previewReady = TvLibraryState.Ready(
    history = listOf(previewVideo("a", "Cách nấu bún bò Huế"), previewVideo("b", "UFC 2026")),
    saved = listOf(previewVideo("c", "Sơn Tùng M-TP | SUPERCAR")),
    playlists = listOf(Playlist("p", "Nhạc chill", "", 12, false, emptyList())),
)

@Composable
private fun preview(state: TvLibraryState, strings: Strings = EnglishStrings) = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides strings) {
        TvLibraryContent(state, "", previewActions)
    }
}

@Preview
@Composable
private fun TvLibraryReadyPreview() = preview(previewReady)

@Preview
@Composable
private fun TvLibraryLoadingPreview() = preview(TvLibraryState.Loading)

@Preview
@Composable
private fun TvLibraryEmptyPreview() = preview(TvLibraryState.Ready(emptyList(), emptyList(), emptyList()))

@Preview
@Composable
private fun TvLibraryVietnamesePreview() = preview(previewReady, VietnameseStrings)
