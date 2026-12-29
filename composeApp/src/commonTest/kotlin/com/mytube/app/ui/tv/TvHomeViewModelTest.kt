package com.mytube.app.ui.tv

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartEntry
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.RankMove
import com.mytube.app.domain.model.SeenCards
import com.mytube.app.domain.model.Topic
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.WatchedChannel
import com.mytube.app.domain.repository.ChartRepository
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.repository.SeenCardsRepository
import com.mytube.app.domain.repository.ServerNotConfigured
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The television's Home: every shelf asked for together, mixed when
 * somebody asks for a fresh Home, and only Continue watching asked again as
 * the player closes. The rules of the mix itself are TvHomeMixTest's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TvHomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val now = 1_800_000_000_000L
    private val day = 24 * 60 * 60 * 1000L

    @BeforeTest
    fun setUp() {
        // viewModelScope is Dispatchers.Main, which does not exist off-device.
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    // --- the first load ------------------------------------------------------

    @Test
    fun `the first load lays every shelf out in the agreed order`() = runTest(dispatcher) {
        val model = home(
            FakeVideos(
                history = listOf(video("half", watched = 0.5)),
                missed = mapOf("" to page("new1", next = "")),
                live = listOf(video("onAir")),
                feed = mapOf(
                    ("" to "") to page("rec", next = ""),
                    ("Music" to "") to page("m1", next = ""),
                    ("News" to "") to page("n1", next = ""),
                    ("Pets" to "") to page("p1", next = ""),
                ),
                topics = listOf(Topic("Music", 4), Topic("News", 2), Topic("Pets", 1)),
                channels = listOf(watched("c1")),
            ),
        )
        advance()

        val kinds = ready(model).shelves.map { it.kind } - ShelfKind.Clips
        assertEquals(
            listOf(ShelfKind.ContinueWatching, ShelfKind.Missed),
            kinds.take(2),
        )
        assertIs<ShelfKind.OfTopic>(kinds[2])
        assertEquals(listOf(ShelfKind.MostWatchedChannels, ShelfKind.DailyChart, ShelfKind.Recommended), kinds.subList(3, 6))
        assertIs<ShelfKind.OfTopic>(kinds[6])
        assertEquals(ShelfKind.Live, kinds[7])
        assertIs<ShelfKind.OfTopic>(kinds[8])
        assertEquals(9, kinds.size)
    }

    @Test
    fun `the topic shelves are the topics the profile watched most in fifteen days`() = runTest(dispatcher) {
        val model = home(
            FakeVideos(
                history = listOf(
                    video("a", topics = listOf("News"), watchedDaysAgo = 1),
                    video("b", topics = listOf("News"), watchedDaysAgo = 2),
                    video("c", topics = listOf("Pets"), watchedDaysAgo = 3),
                    video("old", topics = listOf("Music"), watchedDaysAgo = 20),
                ),
                feed = listOf("Music", "News", "Pets", "Travel").associate { (it to "") to page("$it-1", next = "") },
                topics = listOf(Topic("Music", 9), Topic("News", 9), Topic("Pets", 9), Topic("Travel", 9)),
            ),
        )
        advance()

        val topics = ready(model).shelves.mapNotNull { (it.kind as? ShelfKind.OfTopic)?.topic?.name }
        assertEquals(listOf("News", "Pets"), topics.take(2))
        assertEquals(3, topics.size)
    }

    /**
     * Only what somebody is in the middle of, and no more than a row's worth.
     * Offering to "continue" a video watched to the end is offering to resume
     * something nobody is in the middle of.
     */
    @Test
    fun `continue watching keeps only videos in progress, at most twelve`() = runTest(dispatcher) {
        val history = listOf(video("done", watched = 1.0), video("barely", watched = 0.01)) +
            (1..14).map { video("half$it", watched = 0.5) }
        val model = home(FakeVideos(history = history))
        advance()

        val ids = shelf(model, ShelfKind.ContinueWatching).videos.map { it.id }
        assertEquals((1..12).map { "half$it" }, ids)
    }

    @Test
    fun `history is asked for a whole page, which the taste reads`() = runTest(dispatcher) {
        val videos = FakeVideos()
        home(videos)
        advance()
        assertEquals(listOf(100), videos.historyLimits)
    }

    @Test
    fun `empty shelves are not shown`() = runTest(dispatcher) {
        val model = home(FakeVideos(feed = mapOf(("" to "") to page("a", next = ""))))
        advance()

        assertEquals(listOf(ShelfKind.DailyChart, ShelfKind.Recommended), ready(model).shelves.filter { it.shows }.map { it.kind })
    }

    @Test
    fun `an unconfigured server asks for one rather than failing`() = runTest(dispatcher) {
        val model = home(FakeVideos(failWith = ServerNotConfigured()))
        advance()
        assertEquals(TvHomeState.NeedsServer, model.state.value)
    }

    @Test
    fun `any other failure says what went wrong`() = runTest(dispatcher) {
        val model = home(FakeVideos(failWith = IllegalStateException("gateway answered 502")))
        advance()
        assertEquals(TvHomeState.Failed("gateway answered 502"), model.state.value)
    }

    /** Missed, the chart, the channels and a topic are shelves that may simply be absent. */
    @Test
    fun `a shelf that may be absent fails without failing Home`() = runTest(dispatcher) {
        val model = home(
            FakeVideos(
                missedFails = true,
                channelsFail = true,
                feed = mapOf(("" to "") to page("a", next = "")),
                feedFails = mutableSetOf("Music" to ""),
                topics = listOf(Topic("Music", 3)),
            ),
            FakeCharts(fails = true),
        )
        advance()

        val shelves = ready(model).shelves
        assertEquals(listOf(ShelfKind.Recommended), shelves.filter { it.shows }.map { it.kind })
        assertTrue(shelves.none { it.kind is ShelfKind.OfTopic }, "a topic whose feed failed is no shelf")
    }

    @Test
    fun `refresh after a failure asks again`() = runTest(dispatcher) {
        val videos = FakeVideos(failWith = IllegalStateException("down"), feed = mapOf(("" to "") to page("a", next = "")))
        val model = home(videos)
        advance()
        assertIs<TvHomeState.Failed>(model.state.value)

        videos.failWith = null
        model.refresh()
        assertEquals(TvHomeState.Loading, model.state.value)
        advance()

        assertEquals(listOf("a"), shelf(model, ShelfKind.Recommended).videos.map { it.id })
    }

    @Test
    fun `the chart is Vietnam's day, and the channels are the last month's dozen`() = runTest(dispatcher) {
        val videos = FakeVideos(channels = listOf(watched("c1"), watched("c2")))
        val charts = FakeCharts()
        val model = home(videos, charts)
        advance()

        assertEquals(listOf(ChartKind.DailyVideos to ChartRegion.Vietnam), charts.asked)
        assertEquals(listOf(30 to 12), videos.channelAsks)
        assertEquals(listOf("c1", "c2"), shelf(model, ShelfKind.MostWatchedChannels).channels.map { it.channel.id })
        assertEquals(chartIds, shelf(model, ShelfKind.DailyChart).videos.map { it.id }.toSet())
    }

    @Test
    fun `no video is on two shelves`() = runTest(dispatcher) {
        val model = home(
            FakeVideos(
                missed = mapOf("" to page("x", "y", next = "")),
                feed = mapOf(("" to "") to page("x", "z", next = "")),
            ),
        )
        advance()

        assertEquals(setOf("x", "y"), shelf(model, ShelfKind.Missed).videos.map { it.id }.toSet())
        assertEquals(listOf("z"), shelf(model, ShelfKind.Recommended).videos.map { it.id })
    }

    // --- seen and mixed ---------------------------------------------------------

    @Test
    fun `what a Home showed at the head of its mixed shelves is remembered for the profile`() = runTest(dispatcher) {
        val seen = FakeSeen()
        home(FakeVideos(feed = mapOf(("" to "") to page("a", "b", next = ""))), seen = seen, profile = "u_lm")
        advance()

        val written = seen.stored.getValue("u_lm")
        assertEquals(setOf("a", "b") + chartIds, written.shownAt.keys)
        assertTrue(written.shownAt.values.all { it == now })
    }

    @Test
    fun `cards shown on an earlier Home come after the ones not shown`() = runTest(dispatcher) {
        val seen = FakeSeen(mutableMapOf("u_lm" to SeenCards.None.withShown(listOf("s1", "s2", "s3"), now - day)))
        val model = home(
            FakeVideos(feed = mapOf(("" to "") to page("s1", "s2", "s3", "n1", "n2", next = ""))),
            seen = seen,
            profile = "u_lm",
        )
        advance()

        val ids = shelf(model, ShelfKind.Recommended).videos.map { it.id }
        assertEquals(setOf("n1", "n2"), ids.take(2).toSet())
    }

    @Test
    fun `mixing swaps a fresh Home in without the loading screen`() = runTest(dispatcher) {
        val videos = FakeVideos(feed = mapOf(("" to "") to page("a", next = "")))
        val model = home(videos)
        advance()
        assertEquals(0, ready(model).mix)

        videos.feed["" to ""] = page("b", next = "")
        model.mix()
        runCurrent()
        assertIs<TvHomeState.Ready>(model.state.value, "the shelves stay while it is asked")
        advance()

        assertEquals(1, ready(model).mix)
        assertEquals(listOf("b"), shelf(model, ShelfKind.Recommended).videos.map { it.id })
    }

    @Test
    fun `a mix that fails leaves the shelves as they were`() = runTest(dispatcher) {
        val videos = FakeVideos(feed = mapOf(("" to "") to page("a", next = "")))
        val model = home(videos)
        advance()
        val before = ready(model)

        videos.failWith = IllegalStateException("down")
        model.mix()
        advance()

        assertEquals(before, model.state.value)
    }

    @Test
    fun `mixing from a failed Home goes through a full load`() = runTest(dispatcher) {
        val videos = FakeVideos(failWith = IllegalStateException("down"))
        val model = home(videos)
        advance()

        videos.failWith = null
        model.mix()
        assertEquals(TvHomeState.Loading, model.state.value)
        advance()
        assertIs<TvHomeState.Ready>(model.state.value)
    }

    // --- catching up -------------------------------------------------------------

    /** Home is mixed only when somebody asks for a fresh one, never as the player closes. */
    @Test
    fun `catching up asks Continue watching again and leaves every other shelf as it was mixed`() = runTest(dispatcher) {
        val videos = FakeVideos(
            history = listOf(video("old", watched = 0.5)),
            missed = mapOf("" to page("m1", "m2", "m3", next = "")),
            feed = mapOf(("" to "") to page("a", "b", "c", "d", next = "")),
        )
        val model = home(videos)
        advance()
        val before = ready(model).shelves
        val feedCalls = videos.feedCalls.size

        videos.history = listOf(video("new", watched = 0.3), video("old", watched = 0.5))
        model.catchUp()
        advance()

        val after = ready(model)
        assertEquals(listOf("new", "old"), shelf(model, ShelfKind.ContinueWatching).videos.map { it.id })
        assertEquals(before.filter { it.kind != ShelfKind.ContinueWatching }, after.shelves.filter { it.kind != ShelfKind.ContinueWatching })
        assertEquals(0, after.mix)
        assertEquals(feedCalls, videos.feedCalls.size, "the feed is not asked again")
    }

    @Test
    fun `catching up that fails leaves the shelves as they were`() = runTest(dispatcher) {
        val videos = FakeVideos(history = listOf(video("half", watched = 0.5)))
        val model = home(videos)
        advance()
        val before = ready(model)

        videos.failWith = IllegalStateException("down")
        model.catchUp()
        advance()

        assertEquals(before, model.state.value)
    }

    @Test
    fun `catching up from a failed Home goes through a full load`() = runTest(dispatcher) {
        val videos = FakeVideos(failWith = IllegalStateException("down"))
        val model = home(videos)
        advance()

        videos.failWith = null
        model.catchUp()
        advance()
        assertIs<TvHomeState.Ready>(model.state.value)
    }

    // --- next pages --------------------------------------------------------------

    /**
     * Merged, never concatenated: a video ranked onto two pages is one repeated
     * lazy key, and a repeated key is a SIGABRT rather than a repetition.
     */
    @Test
    fun `more of the recommended shelf comes from the feed, without repeating a row`() = runTest(dispatcher) {
        val videos = FakeVideos(
            feed = mapOf(
                ("" to "") to page("a", "b", next = "p2"),
                ("" to "p2") to page("b", "c", next = "p3"),
            ),
        )
        val model = home(videos)
        advance()

        model.loadMore(ShelfKind.Recommended)
        advance()

        val shelf = shelf(model, ShelfKind.Recommended)
        assertEquals(setOf("a", "b"), shelf.videos.take(2).map { it.id }.toSet())
        assertEquals("c", shelf.videos.last().id)
        assertEquals(3, shelf.videos.size)
        assertEquals("p3", shelf.nextPageToken)
        assertFalse(shelf.loadingMore)
    }

    @Test
    fun `a next page leaves out what another shelf already shows`() = runTest(dispatcher) {
        val videos = FakeVideos(
            missed = mapOf("" to page("m", next = "")),
            feed = mapOf(
                ("" to "") to page("a", next = "p2"),
                ("" to "p2") to page("m", "c", next = ""),
            ),
        )
        val model = home(videos)
        advance()

        model.loadMore(ShelfKind.Recommended)
        advance()

        assertEquals(listOf("a", "c"), shelf(model, ShelfKind.Recommended).videos.map { it.id })
    }

    /** More of this list comes from this list: the feed is a different question. */
    @Test
    fun `more of the missed shelf comes from missed, not from the feed`() = runTest(dispatcher) {
        val videos = FakeVideos(
            missed = mapOf(
                "" to page("new1", next = "cursor"),
                "cursor" to page("new2", next = ""),
            ),
        )
        val model = home(videos)
        advance()
        val feedBefore = videos.feedCalls.toList()

        model.loadMore(ShelfKind.Missed)
        advance()

        assertEquals(listOf("new1", "new2"), shelf(model, ShelfKind.Missed).videos.map { it.id })
        assertEquals(listOf("", "cursor"), videos.missedCalls)
        assertEquals(feedBefore, videos.feedCalls)
    }

    /** Lists, not feeds: everything they have arrived in the first answer. */
    @Test
    fun `only missed and recommended ask for more`() = runTest(dispatcher) {
        val videos = FakeVideos(
            history = listOf(video("half", watched = 0.5)),
            live = listOf(video("onAir")),
            feed = mapOf(("Music" to "") to page("m1", next = "mp2")),
            topics = listOf(Topic("Music", 3)),
        )
        val model = home(videos)
        advance()
        val feedBefore = videos.feedCalls.size
        val music = ready(model).shelves.first { it.kind is ShelfKind.OfTopic }.kind

        listOf(ShelfKind.Live, ShelfKind.ContinueWatching, ShelfKind.DailyChart, music).forEach { model.loadMore(it) }
        advance()

        assertEquals(feedBefore, videos.feedCalls.size)
        assertTrue(ready(model).shelves.none { it.loadingMore })
    }

    /**
     * Focus resting on the last card fires this on every move. Without the
     * guard a slow answer becomes a run of identical requests.
     */
    @Test
    fun `asking for more while a page is on its way asks once`() = runTest(dispatcher) {
        val videos = FakeVideos(
            feed = mapOf(
                ("" to "") to page("a", next = "p2"),
                ("" to "p2") to page("b", next = "p3"),
            ),
            feedDelays = mapOf(("" to "p2") to 1_000L),
        )
        val model = home(videos)
        advance()

        model.loadMore(ShelfKind.Recommended)
        runCurrent()
        assertTrue(shelf(model, ShelfKind.Recommended).loadingMore)
        repeat(4) { model.loadMore(ShelfKind.Recommended) }
        advance()

        assertEquals(1, videos.feedCalls.count { it == ("" to "p2") })
        assertEquals(listOf("a", "b"), shelf(model, ShelfKind.Recommended).videos.map { it.id })
    }

    /** Taking away what is on screen because the *next* page did not arrive is the phone feed's rule too. */
    @Test
    fun `a next page that fails leaves the shelf as it was`() = runTest(dispatcher) {
        val videos = FakeVideos(
            feed = mapOf(("" to "") to page("a", "b", next = "p2")),
            feedFails = mutableSetOf("" to "p2"),
        )
        val model = home(videos)
        advance()
        val before = shelf(model, ShelfKind.Recommended)

        model.loadMore(ShelfKind.Recommended)
        advance()

        val after = shelf(model, ShelfKind.Recommended)
        assertEquals(before, after)
        assertTrue(after.canLoadMore, "the same page can be asked for again")
    }

    /** The last question wins, not the last answer. */
    @Test
    fun `a page in flight when Home is mixed never lands in the new Home`() = runTest(dispatcher) {
        val videos = FakeVideos(
            feed = mapOf(
                ("" to "") to page("a", next = "p2"),
                ("" to "p2") to page("late", next = ""),
            ),
            feedDelays = mapOf(("" to "p2") to 1_000L),
        )
        val model = home(videos)
        advance()

        model.loadMore(ShelfKind.Recommended)
        runCurrent()
        model.mix()
        advance()

        assertTrue(shelf(model, ShelfKind.Recommended).videos.none { it.id == "late" })
    }

    // --- opening a card ------------------------------------------------------------

    @Test
    fun `a chart card is written to the catalogue and opens with its chart as up next`() = runTest(dispatcher) {
        val videos = FakeVideos()
        val model = home(videos)
        advance()
        val chart = shelf(model, ShelfKind.DailyChart).videos
        var opened: Pair<String, List<String>>? = null

        model.openVideo(chart.first { it.id == "ch2" }, ShelfKind.DailyChart) { id, queue -> opened = id to queue.map { it.id } }
        advance()

        assertEquals(listOf("https://www.youtube.com/watch?v=ch2"), videos.written)
        assertEquals("lib-ch2" to chart.map { if (it.id == "ch2") "lib-ch2" else it.id }, opened)
    }

    @Test
    fun `a library card opens as itself, queued alone so the player has its picture at once`() = runTest(dispatcher) {
        val videos = FakeVideos(feed = mapOf(("" to "") to page("r1", next = "")))
        val model = home(videos)
        advance()
        var opened: Pair<String, List<String>>? = null

        model.openVideo(shelf(model, ShelfKind.Recommended).videos.single(), ShelfKind.Recommended) { id, queue ->
            opened = id to queue.map { it.id }
        }
        advance()

        assertEquals(emptyList(), videos.written)
        assertEquals("r1" to listOf("r1"), opened)
    }

    @Test
    fun `a chart card YouTube will not hand over says so on its shelf`() = runTest(dispatcher) {
        val model = home(FakeVideos(refuse = true))
        advance()

        model.openVideo(shelf(model, ShelfKind.DailyChart).videos[0], ShelfKind.DailyChart) { _, _ -> error("opened a refusal") }
        advance()

        assertEquals(ShelfKind.DailyChart.key, model.openFailedOn.value)
    }

    // --- the short clips -----------------------------------------------------

    @Test
    fun `the clips come after Missed, ten of them, those not shown in three days first`() = runTest(dispatcher) {
        val seen = FakeSeen(mutableMapOf("u_test" to SeenCards((1..25).associate { "k$it" to now - day })))
        val model = home(FakeVideos(missed = mapOf("" to page("m", next = ""))), seen = seen, clips = FakeCovers(clips(1..30)))
        advance()

        assertEquals(listOf(ShelfKind.Missed, ShelfKind.Clips), ready(model).shelves.filter { it.shows }.map { it.kind }.take(2))
        assertEquals((26..30).map { "k$it" } + (1..5).map { "k$it" }, covers(model))
        assertTrue(seen.stored.getValue("u_test").seenRecently("k30", now))
    }

    @Test
    fun `with the tab off, or a server that has none, there is no clips shelf`() = runTest(dispatcher) {
        for (covers in listOf(FakeCovers(emptyList()), FakeCovers(emptyList(), fails = true))) {
            val model = home(FakeVideos(missed = mapOf("" to page("m", next = ""))), clips = covers)
            advance()
            assertTrue(ready(model).shelves.none { it.kind == ShelfKind.Clips && it.shows })
        }
    }

    @Test
    fun `coming back, the clips seen leave, the rest keep their places and others join at the end`() = runTest(dispatcher) {
        val source = FakeCovers(clips(1..10))
        val model = home(FakeVideos(), clips = source)
        advance()

        source.answer = clips(3..12)
        model.dropSeenClips(setOf("k1", "k2"))
        assertEquals((3..10).map { "k$it" }, covers(model), "the seen ones wait for no server")
        advance()

        assertEquals((3..10).map { "k$it" }, source.kept.last())
        assertEquals((3..12).map { "k$it" }, covers(model))
    }

    @Test
    fun `a server that does not answer leaves the clips not seen where they are`() = runTest(dispatcher) {
        val source = FakeCovers(clips(1..10))
        val model = home(FakeVideos(), clips = source)
        advance()
        source.fails = true
        model.dropSeenClips(setOf("k1"))
        advance()
        assertEquals((2..10).map { "k$it" }, covers(model))
    }

    @Test
    fun `an answer that has not heard what was seen shows none of it`() = runTest(dispatcher) {
        val source = FakeCovers(clips(1..10))
        val model = home(FakeVideos(), clips = source)
        advance()
        model.dropSeenClips(setOf("k1"))
        advance()
        assertEquals((2..10).map { "k$it" }, covers(model))
    }

    @Test
    fun `a fresh Home wins over a shelf being filled up`() = runTest(dispatcher) {
        val source = FakeCovers(clips(1..10))
        val model = home(FakeVideos(), clips = source)
        advance()
        source.answer = clips(21..30)
        model.dropSeenClips(setOf("k1"))
        model.mix()
        model.dropSeenClips(setOf("k2"))
        advance()
        assertEquals((21..30).map { "k$it" }, covers(model))
    }

    @Test
    fun `a clip seen while Home was being mixed is not on it`() = runTest(dispatcher) {
        val source = FakeCovers(clips(1..10))
        val model = home(FakeVideos(), clips = source)
        advance()
        model.mix()
        model.dropSeenClips(setOf("k1"))
        advance()
        assertEquals((2..10).map { "k$it" }, covers(model))
    }

    @Test
    fun `clips that take their time do not hold Home up`() = runTest(dispatcher) {
        val model = home(FakeVideos(missed = mapOf("" to page("m", next = ""))), clips = FakeCovers(clips(1..10), takes = 15_000))
        testScheduler.advanceTimeBy(5_000)
        assertTrue(ready(model).shelves.none { it.kind == ShelfKind.Clips && it.shows })
        assertTrue(shelf(model, ShelfKind.Missed).shows)
    }

    // --- helpers -------------------------------------------------------------

    private fun clips(ids: IntRange) = ids.map { previewClip("k$it", "k$it") }

    private fun covers(model: TvHomeViewModel) = shelf(model, ShelfKind.Clips).clips.map { it.id }

    private class FakeCovers(var answer: List<Clip>, var fails: Boolean = false, val takes: Long = 0) {
        val kept = mutableListOf<List<String>>()

        suspend fun ask(count: Int, keep: List<String>): List<Clip> {
            delay(takes)
            kept += keep
            if (fails) error("gateway answered 404")
            return answer.take(count)
        }
    }

    /** The chart's cards: three, all at the head of its shelf. */
    private val chartIds = setOf("ch1", "ch2", "ch3")

    private fun home(
        videos: FakeVideos,
        charts: FakeCharts = FakeCharts(),
        seen: FakeSeen = FakeSeen(),
        profile: String = "u_test",
        clips: FakeCovers = FakeCovers(emptyList()),
    ) = TvHomeViewModel(videos, charts, seen, clips::ask, profile, nowMillis = { now }, random = Random(7))

    private fun TestScope.advance() = testScheduler.advanceUntilIdle()

    private fun ready(model: TvHomeViewModel) = assertIs<TvHomeState.Ready>(model.state.value)

    private fun shelf(model: TvHomeViewModel, kind: ShelfKind): Shelf =
        ready(model).shelves.single { it.kind.key == kind.key }

    private fun video(
        id: String,
        watched: Double = 0.0,
        topics: List<String> = emptyList(),
        watchedDaysAgo: Int? = null,
    ) = Video(
        id = id,
        title = id,
        channel = Channel(id = "c", name = "c", handle = "@c", avatarPath = ""),
        durationSeconds = 100,
        viewCount = 0,
        publishedAt = "",
        thumbnailPath = "",
        watchedFraction = watched,
        topics = topics,
        lastWatchedAtMillis = watchedDaysAgo?.let { now - it * day } ?: 0,
    )

    private fun watched(id: String) =
        WatchedChannel(Channel(id = id, name = id, handle = "", avatarPath = ""), videosWatched = 3, hasNew = false)

    private fun page(vararg ids: String, next: String) = FeedPage(ids.map { video(it) }, next)

    private class FakeSeen(val stored: MutableMap<String, SeenCards> = mutableMapOf()) : SeenCardsRepository {
        override suspend fun seenCards(profileId: String) = stored[profileId] ?: SeenCards.None
        override suspend fun setSeenCards(profileId: String, cards: SeenCards) {
            stored[profileId] = cards
        }
    }

    private class FakeCharts(
        val fails: Boolean = false,
        private val delayMillis: Long = 0,
    ) : ChartRepository {
        val asked = mutableListOf<Pair<ChartKind, ChartRegion>>()

        override suspend fun chart(kind: ChartKind, region: ChartRegion): Chart {
            asked += kind to region
            delay(delayMillis)
            if (fails) error("gateway answered 502")
            return Chart(
                kind = kind,
                region = region,
                title = "",
                checkedAt = "2026-12-10T04:19:32Z",
                entries = listOf("ch1", "ch2", "ch3").mapIndexed { i, id -> ChartEntry(i + 1, RankMove.Untracked, upstream(id)) },
            )
        }

        private fun upstream(id: String) = Video(
            id = id,
            title = id,
            channel = Channel(id = "", name = "Artist", handle = "", avatarPath = ""),
            durationSeconds = 200,
            viewCount = 1_000,
            publishedAt = "",
            thumbnailPath = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
            sourceUrl = "https://www.youtube.com/watch?v=$id",
            inLibrary = false,
        )
    }

    /**
     * The gateway, answering by what it is asked rather than by call count.
     *
     * Keyed on (topic, pageToken) for the feed and on the token for missed —
     * which is what the server does, and what keeps a test that asks in a
     * different order from consuming a page meant for another question. Every
     * call is recorded, so a test can say what was *not* asked.
     */
    private class FakeVideos(
        var history: List<Video> = emptyList(),
        var missed: Map<String, FeedPage> = mapOf("" to FeedPage(emptyList(), "")),
        val missedFails: Boolean = false,
        val live: List<Video> = emptyList(),
        feed: Map<Pair<String, String>, FeedPage> = emptyMap(),
        val feedFails: MutableSet<Pair<String, String>> = mutableSetOf(),
        val feedDelays: Map<Pair<String, String>, Long> = emptyMap(),
        var topics: List<Topic> = emptyList(),
        val channels: List<WatchedChannel> = emptyList(),
        val channelsFail: Boolean = false,
        /** `ensureExternal` answers with no id, as the gateway does for a video YouTube refuses. */
        val refuse: Boolean = false,
        /** Thrown by every call Home cannot do without, as an unreachable server would. */
        var failWith: Throwable? = null,
    ) : StubVideoRepository() {
        val feed = feed.toMutableMap()
        val feedCalls = mutableListOf<Pair<String, String>>()
        val missedCalls = mutableListOf<String>()
        val historyLimits = mutableListOf<Int>()
        val channelAsks = mutableListOf<Pair<Int, Int>>()
        val written = mutableListOf<String>()

        override suspend fun feed(topic: String, pageToken: String): FeedPage {
            val key = topic to pageToken
            feedCalls += key
            feedDelays[key]?.let { delay(it) }
            failWith?.let { throw it }
            if (key in feedFails) throw IllegalStateException("upstream said no")
            return feed[key] ?: FeedPage(emptyList(), "")
        }

        override suspend fun missed(pageToken: String): FeedPage {
            missedCalls += pageToken
            failWith?.let { throw it }
            if (missedFails) throw IllegalStateException("upstream said no")
            return missed[pageToken] ?: FeedPage(emptyList(), "")
        }

        override suspend fun history(limit: Int): List<Video> {
            historyLimits += limit
            failWith?.let { throw it }
            return history
        }

        override suspend fun live(): List<Video> {
            failWith?.let { throw it }
            return live
        }

        override suspend fun topics(): List<Topic> {
            failWith?.let { throw it }
            return topics
        }

        override suspend fun mostWatchedChannels(days: Int, limit: Int): List<WatchedChannel> {
            channelAsks += days to limit
            if (channelsFail) throw IllegalStateException("404")
            return channels
        }

        override suspend fun ensureExternal(sourceUrl: String): String {
            written += sourceUrl
            return if (refuse) "" else "lib-" + sourceUrl.substringAfterLast('=')
        }
    }
}
