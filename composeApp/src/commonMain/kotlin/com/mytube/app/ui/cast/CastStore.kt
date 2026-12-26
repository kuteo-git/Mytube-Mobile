package com.mytube.app.ui.cast

import com.mytube.app.domain.model.CastAnswer
import com.mytube.app.domain.model.CastDevice
import com.mytube.app.domain.model.CastEnd
import com.mytube.app.domain.model.CastHandback
import com.mytube.app.domain.model.CastItem
import com.mytube.app.domain.model.CastNarration
import com.mytube.app.domain.model.CastRefusal
import com.mytube.app.domain.model.CastSession
import com.mytube.app.domain.model.CastSong
import com.mytube.app.domain.model.CastState
import com.mytube.app.domain.model.indexAfterEdit
import com.mytube.app.domain.model.moved
import com.mytube.app.domain.repository.CastRepository
import com.mytube.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * What the remote is showing. The remote is the watch screen while a speaker
 * plays: open, it is asked about every second.
 */
sealed interface CastRemote {
    data object Closed : CastRemote
    /** Asked for, not yet answered. */
    data class Opening(val sessionId: String) : CastRemote
    data class Showing(val session: CastSession) : CastRemote
}

/** Something to tell the viewer once. */
sealed interface CastNotice {
    data object None : CastNotice
    data class Ended(val end: CastEnd) : CastNotice
    data class Refused(val why: CastRefusal) : CastNotice
    data object QueueReloaded : CastNotice
}

data class CastUiState(
    val devices: List<CastDevice> = emptyList(),
    /** Asking for the speakers, as against having asked and found none. */
    val devicesLoading: Boolean = false,
    val pickerOpen: Boolean = false,
    /** Sessions running anywhere in the house, for the bar on every page. */
    val running: List<CastSession> = emptyList(),
    val remote: CastRemote = CastRemote.Closed,
    val notice: CastNotice = CastNotice.None,
    /** Asking whether to stop casting or carry on, after the lit cast button was pressed again. */
    val asking: Boolean = false,
    /**
     * A video picked while a speaker plays, sent and not yet answered, or
     * empty. Until the answer the speaker still reports the song before it, and
     * the screen must not be pulled back to that one.
     */
    val pending: String = "",
) {
    /** Something is playing on a speaker: the cast button is drawn lit. */
    val casting: Boolean get() = running.isNotEmpty() || remote !is CastRemote.Closed

    /** The session the miniplayer shows and a picked video goes to, or null. */
    val speaker: CastSession? get() = (remote as? CastRemote.Showing)?.session ?: running.firstOrNull()
}

/**
 * How often to ask about sessions, or null for not at all.
 *
 * Every second while the remote is open, so a pause pressed on another phone
 * shows here within two; every five otherwise, which is only for the bar; never
 * in the background, where nobody is looking and the OS would rather we slept.
 */
/**
 * Whether a speaker holds this device's videos, so its own player waits
 * paused. Never a television's: it casts nothing, and a song the profile's
 * phone had playing on the R1 left every video opened on the TV unplayed
 * until Play was pressed (measured on the Chromecast, 2026-12-21).
 */
fun yieldsToSpeaker(casting: Boolean, television: Boolean): Boolean = casting && !television

fun castPollMillis(remoteOpen: Boolean, foreground: Boolean): Long? = when {
    !foreground -> null
    remoteOpen -> 1_000L
    else -> 5_000L
}

/**
 * The household's speakers, held for the life of the app.
 *
 * Not a screen's ViewModel: a speaker plays on whatever page is open, and the
 * miniplayer shows it on every one, so this lives beside the container and is
 * told when the app goes to the background.
 */
class CastStore(
    private val repository: CastRepository,
    /** Where the phone keeps narration on or off — the speaker's switch too. */
    private val preferences: PreferencesRepository,
    private val scope: CoroutineScope,
    /** What plays after a video and its list, in order: the suggestions beside it. */
    private val upNext: suspend (String) -> List<CastSong>,
) {
    private val _state = MutableStateFlow(CastUiState())
    val state: StateFlow<CastUiState> = _state.asStateFlow()

    private var foreground = true
    private var poller: Job? = null
    // Whether the first answer since the app started has been read. A session
    // already playing then is the app being reopened mid-cast, and it comes
    // back as it was left — on the remote. Later ones are another phone's
    // doing and only light the button.
    private var startChecked = false

    init {
        repoll()
    }

    private val remoteId: String
        get() = when (val r = _state.value.remote) {
            CastRemote.Closed -> ""
            is CastRemote.Opening -> r.sessionId
            is CastRemote.Showing -> r.session.id
        }

    private val showing: CastSession?
        get() = (_state.value.remote as? CastRemote.Showing)?.session

    // What a command goes to: the remote's session, or with the remote closed
    // the one the miniplayer is showing.
    private val commandId: String
        get() = remoteId.ifEmpty { _state.value.running.firstOrNull()?.id.orEmpty() }

    fun setForeground(value: Boolean) {
        if (foreground == value) return
        foreground = value
        repoll()
    }

    private fun repoll() {
        poller?.cancel()
        val every = castPollMillis(remoteId.isNotEmpty(), foreground) ?: return
        poller = scope.launch {
            while (isActive) {
                pollOnce()
                delay(every)
            }
        }
    }

    private suspend fun pollOnce() {
        val id = remoteId
        if (id.isNotEmpty()) {
            refresh(id)
            return
        }
        when (val answer = repository.sessions()) {
            is CastAnswer.Done -> {
                _state.update { it.copy(running = answer.value) }
                if (!startChecked) {
                    startChecked = true
                    val playing = answer.value.firstOrNull()
                    if (playing != null && _state.value.remote == CastRemote.Closed) {
                        _state.update { it.copy(remote = CastRemote.Showing(playing)) }
                        repoll()
                    }
                }
            }
            is CastAnswer.Refused -> Unit
        }
    }

    private suspend fun refresh(id: String) {
        when (val answer = repository.session(id)) {
            is CastAnswer.Done -> show(answer.value)
            is CastAnswer.Refused -> if (answer.why == CastRefusal.NotFound) close(CastNotice.None)
        }
    }

    private fun show(session: CastSession) {
        if (session.state == CastState.Ended) {
            close(if (session.end.needsSaying) CastNotice.Ended(session.end) else CastNotice.None)
            return
        }
        if (remoteId == session.id) {
            _state.update { it.copy(remote = CastRemote.Showing(session)) }
        } else {
            _state.update { s -> s.copy(running = s.running.map { if (it.id == session.id) session else it }) }
        }
    }

    private fun close(notice: CastNotice) {
        _state.update { it.copy(remote = CastRemote.Closed, notice = notice, running = emptyList()) }
        repoll()
    }

    /**
     * Another profile on this phone. Its casts are its own (the gateway lists
     * only the asker's), so whatever the last profile was casting is
     * forgotten here, still playing on its speaker, and the list asked again.
     * Kept, it lit the button and took the new profile's next video to the
     * last one's speaker.
     */
    fun profileChanged() {
        _state.update { CastUiState(devices = it.devices) }
        repoll()
    }

    /** Asked once when a player appears, and again whenever the picker opens. */
    fun loadDevices() {
        _state.update { it.copy(devicesLoading = true) }
        scope.launch {
            val devices = repository.devices()
            _state.update { it.copy(devices = devices, devicesLoading = false) }
        }
    }

    fun openPicker() {
        _state.update { it.copy(pickerOpen = true) }
        loadDevices()
    }

    fun closePicker() = _state.update { it.copy(pickerOpen = false) }

    /**
     * Narrated when the phone's narration is on: one switch, see [narration].
     * [narrateFirst]: the switch was pressed on for the first video on the
     * phone, so the speaker narrates it whatever language it speaks, as the
     * phone did.
     */
    fun start(device: CastDevice, songs: List<CastSong>, positionSeconds: Double, narrateFirst: Boolean) {
        _state.update { it.copy(pickerOpen = false) }
        scope.launch {
            val position = positionSeconds.roundToInt().coerceAtLeast(0)
            when (val answer = repository.start(device.id, songs, position, narrationWanted(), preferences.ttsVoice())) {
                is CastAnswer.Done -> {
                    var session = answer.value
                    if (narrateFirst) {
                        (repository.narration(session.id, true) as? CastAnswer.Done)?.let { session = it.value }
                    }
                    _state.update { it.copy(remote = CastRemote.Showing(session)) }
                    repoll()
                }
                is CastAnswer.Refused -> _state.update { it.copy(notice = CastNotice.Refused(answer.why)) }
            }
        }
    }

    /**
     * A video picked in the app, with what follows it, while a speaker plays.
     *
     * It goes to that speaker and the remote opens on it; the one already
     * playing only opens the remote. False when no speaker plays, and the phone
     * opens the video itself. Its suggestions go after its list, as up next
     * shows them on the phone, none of them a row of that list ([listed]),
     * played or not.
     */
    fun pick(songs: List<CastSong>, listed: Set<String>): Boolean {
        val playing = _state.value.speaker ?: return false
        val picked = songs.firstOrNull()?.videoId ?: return false
        if (playing.current?.videoId == picked) {
            showSpeaker()
            return true
        }
        _state.update { it.copy(pending = picked) }
        scope.launch {
            val all = (songs + followers(picked).filter { it.videoId !in listed }).distinctBy { it.videoId }
            // A new session, narrated as the phone's switch says.
            when (val answer = repository.start(playing.device.id, all, 0, narrationWanted(), preferences.ttsVoice())) {
                is CastAnswer.Done -> {
                    _state.update {
                        it.copy(remote = CastRemote.Showing(answer.value), running = listOf(answer.value), pending = "")
                    }
                    repoll()
                }
                is CastAnswer.Refused -> _state.update { it.copy(notice = CastNotice.Refused(answer.why), pending = "") }
            }
        }
        return true
    }

    private suspend fun followers(videoId: String): List<CastSong> = try {
        upNext(videoId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The list is still the list that was picked.
        emptyList()
    }

    fun openRemote(sessionId: String) {
        _state.update { it.copy(remote = CastRemote.Opening(sessionId)) }
        repoll()
    }

    fun closeRemote() {
        _state.update { it.copy(remote = CastRemote.Closed) }
        repoll()
    }

    fun noticeShown() = _state.update { it.copy(notice = CastNotice.None) }

    private fun command(call: suspend (String) -> CastAnswer<CastSession>) {
        val id = commandId.ifEmpty { return }
        scope.launch {
            when (val answer = call(id)) {
                is CastAnswer.Done -> show(answer.value)
                is CastAnswer.Refused -> when (answer.why) {
                    CastRefusal.StaleQueue -> {
                        _state.update { it.copy(notice = CastNotice.QueueReloaded) }
                        refresh(id)
                    }
                    CastRefusal.Ended, CastRefusal.NotFound -> refresh(id)
                    else -> _state.update { it.copy(notice = CastNotice.Refused(answer.why)) }
                }
            }
        }
    }

    fun pause() = command(repository::pause)
    fun resume() = command(repository::resume)
    fun next() = command(repository::next)
    fun stop() = command(repository::stop)
    fun seek(seconds: Int) = command { repository.seek(it, seconds) }

    /**
     * Goes to a moment and plays it: a moment asked for is to be heard. In
     * one command, the seek answered before the resume is sent, since two
     * commands are not kept in order.
     */
    fun playFrom(seconds: Int) = command { id ->
        val sought = repository.seek(id, seconds)
        if (sought is CastAnswer.Done && sought.value.state == CastState.Paused) repository.resume(id) else sought
    }
    fun volume(percent: Int) = command { repository.volume(it, percent) }
    fun jump(index: Int) = command { repository.jump(it, index) }

    private fun edit(change: (List<CastItem>) -> List<CastItem>) {
        val session = showing ?: return
        val edited = change(session.queue)
        if (edited.isEmpty() || edited == session.queue) return
        val index = session.indexAfterEdit(edited)
        // Shown at once: a row let go would otherwise jump back to where it was
        // for the round trip, and then jump again. The answer, or a refusal's
        // reload, replaces it.
        _state.update { it.copy(remote = CastRemote.Showing(session.copy(queue = edited, currentIndex = index))) }
        command { repository.replaceQueue(it, session.version, edited.map(CastItem::videoId), index) }
    }

    /**
     * Narration on the speaker, or off. Shown at once as asked; the speaker
     * moves onto the narrated song when the server has made it.
     *
     * The phone's switch too: one preference, read by the player as a video
     * opens and by every cast this phone starts. Two switches meant narration
     * on in the player was not on at the speaker, and the other way round.
     */
    fun narration(on: Boolean) {
        val session = showing ?: return
        val asked = if (on) CastNarration.Preparing else CastNarration.Off
        _state.update { it.copy(remote = CastRemote.Showing(session.copy(narration = asked))) }
        scope.launch { preferences.setNarration(on) }
        command { repository.narration(it, on) }
    }

    private suspend fun narrationWanted(): Boolean = preferences.narration()

    /**
     * The phone's TTS voice changed: this phone's cast reads in it too, from
     * where the song is once the new voice is ready. The preference itself is
     * written by whoever chose it.
     */
    fun ttsVoiceChanged(voice: String) = command { repository.ttsVoice(it, voice) }

    /** A song dragged by its handle from [from] to [to]. */
    fun move(from: Int, to: Int) = edit { it.moved(from, to) }
    fun remove(index: Int) = edit { q -> q.filterIndexed { i, _ -> i != index } }

    /** The lit cast button, pressed: ask whether to stop or carry on. */
    fun askAboutCasting() = _state.update { it.copy(asking = true) }

    /** The remote, on whatever the speaker is playing: the miniplayer pressed. */
    fun showSpeaker() {
        val session = _state.value.running.firstOrNull()
        if (session != null && remoteId.isEmpty()) {
            _state.update { it.copy(remote = CastRemote.Showing(session)) }
            repoll()
        }
    }

    /** Stop casting and carry on here. */
    fun stopCasting(onHandback: (CastHandback) -> Unit) {
        val id = remoteId.ifEmpty { _state.value.running.firstOrNull()?.id.orEmpty() }
        _state.update { it.copy(asking = false) }
        if (id.isNotEmpty()) handoff(id, onHandback)
    }

    fun dismissAsking() = _state.update { it.copy(asking = false) }

    /**
     * A film plays on the phone only, so opening one ends every cast of this
     * profile, as the stop button would. Left playing, the speaker went on
     * under the film, and the watch screen and the miniplayer fought over
     * which of the two they stood for. Dropped from the screen at once; the
     * poll is held until the speakers have been told, or it would bring
     * them back.
     */
    fun filmOpened() {
        val ids = (_state.value.running.map { it.id } + remoteId).filter(String::isNotEmpty).distinct()
        if (ids.isEmpty()) return
        poller?.cancel()
        _state.update { it.copy(remote = CastRemote.Closed, running = emptyList(), pending = "") }
        scope.launch {
            ids.forEach { repository.stop(it) }
            repoll()
        }
    }

    /** Stops the speaker and hands its position to [onHandback], which carries on here. */
    fun handoff(onHandback: (CastHandback) -> Unit) = handoff(remoteId, onHandback)

    private fun handoff(id: String, onHandback: (CastHandback) -> Unit) {
        if (id.isEmpty()) return
        scope.launch {
            when (val answer = repository.handoff(id)) {
                is CastAnswer.Done -> {
                    close(CastNotice.None)
                    onHandback(answer.value)
                }
                is CastAnswer.Refused -> _state.update { it.copy(notice = CastNotice.Refused(answer.why)) }
            }
        }
    }
}
