package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmPageKind
import com.mytube.app.domain.model.FilmPerson
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.Video
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.films.FilmsState
import com.mytube.app.ui.channel.ChannelContent
import com.mytube.app.ui.channel.ChannelState
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.search.FilmMatches
import com.mytube.app.ui.search.SearchState
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A row of cards runs off the screen's edge, on every page that stands in from
 * it: cut at the page's margin, a card looked broken off. Bounds are what is
 * left after every clip, so a card cut short of the edge says so.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TvEdgeRowTest {

    @Test
    fun aChannelsShelfRunsOffBothSidesAndStartsAndEndsAtTheMargins() = page(PageMargins(48.dp, 48.dp), {
        ChannelContent(
            state = ChannelState.Ready(channel = videos[0].channel, videoCount = 12, videos = videos, sortOptions = emptyList(), sortToken = "", nextPageToken = ""),
            mediaBaseUrl = "", onOpenSettings = {}, onOpenVideo = { _, _ -> }, onRetry = {}, onSelectSort = {},
            onToggleSubscribed = {}, onLoadMore = {},
        )
    }) {
        assertEquals(CARD_START, card(0).left, "the first card keeps its place")
        assertEquals(WIDTH, cards().maxOf { it.right }, "runs off the right")
        press(FocusDirection.Down)
        toTheEnd()
        assertEquals(0f, cards().minOf { it.left }, "runs off the left")
        assertEquals(WIDTH - CARD_START, card(videos.lastIndex).right, "the last card clear of the edge")
    }

    /** Beside the rail, with no host to pad it. */
    @Test
    fun theLibrarysShelvesRunOffTheRight() = page(PageMargins.None, {
        TvLibraryContent(
            TvLibraryState.Ready(history = videos, saved = emptyList(), playlists = emptyList()), "",
            TvLibraryActions({}, {}, {}, {}, { _, _ -> }),
        )
    }) {
        assertEquals(WIDTH, cards().maxOf { it.right })
    }

    @Test
    fun aFilmPagesCastRunsOffTheLeft() = page(PageMargins.None, {
        TvFilmPageContent(FilmsState.Ready(film), "", {}, {}, {}, { _, _ -> })
    }) {
        press(FocusDirection.Down)
        toTheEnd()
        assertEquals(0f, texts { it.startsWith("Person") }.minOf { it.left })
    }

    @Test
    fun theFilmsASearchFoundRunOffTheRight() = page(PageMargins(48.dp, 48.dp), {
        TvSearchContent(
            query = "batman", state = SearchState.Ready("batman", videos), suggestions = emptyList(), asking = true,
            opening = "", openFailed = false, mediaBaseUrl = "", startLayout = KeyboardLayout.Latin, voice = null,
            onType = {}, onRetry = {}, onOpen = {}, onMore = {},
            films = FilmMatches(List(12) { FilmCard.Movie("m$it", "Film $it $LONG", 2020, "", 0f, "", 60) }, emptyList()),
            onOpenFilm = { _, _ -> },
        )
    }) {
        assertEquals(WIDTH, texts { it.startsWith("Film ") }.maxOf { it.right }, "the posters")
        assertEquals(true, texts { it.startsWith("Video ") }.all { it.right <= WIDTH - MARGIN }, "a video's row keeps the margin")
    }

    private val videos = List(12) {
        Video(
            id = "v$it", title = "Video $it $LONG", channel = Channel(id = "c", name = "Channel", handle = "", avatarPath = ""),
            durationSeconds = 60, viewCount = 1, publishedAt = "", thumbnailPath = "",
        )
    }

    private val film = FilmDetail(
        id = "plex-1", kind = FilmPageKind.Movie, title = "The Film", originalTitle = "", tagline = "", summary = "",
        year = 2020, durationSeconds = 60, contentRating = "", genres = emptyList(), directors = emptyList(),
        cast = List(16) { FilmPerson("Person $it", "Role $it", "") }, ratings = emptyList(), posterPath = "", backdropPath = "",
        watched = false, play = FilmPlay.Start("plex-1", season = 0, episode = 0, durationSeconds = 60, resumeAtSeconds = 0),
        seasons = emptyList(), tracks = FilmTracks("", emptyList(), emptyList()), showTitle = "",
    )

    private fun page(margins: PageMargins, content: @Composable () -> Unit, test: Page.() -> Unit) = onSwing {
        coilReady
        lateinit var focus: FocusManager
        val scene = ImageComposeScene(width = WIDTH.toInt(), height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true, LocalPageMargins provides margins) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    Box(Modifier.padding(start = margins.start, end = margins.end)) { content() }
                }
            }
        }
        try {
            Page(scene) { focus }.apply { frames(30) }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private class Page(private val scene: ImageComposeScene, private val focus: () -> FocusManager) {
        private var t = 0L

        fun frames(n: Int) = repeat(n) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }

        fun press(direction: FocusDirection) {
            focus().moveFocus(direction)
            frames(30)
        }

        fun toTheEnd() {
            press(FocusDirection.Down)
            repeat(16) { press(FocusDirection.Right) }
        }

        fun cards() = texts { it.startsWith("Video ") }
        fun card(index: Int) = texts { it.startsWith("Video $index ") }.single()

        fun texts(isIt: (String) -> Boolean): List<Rect> =
            scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }
                .filter { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { isIt(it.text) } == true }
                .map { it.boundsInRoot }
                .filter { it.width > 0 }

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }

    private companion object {
        const val WIDTH = 1920f
        const val MARGIN = 96f

        /** So a title is as wide as its card, and says where the card is cut. */
        const val LONG = "with a title long enough to fill the width of any card it is on, twice over"

        /** The page's margin and the room for a card's ring. */
        const val CARD_START = MARGIN + 32f
    }
}
