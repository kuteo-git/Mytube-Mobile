package com.mytube.app.screenshot

import com.mytube.app.ui.search.FilmMatches
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.home.HomeContent
import com.mytube.app.ui.home.HomeState
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.settings.CheckState
import com.mytube.app.ui.settings.ServerSetupContent
import com.mytube.app.ui.settings.ServerSetupState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.mytube.app.ui.search.SearchContent
import com.mytube.app.ui.search.SearchState
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.tv.KeyboardLayout
import com.mytube.app.ui.tv.TvSearchContent
import java.io.File
import kotlin.test.Test
import com.mytube.app.ui.tv.TvShell
import com.mytube.app.ui.tv.TvFilmsContent
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.shell.shellTabs
import com.mytube.app.ui.films.FilmsState
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmCard

/**
 * Writes a PNG of every screen, in both languages.
 *
 * A `@Test` only because that is the cheapest way to run JVM code with the
 * project's classpath; it asserts nothing and cannot fail a build for what a
 * screen looks like. That is deliberate — screenshots here are for **looking
 * at**, not for comparing against a stored image. Golden-image tests were
 * explicitly not wanted, and a picture that fails a build because a font
 * rendered a pixel differently is the reason.
 *
 * Run with:  ./gradlew jvmTest --tests '*Screenshots*'
 * Output in: composeApp/build/screenshots/
 */
class Screenshots {

    private val renderer = ScreenRenderer(File("build/screenshots"))

    /**
     * The real library on disk, so the pictures show real thumbnails.
     *
     * A `file://` base rather than the gateway, because the screenshots must
     * render whether or not the stack happens to be running, and the images are
     * the same bytes either way.
     */
    private val mediaBase = "file:///Volumes/Data2/Youtube"

    /** The television's Films tab, in its rail, at the Chromecast's 1080p. */
    @Test
    fun renderTvFilms() {
        val tv = ScreenRenderer(File("build/screenshots"), width = 1920, height = 1080, density = 2f)
        val shelves = listOf(
            FilmShelf(
                "continue", FilmShelfKind.ContinueWatching,
                listOf(
                    FilmCard.Movie("plex-1", "Blades of the Guardians", 2026, "", 0.3f, "", 7555),
                    FilmCard.Show("plex-9", "Game of Thrones", 2011, "", 7, 73, 61),
                ),
                2,
            ),
            FilmShelf(
                "section-1", FilmShelfKind.Movies,
                (1..9).map { FilmCard.Movie("plex-m$it", "A film with a long title $it", 2020 + it % 6, "", 0f, "", 6000) },
                9,
            ),
            FilmShelf(
                "section-2", FilmShelfKind.Shows,
                listOf(FilmCard.Show("plex-9", "Game of Thrones", 2011, "", 7, 73, 61)),
                1,
            ),
        )
        for ((name, strings) in listOf("tv-films" to EnglishStrings, "tv-films-vi" to VietnameseStrings)) {
            tv.render(name, strings) {
                CompositionLocalProvider(LocalTelevision provides true) {
                    TvShell(Tab.Films, shellTabs(filmsShown = true, television = true), {}, {}, profileName = "KuTeo", onOpenProfile = {}) {
                        TvFilmsContent(FilmsState.Ready(shelves), "", {}, {}, {}, {}, onListen = {}, onSearch = {})
                    }
                }
            }
        }
    }

    @Test
    fun renderEveryScreen() {
        // --- server setup ---------------------------------------------------
        renderer.render("setup-empty", EnglishStrings) {
            ServerSetupContent(ServerSetupState(), {}, {}, {})
        }
        renderer.render("setup-found", EnglishStrings) {
            ServerSetupContent(
                ServerSetupState("10.25.113.151:8180", CheckState.Reachable),
                {}, {}, {},
            )
        }
        // The failure line is the longest string in the app, and it is longer
        // again in Vietnamese — the case most likely to wrap badly.
        renderer.render("setup-failed-vi", VietnameseStrings) {
            ServerSetupContent(
                ServerSetupState("10.25.113.9:8180", CheckState.Failed),
                {}, {}, {},
            )
        }

        // --- home -----------------------------------------------------------
        renderer.render("home-feed", EnglishStrings) {
            HomeContent(
                HomeState.Ready(videos = feed(), nextPageToken = "t1"),
                mediaBase, {}, {}, {}, {},
            )
        }
        renderer.render("home-feed-vi", VietnameseStrings) {
            HomeContent(
                HomeState.Ready(videos = feed(), nextPageToken = "t1"),
                mediaBase, {}, {}, {}, {},
            )
        }
        renderer.render("home-no-server", EnglishStrings) {
            HomeContent(HomeState.NeedsServer, "", {}, {}, {}, {})
        }
        renderer.render("home-failed-vi", VietnameseStrings) {
            HomeContent(HomeState.Failed("gateway answered 502"), "", {}, {}, {}, {})
        }
    }

    private val tv = ScreenRenderer(File("build/screenshots"), width = 1920, height = 1080, density = 2f)

    /** The search page in each of its states, on the phone and the television. */
    @Test
    fun renderSearch() {
        val upstream = feed().map { it.copy(inLibrary = false, sourceUrl = "https://www.youtube.com/watch?v=${it.id}") }
        val states = listOf(
            "idle" to (SearchState.Idle to false),
            "asking" to (SearchState.Idle to true),
            "results" to (SearchState.Ready("nepal", upstream) to false),
            "refining" to (SearchState.Ready("nepal", upstream) to true),
            "none" to (SearchState.Ready("zzzz", emptyList()) to false),
            "failed" to (SearchState.Failed("x") to false),
        )
        for ((name, pair) in states) {
            val (state, asking) = pair
            val query = (state as? SearchState.Ready)?.query ?: if (name == "idle") "" else "nepal"
            renderer.render("search-$name", EnglishStrings) {
                SearchContent(
                    state = state, suggestions = feed(), asking = asking, opening = "",
                    openFailed = false, query = query, mediaBaseUrl = mediaBase,
                    onBack = {}, onType = {}, onClear = {}, onRetry = {}, onOpen = {},
                    onLoadMore = {}, onOpenChannel = {}, onNotInterested = {},
                    films = FilmMatches.None, onOpenFilm = { _, _ -> },
                )
            }
            tv.render("tv-search-$name", EnglishStrings) {
                CompositionLocalProvider(LocalTelevision provides true) {
                    Box(Modifier.fillMaxSize().background(Tokens.bg)) {
                        TvSearchContent(
                            query = query, state = state, suggestions = feed(), asking = asking,
                            opening = "", openFailed = false, mediaBaseUrl = mediaBase, startLayout = KeyboardLayout.Latin,
                            voice = {}, onType = {}, onRetry = {}, onOpen = {}, onMore = {},
                            onNotInterested = {}, onSaveToPlaylist = {},
                            films = if (name == "results") FilmMatches(
                                movies = listOf(FilmCard.Movie("plex-1", "Blades of the Guardians", 2026, "", 0f, "", 7555)),
                                shows = listOf(FilmCard.Show("plex-9", "Game of Thrones", 2011, "", 7, 73, 61)),
                            ) else FilmMatches.None,
                            onOpenFilm = { _, _ -> },
                        )
                    }
                }
            }
        }
    }

    /**
     * Titles and numbers copied from a real `/api/feed` response.
     *
     * Invented sample data flatters a layout: real titles are longer than
     * anybody writing a mock would choose, and the two-line clamp only shows its
     * behaviour against one.
     */
    private fun feed() = listOf(
        video(
            "LkVLxE0B7P8",
            "Canadian describes what he saw as catastrophic floods hit Nepal | Hanomansing Tonight",
            "CBC News", "UCuFFtHWoLl5fauMMD5Ww2jA", 451, 157_000,
        ),
        video(
            "Kidu9qrRV6o",
            "Eminem — Full Dark Symphonic Orchestra Cover | Cinematic & Intense",
            "ORKESTRAL", "UCP9BFw4FQjXrqioylAfsUnQ", 218, 40_800,
        ),
        video(
            "RPnVqjWXkUw",
            "Three hours of something, and a title long enough to be cut off after two lines on a phone screen",
            "NASA", "UCLA_DiR1FfKNvjuUpBHmylQ", 10_801, 4_730_000,
        ),
    )

    private fun video(
        id: String,
        title: String,
        channel: String,
        channelId: String,
        seconds: Int,
        views: Long,
    ) = Video(
        id = id,
        title = title,
        channel = Channel(
            id = channelId,
            name = channel,
            handle = "@$channel",
            avatarPath = "channels/$channelId/avatar.jpg",
        ),
        durationSeconds = seconds,
        viewCount = views,
        publishedAt = "2026-08-28T05:35:52Z",
        thumbnailPath = "thumbnails/$id.jpg",
    )
}
