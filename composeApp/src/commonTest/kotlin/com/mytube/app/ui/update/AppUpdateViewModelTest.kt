package com.mytube.app.ui.update

import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.AppVersion
import com.mytube.app.domain.model.InstallFile
import com.mytube.app.domain.model.ReleaseNotes
import com.mytube.app.domain.repository.AppUpdateRepository
import com.mytube.app.domain.update.AppUpdater
import com.mytube.app.domain.update.UpdateStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal fun release(code: Int, version: String = "0.3.$code") = AppRelease(
    version = version,
    code = code,
    notes = ReleaseNotes("What is new", "Có gì mới"),
    apk = InstallFile("https://x/$version.apk", "ab", 10),
    profiles = emptyList(),
    iosSource = "https://x/altstore.json",
    ipa = "https://x/$version.ipa",
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest {

    private class Updates(var newest: AppRelease?) : AppUpdateRepository {
        var asked = 0
        var answered = 0
        override suspend fun latest(): AppRelease {
            asked++
            return newest ?: error("no network")
        }
        override suspend fun answeredCode() = answered
        override suspend fun setAnsweredCode(code: Int) { answered = code }
    }

    private class Installer(code: Int = 74) : AppUpdater {
        override val current = AppVersion("0.3.35", code)
        override val installsItself = true
        override val step = MutableStateFlow<UpdateStep>(UpdateStep.Idle)
        val started = mutableListOf<AppRelease>()
        override fun start(release: AppRelease) { started += release }
        override fun returned() {}
    }

    @BeforeTest fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun reset() = Dispatchers.resetMain()

    private fun TestScope.model(updates: Updates, installer: Installer = Installer()) =
        AppUpdateViewModel(updates, installer) { testScheduler.currentTime }

    @Test
    fun aNewerReleaseIsOfferedAndAnOlderOrEqualOneIsNot() = runTest {
        val updates = Updates(release(75))
        val model = model(updates)
        model.check()
        assertEquals(75, model.state.value.release?.code)

        for (code in listOf(74, 73)) {
            updates.newest = release(code)
            model.check()
            assertNull(model.state.value.release, "release $code over 74")
        }
    }

    @Test
    fun itAsksAtOnceThenEveryHalfHourWhileOpen() = runTest {
        val updates = Updates(release(75))
        val model = model(updates)
        val open = launch { model.checkWhileOpen() }
        runCurrent()
        assertEquals(1, updates.asked)
        advanceTimeBy(29 * 60_000L); runCurrent()
        assertEquals(1, updates.asked)
        advanceTimeBy(60_001L); runCurrent()
        assertEquals(2, updates.asked)
        open.cancel()
    }

    @Test
    fun comingBackToTheAppWithinTheHalfHourAsksNothing() = runTest {
        val updates = Updates(release(75))
        val model = model(updates)
        launch { model.checkWhileOpen() }.also { runCurrent(); it.cancel() }
        advanceTimeBy(5 * 60_000L)
        val again = launch { model.checkWhileOpen() }
        runCurrent()
        assertEquals(1, updates.asked)
        advanceTimeBy(25 * 60_000L + 1); runCurrent()
        assertEquals(2, updates.asked)
        again.cancel()
    }

    @Test
    fun aCheckNobodyAnsweredKeepsWhatWasOfferedAndSaysSo() = runTest {
        val updates = Updates(release(75))
        val model = model(updates)
        model.check()
        updates.newest = null
        model.check()
        assertEquals(75, model.state.value.release?.code)
        assertTrue(model.state.value.checkFailed)
        assertFalse(model.state.value.checking)
    }

    @Test
    fun aReleaseIsAnnouncedUntilItIsAnsweredAndNeverAgain() = runTest {
        val updates = Updates(release(75))
        val model = model(updates)
        model.check()
        assertTrue(model.state.value.announces)
        model.later()
        assertFalse(model.state.value.announces)
        model.check()
        assertFalse(model.state.value.announces)
        // The next launch.
        val next = model(updates)
        next.check()
        assertFalse(next.state.value.announces)
        // A release after it is news again.
        updates.newest = release(76)
        next.check()
        assertTrue(next.state.value.announces)
    }

    @Test
    fun updateStartsTheReleaseOfferedAndAnswersIt() = runTest {
        val updates = Updates(release(75))
        val installer = Installer()
        val model = model(updates, installer)
        model.check()
        model.update()
        assertEquals(listOf(75), installer.started.map { it.code })
        assertEquals(75, updates.answered)
        assertFalse(model.state.value.announces)
    }

    @Test
    fun updatePressedTwiceWhileItDownloadsStartsOnce() = runTest {
        val installer = Installer()
        val model = model(Updates(release(75)), installer)
        model.check()
        model.update()
        installer.step.value = UpdateStep.Downloading(1, 10)
        model.update()
        assertEquals(1, installer.started.size)
        // Android's dialog can be left without an answer: it may be asked again.
        installer.step.value = UpdateStep.Confirming
        model.update()
        assertEquals(2, installer.started.size)
    }
}
