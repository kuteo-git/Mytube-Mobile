package com.mytube.app.data.local

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** One row of the list being played through, as the device keeps it: what up next draws and a speaker is told. */
@Serializable
internal data class KeptRow(
    val id: String,
    val title: String = "",
    val channelId: String = "",
    val channel: String = "",
    val avatar: String = "",
    val seconds: Int = 0,
    val views: Long = 0,
    val published: String = "",
    val thumbnail: String = "",
    val sourceUrl: String = "",
    val inLibrary: Boolean = true,
    val movie: Boolean = false,
    /** An episode's season and number, both; -1 for anything else. */
    val season: Int = -1,
    val episode: Int = -1,
)

private val json = Json { ignoreUnknownKeys = true }
private val rows = ListSerializer(KeptRow.serializer())

internal fun encodeList(list: List<Video>): String = if (list.isEmpty()) "" else json.encodeToString(rows, list.map(::keptRow))

/** Empty for anything [encodeList] did not write. */
internal fun decodeList(raw: String): List<Video> =
    if (raw.isEmpty()) emptyList() else runCatching { json.decodeFromString(rows, raw).map(KeptRow::toVideo) }.getOrDefault(emptyList())

private fun keptRow(v: Video): KeptRow {
    val episode = v.kind as? VideoKind.Episode
    return KeptRow(
        id = v.id, title = v.title, channelId = v.channel.id, channel = v.channel.name, avatar = v.channel.avatarPath,
        seconds = v.durationSeconds, views = v.viewCount, published = v.publishedAt, thumbnail = v.thumbnailPath,
        sourceUrl = v.sourceUrl, inLibrary = v.inLibrary, movie = v.kind == VideoKind.Movie,
        season = episode?.season ?: -1, episode = episode?.number ?: -1,
    )
}

private fun KeptRow.toVideo() = Video(
    id = id,
    title = title,
    channel = Channel(id = channelId, name = channel, handle = "", avatarPath = avatar),
    durationSeconds = seconds,
    viewCount = views,
    publishedAt = published,
    thumbnailPath = thumbnail,
    sourceUrl = sourceUrl,
    inLibrary = inLibrary,
    kind = when {
        movie -> VideoKind.Movie
        episode >= 0 -> VideoKind.Episode(season, episode)
        else -> VideoKind.YouTube
    },
)
