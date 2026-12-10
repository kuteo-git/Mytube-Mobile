package com.mytube.app.ui

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartEntry
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.RankMove
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChartRepository
import com.mytube.app.domain.repository.ServerNotConfigured
import com.mytube.app.ui.more.ChartPageState
import com.mytube.app.ui.more.ChartsViewModel
import com.mytube.app.ui.watch.InstantPreferences
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChartsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun opensOnTheStoredRegionAndLoadsItsThreeCharts() = runTest(dispatcher) {
        val charts = FakeCharts()
        val model = ChartsViewModel(charts, Preferences(ChartRegion.Global), StubVideoRepository())
        advanceUntilIdle()

        val state = model.state.value
        assertEquals(ChartRegion.Global, state.region)
        assertEquals(ChartKind.entries.map { it to ChartRegion.Global }.toSet(), charts.asked.toSet())
        ChartKind.entries.forEach { kind ->
            val page = assertIs<ChartPageState.Ready>(state.page(kind))
            assertEquals(kind, page.chart.kind)
            assertEquals(ChartRegion.Global, page.chart.region)
        }
    }

    @Test
    fun nothingIsAskedForBeforeTheStoredRegionIsKnown() = runTest(dispatcher) {
        val stored = CompletableDeferred<ChartRegion>()
        val charts = FakeCharts()
        val model = ChartsViewModel(charts, Preferences(stored), StubVideoRepository())
        advanceUntilIdle()

        assertTrue(charts.asked.isEmpty(), "asked ${charts.asked} before the stored region was read")
        ChartKind.entries.forEach { assertIs<ChartPageState.Loading>(model.state.value.page(it)) }

        stored.complete(ChartRegion.Global)
        advanceUntilIdle()
        assertEquals(ChartRegion.Global, model.state.value.region)
    }

    @Test
    fun aRegionPickedWhileTheStoredOneIsReadWins() = runTest(dispatcher) {
        val stored = CompletableDeferred<ChartRegion>()
        val model = ChartsViewModel(FakeCharts(), Preferences(stored), StubVideoRepository())
        advanceUntilIdle()

        model.selectRegion(ChartRegion.Global)
        stored.complete(ChartRegion.Vietnam)
        advanceUntilIdle()

        assertEquals(ChartRegion.Global, model.state.value.region)
    }

    @Test
    fun pickingARegionRemembersItAndKeepsWhatTheOtherAlreadyHad() = runTest(dispatcher) {
        val charts = FakeCharts()
        val preferences = Preferences(ChartRegion.Vietnam)
        val model = ChartsViewModel(charts, preferences, StubVideoRepository())
        advanceUntilIdle()

        model.selectRegion(ChartRegion.Global)
        advanceUntilIdle()
        assertEquals(ChartRegion.Global, preferences.saved)
        assertEquals(ChartRegion.Global, model.state.value.region)
        assertIs<ChartPageState.Ready>(model.state.value.page(ChartKind.TopSongs))

        model.selectRegion(ChartRegion.Vietnam)
        advanceUntilIdle()
        assertEquals(6, charts.asked.size, "switching back asked again: ${charts.asked}")
        assertEquals(ChartRegion.Vietnam, model.state.value.page(ChartKind.TopVideos).let {
            assertIs<ChartPageState.Ready>(it).chart.region
        })
    }

    @Test
    fun anAnswerForTheRegionLeftBehindDoesNotReachTheScreen() = runTest(dispatcher) {
        val charts = FakeCharts(slowRegion = ChartRegion.Vietnam)
        val model = ChartsViewModel(charts, Preferences(ChartRegion.Vietnam), StubVideoRepository())
        dispatcher.scheduler.runCurrent()

        model.selectRegion(ChartRegion.Global)
        advanceUntilIdle()

        ChartKind.entries.forEach { kind ->
            val page = assertIs<ChartPageState.Ready>(model.state.value.page(kind))
            assertEquals(ChartRegion.Global, page.chart.region, "$kind shows the region left behind")
        }
    }

    @Test
    fun oneChartFailingLeavesTheOthersAndRetriesAlone() = runTest(dispatcher) {
        val charts = FakeCharts(failing = mutableSetOf(ChartKind.DailyVideos))
        val model = ChartsViewModel(charts, Preferences(ChartRegion.Vietnam), StubVideoRepository())
        advanceUntilIdle()

        assertIs<ChartPageState.Failed>(model.state.value.page(ChartKind.DailyVideos))
        assertIs<ChartPageState.Ready>(model.state.value.page(ChartKind.TopVideos))
        assertIs<ChartPageState.Ready>(model.state.value.page(ChartKind.TopSongs))

        charts.failing.clear()
        charts.asked.clear()
        model.retry(ChartKind.DailyVideos)
        advanceUntilIdle()
        assertEquals(listOf(ChartKind.DailyVideos to ChartRegion.Vietnam), charts.asked)
        assertIs<ChartPageState.Ready>(model.state.value.page(ChartKind.DailyVideos))
    }

    @Test
    fun noServerAddressAsksForOne() = runTest(dispatcher) {
        val model = ChartsViewModel(FakeCharts(noServer = true), Preferences(ChartRegion.Vietnam), StubVideoRepository())
        advanceUntilIdle()

        ChartKind.entries.forEach { assertIs<ChartPageState.NeedsServer>(model.state.value.page(it)) }
    }

    @Test
    fun aRowOpensWithTheWholeChartAsUpNextAndIsWrittenFirst() = runTest(dispatcher) {
        val videos = object : StubVideoRepository() {
            val written = mutableListOf<String>()
            override suspend fun ensureExternal(sourceUrl: String): String {
                written += sourceUrl
                return "b"
            }
        }
        val model = ChartsViewModel(FakeCharts(), Preferences(ChartRegion.Vietnam), videos)
        advanceUntilIdle()
        val chart = assertIs<ChartPageState.Ready>(model.state.value.page(ChartKind.TopVideos)).chart

        var opened: Pair<String, List<QueueItem>>? = null
        model.openVideo(chart.entries[1].video, chart) { id, queue -> opened = id to queue }
        advanceUntilIdle()

        assertEquals(listOf("https://www.youtube.com/watch?v=b"), videos.written)
        val (id, queue) = opened ?: error("never opened")
        assertEquals("b", id)
        assertEquals(listOf("a", "b", "c"), queue.map { it.id })
        assertEquals(listOf(false, true, false), queue.map { it.inLibrary })
    }

    private class Preferences(
        private val stored: CompletableDeferred<ChartRegion>,
    ) : com.mytube.app.domain.repository.PreferencesRepository by InstantPreferences {
        constructor(region: ChartRegion) : this(CompletableDeferred(region))

        var saved: ChartRegion? = null
        override suspend fun chartRegion() = stored.await()
        override suspend fun setChartRegion(region: ChartRegion) {
            saved = region
        }
    }

    private class FakeCharts(
        val failing: MutableSet<ChartKind> = mutableSetOf(),
        private val noServer: Boolean = false,
        private val slowRegion: ChartRegion? = null,
    ) : ChartRepository {
        val asked = mutableListOf<Pair<ChartKind, ChartRegion>>()

        override suspend fun chart(kind: ChartKind, region: ChartRegion): Chart {
            asked += kind to region
            if (noServer) throw ServerNotConfigured()
            if (region == slowRegion) delay(1_000)
            if (kind in failing) error("gateway answered 502")
            return Chart(
                kind = kind,
                region = region,
                title = "$kind $region",
                checkedAt = "2026-12-10T04:19:32Z",
                entries = listOf("a", "b", "c").mapIndexed { i, id -> ChartEntry(i + 1, RankMove.Untracked, upstream(id)) },
            )
        }
    }
}

private fun upstream(id: String) = Video(
    id = id,
    title = "Song $id",
    channel = Channel(id = "", name = "Artist", handle = "", avatarPath = ""),
    durationSeconds = 200,
    viewCount = 1_000,
    publishedAt = "",
    thumbnailPath = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
    sourceUrl = "https://www.youtube.com/watch?v=$id",
    inLibrary = false,
)
