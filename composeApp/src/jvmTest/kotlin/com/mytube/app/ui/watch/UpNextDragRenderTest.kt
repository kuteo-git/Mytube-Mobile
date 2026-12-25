package com.mytube.app.ui.watch

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.queue.QueueDrag
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Up next's rows, measured and dragged. A drag counts places by one row's
 * height, so a row that grew a line (a long title, the "New" badge, no views)
 * would land the held row in the wrong place.
 */
@OptIn(ExperimentalComposeUiApi::class)
class UpNextDragRenderTest {

    private val videos = List(8) { i ->
        Video(
            id = "v$i",
            title = if (i % 2 == 0) "Short" else "A title long enough to need both of the lines it is given, and then some more",
            channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
            durationSeconds = if (i == 3) 0 else 245,
            viewCount = if (i == 5) 0 else 66_000,
            publishedAt = if (i == 6) "" else "2026-12-20T09:00:00Z",
            thumbnailPath = "",
            addedAt = if (i == 1) "2026-12-22T08:00:00Z" else "2026-11-01T08:00:00Z",
        )
    }

    @Test
    fun everyRowIsOneHeightAndAHeldRowLandsWhereItWasDropped() = onSwing {
        coilReady
        val list = LazyListState()
        val drag = QueueDrag<Video>()
        var moved: Pair<Int, Int>? = null
        val density = 3f
        val scene = ImageComposeScene(width = 390 * 3, height = 900 * 3, density = Density(density)) {
            MytubeTheme {
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    upNextItems(
                        key = "up-next", current = videos.first(), videos = videos,
                        collapsed = false, channelOnly = false, loading = false, loadingMore = false,
                        mediaBaseUrl = "", drag = drag, list = list,
                        onToggleCollapsed = {}, onSelectFilter = {}, onOpenVideo = {},
                        onMove = { f, t -> moved = f to t }, onRemove = {}, today = "2026-12-22",
                    )
                }
            }
        }
        var t = 0L
        fun frames(n: Int) = repeat(n) { scene.render(t); t += 16_000_000L }
        try {
            frames(5)
            val rows = list.layoutInfo.visibleItemsInfo.filter { (it.key as? String)?.startsWith("v") == true }
            assertEquals(8, rows.size, "all eight rows on screen")
            assertEquals(1, rows.map { it.size }.distinct().size, "row heights ${rows.map { it.size }}")

            // Row 1 picked up by its handle and carried down by two and a half rows.
            val row = rows[1]
            val x = (16 + 20) * density
            val y = row.offset + row.size / 2f
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, y), timeMillis = t / 1_000_000)
            frames(2)
            val target = y + row.size * 2.5f
            var at = y
            while (at < target) {
                at = minOf(target, at + 30f)
                scene.sendPointerEvent(PointerEventType.Move, Offset(x, at), timeMillis = t / 1_000_000)
                frames(1)
            }
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, at), timeMillis = t / 1_000_000)
            frames(3)
            assertEquals(1 to 3, assertNotNull(moved, "letting go moved nothing"))

            // And back up: row 5 carried up by two and a half rows.
            moved = null
            val up = list.layoutInfo.visibleItemsInfo.first { it.key == "v5#0" }
            val from = up.offset + up.size / 2f
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, from), timeMillis = t / 1_000_000)
            frames(2)
            val top = from - up.size * 2.5f
            at = from
            while (at > top) {
                at = maxOf(top, at - 30f)
                scene.sendPointerEvent(PointerEventType.Move, Offset(x, at), timeMillis = t / 1_000_000)
                frames(1)
            }
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, at), timeMillis = t / 1_000_000)
            frames(3)
            assertEquals(5 to 3, assertNotNull(moved, "letting go of a row carried up moved nothing"))
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    /**
     * A row carried up past the first row on screen. The list keeps its first
     * row by key, so a swap with it scrolled the list after that row, the held
     * one above the screen, disposed, and its gesture with it: let go, the row
     * went back where it was. Measured on the emulator before this test.
     */
    @Test
    fun aRowCarriedPastTheFirstRowOnScreenIsStillHeld() = onSwing {
        coilReady
        val many = List(20) { i -> videos[i % videos.size].copy(id = "w$i") }
        val list = LazyListState()
        val drag = QueueDrag<Video>()
        var moved: Pair<Int, Int>? = null
        val density = 3f
        val scene = ImageComposeScene(width = 390 * 3, height = 700 * 3, density = Density(density)) {
            MytubeTheme {
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    upNextItems(
                        key = "up-next", current = many.first(), videos = many,
                        collapsed = false, channelOnly = false, loading = false, loadingMore = false,
                        mediaBaseUrl = "", drag = drag, list = list,
                        onToggleCollapsed = {}, onSelectFilter = {}, onOpenVideo = {},
                        onMove = { f, t -> moved = f to t }, onRemove = {}, today = "2026-12-22",
                    )
                }
            }
        }
        var t = 0L
        fun frames(n: Int) = repeat(n) { scene.render(t); t += 16_000_000L }
        try {
            frames(3)
            runBlocking { list.scrollToItem(8, 60) }
            frames(3)
            val rows = list.layoutInfo.visibleItemsInfo.filter { (it.key as? String)?.startsWith("w") == true }
            val row = rows[2]
            val from = many.indexOfFirst { "${it.id}#0" == row.key }
            val x = (16 + 20) * density
            val y = row.offset + row.size / 2f
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, y), timeMillis = t / 1_000_000)
            frames(2)
            // Up past the first row on screen, the finger still on it.
            val top = maxOf(y - row.size * 1.5f, rows[0].offset + row.size / 2f)
            var at = y
            while (at > top) {
                at = maxOf(top, at - 30f)
                scene.sendPointerEvent(PointerEventType.Move, Offset(x, at), timeMillis = t / 1_000_000)
                frames(1)
            }
            frames(20)
            assertTrue(drag.holding, "the row carried past the first row on screen was dropped")
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, at), timeMillis = t / 1_000_000)
            frames(3)
            val (f, to) = assertNotNull(moved, "letting go moved nothing")
            assertEquals(from, f)
            assertTrue(to < from, "carried up, it landed at $to from $from")
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }
}
