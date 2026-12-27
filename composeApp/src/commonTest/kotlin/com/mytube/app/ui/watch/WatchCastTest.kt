package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.StubVideoRepository
import com.mytube.app.data.local.decodeList
import com.mytube.app.data.local.encodeList
import com.mytube.app.data.remote.toBody
import com.mytube.app.domain.model.CastItem
import com.mytube.app.domain.model.CastSong
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.ui.cast.Prefs
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The watch screen while a speaker plays: it follows the speaker's song, and the
 * phone's paused player must not speak for it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchCastTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a speaker gets the rest of the list a video was opened from`() {
        val queue = listOf(item("a"), item("b"), item("c", inLibrary = false), item("d"))
        assertEquals(listOf("b", "c", "d"), castQueueOf("b", queue).map { it.videoId }, "new to the library or not")
        assertEquals(listOf("x"), castQueueOf("x", queue).map { it.videoId }, "a video not in the list goes alone")
        assertEquals(listOf("d"), castQueueOf("d", queue).map { it.videoId })
    }

    @Test
    fun `a video opened from the feed takes its up next to the speaker`() = runTest(dispatcher) {
        val model = open(RailVideos(rail = listOf("r1", "r2")))
        // The suggestion the library lacks goes too: the gateway writes what it
        // served into the catalogue before the speaker is handed it.
        assertEquals(listOf("first", "r1", "r2", "upstream"), model.castQueue().map { it.videoId })
    }

    /**
     * The household's recording, 2026-12-26: an agent's playlist of ten, all
     * played on the phone, and the speaker got seven. The fifth, seventh and
     * eighth had never been in the library.
     */
    @Test
    fun `a speaker is handed up next as it is shown, songs new to the library too`() = runTest(dispatcher) {
        val fresh = setOf("s5", "s7", "s8")
        val songs = listOf("first") + (2..10).map { "s$it" }
        val model = open(RailVideos(rail = listOf("r1", "r2")), openedFrom = songs.map { item(it, inLibrary = it !in fresh) })
        val shown = (model.state.value as WatchState.Playing).upNext.map { it.id }
        assertEquals(songs.drop(1) + listOf("r1", "r2", "upstream"), shown)
        assertEquals(listOf("first") + shown, model.castQueue().map { it.videoId })
    }

    @Test
    fun `a song new to the library goes to the speaker with what its row says`() = runTest(dispatcher) {
        val model = open(RailVideos(rail = emptyList()), openedFrom = listOf(item("first"), item("s2", inLibrary = false), item("s3")))
        val sent = model.castQueue().associateBy { it.videoId }
        assertEquals("s2", (sent.getValue("s2") as CastSong.Upstream).video.title)
        assertEquals(CastSong.Held("s3"), sent["s3"])
    }

    /** "bấm bất kì 1 item trong collection": the fourth of ten pressed plays 4 to 10, then 1 to 3. */
    @Test
    fun `any row of a list pressed plays the whole list`() {
        val list = (1..10).map { item("$it") }
        assertEquals((4..10).map { "$it" } + listOf("1", "2", "3"), list.playedFrom("4").map { it.id })
        assertEquals(list, list.playedFrom("1"))
        assertEquals(list, list.playedFrom("elsewhere"))
    }

    /** A row further down up next passes over the ones between, and the wrap is not dealt again. */
    @Test
    fun `a row pressed in up next goes on from there`() = runTest(dispatcher) {
        val model = open(RailVideos(rail = listOf("r1", "5")), openedFrom = listOf("first", "5", "6", "7", "1").map { item(it) })
        model.advanceTo("7", start = StartAt.Resume)
        advanceUntilIdle()
        assertEquals(listOf("1", "r1", "upstream"), shown(model), "5 was passed over, and no suggestion brings it back")
    }

    /** Dragged or pruned at the speaker, or started from another phone: up next here is the speaker's queue. */
    @Test
    fun `the speaker's queue becomes this sitting's list`() = runTest(dispatcher) {
        val prefs = ListPrefs()
        val model = open(RailVideos(rail = listOf("r1")), openedFrom = listOf("first", "a", "b").map { item(it) }, prefs = prefs)
        model.moveUpNext(from = 1, to = 0)
        model.followList(listOf("first", "b", "z").map { CastItem(it, "Song $it", "Chan", "", 200, 7, "") })
        advanceUntilIdle()
        assertEquals(listOf("b", "z", "r1", "upstream"), shown(model))
        assertEquals("Song z", (model.state.value as WatchState.Playing).upNext[1].title)
        assertEquals(listOf("first", "b", "z"), prefs.list.map { it.id }, "kept for when the app is killed")
        assertEquals(listOf("first", "b", "z", "r1", "upstream"), model.castQueue().map { it.videoId })
    }

    /** "tính luôn case tắt app": what is kept opens as the same up next, and casts as it. */
    @Test
    fun `the list is kept as it was left, and a killed app opens it again`() = runTest(dispatcher) {
        val prefs = ListPrefs()
        val rail = RailVideos(rail = listOf("r1"))
        val model = open(rail, openedFrom = listOf(item("first"), item("a"), item("b", inLibrary = false), item("c")), prefs = prefs)
        assertEquals(listOf("first", "a", "b", "c"), prefs.list.map { it.id })
        model.moveUpNext(from = 1, to = 0)
        model.removeUpNext(1)
        advanceUntilIdle()
        val left = shown(model)
        assertEquals(listOf("b", "c", "r1", "upstream"), left)

        val again = open(rail, openedFrom = decodeList(encodeList(prefs.list)).map { it.asQueueItem() }, prefs = prefs)
        assertEquals(left, shown(again))
        assertEquals(model.castQueue().map { it.toBody() }, again.castQueue().map { it.toBody() }, "the speaker is told the same")
    }

    @Test
    fun `autoplay in the background is remembered as the video being watched`() = runTest(dispatcher) {
        val prefs = ListPrefs()
        val model = open(RailVideos(rail = emptyList()), openedFrom = listOf(item("first"), item("a")), prefs = prefs)
        model.advanceTo("a", start = StartAt.Beginning)
        advanceUntilIdle()
        assertEquals("a", prefs.last)
    }

    private fun shown(model: WatchViewModel) = (model.state.value as WatchState.Playing).upNext.map { it.id }

    private class ListPrefs : Prefs() {
        var list: List<Video> = emptyList()
        var last = ""
        override suspend fun setLastList(list: List<Video>) { this.list = list }
        override suspend fun setLastVideoId(id: String) { last = id }
    }

    /**
     * Following the speaker onto its next song must not write the phone's
     * paused position for the song before: the cast service records the
     * speaker's, and this would put "30 seconds in" over "finished".
     */
    @Test
    fun `following a speaker reports nothing for the paused video here`() = runTest(dispatcher) {
        val videos = RailVideos(rail = emptyList())
        val players = SilentPlayers()
        val model = open(videos, players)
        players.made.single().state.value = PlaybackState(positionSeconds = 30.0, durationSeconds = 100.0)
        advanceUntilIdle()

        model.playsElsewhere = true
        model.advanceTo("second", start = StartAt.Resume)
        advanceUntilIdle()

        assertEquals(emptyList(), videos.recorded)
    }

    @Test
    fun `moving on with nothing elsewhere still reports where it was`() = runTest(dispatcher) {
        val videos = RailVideos(rail = emptyList())
        val players = SilentPlayers()
        val model = open(videos, players)
        players.made.single().state.value = PlaybackState(positionSeconds = 30.0, durationSeconds = 100.0)
        advanceUntilIdle()

        model.advanceTo("second", start = StartAt.Resume)
        advanceUntilIdle()

        assertEquals(listOf("first"), videos.recorded, "the other half: the guard is not simply 'never report'")
    }

    /**
     * "bật cho watch thì ko đồng nghĩa đã bật cho thuyết minh": the speaker's
     * switch is the phone's preference, so a sitting the speaker hands back
     * narrates as that switch was left — on from where the speaker was, or off.
     */
    @Test
    fun `a sitting handed back narrates as the speaker's switch was left`() = runTest(dispatcher) {
        val prefs = Prefs(narration = false)
        val narration = RecordedPasses()
        val model = open(RailVideos(rail = emptyList()), prefs = prefs, narration = narration)
        model.playsElsewhere = true

        prefs.narration = true // switched on at the speaker
        model.playsElsewhere = false
        model.resumeFromSpeaker(200.0)
        advanceUntilIdle()
        assertEquals(listOf(200.0), narration.from, "the speaker narrated; the phone does not")
        assertTrue((model.state.value as WatchState.Playing).narrating)

        model.playsElsewhere = true
        prefs.narration = false // and off again there
        model.playsElsewhere = false
        model.resumeFromSpeaker(300.0)
        advanceUntilIdle()
        assertFalse((model.state.value as WatchState.Playing).narrating, "the speaker stopped narrating; the phone did not")
    }

    private fun item(id: String, inLibrary: Boolean = true) =
        Video(
            id = id, title = id, channel = Channel(id = "c", name = "c", handle = "", avatarPath = ""),
            durationSeconds = 1, viewCount = 0, publishedAt = "", thumbnailPath = "",
            sourceUrl = "", inLibrary = inLibrary,
        ).asQueueItem()

    private fun TestScope.open(
        videos: RailVideos,
        players: SilentPlayers = SilentPlayers(),
        prefs: PreferencesRepository = InstantPreferences,
        narration: NarrationRepository = IdleNarration,
        openedFrom: List<QueueItem> = emptyList(),
    ): WatchViewModel {
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Beginning,
            autoPlay = false,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = videos,
            streams = PlayableStreams,
            storyboards = NoStoryboards,
            narration = narration,
            films = NoFilms,
            preferences = prefs,
            openedFrom = openedFrom,
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = players,
        )
        advanceUntilIdle()
        return model
    }

    private class RailVideos(private val rail: List<String>) : StubVideoRepository() {
        val recorded = mutableListOf<String>()

        override suspend fun video(id: String) = video(id, inLibrary = true)

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) =
            FeedPage(rail.map { video(it, inLibrary = true) } + video("upstream", inLibrary = false), "")

        override suspend fun recordProgress(videoId: String, positionSeconds: Double, watchedFraction: Double) {
            recorded += videoId
        }

        private fun video(id: String, inLibrary: Boolean) = Video(
            id = id,
            title = id,
            channel = Channel(id = "c", name = "Hoài Lâm", handle = "@hl", avatarPath = ""),
            durationSeconds = 100,
            viewCount = 0,
            publishedAt = "",
            thumbnailPath = "thumbnails/$id.jpg",
            inLibrary = inLibrary,
            subtitles = listOf(SubtitleTrack("en", "English", "/media/$id/en.vtt", generated = false)),
        )
    }

}
