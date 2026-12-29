package com.mytube.app.ui.clips

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ClipListViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun ticksPressedFastReachTheServerInTheOrderTheyWerePressed() = runTest(dispatcher) {
        val server = mutableListOf<String>()
        val model = ClipListViewModel { listOf("a") }
        model.change(listOf("b")) { delay(500); server += "b" }
        model.change(listOf("c")) { server += "c" }
        advanceUntilIdle()
        assertEquals(listOf("b", "c"), server)
    }

    @Test
    fun aListReadBeforeATickDoesNotUndoIt() = runTest(dispatcher) {
        val answer = CompletableDeferred<List<String>>()
        val model = ClipListViewModel { answer.await() }
        model.refresh()
        runCurrent()
        model.change(listOf("ticked")) {}
        answer.complete(listOf("as it was"))
        advanceUntilIdle()
        assertEquals(ClipListState.Ready(listOf("ticked")), model.state.value)
    }

    @Test
    fun aTickTheServerRefusesIsReadAgain() = runTest(dispatcher) {
        val model = ClipListViewModel { listOf("as it was") }
        model.change(listOf("ticked")) { error("refused") }
        advanceUntilIdle()
        assertEquals(ClipListState.Ready(listOf("as it was")), model.state.value)
    }
}
