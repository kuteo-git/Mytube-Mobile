package com.mytube.app.ui

import com.mytube.app.data.remote.dto.PlexStatusDto
import com.mytube.app.data.remote.dto.plexRefusalOf
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.PlexRefusal
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.repository.PlexRefused
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.settings.PlexState
import com.mytube.app.ui.settings.PlexStatus
import com.mytube.app.ui.settings.PlexViewModel
import com.mytube.app.ui.settings.plexStatusLine
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.shell.shellTabs
import com.mytube.app.ui.watch.NoFilms
import androidx.compose.ui.text.input.TextFieldValue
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Plex row in Settings, and the Films tab that follows it. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlexViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private class FakePlex(
        var server: PlexServer = PlexServer.None,
        var refusal: PlexRefusal? = null,
    ) : FilmRepository by NoFilms {
        val saves = mutableListOf<Pair<String, String>>()
        override suspend fun plexServer() = server
        override suspend fun setPlexServer(url: String, token: String): PlexServer {
            saves += url to token
            refusal?.let { throw PlexRefused(it) }
            server = PlexServer(url, hasToken = true, connected = true)
            return server
        }
        override suspend fun forgetPlexServer() {
            server = PlexServer.None
        }
    }

    @Test
    fun filmsIsOnTheBarOnlyWhilePlexAnswers() {
        assertEquals(listOf(Tab.Home, Tab.History, Tab.Settings), shellTabs(filmsShown = false, clipsShown = false, television = false))
        assertEquals(listOf(Tab.Home, Tab.Films, Tab.History, Tab.Settings), shellTabs(filmsShown = true, clipsShown = false, television = false))
        assertEquals(listOf(Tab.Home, Tab.Clips, Tab.History, Tab.Settings), shellTabs(filmsShown = false, clipsShown = true, television = false))
    }

    /** YouTube's TV rail: Subscriptions, and History inside Library. */
    @Test
    fun theTelevisionsRailHasSubscriptionsAndLibraryInPlaceOfHistory() {
        assertEquals(
            listOf(Tab.Home, Tab.Clips, Tab.Films, Tab.Subscriptions, Tab.Library, Tab.Settings),
            shellTabs(filmsShown = true, clipsShown = true, television = true),
        )
        assertEquals(listOf(Tab.Home, Tab.Subscriptions, Tab.Library, Tab.Settings), shellTabs(filmsShown = false, clipsShown = false, television = true))
    }

    @Test
    fun aSavedServerIsShownWithItsAddressAndNoToken() = runTest(dispatcher) {
        val plex = FakePlex(PlexServer("http://127.0.0.1:32400", hasToken = true, connected = true))
        val told = mutableListOf<PlexServer>()
        val model = PlexViewModel(plex) { told += it }
        model.load()
        advanceUntilIdle()

        val state = model.state.value
        assertEquals("http://127.0.0.1:32400", state.url.text)
        assertEquals(state.url.text.length, state.url.selection.start, "the caret is at the end of the address")
        assertEquals("", state.token)
        assertEquals(listOf(plex.server), told)
    }

    @Test
    fun savingTellsTheBarFilmsIsThere() = runTest(dispatcher) {
        val plex = FakePlex()
        val told = mutableListOf<PlexServer>()
        val model = PlexViewModel(plex) { told += it }
        model.load()
        advanceUntilIdle()

        model.urlChanged(TextFieldValue(" http://10.0.0.5:32400 "))
        model.tokenChanged("abc")
        model.save()
        advanceUntilIdle()

        assertEquals(listOf("http://10.0.0.5:32400" to "abc"), plex.saves)
        assertTrue(told.last().connected)
        assertEquals("", model.state.value.token, "a saved token is not kept on the page")
        assertEquals(PlexStatus.Answered, model.state.value.status)
    }

    @Test
    fun aRefusedTokenSaysSoAndKeepsTheTabAway() = runTest(dispatcher) {
        val plex = FakePlex(refusal = PlexRefusal.Token)
        val told = mutableListOf<PlexServer>()
        val model = PlexViewModel(plex) { told += it }
        model.load()
        advanceUntilIdle()

        model.urlChanged(TextFieldValue("http://10.0.0.5:32400"))
        model.tokenChanged("wrong")
        model.save()
        advanceUntilIdle()

        assertEquals(PlexStatus.Refused(PlexRefusal.Token), model.state.value.status)
        assertFalse(told.last().connected)
        assertEquals("Plex refused this token", plexStatusLine(model.state.value, EnglishStrings))
    }

    @Test
    fun aTokenIsNeededUnlessOneIsSaved() {
        val empty = PlexState.Initial.copy(url = TextFieldValue("http://x:32400"), status = PlexStatus.Answered)
        assertFalse(empty.canSave)
        assertTrue(empty.copy(saved = PlexServer("http://x:32400", hasToken = true, connected = false)).canSave)
    }

    @Test
    fun disconnectingTakesFilmsAway() = runTest(dispatcher) {
        val plex = FakePlex(PlexServer("http://127.0.0.1:32400", hasToken = true, connected = true))
        val told = mutableListOf<PlexServer>()
        val model = PlexViewModel(plex) { told += it }
        model.load()
        advanceUntilIdle()

        model.forget()
        advanceUntilIdle()

        assertEquals(PlexServer.None, told.last())
        assertEquals("", model.state.value.url.text)
        assertEquals("Not set", plexStatusLine(model.state.value, EnglishStrings))
    }

    @Test
    fun theGatewaysWordsBecomeReasons() {
        assertEquals(PlexRefusal.Address, plexRefusalOf("address"))
        assertEquals(PlexRefusal.Token, plexRefusalOf("token"))
        assertEquals(PlexRefusal.Unreachable, plexRefusalOf("unreachable"))
        assertEquals(PlexRefusal.Unreachable, plexRefusalOf("something new"))
    }

    /** Copied from the running gateway: `{"url":"http://127.0.0.1:32400","hasToken":true,"connected":true}`. */
    @Test
    fun theStatusMapsWithAMissingFieldAsFalse() {
        assertEquals(
            PlexServer("http://127.0.0.1:32400", hasToken = true, connected = true),
            PlexStatusDto("http://127.0.0.1:32400", true, true).toDomain(),
        )
        assertEquals(PlexServer.None, PlexStatusDto().toDomain())
    }
}
