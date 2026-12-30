package com.mytube.app.ui.tv

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.SeenCards
import com.mytube.app.domain.model.Topic
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.model.WatchedChannel
import com.mytube.app.domain.repository.FeedPage
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * How the television's Home is put together and mixed: the household's
 * agreement of 2026-12-23, one rule per test.
 */
class TvHomeMixTest {

    private val now = 1_800_000_000_000L
    private val day = 24 * 60 * 60 * 1000L

    // --- taste -------------------------------------------------------------

    @Test
    fun tasteCountsTopicsAndChannelsOfTheLastFifteenDays() {
        val taste = tasteOf(
            listOf(
                video("a", topics = listOf("Music"), channel = "c1", watchedDaysAgo = 1),
                video("b", topics = listOf("Music", "Comedy"), channel = "c1", watchedDaysAgo = 14),
                video("old", topics = listOf("Gaming"), channel = "c2", watchedDaysAgo = 16),
                video("never", topics = listOf("Sports"), channel = "c3", watchedDaysAgo = null),
            ),
            nowMillis = now,
        )

        assertEquals(mapOf("Music" to 2, "Comedy" to 1), taste.topics)
        assertEquals(mapOf("c1" to 2), taste.channels)
    }

    @Test
    fun aFilmIsNotPartOfTheTaste() {
        val taste = tasteOf(
            listOf(video("f", topics = listOf("Hài"), channel = "plex", watchedDaysAgo = 1, kind = VideoKind.Movie)),
            nowMillis = now,
        )
        assertEquals(Taste.None, taste)
    }

    // --- which three topics --------------------------------------------------

    @Test
    fun theThreeTopicShelvesAreTheBestLikedTopics() {
        val taste = Taste(topics = mapOf("Music" to 5, "Comedy" to 9, "News" to 2, "Gaming" to 1), channels = emptyMap())
        val picks = topicPicks(taste, topics("Music", "Comedy", "News", "Gaming", "Pets"), Random(1))
        assertEquals(listOf("Comedy", "Music", "News"), picks.map { it.name })
    }

    @Test
    fun aLikedTopicTheLibraryHasNoVideosOfIsSkipped() {
        val taste = Taste(topics = mapOf("Music" to 5, "Comedy" to 9), channels = emptyMap())
        val picks = topicPicks(
            taste,
            listOf(Topic("Music", 3), Topic("Comedy", 0), Topic("News", 4), Topic("Pets", 2)),
            Random(1),
        )
        assertEquals("Music", picks.first().name)
        assertEquals(3, picks.size)
        assertTrue(picks.none { it.name == "Comedy" })
    }

    @Test
    fun withNoTasteThreeTopicsAreChosenAtRandom() {
        val all = topics("Music", "Comedy", "News", "Gaming", "Pets", "Travel")
        val first = topicPicks(Taste.None, all, Random(1))
        assertEquals(3, first.size)
        assertEquals(3, first.distinct().size)
        val draws = (1..20).map { seed -> topicPicks(Taste.None, all, Random(seed)).map { it.name }.toSet() }.toSet()
        assertTrue(draws.size > 1, "every draw was the same three topics")
    }

    @Test
    fun fewerTopicsThanShelvesMakeFewerShelves() {
        assertEquals(listOf("Music"), topicPicks(Taste.None, topics("Music"), Random(1)).map { it.name })
    }

    // --- what goes into a topic shelf ---------------------------------------------

    @Test
    fun aTopicShelfIsThreeQuartersItsTopicAndAQuarterOtherLikedTopics() {
        val main = (1..30).map { video("m$it") }
        val others = listOf((1..10).map { video("x$it") }, (1..10).map { video("y$it") })

        val shelf = topicMix(main, others)

        assertEquals(TOPIC_SHELF_SIZE, shelf.size)
        assertEquals(18, shelf.count { it.id.startsWith("m") })
        assertEquals(6, shelf.count { !it.id.startsWith("m") })
        assertTrue(shelf.any { it.id.startsWith("x") } && shelf.any { it.id.startsWith("y") }, "both other topics are in it")
    }

    @Test
    fun aTopicShelfWithoutOthersIsAllItsTopic() {
        val main = (1..30).map { video("m$it") }
        assertEquals(main.take(TOPIC_SHELF_SIZE).map { it.id }, topicMix(main, emptyList()).map { it.id })
    }

    @Test
    fun aVideoInTheTopicAndAnOtherIsInTheShelfOnce() {
        val main = (1..4).map { video("m$it") }
        val shelf = topicMix(main, listOf(listOf(video("m1"), video("x1"))))
        assertEquals(shelf.map { it.id }.distinct(), shelf.map { it.id })
    }

    // --- mixing ----------------------------------------------------------------

    @Test
    fun aCardNotSeenComesBeforeOneSeen() {
        val videos = listOf(video("seen1"), video("new1"), video("seen2"), video("new2"))
        val seen = SeenCards.None.withShown(listOf("seen1", "seen2"), now - day)

        val order = mixed(videos, seen, Taste.None, Random(3), now).map { it.id }

        assertEquals(setOf("new1", "new2"), order.take(2).toSet())
        assertEquals(setOf("seen1", "seen2"), order.drop(2).toSet())
    }

    @Test
    fun aCardSeenMoreThanThreeDaysAgoCountsAsNew() {
        val videos = listOf(video("long ago"), video("yesterday"))
        val seen = SeenCards.None
            .withShown(listOf("long ago"), now - 4 * day)
            .withShown(listOf("yesterday"), now - day)

        assertEquals("long ago", mixed(videos, seen, Taste.None, Random(3), now).first().id)
    }

    @Test
    fun amongNewCardsTheOnesToTheProfilesTasteComeFirst() {
        val liked = video("liked", topics = listOf("Music"), channel = "c1")
        val others = (1..8).map { video("o$it", topics = listOf("Pets"), channel = "c9") }
        val taste = Taste(topics = mapOf("Music" to 6), channels = mapOf("c1" to 4))

        repeat(10) { seed ->
            assertEquals("liked", mixed(others + liked, SeenCards.None, taste, Random(seed), now).first().id)
        }
    }

    @Test
    fun eachRefreshOrdersTheSameCardsDifferently() {
        val videos = (1..12).map { video("v$it") }
        val orders = (1..6).map { seed -> mixed(videos, SeenCards.None, Taste.None, Random(seed), now).map { it.id } }
        assertTrue(orders.toSet().size > 1, "every refresh was the same order")
        orders.forEach { assertEquals(videos.map { it.id }.toSet(), it.toSet()) }
    }

    // --- the shelves and their order ---------------------------------------------------

    @Test
    fun homeIsLaidOutInTheAgreedOrder() {
        val shelves = shelvesFrom(
            continueWatching = listOf(video("half")),
            missed = FeedPage(listOf(video("miss")), ""),
            live = listOf(video("air")),
            recommended = FeedPage(listOf(video("rec")), ""),
            topicShelves = listOf(
                TopicShelf(Topic("Comedy", 9), listOf(video("t1"))),
                TopicShelf(Topic("Music", 9), listOf(video("t2"))),
                TopicShelf(Topic("News", 9), listOf(video("t3"))),
            ),
            channels = listOf(watched("c1")),
        )

        assertEquals(
            listOf(
                ShelfKind.ContinueWatching,
                ShelfKind.Missed,
                ShelfKind.Clips,
                ShelfKind.OfTopic(Topic("Comedy", 9)),
                ShelfKind.MostWatchedChannels,
                ShelfKind.DailyChart,
                ShelfKind.Recommended,
                ShelfKind.OfTopic(Topic("Music", 9)),
                ShelfKind.Live,
                ShelfKind.OfTopic(Topic("News", 9)),
            ),
            shelves.map { it.kind },
        )
    }

    @Test
    fun withFewerTopicsTheMissingTopicShelvesAreLeftOut() {
        val shelves = shelvesFrom(
            continueWatching = emptyList(),
            missed = null,
            live = emptyList(),
            recommended = FeedPage(emptyList(), ""),
            topicShelves = listOf(TopicShelf(Topic("Comedy", 9), listOf(video("t1")))),
            channels = emptyList(),
        )
        assertEquals(1, shelves.count { it.kind is ShelfKind.OfTopic })
    }

    @Test
    fun aVideoIsShownOnlyOnTheHighestShelfThatHasIt() {
        val shelves = withoutRepeats(
            listOf(
                ready(ShelfKind.Missed, "a", "b"),
                ready(ShelfKind.OfTopic(Topic("Music", 1)), "b", "c"),
                ready(ShelfKind.Recommended, "a", "c", "d"),
            ),
        )
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("d")), shelves.map { s -> s.videos.map { it.id } })
    }

    @Test
    fun continueWatchingKeepsWhatItHasEvenWhenAShelfAboveCouldNot() {
        val shelves = withoutRepeats(listOf(ready(ShelfKind.ContinueWatching, "a"), ready(ShelfKind.Missed, "a", "b")))
        assertEquals(listOf("a"), shelves[0].videos.map { it.id })
        assertEquals(listOf("b"), shelves[1].videos.map { it.id })
    }

    @Test
    fun arrangingMixesOnlyTheShelvesThatAreMixed() {
        val cw = ready(ShelfKind.ContinueWatching, "c1", "c2", "c3", "c4", "c5", "c6")
        val live = ready(ShelfKind.Live, "l1", "l2", "l3", "l4", "l5", "l6")
        val missed = ready(ShelfKind.Missed, "m1", "m2", "m3", "m4", "m5", "m6")
        val seen = SeenCards.None.withShown(listOf("m1", "m2", "m3"), now - day)

        val arranged = mixedHome(listOf(cw, missed, live), seen, Taste.None, Random(5), now)

        assertEquals(cw.videos, arranged[0].videos)
        assertEquals(live.videos, arranged[2].videos)
        assertEquals(setOf("m4", "m5", "m6"), arranged[1].videos.take(3).map { it.id }.toSet())
    }

    /**
     * "Music and more" leads with music. Mixed as one list, the quarter from
     * other topics came first for a profile that watches the news more than
     * music (seen on the emulator, 2026-12-23).
     */
    @Test
    fun aTopicShelfLeadsWithItsOwnTopicAndTakesAnOtherEveryFourthCard() {
        val music = (1..9).map { video("m$it", topics = listOf("Music")) }
        val news = (1..3).map { video("n$it", topics = listOf("News & Politics"), channel = "news") }
        val shelf = Shelf(ShelfKind.OfTopic(Topic("Music", 9)), music + news, "")
        val taste = Taste(topics = mapOf("News & Politics" to 30, "Music" to 1), channels = mapOf("news" to 30))

        val order = mixedHome(listOf(shelf), SeenCards.None, taste, Random(2), now).single().videos.map { it.id.first() }

        assertEquals("mmmnmmmnmmmn", order.joinToString(""))
    }

    @Test
    fun theTopFiveOfEachMixedShelfAreWhatIsRememberedAsSeen() {
        val shelves = listOf(
            ready(ShelfKind.ContinueWatching, "c1", "c2"),
            ready(ShelfKind.Missed, "m1", "m2", "m3", "m4", "m5", "m6", "m7"),
            ready(ShelfKind.Live, "l1"),
            ready(ShelfKind.Recommended, "r1", "r2"),
        )
        assertEquals(listOf("m1", "m2", "m3", "m4", "m5", "r1", "r2"), shownAtTop(shelves))
    }

    // --- helpers -----------------------------------------------------------------

    private fun ready(kind: ShelfKind, vararg ids: String) =
        Shelf(kind, ids.map { video(it) }, "")

    private fun topics(vararg names: String) = names.map { Topic(it, 5) }

    private fun watched(id: String) =
        WatchedChannel(Channel(id = id, name = id, handle = "", avatarPath = ""), videosWatched = 3, hasNew = false)

    private fun video(
        id: String,
        topics: List<String> = emptyList(),
        channel: String = "c",
        watchedDaysAgo: Int? = null,
        kind: VideoKind = VideoKind.YouTube,
    ) = Video(
        id = id,
        title = id,
        channel = Channel(id = channel, name = channel, handle = "", avatarPath = ""),
        durationSeconds = 100,
        viewCount = 0,
        publishedAt = "",
        thumbnailPath = "",
        kind = kind,
        topics = topics,
        lastWatchedAtMillis = watchedDaysAgo?.let { now - it * day + 1 } ?: 0,
    )
}
