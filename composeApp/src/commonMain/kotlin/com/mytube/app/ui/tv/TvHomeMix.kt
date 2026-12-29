package com.mytube.app.ui.tv

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.SeenCards
import com.mytube.app.domain.model.Topic
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.model.WatchedChannel
import com.mytube.app.domain.repository.FeedPage
import kotlin.random.Random

/*
 * How the television's Home is put together and mixed, as the household
 * agreed it on 2026-12-23. Every rule is a pure function here, tested in
 * TvHomeMixTest; the ViewModel only asks the server and calls these.
 */

/** What one profile has been watching: how many videos of each topic and each channel. */
data class Taste(val topics: Map<String, Int>, val channels: Map<String, Int>) {
    companion object {
        val None = Taste(emptyMap(), emptyMap())
    }
}

/** How far back the taste reads. */
internal const val TASTE_DAYS = 15

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/**
 * The topics and channels of what was watched in the last [TASTE_DAYS].
 * Films are left out: a film's genres are the library's, not YouTube's
 * topics, and Plex is not a channel.
 */
internal fun tasteOf(history: List<Video>, nowMillis: Long): Taste {
    val since = nowMillis - TASTE_DAYS * DAY_MILLIS
    val recent = history.filter { it.kind == VideoKind.YouTube && it.wasWatched && it.lastWatchedAtMillis >= since }
    return Taste(
        topics = recent.flatMap { it.topics.distinct() }.groupingBy { it }.eachCount(),
        channels = recent.map { it.channel.id }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount(),
    )
}

/** How many topic shelves Home has: A, B and C. */
internal const val TOPIC_SHELVES = 3

/**
 * The topics of Home's topic shelves: the profile's best liked, then, if it
 * likes fewer than three, others drawn at random. A topic the library holds
 * no videos of is never one.
 */
internal fun topicPicks(taste: Taste, topics: List<Topic>, random: Random): List<Topic> {
    val held = topics.filter { it.videoCount > 0 }
    val liked = held
        .filter { (taste.topics[it.name] ?: 0) > 0 }
        .sortedByDescending { taste.topics[it.name] ?: 0 }
        .take(TOPIC_SHELVES)
    val drawn = (held - liked.toSet()).shuffled(random).take(TOPIC_SHELVES - liked.size)
    return liked + drawn
}

/** The cards a topic shelf holds. */
internal const val TOPIC_SHELF_SIZE = 24

/** A topic shelf before it is mixed: its topic and the cards it was given. */
data class TopicShelf(val topic: Topic, val videos: List<Video>)

/**
 * A topic shelf's cards: three quarters [main], its own topic's, and a
 * quarter from [others], the other liked topics', taken from each in turn.
 * With nothing from the others it is all its own topic.
 */
internal fun topicMix(main: List<Video>, others: List<List<Video>>): List<Video> {
    val mainShare = if (others.all { it.isEmpty() }) TOPIC_SHELF_SIZE else TOPIC_SHELF_SIZE * 3 / 4
    val head = main.distinctBy { it.id }.take(mainShare)
    val taken = head.mapTo(mutableSetOf()) { it.id }
    val fromOthers = inTurn(others).filter { taken.add(it.id) }.take(TOPIC_SHELF_SIZE - head.size).toList()
    val rest = main.asSequence().filter { taken.add(it.id) }.take(TOPIC_SHELF_SIZE - head.size - fromOthers.size)
    return head + fromOthers + rest
}

/** The first of each list, then the second of each, and so on. */
private fun <T> inTurn(lists: List<List<T>>): Sequence<T> = sequence {
    val longest = lists.maxOfOrNull { it.size } ?: 0
    for (i in 0 until longest) lists.forEach { list -> list.getOrNull(i)?.let { yield(it) } }
}

/**
 * A shelf's cards in a fresh order: the ones not shown at a shelf's head in
 * the last three days first, then the rest; within each, the ones nearest the
 * profile's taste first, with the server's order a little and chance a little.
 */
internal fun mixed(videos: List<Video>, seen: SeenCards, taste: Taste, random: Random, nowMillis: Long): List<Video> {
    val topicMost = taste.topics.values.maxOrNull() ?: 0
    val channelMost = taste.channels.values.maxOrNull() ?: 0
    fun fit(video: Video): Double {
        val topic = if (topicMost == 0) 0.0 else (video.topics.maxOfOrNull { taste.topics[it] ?: 0 } ?: 0) / topicMost.toDouble()
        val channel = if (channelMost == 0) 0.0 else (taste.channels[video.channel.id] ?: 0) / channelMost.toDouble()
        return (topic + channel) / 2
    }
    val weighed = videos.mapIndexed { i, video ->
        val serverOrder = 1.0 - i.toDouble() / videos.size
        video to FIT_WEIGHT * fit(video) + ORDER_WEIGHT * serverOrder + random.nextDouble()
    }
    val (fresh, shown) = weighed.partition { (video, _) -> !seen.seenRecently(video.id, nowMillis) }
    return (fresh.sortedByDescending { it.second } + shown.sortedByDescending { it.second }).map { it.first }
}

/** A card wholly to the profile's taste always comes before one not to it at all. */
private const val FIT_WEIGHT = 2.0
private const val ORDER_WEIGHT = 0.5

/** How many cards at a mixed shelf's head count as shown. */
internal const val SHOWN_AT_TOP = 5

/** Whether Home orders a shelf afresh every time it is mixed. */
internal val ShelfKind.mixes: Boolean
    get() = when (this) {
        ShelfKind.Missed, ShelfKind.Recommended, is ShelfKind.OfTopic, ShelfKind.DailyChart -> true
        // What somebody is in the middle of, what is on air in the server's
        // order, and the channels by how much they are watched: each already
        // in the order that means something.
        // The clips are dealt by [clipCovers].
        ShelfKind.ContinueWatching, ShelfKind.Clips, ShelfKind.Live, ShelfKind.MostWatchedChannels -> false
    }

/**
 * Home's shelves in the agreed order: Continue watching, Missed, the short
 * clips, topic A,
 * the channels watched most, the day's chart, Recommended, topic B, Live,
 * topic C. A topic shelf that was not picked is left out; an empty shelf is
 * kept and not drawn (see [Shelf.shows]).
 */
internal fun shelvesFrom(
    continueWatching: List<Video>,
    missed: FeedPage?,
    live: List<Video>,
    recommended: FeedPage,
    topicShelves: List<TopicShelf>,
    channels: List<WatchedChannel>,
    daily: List<Video> = emptyList(),
    clips: List<Clip> = emptyList(),
): List<Shelf> {
    fun topic(i: Int) = topicShelves.getOrNull(i)?.let { Shelf(ShelfKind.OfTopic(it.topic), it.videos, "") }
    return listOfNotNull(
        Shelf(ShelfKind.ContinueWatching, continueWatching, ""),
        Shelf(ShelfKind.Missed, missed?.videos.orEmpty(), missed?.nextPageToken.orEmpty()),
        Shelf(ShelfKind.Clips, emptyList(), "", clips = clips),
        topic(0),
        Shelf(ShelfKind.MostWatchedChannels, emptyList(), "", channels = channels),
        Shelf(ShelfKind.DailyChart, daily, ""),
        Shelf(ShelfKind.Recommended, recommended.videos, recommended.nextPageToken),
        topic(1),
        Shelf(ShelfKind.Live, live, ""),
        topic(2),
    )
}

/** Every video on one shelf only: the highest that has it keeps it. */
internal fun withoutRepeats(shelves: List<Shelf>): List<Shelf> {
    val placed = mutableSetOf<String>()
    return shelves.map { shelf -> shelf.copy(videos = shelf.videos.filter { placed.add(it.id) }) }
}

/** Home as it is drawn after a mix: no video twice, and every mixed shelf in a fresh order. */
internal fun mixedHome(shelves: List<Shelf>, seen: SeenCards, taste: Taste, random: Random, nowMillis: Long): List<Shelf> =
    withoutRepeats(shelves).map { shelf ->
        val kind = shelf.kind
        when {
            kind is ShelfKind.OfTopic -> {
                // Its own topic and the others mixed apart and dealt three to
                // one, so "Music and more" leads with music whatever else the
                // profile watches more of.
                val (own, others) = shelf.videos.partition { kind.topic.name in it.topics }
                shelf.copy(videos = dealt(mixed(own, seen, taste, random, nowMillis), mixed(others, seen, taste, random, nowMillis)))
            }
            kind.mixes -> shelf.copy(videos = mixed(shelf.videos, seen, taste, random, nowMillis))
            else -> shelf
        }
    }

/** Three of [own], then one of [others], over and over; whatever is left of either at the end. */
private fun dealt(own: List<Video>, others: List<Video>): List<Video> = buildList {
    val rest = others.iterator()
    own.forEachIndexed { i, video ->
        add(video)
        if (i % 3 == 2 && rest.hasNext()) add(rest.next())
    }
    while (rest.hasNext()) add(rest.next())
}

/** The covers on the clips shelf. */
internal const val CLIP_COVERS = 10

/** The covers a fresh Home shows of [clips]: those not shown in three days first, each in the server's order. */
internal fun clipCovers(clips: List<Clip>, seen: SeenCards, nowMillis: Long): List<Clip> =
    clips.distinctBy { it.id }.sortedBy { seen.seenRecently(it.id, nowMillis) }.take(CLIP_COVERS)

/** The ids at the head of each mixed shelf and every clip's: what this Home showed, to be marked as seen. */
internal fun shownAtTop(shelves: List<Shelf>): List<String> =
    shelves.filter { it.kind.mixes }.flatMap { shelf -> shelf.videos.take(SHOWN_AT_TOP).map { it.id } } +
        shelves.flatMap { shelf -> shelf.clips.map { it.id } }
