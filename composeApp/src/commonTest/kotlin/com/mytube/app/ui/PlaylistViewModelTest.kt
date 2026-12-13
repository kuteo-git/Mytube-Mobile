package com.mytube.app.ui

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaylistPage
import com.mytube.app.ui.playlist.PlaylistState
import com.mytube.app.ui.playlist.PlaylistViewModel
import com.mytube.app.ui.playlist.PlaylistsViewModel
import com.mytube.app.ui.playlist.PlaylistsState
import com.mytube.app.ui.playlist.PlaylistEdit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** One collection, and what removing from it means. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun removingTakesTheRowOffThePage() = runTest(dispatcher) {
        val repo = FakePlaylist()
        val model = PlaylistViewModel("pl_music", repo)
        advanceUntilIdle()

        model.remove(video("v1"))
        advanceUntilIdle()

        val ready = assertIs<PlaylistState.Ready>(model.state.value)
        assertEquals(listOf("v2"), ready.videos.map { it.id })
        assertEquals(listOf("pl_music" to "v1"), repo.removed)
    }

    /**
     * The count in the header follows the rows.
     *
     * Found by QA: remove the last video and the page said "1 video" over an
     * empty list, because the header reads `itemCount` from the first answer
     * and only the rows were changed.
     */
    @Test
    fun removingLowersTheCountInTheHeader() = runTest(dispatcher) {
        val model = PlaylistViewModel("pl_music", FakePlaylist())
        advanceUntilIdle()
        val before = assertIs<PlaylistState.Ready>(model.state.value).playlist.itemCount

        model.remove(video("v1"))
        advanceUntilIdle()

        assertEquals(before - 1, assertIs<PlaylistState.Ready>(model.state.value).playlist.itemCount)
    }

    /** And comes back with the row when the server refuses. */
    @Test
    fun aRefusedRemovalPutsTheCountBack() = runTest(dispatcher) {
        val model = PlaylistViewModel("pl_music", FakePlaylist(removeFails = true))
        advanceUntilIdle()
        val before = assertIs<PlaylistState.Ready>(model.state.value).playlist.itemCount

        model.remove(video("v1"))
        advanceUntilIdle()

        assertEquals(before, assertIs<PlaylistState.Ready>(model.state.value).playlist.itemCount)
    }

    /**
     * A failed removal puts the row back.
     *
     * Unlike the feed's "not interested", which never returns a card: that list
     * is a ranking and the row is gone from the viewer's page either way. This
     * page **is** the playlist, so a video still in it that is not drawn is the
     * screen lying about its own contents.
     */
    @Test
    fun aRefusedRemovalPutsTheRowBack() = runTest(dispatcher) {
        val repo = FakePlaylist(removeFails = true)
        val model = PlaylistViewModel("pl_music", repo)
        advanceUntilIdle()

        model.remove(video("v1"))
        advanceUntilIdle()

        val ready = assertIs<PlaylistState.Ready>(model.state.value)
        assertEquals(listOf("v1", "v2"), ready.videos.map { it.id })
    }

    /** A held row on the list renames it: drawn first, sent second. */
    @Test
    fun aRowRenamedFromTheListTakesItsNewName() = runTest(dispatcher) {
        val repo = FakePlaylist()
        val model = PlaylistsViewModel(repo)
        advanceUntilIdle()

        model.startRenaming(repo.music)
        model.renameChanged("Nhạc Việt")
        model.rename()
        advanceUntilIdle()

        val ready = assertIs<PlaylistsState.Ready>(model.state.value)
        assertEquals(listOf("Nhạc Việt"), ready.playlists.map { it.title })
        assertEquals(PlaylistEdit.None, ready.editing)
    }

    @Test
    fun aRefusedRenameKeepsTheOldName() = runTest(dispatcher) {
        val repo = FakePlaylist(updateFails = true)
        val model = PlaylistsViewModel(repo)
        advanceUntilIdle()

        model.startRenaming(repo.music)
        model.renameChanged("Nhạc Việt")
        model.rename()
        advanceUntilIdle()

        val ready = assertIs<PlaylistsState.Ready>(model.state.value)
        assertEquals(listOf("Nhạc"), ready.playlists.map { it.title })
    }

    @Test
    fun aRowDeletedFromTheListLeavesIt() = runTest(dispatcher) {
        val repo = FakePlaylist()
        val model = PlaylistsViewModel(repo)
        advanceUntilIdle()

        model.askDelete(repo.music)
        assertIs<PlaylistEdit.Deleting>(assertIs<PlaylistsState.Ready>(model.state.value).editing)
        model.delete()
        advanceUntilIdle()

        val ready = assertIs<PlaylistsState.Ready>(model.state.value)
        assertEquals(emptyList(), ready.playlists)
        assertEquals(listOf("pl_music"), repo.deleted)
    }

    @Test
    fun aDismissedDeleteKeepsTheRow() = runTest(dispatcher) {
        val repo = FakePlaylist()
        val model = PlaylistsViewModel(repo)
        advanceUntilIdle()

        model.askDelete(repo.music)
        model.stopEditing()
        model.delete()
        advanceUntilIdle()

        assertEquals(1, assertIs<PlaylistsState.Ready>(model.state.value).playlists.size)
        assertEquals(emptyList(), repo.deleted)
    }

    /**
     * Reported from the phone: a playlist of 139 showed 24, the gateway's first
     * page, because the token for the next one was never followed. The list is
     * also the queue Play all hands the player, so autoplay stopped at 24 too.
     * Pages here are the gateway's as measured: 24 each, the token an offset.
     */
    @Test
    fun everyPageOfALongPlaylistIsLoaded() = runTest(dispatcher) {
        val model = PlaylistViewModel("pl_long", PagedPlaylist(size = 139))
        advanceUntilIdle()

        val ready = assertIs<PlaylistState.Ready>(model.state.value)
        assertEquals((1..139).map { "v$it" }, ready.videos.map { it.id })
    }

    /** The first page is drawn without waiting for the last. */
    @Test
    fun theFirstPageIsShownBeforeTheRestArrive() = runTest(dispatcher) {
        val repo = PagedPlaylist(size = 139)
        repo.holdAfterFirst = true
        val model = PlaylistViewModel("pl_long", repo)
        advanceUntilIdle()

        assertEquals(24, assertIs<PlaylistState.Ready>(model.state.value).videos.size)
    }

    // A top-level factory rather than a method on the test class: `FakePlaylist`
    // below is a plain nested class, and it needs this too. It was `inner` for
    // one build so it could reach the outer's copy, and the compiler emitted a
    // suspend function that would not verify — `java.lang.VerifyError` on the
    // first call.
    private fun video(id: String) = Video(
        id = id,
        title = id,
        channel = Channel("c", "c", "", ""),
        durationSeconds = 1,
        viewCount = 0,
        publishedAt = "",
        thumbnailPath = "",
    )

    private class FakePlaylist(
        private val removeFails: Boolean = false,
        private val updateFails: Boolean = false,
    ) : StubVideoRepository() {
        val removed = mutableListOf<Pair<String, String>>()
        val deleted = mutableListOf<String>()
        val music = Playlist("pl_music", "Nhạc", "", 2, false, emptyList())

        override suspend fun playlists(videoId: String) = listOf(music)

        override suspend fun playlist(playlistId: String, pageToken: String) = PlaylistPage(
            playlist = Playlist(playlistId, "Nhạc", "", 2, false, emptyList()),
            videos = listOf(row("v1"), row("v2")),
            nextPageToken = "",
        )

        private fun row(id: String) = Video(
            id = id,
            title = id,
            channel = Channel("c", "c", "", ""),
            durationSeconds = 1,
            viewCount = 0,
            publishedAt = "",
            thumbnailPath = "",
        )

        override suspend fun removeFromPlaylist(playlistId: String, videoId: String) {
            removed += playlistId to videoId
            if (removeFails) throw IllegalStateException("the library said no")
        }

        override suspend fun updatePlaylist(
            playlistId: String,
            title: String,
            description: String,
        ): Playlist {
            if (updateFails) throw IllegalStateException("the library said no")
            return Playlist(playlistId, title, description, 2, false, emptyList())
        }

        override suspend fun deletePlaylist(playlistId: String) {
            deleted += playlistId
        }

        override suspend fun createPlaylist(title: String) = throw NotImplementedError()

        override suspend fun feed(topic: String, pageToken: String) = throw NotImplementedError()
        override suspend fun video(id: String) = throw NotImplementedError()
        override suspend fun channelPage(
            channelId: String,
            sortToken: String,
            pageToken: String,
        ) = throw NotImplementedError()
    }

    private class PagedPlaylist(private val size: Int) : StubVideoRepository() {
        var holdAfterFirst = false
        private val gate = kotlinx.coroutines.CompletableDeferred<Unit>()

        override suspend fun playlist(playlistId: String, pageToken: String): PlaylistPage {
            val from = pageToken.ifEmpty { "0" }.toInt()
            if (from > 0 && holdAfterFirst) gate.await()
            val to = minOf(from + 24, size)
            return PlaylistPage(
                playlist = Playlist(playlistId, "Luke Music", "", size, false, emptyList()),
                videos = (from + 1..to).map {
                    Video(
                        id = "v$it",
                        title = "v$it",
                        channel = Channel("c", "c", "", ""),
                        durationSeconds = 1,
                        viewCount = 0,
                        publishedAt = "",
                        thumbnailPath = "",
                    )
                },
                nextPageToken = if (to < size) "$to" else "",
            )
        }
    }
}
