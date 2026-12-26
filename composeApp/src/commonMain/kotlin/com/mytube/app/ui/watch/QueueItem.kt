package com.mytube.app.ui.watch

import com.mytube.app.domain.model.CastItem
import com.mytube.app.domain.model.CastSong
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.asCastSong

/**
 * One row of the list a video was opened from.
 *
 * It used to be the id alone, and that was enough for as long as every queue
 * came from the catalogue. A **channel page's** does not: its uploads come from
 * YouTube, so most rows have never been near this disk, and pressing next asked
 * `/api/videos/{id}` for one of them — which the gateway answers 404 for, and
 * the watch screen turned into *"YouTube will not hand this video over"* for a
 * video YouTube was serving perfectly well.
 *
 * `ChannelViewModel.openVideo` had always known this and wrote the row before
 * navigating; its own comment claimed the rest of the page *"takes this same
 * path when it is reached"*, and nothing did — next never went through it. So
 * the queue carries what that decision needs rather than an id somebody has to
 * look the answer up for: the address to write, and whether it has to be
 * written at all.
 *
 * **Neither field has a default, and `inLibrary` is why.** A default of `true`
 * reads as "do not write this", so a caller that forgot the flag would get back
 * exactly the 404 this type was added to stop, with nothing reporting it. That
 * is the trap `startAtBeginning` was already caught by — *"it bought one short
 * call site and paid for it with a fault nothing can catch"* — and here the
 * convenient default is the bug itself.
 */
data class QueueItem(
    /**
     * The row as the page drew it — up next draws it again — and as it is now:
     * once the sitting writes it into the catalogue, under the id it was
     * written as and marked as in the library ([written]).
     */
    val video: Video,
) {
    val id: String get() = video.id
    /** @see Video.sourceUrl */
    val sourceUrl: String get() = video.sourceUrl
    /** @see Video.inLibrary */
    val inLibrary: Boolean get() = video.inLibrary

    /**
     * This row, now in the catalogue under [id].
     *
     * The address is carried rather than dropped: it is the only thing a row
     * can be re-resolved from, and nothing is gained by forgetting it.
     */
    fun written(id: String) = QueueItem(video.copy(id = id, inLibrary = true))
}

fun Video.asQueueItem() = QueueItem(this)

/**
 * The list as it plays when [videoId] is the row pressed in it: that row, the
 * ones after it, then the ones above it. Whichever row is pressed, the whole
 * list plays.
 */
fun List<QueueItem>.playedFrom(videoId: String): List<QueueItem> {
    val here = indexOfFirst { it.id == videoId }
    return if (here > 0) drop(here) + take(here) else this
}

/**
 * What a speaker plays for [videoId] in [queue]: the video, then the rest of
 * the list after it, every row of it. A video not in the list goes alone.
 */
fun castQueueOf(videoId: String, queue: List<QueueItem>): List<CastSong> {
    val here = queue.indexOfFirst { it.id == videoId }
    val rest = if (here >= 0) queue.drop(here + 1).map { it.video.asCastSong() } else emptyList()
    return listOf(CastSong.Held(videoId)) + rest
}

/** A speaker's queue as a list to play through, each row as [known] has it when it does. */
fun queueOf(items: List<CastItem>, known: List<Video>): List<QueueItem> {
    val held = known.associateBy { it.id }
    return items.map { item ->
        // On a speaker it is in the library: the server writes it in first.
        (held[item.videoId]?.copy(inLibrary = true) ?: item.asVideo()).asQueueItem()
    }
}

private fun CastItem.asVideo() = Video(
    id = videoId,
    title = title,
    channel = Channel(id = "", name = channel, handle = "", avatarPath = ""),
    durationSeconds = durationSeconds,
    viewCount = viewCount,
    publishedAt = publishedAt,
    thumbnailPath = thumbnailUrl,
)
