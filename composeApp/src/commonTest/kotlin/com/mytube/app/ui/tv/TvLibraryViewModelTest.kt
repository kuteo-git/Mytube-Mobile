package com.mytube.app.ui.tv

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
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

@OptIn(ExperimentalCoroutinesApi::class)
class TvLibraryViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun row(id: String) = Video(
        id = id, title = id, channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
        durationSeconds = 60, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = true,
    )

    @Test
    fun aListThatCannotBeReadLeavesTheOthersOnScreen() = runTest(dispatcher) {
        val model = TvLibraryViewModel(object : StubVideoRepository() {
            override suspend fun history(limit: Int): List<Video> = error("gateway answered 502")
            override suspend fun saved() = listOf(row("s"))
        })

        model.load()
        advanceUntilIdle()

        assertEquals(TvLibraryState.Ready(emptyList(), listOf(row("s")), emptyList()), model.state.value)
    }
}
