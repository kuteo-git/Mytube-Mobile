package com.mytube.app.ui.watch

import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.moved

/**
 * What the viewer did to one chip's up next while this video plays: the rows
 * in the order they were left in, and the rows taken away. All and From X each
 * keep their own; another video starts with none.
 */
data class UpNextEdit(val order: List<Video>, val removed: Set<String>)

/**
 * Up next as the server gave it, rearranged as [edit] left it. Rows that
 * arrived since (the next page, or a chip asked again) go after the ones
 * arranged, and a row taken away stays away however often it is suggested.
 */
fun arranged(base: List<Video>, edit: UpNextEdit?): List<Video> {
    if (edit == null) return base
    val ordered = edit.order.filter { it.id !in edit.removed }
    val held = ordered.mapTo(HashSet()) { it.id }
    return ordered + base.filter { it.id !in held && it.id !in edit.removed }
}

/** [shown] with one row dragged from [from] to [to]. */
fun UpNextEdit?.moving(shown: List<Video>, from: Int, to: Int) =
    UpNextEdit(shown.moved(from, to), this?.removed.orEmpty())

/** [shown] without the row at [index]. */
fun UpNextEdit?.removing(shown: List<Video>, index: Int): UpNextEdit {
    val gone = shown.getOrNull(index) ?: return this ?: UpNextEdit(shown, emptySet())
    return UpNextEdit(shown - gone, this?.removed.orEmpty() + gone.id)
}

/**
 * The queue a video opened from an edited up next plays on: the video being
 * left, then the list as it was arranged, then whatever of the list it was
 * opened from up next had not shown. Up next shows a window of that list, and
 * a long playlist keeps going after the window.
 */
fun editedQueue(current: Video, shown: List<Video>, queue: List<QueueItem>, removed: Set<String>): List<QueueItem> {
    val here = queue.indexOfFirst { it.id == current.id }
    val held = shown.mapTo(HashSet()) { it.id } + current.id
    val after = if (here >= 0) queue.drop(here + 1) else emptyList()
    val rest = after.filter { it.id !in held && it.id !in removed }
    return (listOf(current) + shown).map { it.asQueueItem() } + rest
}
