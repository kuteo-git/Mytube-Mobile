package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChannelPage
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.PlaylistPage
import com.mytube.app.domain.repository.StoryboardRepository
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import com.mytube.app.domain.repository.VideoRefused
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pressing next inside a channel's queue.
 *
 * A channel's uploads come from **YouTube**, so most of the rows on that page
 * have no catalogue entry at all. `ChannelViewModel.openVideo` knows that and
 * writes the row before it navigates — and the queue it hands over goes
 * straight past it: pressing next asked `/api/videos/{id}` for an upstream id
 * the household had never imported, and the watch screen answered
 * *"gateway answered 404"* for a video YouTube was serving perfectly well.
 *
 * That is the same lie the charter records for the live and local tiers, one
 * screen over, and the doc comment on `openVideo` claimed the opposite:
 * *"every one of them takes this same path when it is reached"*. Nothing took
 * it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchQueueTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the next row in a channel's queue is written before it is opened`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"))
        val model = open(videos, queue = listOf(item("first", inLibrary = true), item("second")))

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        val state = model.state.value
        assertTrue(state is WatchState.Playing, "expected the video to play, was $state")
        assertEquals("second", state.video.id)
        assertEquals(listOf("https://www.youtube.com/watch?v=second"), videos.ensured)
    }

    /**
     * Opened from a channel's Popular, Latest or Older, the list read there is
     * what up next shows — "bấm vào video ở popular, latest, older thì nó ko
     * load playlist của video đó vào watch khi play". It used to show the
     * server's recommendations, with the channel's order used only, unseen, for
     * what autoplay picked.
     */
    @Test
    fun `up next is the rest of the list the video was opened from, then the rail`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), rail = listOf("third", "recommended"))
        val model = open(
            videos,
            queue = listOf(item("zeroth"), item("first", inLibrary = true), item("second"), item("third")),
        )

        val state = model.state.value
        assertTrue(state is WatchState.Playing, "expected the video to play, was $state")
        assertEquals(listOf("second", "third", "recommended"), state.upNext.map { it.id })
        assertEquals("second", state.nextId)
    }

    @Test
    fun `up next shows the list before the rail has answered`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), rail = listOf("recommended"), railNeverAnswers = true)
        val model = open(videos, queue = listOf(item("first", inLibrary = true), item("second")))

        val state = model.state.value
        assertTrue(state is WatchState.Playing, "expected the video to play, was $state")
        assertEquals(listOf("second"), state.upNext.map { it.id })
        assertEquals("second", state.nextId)
    }

    /** The rail recommending a row of the list already played would loop autoplay through it again. */
    @Test
    fun `the rail never repeats a row of the list`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), rail = listOf("zeroth", "recommended"))
        val model = open(videos, queue = listOf(item("zeroth"), item("first", inLibrary = true), item("second")))

        val state = model.state.value as WatchState.Playing
        assertEquals(listOf("second", "recommended"), state.upNext.map { it.id })
    }

    @Test
    fun `from this channel keeps only this channel's rows of the list`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), rail = listOf("recommended"))
        val model = open(
            videos,
            queue = listOf(item("first", inLibrary = true), item("elsewhere", channelId = "other"), item("second")),
        )

        model.filterRail(channelOnly = true)
        advanceUntilIdle()

        val state = model.state.value as WatchState.Playing
        assertEquals(listOf("second", "recommended"), state.upNext.map { it.id })
        assertEquals("second", state.nextId)
    }

    @Test
    fun `a long list is shown whole, as it plays`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), rail = listOf("recommended"))
        val model = open(videos, queue = listOf(item("first", inLibrary = true)) + List(60) { item("row$it") })

        val state = model.state.value as WatchState.Playing
        assertEquals(List(60) { "row$it" } + "recommended", state.upNext.map { it.id })
    }

    @Test
    fun `a row already in the library is not written again`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first", "second"))
        val model = open(
            videos,
            queue = listOf(item("first", inLibrary = true), item("second", inLibrary = true)),
        )

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        assertEquals(emptyList(), videos.ensured)
        assertTrue(model.state.value is WatchState.Playing)
    }

    /**
     * Moving on hands the narrator nothing from the video before.
     *
     * The narrator matches clips against the playhead, and a list left over from
     * the last video is a list of *its* lines at *its* times — played over the
     * next one and ducking it, until that video's own pass is asked for, which
     * waits on its captions. Found by review: `advanceTo` cancelled the poll and
     * never told the player.
     */
    @Test
    fun `advancing takes the last video's narration off the player`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first", "second"))
        val players = FakePlayerFactory()
        val model = open(
            videos,
            queue = listOf(item("first", inLibrary = true), item("second", inLibrary = true)),
            narration = NarratedOnly("first"),
            players = players,
        )
        model.toggleNarration()
        advanceUntilIdle()
        val player = players.created.single()
        assertEquals(1, player.clips.size, "the first video's line should be playing")

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        assertEquals(emptyList(), player.clips)
    }

    /**
     * Closing cancels a pass this sitting started, even with the switch off.
     *
     * Switching narration off leaves the pass running on purpose — it is
     * writing lines the next viewing would pay for again — so the switch is not
     * evidence that nothing is running. The close button checked it anyway, and
     * off-then-close left the server translating to the end of a video nobody
     * was watching. Found by review.
     */
    @Test
    fun `closing cancels the pass even after narration was switched off`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"))
        val narration = NarratedOnly("first")
        val model = open(videos, queue = emptyList(), narration = narration)
        model.toggleNarration()
        advanceUntilIdle()
        model.toggleNarration()
        advanceUntilIdle()

        model.stop()
        advanceUntilIdle()

        assertEquals(listOf("first"), narration.stopped)
    }

    /** And asks nothing of the server when no pass was ever started. */
    @Test
    fun `closing without narration cancels nothing`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"))
        val narration = NarratedOnly("first")
        val model = open(videos, queue = emptyList(), narration = narration)

        model.stop()
        advanceUntilIdle()

        assertEquals(emptyList(), narration.stopped)
    }

    /**
     * A gateway that lost the pass is asked for it again, and the voice keeps
     * the lines it has.
     *
     * The gateway holds a pass in memory, so a restart forgets it and the next
     * poll answers Idle with no clips. The poll read that as the pass being
     * over: it handed the player the empty list, which silences it, and stopped
     * asking. The voice stayed silent for the rest of the video until the
     * switch was turned off and on again.
     */
    @Test
    fun `a pass the gateway forgot is asked for again`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"))
        val players = FakePlayerFactory()
        val gateway = ScriptedPasses(
            running(clip("a")),
            Narration(NarrationStatus.Idle, done = 0, total = 0, clips = emptyList()),
            done(clip("a"), clip("b")),
        )
        val model = open(videos, queue = emptyList(), narration = gateway, players = players)

        model.toggleNarration()
        advanceUntilIdle()

        assertEquals(2, gateway.started.size, "the forgotten pass should be asked for again")
        assertTrue(players.created.single().emptied == 0, "the voice was silenced by an answer that had lost the pass")
        assertEquals(2, players.created.single().clips.size)
    }

    /**
     * Choosing a voice asks the server to translate into it from where the
     * video is, once however often it is pressed, and the control reads as
     * working until the pass is done.
     */
    @Test
    fun `choosing a voice asks the server once, from the playhead`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), captioned = true)
        val gateway = ScriptedPasses(running(clip("a")), running(clip("a")), done(clip("a")))
        val model = open(videos, queue = emptyList(), narration = gateway)
        model.toggleNarration()
        testScheduler.advanceTimeBy(100)

        model.chooseTranslationStyle(TranslationStyle.Playful)
        model.chooseTranslationStyle(TranslationStyle.Playful)
        testScheduler.advanceTimeBy(100)

        assertEquals(listOf(TranslationStyle.Playful), gateway.restyled, "the second press while translating asked again")
        val playing = model.state.value as WatchState.Playing
        assertTrue(playing.restyling)
        assertEquals(TranslationStyle.Playful, playing.translation.style, "the chosen row is not ticked at once")

        advanceUntilIdle()
        assertTrue(!(model.state.value as WatchState.Playing).restyling, "still translating after the pass was done")
    }

    /** Another voice while one is being translated is a new question. */
    @Test
    fun `choosing another voice while one is translating asks again`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), captioned = true)
        val gateway = ScriptedPasses(running(clip("a")), running(clip("a")), done(clip("a")))
        val model = open(videos, queue = emptyList(), narration = gateway)
        model.toggleNarration()
        testScheduler.advanceTimeBy(100)

        model.chooseTranslationStyle(TranslationStyle.Playful)
        testScheduler.advanceTimeBy(100)
        model.chooseTranslationStyle(TranslationStyle.Crude)
        testScheduler.advanceTimeBy(100)

        assertEquals(listOf(TranslationStyle.Playful, TranslationStyle.Crude), gateway.restyled)
    }

    /** The voice in use, with every line, asks nothing. */
    @Test
    fun `choosing the voice in use when it is complete asks nothing`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), captioned = true)
        val gateway = ScriptedPasses(done(clip("a")))
        gateway.translation = DraftOnly.copy(
            style = TranslationStyle.Standard,
            styles = DraftOnly.styles.map {
                if (it.style == TranslationStyle.Standard) it.copy(translated = it.total) else it
            },
        )
        val model = open(videos, queue = emptyList(), narration = gateway)
        model.toggleNarration()
        advanceUntilIdle()
        assertEquals(TranslationStyle.Standard, (model.state.value as WatchState.Playing).translation.style,
            "the video's voice was not read from the server")

        model.chooseTranslationStyle(TranslationStyle.Standard)
        advanceUntilIdle()

        assertEquals(emptyList(), gateway.restyled)
    }

    /** With neither the voice nor the machine's subtitles on, nothing is read. */
    @Test
    fun `choosing a voice does nothing with narration off`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), captioned = true)
        val gateway = ScriptedPasses(done(clip("a")))
        val model = open(videos, queue = emptyList(), narration = gateway)

        model.chooseTranslationStyle(TranslationStyle.Playful)
        advanceUntilIdle()

        assertEquals(0, gateway.restyled.size)
    }

    /** A start the gateway did not answer is asked again, not given up on. */
    @Test
    fun `a pass that could not be asked for is asked again`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"))
        val players = FakePlayerFactory()
        val gateway = ScriptedPasses(done(clip("a")), failedStarts = 1)
        val model = open(videos, queue = emptyList(), narration = gateway, players = players)

        model.toggleNarration()
        advanceUntilIdle()

        assertEquals(1, gateway.started.size)
        assertEquals(1, players.created.single().clips.size, "the voice never started")
    }

    /**
     * Retry must not buy the write twice.
     *
     * `load()` runs `ensureInCatalogue` every time, and `retry()` is `load()`.
     * The queue used to be a constructor `val`, so the row this sitting had
     * already written still read `inLibrary = false` — and every press of Try
     * again was another `POST /api/videos/external`, which is one full metadata
     * fetch upstream. The charter records what this library has already been
     * blocked for: *"every full metadata request answered with 'Sign in to
     * confirm you're not a bot', taking stream resolution down with it."*
     */
    @Test
    fun `a row written once is not written again when the stream is retried`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"))
        val model = open(
            videos,
            queue = listOf(item("first", inLibrary = true), item("second")),
            streams = FailingStreams,
        )

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()
        assertTrue(model.state.value is WatchState.Failed, "expected the stream to fail")
        assertEquals(1, videos.ensured.size)

        model.retry()
        advanceUntilIdle()
        model.retry()
        advanceUntilIdle()

        assertEquals(
            listOf("https://www.youtube.com/watch?v=second"),
            videos.ensured,
            "the row was already written; two retries must not write it twice",
        )
    }

    /**
     * A row written under a different id keeps its place in the queue.
     *
     * `ensureInCatalogue` may be handed back an id other than the one it asked
     * about, and `nextId` finds this video in the queue **by id**. Without the
     * queue being rewritten alongside `videoId`, nothing matches — and the rest
     * of a channel sorted by Popular quietly follows the recommendation rail
     * instead of the order somebody chose. Silent, which is what makes it worth
     * a test rather than a comment.
     */
    @Test
    fun `a row written under a new id still knows what follows it`() = runTest(dispatcher) {
        val videos = FakeVideos(
            catalogue = mutableSetOf("first", "third"),
            writesAs = { "$it-in-catalogue" },
        )
        val model = open(
            videos,
            queue = listOf(
                item("first", inLibrary = true),
                item("second"),
                item("third", inLibrary = true),
            ),
        )

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        val state = model.state.value
        assertTrue(state is WatchState.Playing, "expected the video to play, was $state")
        assertEquals("second-in-catalogue", state.video.id)
        assertEquals("third", state.nextId, "next must stay inside the queue")
    }

    /**
     * An empty id back is a refusal wearing a success's clothes.
     *
     * The gateway answers 200 with `{"videoId":""}` when it could not resolve
     * the address. Nothing is renamed on the strength of that, and the load
     * fails the way it would have anyway — which is honest: there is genuinely
     * nothing to play.
     */
    @Test
    fun `an empty id back leaves the video alone and fails the load`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), writesAs = { "" })
        val model = open(videos, queue = listOf(item("first", inLibrary = true), item("second")))

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        val state = model.state.value
        assertTrue(state is WatchState.Failed, "expected the load to fail, was $state")
        assertEquals(1, videos.ensured.size, "the write was attempted once")
    }

    /** The alert read "gateway answered 500" over a video YouTube had refused, 2026-12-27. */
    @Test
    fun `a video YouTube refuses as it is written in says so`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), refusedAs = "unavailable")
        val model = open(videos, queue = listOf(item("first", inLibrary = true), item("second")))

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        val state = model.state.value
        assertTrue(state is WatchState.Unavailable, "expected a refusal, was $state")
        assertEquals("second", state.video.id)
        assertEquals("unavailable", state.reason)
    }

    /**
     * A load already running is the one the viewer is waiting on.
     *
     * `retry()` is `load()`, and `load()` had no job: two presses of Try again
     * over a slow network launched two coroutines that both read the queue
     * before either had written anything, so both asked the gateway to write
     * the row. One call is one full metadata fetch upstream, and this library
     * has been blocked for making too many of them.
     *
     * The test the first fix shipped with could not catch this — it put
     * `advanceUntilIdle()` between the two presses, which is the sequential
     * case, and the fake did not suspend, which makes every case sequential.
     */
    @Test
    fun `a row is written once when two loads overlap`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first"), ensureDelayMillis = 100)
        val model = open(
            videos,
            queue = listOf(item("first", inLibrary = true), item("second")),
            streams = FailingStreams,
        )

        model.advanceTo("second", start = StartAt.Beginning)
        // Half way through the write, which is where a thumb lands.
        testScheduler.advanceTimeBy(50)
        model.retry()
        advanceUntilIdle()

        assertEquals(
            listOf("https://www.youtube.com/watch?v=second"),
            videos.ensured,
            "the row was written more than once",
        )
    }

    /**
     * The guard above must not swallow a real change of video.
     *
     * Ignoring a second load is right only while it is the *same* video. A
     * viewer pressing next during a slow load is asking for something else, and
     * a guard that could not tell the two apart would leave them watching the
     * video they had already left.
     */
    @Test
    fun `advancing to another video replaces a load in flight`() = runTest(dispatcher) {
        val videos = FakeVideos(catalogue = mutableSetOf("first", "third"), ensureDelayMillis = 100)
        val model = open(
            videos,
            queue = listOf(
                item("first", inLibrary = true),
                item("second"),
                item("third", inLibrary = true),
            ),
        )

        model.advanceTo("second", start = StartAt.Beginning)
        testScheduler.advanceTimeBy(50)
        model.advanceTo("third", start = StartAt.Beginning)
        advanceUntilIdle()

        assertEquals("third", model.currentVideoId)
        assertTrue(model.state.value is WatchState.Playing, "the newer video is what plays")
    }

    /**
     * Up next is YouTube's panel now, so the row autoplay reaches is often one
     * the catalogue has never held. Reached from the rail rather than a queue,
     * it was asked for by id and answered 404.
     */
    @Test
    fun `a suggestion from the rail is written before it plays`() = runTest(dispatcher) {
        val videos = FakeVideos(
            catalogue = mutableSetOf("first"),
            railPages = { _, _ -> FeedPage(listOf(item("suggested").video), "") },
        )
        val model = open(videos, queue = emptyList())

        model.advanceTo("suggested", start = StartAt.Beginning)
        advanceUntilIdle()

        val state = model.state.value
        assertTrue(state is WatchState.Playing, "expected the suggestion to play, was $state")
        assertEquals("suggested", state.video.id)
        assertEquals(listOf("https://www.youtube.com/watch?v=suggested"), videos.ensured)
    }

    @Test
    fun `the rail's next page is asked for once and added at its end`() = runTest(dispatcher) {
        val videos = FakeVideos(
            catalogue = mutableSetOf("first"),
            railPages = { _, token ->
                when (token) {
                    "" -> FeedPage(listOf(item("a").video, item("b").video), "P2")
                    "P2" -> FeedPage(listOf(item("b").video, item("c").video), "")
                    else -> error("asked for page $token")
                }
            },
        )
        val model = open(videos, queue = emptyList())

        model.loadMoreUpNext()
        model.loadMoreUpNext()
        advanceUntilIdle()
        model.loadMoreUpNext()
        advanceUntilIdle()

        val state = model.state.value as WatchState.Playing
        assertEquals(listOf("a", "b", "c"), state.upNext.map { it.id }, "the second page's repeat of b is dropped")
        assertEquals(listOf("first@", "first@P2"), videos.railAsked, "one request per page, none past the last")
        assertEquals(false, state.loadingMoreUpNext)
    }

    /** A slow rail for a video already left would put its rows under the next one. */
    @Test
    fun `a rail that answers after its video was left is not shown`() = runTest(dispatcher) {
        val videos = FakeVideos(
            catalogue = mutableSetOf("first", "second"),
            railPages = { videoId, _ -> FeedPage(listOf(item("after-$videoId", inLibrary = true).video), "") },
            railDelayMillis = { if (it == "first") 5_000 else 0 },
        )
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Beginning,
            autoPlay = false,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = videos,
            streams = FakeStreams,
            storyboards = NoStoryboards,
            narration = IdleNarration,
            films = NoFilms,
            preferences = InstantPreferences,
            openedFrom = emptyList(),
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = FakePlayerFactory(),
        )
        advanceTimeBy(100)
        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()

        val state = model.state.value as WatchState.Playing
        assertEquals("second", state.video.id)
        assertEquals(listOf("after-second"), state.upNext.map { it.id })
    }

    private fun item(id: String, inLibrary: Boolean = false, channelId: String = "c") = Video(
        id = id,
        title = id,
        channel = Channel(id = channelId, name = "Hoài Lâm", handle = "@hl", avatarPath = ""),
        durationSeconds = 100,
        viewCount = 0,
        publishedAt = "",
        thumbnailPath = "",
        sourceUrl = if (inLibrary) "" else "https://www.youtube.com/watch?v=$id",
        inLibrary = inLibrary,
    ).asQueueItem()

    private suspend fun kotlinx.coroutines.test.TestScope.open(
        videos: FakeVideos,
        queue: List<QueueItem>,
        streams: StreamRepository = FakeStreams,
        storyboards: StoryboardRepository = NoStoryboards,
        videoId: String = "first",
        narration: NarrationRepository = IdleNarration,
        players: FakePlayerFactory = FakePlayerFactory(),
    ): WatchViewModel {
        val model = WatchViewModel(
            videoId = videoId,
            start = StartAt.Beginning,
            autoPlay = false,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = videos,
            streams = streams,
            storyboards = storyboards,
            narration = narration,
            films = NoFilms,
            preferences = InstantPreferences,
            openedFrom = queue,
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = players,
        )
        advanceUntilIdle()
        return model
    }

    private class FakePlayerFactory : VideoPlayerFactory {
        val created = mutableListOf<FakePlayer>()
        override fun create(): VideoPlayer = FakePlayer().also { created += it }
    }

    private class FakePlayer : VideoPlayer {
        /** The last list of clips handed over, which is what the narrator plays. */
        var clips: List<NarrationClip> = emptyList()
        override val state = MutableStateFlow(PlaybackState()) as StateFlow<PlaybackState>
        override val rendersSubtitles = false
        override fun load(media: PlayingMedia, startAtSeconds: Double) {}
        override fun play() {}
        override fun pause() {}
        override fun seekTo(seconds: Double) {}
        /** How many times a list was taken away, which silences the voice. */
        var emptied = 0
        override fun narrate(clips: List<NarrationClip>) {
            if (clips.isEmpty() && this.clips.isNotEmpty()) emptied++
            this.clips = clips
        }
        override fun setNarrationLevels(voice: Float, duck: Float) {}
        override fun showSubtitles(language: String) {}
        override fun pickAudio(position: Int) {}
        override fun stop() {}
        override fun release() {}
    }

    /** A pass that has finished for [videoId] and has nothing for anything else. */
    /** The gateway's answers to each poll in turn, the last one repeating. */
    private class ScriptedPasses(
        private vararg val answers: Narration,
        private var failedStarts: Int = 0,
    ) : NarrationRepository {
        val started = mutableListOf<Double>()
        val restyled = mutableListOf<TranslationStyle>()
        /** What the gateway says of the video's voices. */
        var translation = DraftOnly
        private var polls = 0
        override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) {
            if (failedStarts > 0) {
                failedStarts--
                error("connection refused")
            }
            started += fromSeconds
        }
        override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) {
            restyled += style
        }
        override suspend fun chooseStyle(videoId: String, style: TranslationStyle) = DraftOnly.copy(style = style)
        override suspend fun translation(videoId: String) = translation
        override suspend fun stop(videoId: String, ttsVoice: String) {}
        override suspend fun state(videoId: String, ttsVoice: String) = answers[minOf(polls++, answers.lastIndex)]
    }

    private fun clip(text: String) =
        NarrationClip(startSeconds = 0.0, durationSeconds = 3.0, clipUrl = "/media/first/$text.wav", text = text)

    private fun running(vararg clips: NarrationClip) =
        Narration(NarrationStatus.Running, done = clips.size, total = 9, clips = clips.toList())

    private fun done(vararg clips: NarrationClip) =
        Narration(NarrationStatus.Done, done = clips.size, total = clips.size, clips = clips.toList())

    private class NarratedOnly(private val videoId: String) : NarrationRepository {
        val stopped = mutableListOf<String>()
        override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) {}
        override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) {}
        override suspend fun chooseStyle(videoId: String, style: TranslationStyle) = DraftOnly.copy(style = style)
        override suspend fun translation(videoId: String) = DraftOnly
        override suspend fun stop(videoId: String, ttsVoice: String) {
            stopped += videoId
        }
        override suspend fun state(videoId: String, ttsVoice: String) = Narration(
            NarrationStatus.Done,
            done = 1,
            total = 1,
            clips = if (videoId == this.videoId) {
                listOf(NarrationClip(startSeconds = 0.0, durationSeconds = 3.0, clipUrl = "/media/$videoId/a.wav", text = "a"))
            } else {
                emptyList()
            },
        )
    }

    /**
     * The catalogue, and what the gateway was asked to write into it.
     *
     * [writesAs] is how the gateway names the row it has written. It answers
     * with the id it was asked about today, so the default does that — but the
     * app does not depend on it, and the test for that needs a gateway which
     * answers with something else.
     */
    private class FakeVideos(
        private val catalogue: MutableSet<String>,
        private val writesAs: (String) -> String = { it },
        /**
         * How long `ensureExternal` takes to answer.
         *
         * Zero by default, and that default is why this file could not see a
         * whole class of fault: a fake that never suspends runs every coroutine
         * to completion before the next one starts, so two overlapping loads
         * cannot be written as a test even though they happen on a real
         * network. The concurrency tests set it.
         */
        private val ensureDelayMillis: Long = 0,
        /** What the gateway recommends after any video, by id. */
        private val rail: List<String> = emptyList(),
        private val railNeverAnswers: Boolean = false,
        /** Every video with English captions, which narration needs. */
        private val captioned: Boolean = false,
        /**
         * Up next as the gateway pages it, by video and token; when set it
         * stands in for [rail]. [railDelayMillis] is how long each video's
         * answer takes, so an answer can arrive after its video was left.
         */
        private val railPages: ((videoId: String, token: String) -> FeedPage)? = null,
        private val railDelayMillis: (String) -> Long = { 0 },
        /** YouTube's reason for refusing every video written in; empty refuses none. */
        private val refusedAs: String = "",
    ) : StubVideoRepository() {
        val ensured = mutableListOf<String>()
        val railAsked = mutableListOf<String>()

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String): FeedPage {
            if (railNeverAnswers) kotlinx.coroutines.awaitCancellation()
            railAsked += "$videoId@$pageToken"
            railDelayMillis(videoId).takeIf { it > 0 }?.let { delay(it) }
            railPages?.let { return it(videoId, pageToken) }
            return FeedPage(rail.map { row(it) }, "")
        }

        override suspend fun video(id: String): Video {
            // What the gateway does for a video it has no row for, and what the
            // watch screen turned into "gateway answered 404".
            if (id !in catalogue) error("gateway answered 404 for /api/videos/$id")
            return row(id)
        }

        private fun row(id: String) = Video(
            id = id,
            title = id,
            channel = Channel(id = "c", name = "Hoài Lâm", handle = "@hl", avatarPath = ""),
            durationSeconds = 100,
            viewCount = 0,
            publishedAt = "",
            thumbnailPath = "thumbnails/$id.jpg",
            subtitles = if (captioned) {
                listOf(SubtitleTrack("en", "English", "/media/$id/1080p.mp4.en.vtt", generated = true))
            } else {
                emptyList()
            },
        )

        override suspend fun ensureExternal(sourceUrl: String): String {
            ensured += sourceUrl
            if (ensureDelayMillis > 0) delay(ensureDelayMillis)
            if (refusedAs.isNotEmpty()) throw VideoRefused(refusedAs)
            val id = writesAs(sourceUrl.substringAfterLast('='))
            if (id.isNotEmpty()) catalogue += id
            return id
        }

        override suspend fun playlist(playlistId: String, pageToken: String) =
            PlaylistPage(emptyPlaylist(playlistId), emptyList(), "")
        override suspend fun createPlaylist(title: String) = emptyPlaylist("")
        override suspend fun updatePlaylist(
            playlistId: String,
            title: String,
            description: String,
        ) = emptyPlaylist(playlistId)

        override suspend fun channelPage(
            channelId: String,
            sortToken: String,
            pageToken: String,
        ) = ChannelPage(
            channel = Channel(id = channelId, name = "", handle = "", avatarPath = ""),
            videoCount = 0,
            videos = emptyList(),
            sortOptions = emptyList(),
            nextPageToken = "",
        )

        private fun emptyPlaylist(id: String) = Playlist(
            id = id,
            title = "",
            description = "",
            itemCount = 0,
            containsVideo = false,
            thumbnailPaths = emptyList(),
        )
    }

    private object FakeStreams : StreamRepository {
        override suspend fun stream(videoId: String, maxHeight: Int): Stream =
            Stream.Playable(url = "http://mac:8180/hls/$videoId/master.m3u8", height = 720)
    }

    /** A gateway that is reachable for the write and not for the stream. */
    private object FailingStreams : StreamRepository {
        override suspend fun stream(videoId: String, maxHeight: Int): Stream =
            error("gateway answered 500 for /api/videos/$videoId/stream")
    }

}
