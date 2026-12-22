package com.mytube.app.ui.watch

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import kotlin.test.Test
import kotlin.test.assertEquals

/** Up next rearranged by hand: dragged, taken away, and what plays after. */
class UpNextEditTest {

    @Test
    fun `nothing edited is the list as it came`() {
        assertEquals(ids("a", "b", "c"), arranged(videos("a", "b", "c"), null).ids())
    }

    @Test
    fun `a dragged row stays where it was put when the next page arrives`() {
        val edit = null.moving(videos("a", "b", "c"), from = 2, to = 0)
        assertEquals(ids("c", "a", "b"), arranged(videos("a", "b", "c"), edit).ids())
        assertEquals(ids("c", "a", "b", "d", "e"), arranged(videos("a", "b", "c", "d", "e"), edit).ids())
    }

    @Test
    fun `a row taken away does not come back with a new answer`() {
        val edit = null.removing(videos("a", "b", "c"), index = 1)
        assertEquals(ids("a", "c"), arranged(videos("a", "b", "c"), edit).ids())
        assertEquals(ids("a", "c", "d"), arranged(videos("b", "d"), edit).ids(), "the server ranked it again; still gone")
    }

    @Test
    fun `edits add up`() {
        val shown = videos("a", "b", "c", "d")
        val moved = null.moving(shown, from = 3, to = 0)
        val gone = moved.removing(arranged(shown, moved), index = 1)
        assertEquals(ids("d", "b", "c"), arranged(shown, gone).ids())
    }

    @Test
    fun `a row moved out of range moves nothing`() {
        val edit = null.moving(videos("a", "b"), from = 0, to = 5)
        assertEquals(ids("a", "b"), arranged(videos("a", "b"), edit).ids())
    }

    /** "C, A, B: play C, then A, B, then C's suggestions." */
    @Test
    fun `the edited list becomes the queue, after the video it leaves`() {
        val queue = editedQueue(current = video("now"), shown = videos("c", "a", "b"), queue = emptyList(), removed = emptySet())
        assertEquals(ids("now", "c", "a", "b"), queue.map { it.id })
    }

    @Test
    fun `the opening list's rows past what up next showed still follow`() {
        val opened = videos("now", "p1", "p2", "p3").map { it.asQueueItem() }
        val queue = editedQueue(current = video("now"), shown = videos("p2", "p1", "r1"), queue = opened, removed = setOf("p3x"))
        assertEquals(ids("now", "p2", "p1", "r1", "p3"), queue.map { it.id })
        val without = editedQueue(current = video("now"), shown = videos("p2", "p1"), queue = opened, removed = setOf("p3"))
        assertEquals(ids("now", "p2", "p1"), without.map { it.id }, "a row taken away is not played from the list either")
    }

    private fun List<Video>.ids() = map { it.id }
    private fun ids(vararg id: String) = id.toList()
    private fun videos(vararg id: String) = id.map(::video)
    private fun video(id: String) = Video(
        id = id, title = id, channel = Channel(id = "c", name = "c", handle = "", avatarPath = ""),
        durationSeconds = 1, viewCount = 0, publishedAt = "", thumbnailPath = "",
    )
}
