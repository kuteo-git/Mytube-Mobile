package com.mytube.app.ui.clips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.ClipWatch
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.repository.ClipRepository
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the page after the last clip says. */
enum class ClipsEnd {
    /** More are being asked for. */
    Asking,

    /** Every clip on the server has been seen; it is fetching new ones. */
    AllSeen,

    /** The end of a list with an end: the saved shelf. */
    ThatIsAll,

    /** The server did not answer. */
    Unreachable,
}

data class ClipsState(
    val clips: List<Clip> = emptyList(),
    val page: Int = 0,
    val end: ClipsEnd = ClipsEnd.Asking,
) {
    val current: Clip? get() = clips.getOrNull(page)
}

/** Where the clips come from: chosen for the profile without end, or the whole of the saved shelf. */
sealed interface ClipSource {
    data object ForYou : ClipSource
    data class Saved(val from: List<Clip>, val at: Int) : ClipSource
}

/** More are asked for once this few are left below the one showing. */
private const val FEW_LEFT = 6

/** Few enough that a clip liked or passed over counts for the ones asked for soon after. */
private const val PAGE = 5

/** Left this long, the clips waiting may be gone from the server, which keeps them a day at most. */
private const val STALE_MILLIS = 6 * 60 * 60 * 1000L

/**
 * The most of a watch that counts on a television, where a clip goes round and
 * round before an empty sofa: three rounds of it, or two minutes.
 */
internal fun mostWatched(durationSeconds: Double): Double = maxOf(3 * durationSeconds, 120.0)

/** While every clip has been seen, how often the server is asked for new ones. */
private const val ASK_AGAIN_MILLIS = 10_000L

class ClipsViewModel(
    private val repository: ClipRepository,
    narration: NarrationRepository,
    private val preferences: PreferencesRepository,
    private val source: ClipSource,
    /** Whose clips these are: a clip still playing as another member is chosen is not that member's. */
    private val profileId: String,
    /** Whether a clip may be left going round with nobody there; see [mostWatched]. */
    private val television: Boolean,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : ViewModel() {
    private val reader = ClipReader(repository, narration, preferences, viewModelScope)

    /** What is read and written over the current clip. */
    val reading: StateFlow<ClipReading> = reader.state

    private val _state = MutableStateFlow(
        when (source) {
            ClipSource.ForYou -> ClipsState()
            is ClipSource.Saved -> ClipsState(source.from, source.at, ClipsEnd.ThatIsAll)
        },
    )
    val state: StateFlow<ClipsState> = _state.asStateFlow()

    private val _fills = MutableStateFlow(true)

    /** Whether a clip fills the screen, as two fingers last left one; see `mayFillTheScreen`. */
    val fills: StateFlow<Boolean> = _fills.asStateFlow()

    private var asking: Job? = null
    private var showing = false
    private var shown = ""
    private var hiddenAt = Long.MAX_VALUE

    /** Every clip that has been on the screen here. */
    private val seenHere = mutableMapOf<String, Clip>()
    val seen: Set<String> get() = seenHere.keys

    /** Those come to by their cover. */
    private val picked = mutableSetOf<String>()

    /** The clip the screen was last left on, and where in it; none once another is turned to. */
    private var left: Pair<String, Double>? = null

    /** The clips to come were chosen by what is no longer chosen, and go when the server answers with others. */
    private var outdated = false

    /** The tab is on the screen, or has left it. */
    fun setShowing(showing: Boolean) {
        this.showing = showing
        if (!showing) {
            hiddenAt = nowMillis()
            return reader.rest()
        }
        if (isStale()) {
            outdated = true
            asking?.cancel()
        }
        reader.readSwitches()
        viewModelScope.launch { _fills.value = preferences.clipsFill() }
        read()
        report()
        askIfFew()
    }

    private fun isStale() = source is ClipSource.ForYou && nowMillis() - hiddenAt > STALE_MILLIS

    /** A finger has turned to [page], [watchedSeconds] after the last one was turned to. */
    fun turnTo(page: Int, watchedSeconds: Double) {
        val from = _state.value
        if (page == from.page) return
        left = null
        from.current?.let { watched(it, watchedSeconds) }
        _state.update { it.copy(page = page.coerceIn(0, it.clips.size)) }
        read()
        report()
        askIfFew()
    }

    /**
     * The clips stopped being shown, [clipId] [watchedSeconds] watched and
     * standing at [positionSeconds]. Named: another may have been picked by the
     * time the corner it played in is gone.
     */
    fun leave(clipId: String, watchedSeconds: Double, positionSeconds: Double) {
        val clip = seenHere[clipId] ?: return
        if (_state.value.current?.id == clipId) left = clipId to positionSeconds
        watched(clip, watchedSeconds)
    }

    /** Where [clipId] goes on from when the screen's players are made again: where it was left, or its start. */
    fun leftAt(clipId: String): Double = left?.takeIf { (id, _) -> id == clipId }?.second ?: 0.0

    fun retry() = askIfFew()

    /**
     * Goes on from [clip], one of the [covers] it was picked from: through the
     * rest of them, then through what was waiting here.
     */
    fun startFrom(clip: Clip, covers: List<Clip>) {
        asking?.cancel()
        val from = if (covers.any { it.id == clip.id }) covers else listOf(clip) + covers
        picked += from.map { it.id }
        left = null
        // What waited too long goes now: later, the covers would go with it.
        val dropsWaiting = outdated || isStale()
        outdated = false
        hiddenAt = Long.MAX_VALUE
        _state.update { now ->
            val waiting = if (dropsWaiting) emptyList() else now.clips.filterNot { it.id in seenHere }
            now.copy(
                clips = (from + waiting).distinctBy { it.id },
                page = from.indexOfFirst { it.id == clip.id },
            )
        }
        if (showing) {
            read()
            report()
            askIfFew()
        }
    }

    /**
     * What clips are chosen from has changed on the server: those after the
     * one on the screen are chosen again, in one step when they are here.
     */
    fun chooseAgain() {
        if (source !is ClipSource.ForYou) return
        outdated = true
        asking?.cancel()
        askIfFew()
    }

    fun keepFill(filled: Boolean) {
        _fills.value = filled
        viewModelScope.launch { preferences.setClipsFill(filled) }
    }

    fun toggleNarration() = reader.toggleNarration()
    fun setVideoLevel(level: Float) = reader.setVideoLevel(level)
    fun chooseSubtitles(chosen: ClipSubtitles) = reader.chooseSubtitles(chosen)
    fun chooseStyle(style: TranslationStyle) = reader.chooseStyle(style)

    private fun read() {
        if (!showing) return
        val now = _state.value
        reader.show(now.current, coming = now.clips.drop(now.page + 1))
    }

    fun react(clip: Clip, reaction: ClipReaction) {
        change(
            to = { if (it.id == clip.id) it.copy(reaction = reaction) else it },
            back = { if (it.id == clip.id) it.copy(reaction = clip.reaction) else it },
        ) { repository.react(clip.id, reaction) }
        if (reaction == ClipReaction.Dislike && source is ClipSource.ForYou && !clip.followed) hide(clip.handle)
    }

    /** The server gives no more of a channel disliked; what came before it was goes from the clips to come. */
    private fun hide(handle: String) {
        _state.update { now ->
            now.copy(clips = now.clips.filterIndexed { index, clip -> index <= now.page || clip.handle != handle })
        }
        read()
        if (showing) askIfFew()
    }

    fun save(clip: Clip, saved: Boolean) = change(
        to = { if (it.id == clip.id) it.copy(saved = saved) else it },
        back = { if (it.id == clip.id) it.copy(saved = clip.saved) else it },
    ) { repository.save(clip.id, saved) }

    /** Told one after another, or of two presses the server could be left with the first. */
    private val following = Mutex()

    /** Every clip of the channel says so, not only the one pressed. [refused] when the server would not have it. */
    fun follow(handle: String, followed: Boolean, refused: () -> Unit) = change(
        to = { if (it.handle == handle) it.copy(followed = followed) else it },
        back = { if (it.handle == handle) it.copy(followed = !followed) else it },
    ) {
        try {
            following.withLock { repository.follow(handle, followed) }
        } catch (e: Throwable) {
            if (e !is CancellationException) refused()
            throw e
        }
    }

    /** Shown at once, and put back when the server would not have it. */
    private fun change(to: (Clip) -> Clip, back: (Clip) -> Clip, tell: suspend () -> Unit) {
        _state.update { it.copy(clips = it.clips.map(to)) }
        viewModelScope.launch {
            try {
                tell()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update { it.copy(clips = it.clips.map(back)) }
            }
        }
    }

    /** Seen from the moment it is turned to, should the app be closed on it. */
    private fun report() {
        val clip = _state.value.current ?: return
        if (!showing || shown == clip.id) return
        shown = clip.id
        seenHere[clip.id] = clip
        watched(clip, 0.0)
    }

    private fun watched(clip: Clip, seconds: Double) {
        val counted = if (television) seconds.coerceAtMost(mostWatched(clip.durationSeconds)) else seconds
        val loops = if (clip.durationSeconds > 0) (counted / clip.durationSeconds).toInt() else 0
        viewModelScope.launch { repository.watched(profileId, ClipWatch(clip.id, counted, loops, picked = clip.id in picked)) }
    }

    private fun askIfFew() {
        if (asking?.isActive == true) return
        if (!outdated && _state.value.clips.size - _state.value.page > FEW_LEFT) return
        if (_state.value.end == ClipsEnd.ThatIsAll) return
        asking = viewModelScope.launch {
            _state.update { if (it.end == ClipsEnd.AllSeen) it else it.copy(end = ClipsEnd.Asking) }
            while (true) {
                val end = ask()
                _state.update { it.copy(end = end) }
                if (end != ClipsEnd.AllSeen || !showing) return@launch
                delay(ASK_AGAIN_MILLIS.milliseconds)
                if (!showing) return@launch
            }
        }
    }

    private suspend fun ask(): ClipsEnd {
        val held = _state.value.kept()
        val more = try {
            repository.next(PAGE, held.takeLast(MOST_HELD).map { it.id })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return ClipsEnd.Unreachable
        }
        // The server may answer before it has heard of what is held here.
        _state.update { now -> now.copy(clips = (now.kept() + more).distinctBy { it.id }) }
        outdated = false
        read()
        report()
        return if (more.isEmpty()) ClipsEnd.AllSeen else ClipsEnd.Asking
    }

    private fun ClipsState.kept(): List<Clip> = if (outdated) clips.take(page + 1) else clips
}

/** Enough to name every clip not yet reported; the server knows the rest. */
private const val MOST_HELD = 60
