package com.mytube.app.ui.agent

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.AgentAbout
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentFact
import com.mytube.app.domain.model.AgentIntent
import com.mytube.app.domain.model.AgentTurn
import com.mytube.app.domain.model.AgentSeek
import com.mytube.app.domain.model.AnswerPart
import com.mytube.app.domain.model.GuideStatus
import com.mytube.app.domain.model.VideoGuide
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.answerParts
import com.mytube.app.domain.repository.AgentRepository
import com.mytube.app.domain.repository.VideoRepository
import com.mytube.app.ui.UpstreamOpener
import com.mytube.app.ui.watch.QueueItem
import com.mytube.app.ui.watch.asQueueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Where one question is, between being asked and its answer's end. */
enum class ExchangeStatus { Asking, Answered, Failed }

/** One question and everything that answered it. */
data class AgentExchange(
    /** Counts up from 1 for the conversation: the key its row is drawn under. */
    val number: Int,
    val question: String,
    val reply: String = "",
    val answer: String = "",
    val cards: List<AgentCard> = emptyList(),
    val facts: List<AgentFact> = emptyList(),
    val intent: AgentIntent = AgentIntent.Find,
    val playlistTitle: String = "",
    val moreQuery: String = "",
    val fallback: Boolean = false,
    val status: ExchangeStatus = ExchangeStatus.Asking,
) {
    /** The answer points at its cards by number, so the cards wear theirs. */
    val cites: Boolean get() = '⟦' in answer

    /** The number the card at [index] wears: its episode in a series' list, else its position when cited; 0 for none. */
    fun numberAt(index: Int): Int = cards[index].number.takeIf { it > 0 } ?: if (cites) index + 1 else 0

    /** A playlist answer is a list with Play all and Save, not a pager. */
    val isPlaylist: Boolean get() = intent == AgentIntent.Playlist && cards.isNotEmpty()
}

/** Saving a playlist answer, for the one exchange it was asked for. */
sealed interface PlaylistSave {
    data object Idle : PlaylistSave
    data class Saving(val number: Int) : PlaylistSave
    data class Saved(val number: Int, val title: String) : PlaylistSave
    data class Failed(val number: Int) : PlaylistSave
}

data class AgentState(
    /** Oldest first. */
    val exchanges: List<AgentExchange> = emptyList(),
    val input: TextFieldValue = TextFieldValue(""),
    /** The microphone is held: [input] is what has been heard so far. */
    val listening: Boolean = false,
    /** The last hold found the microphone not allowed; the system has been asked. */
    val micRefused: Boolean = false,
    /** A question spoken into the remote is on its way to being made out. */
    val hearing: Boolean = false,
    /** The last question spoken into the remote was not made out. */
    val notHeard: Boolean = false,
    val save: PlaylistSave = PlaylistSave.Idle,
    /** What this member was in the middle of, for the empty overlay. */
    val resume: List<Video> = emptyList(),
    /**
     * Things to ask, written by the gateway from this member's watching;
     * empty until it has answered, when the overlay shows its own by the hour.
     */
    val chips: List<String> = emptyList(),
    /** Over a video: its chapters and the questions worth asking about it. */
    val guide: VideoGuide = VideoGuide.Empty,
) {
    val asking: Boolean get() = exchanges.lastOrNull()?.status == ExchangeStatus.Asking
}

/**
 * The conversation with the search agent.
 *
 * The gateway keeps it, per profile: opening the overlay draws the turns it
 * kept ([opened]), so the conversation goes on after the app is closed and on
 * another phone. Lives in the activity's store, like every other ViewModel
 * here, so a question still being answered survives the overlay closing.
 */
class AgentViewModel(
    private val agent: AgentRepository,
    private val videos: VideoRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AgentState())
    val state: StateFlow<AgentState> = _state.asStateFlow()

    private val _opens = Channel<AgentOpening>(Channel.BUFFERED)

    /** A card the agent opened on its own ("mở luôn"), once each. */
    val opens: Flow<AgentOpening> = _opens.receiveAsFlow()

    private val _says = Channel<Flow<String>>(Channel.CONFLATED)

    /**
     * The answer to a question that was spoken, one flow each: its pieces to
     * say aloud ([SpeechCutter]) as they are written, ending with the answer.
     */
    val says: Flow<Flow<String>> = _says.receiveAsFlow()

    private val _seeks = Channel<Int>(Channel.BUFFERED)

    /** Over a video: the one moment an answer was asked to go to, once each. */
    val seeks: Flow<Int> = _seeks.receiveAsFlow()

    private val opener = UpstreamOpener(videos, viewModelScope)

    /** The id of a YouTube card being written into the library to be opened, or empty. */
    val opening: StateFlow<String> = opener.opening

    /**
     * Opens a video card with the answer's other videos as up next, written
     * into the library first when it came from YouTube.
     */
    fun openVideo(video: Video, cards: List<AgentCard>, onOpened: (String, List<QueueItem>) -> Unit) =
        opener.open(video, videoQueue(cards), onOpened)

    private var asking: Job? = null
    private var resumeAsked = false
    private var chipsAsking: Job? = null
    private var conversationAsking: Job? = null
    private var guideAsking: Job? = null

    /** The video whose conversation is drawn, or empty for the profile's own. */
    private var thread = ""
    private var guideOf = ""

    /**
     * Moves to the conversation [about] names: another video's is another
     * conversation, so the one drawn goes, and a question still being
     * answered over the last video is let go.
     */
    private fun enter(about: AgentAbout) {
        val id = (about as? AgentAbout.Video)?.id.orEmpty()
        if (id == thread) return
        thread = id
        asking?.cancel()
        conversationAsking?.cancel()
        _state.update { it.copy(exchanges = emptyList(), input = TextFieldValue(""), listening = false) }
    }

    /**
     * A video is open: its chapters and questions are asked for, and asked
     * again while the gateway is still writing them.
     */
    fun watching(videoId: String) {
        if (videoId == guideOf) return
        guideOf = videoId
        guideAsking?.cancel()
        _state.update { it.copy(guide = VideoGuide.Empty) }
        if (videoId.isEmpty()) return
        guideAsking = viewModelScope.launch {
            repeat(GUIDE_ASKS) {
                val guide = try {
                    agent.guide(videoId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    return@launch
                }
                _state.update { it.copy(guide = guide) }
                if (guide.status != GuideStatus.Making) return@launch
                delay(GUIDE_AGAIN_MILLIS)
            }
        }
    }

    fun inputChanged(value: TextFieldValue) = _state.update { it.copy(input = value, micRefused = false) }

    /**
     * The overlay opened: the conversation the gateway kept is drawn (it may
     * have gone on from another phone), the chips are asked for again (the
     * gateway keeps them an hour, so this is cheap and follows the time of
     * day), and what was being watched is asked for once a launch.
     */
    fun opened(about: AgentAbout) {
        enter(about)
        if (!_state.value.asking && conversationAsking?.isActive != true) {
            conversationAsking = viewModelScope.launch {
                val turns = try {
                    agent.conversation(about)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    return@launch
                }
                // A question asked while the turns were on their way wins.
                _state.update { if (it.asking) it else it.copy(exchanges = exchangesOf(turns)) }
            }
        }
        // Over a video, its own questions are the chips, and nothing is resumed.
        if (about is AgentAbout.Video) return
        if (chipsAsking?.isActive != true) {
            chipsAsking = viewModelScope.launch {
                val chips = try {
                    agent.suggestions()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    emptyList()
                }
                if (chips.isNotEmpty()) _state.update { it.copy(chips = chips) }
            }
        }
        if (resumeAsked) return
        resumeAsked = true
        viewModelScope.launch {
            val history = try {
                videos.history(limit = 12)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyList()
            }
            val unfinished = history
                .filter { it.watchedFraction in RESUME_RANGE }
                .take(RESUME_SHOWN)
            _state.update { it.copy(resume = unfinished) }
        }
    }

    /** Asks what is typed. */
    fun send(about: AgentAbout) = ask(_state.value.input.text, about)

    /**
     * Asks [question], ending the one still being answered: the last
     * question wins, never the last answer.
     */
    fun ask(question: String, about: AgentAbout) = ask(question, about, aloud = false)

    private fun ask(question: String, about: AgentAbout, aloud: Boolean) {
        val text = question.trim()
        if (text.isEmpty()) return
        enter(about)
        asking?.cancel()
        conversationAsking?.cancel()
        val before = _state.value.exchanges.map {
            if (it.status == ExchangeStatus.Asking) it.copy(status = ExchangeStatus.Answered) else it
        }
        val number = (before.lastOrNull()?.number ?: 0) + 1
        _state.update {
            it.copy(
                exchanges = before + AgentExchange(number = number, question = text),
                input = TextFieldValue(""),
                listening = false,
                hearing = false,
                notHeard = false,
            )
        }
        // A spoken question's answer is said as it is written, a piece at a time.
        val spoken = if (aloud) Channel<String>(Channel.UNLIMITED).also { _says.trySend(it.receiveAsFlow()) } else null
        val cutter = SpeechCutter()
        fun exchange() = _state.value.exchanges.firstOrNull { it.number == number }
        asking = viewModelScope.launch {
            try {
                agent.ask(text, about).collect { event ->
                    updateExchange(number) { exchangeAfter(it, event) }
                    if (spoken != null) exchange()?.let { cutter.cut(spokenWords(it), finished = false).forEach(spoken::trySend) }
                    if (event is AgentEvent.Done) {
                        val cards = exchange()?.cards.orEmpty()
                        autoOpened(cards, event.openId)?.let { _opens.send(AgentOpening(it, cards)) }
                        (event.seek as? AgentSeek.To)?.let { _seeks.send(it.seconds) }
                    }
                }
                // A stream that ended without its last line still ended.
                updateExchange(number) {
                    if (it.status == ExchangeStatus.Asking) it.copy(status = ExchangeStatus.Answered) else it
                }
                if (spoken != null) exchange()?.let {
                    cutter.cut(spokenWords(it), finished = true).forEach(spoken::trySend)
                    // An answer with no words says its line instead.
                    if (!cutter.cutAny) spokenAnswer(it).takeIf(String::isNotEmpty)?.let(spoken::trySend)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                updateExchange(number) { it.copy(status = ExchangeStatus.Failed) }
            } finally {
                spoken?.close()
            }
        }
    }

    /** Asks the question of a failed exchange again, as a new one. */
    fun retry(number: Int, about: AgentAbout) {
        _state.value.exchanges.firstOrNull { it.number == number }?.let { ask(it.question, about) }
    }

    fun listeningStarted() = _state.update {
        it.copy(listening = true, micRefused = false, notHeard = false, input = TextFieldValue(""))
    }

    private var hearingJob: Job? = null

    /**
     * The remote's recording is over: its words are made out by the gateway
     * and asked about [about], and the answer said aloud. Null is nothing said.
     */
    fun recorded(wav: ByteArray?, about: AgentAbout) {
        hearingJob?.cancel()
        if (wav == null) {
            _state.update { it.copy(listening = false, notHeard = true) }
            return
        }
        _state.update { it.copy(listening = false, hearing = true, notHeard = false) }
        hearingJob = viewModelScope.launch {
            val words = try {
                agent.hear(wav)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                ""
            }
            if (words.isBlank()) _state.update { it.copy(hearing = false, notHeard = true) }
            else ask(words, about, aloud = true)
        }
    }

    /** The listening was given up (the overlay closed): nothing is asked. */
    fun listeningCancelled() {
        hearingJob?.cancel()
        _state.update { it.copy(listening = false, hearing = false) }
    }

    fun micRefused() = _state.update { it.copy(listening = false, micRefused = true) }

    /** What the recogniser has heard so far, shown in the field as it comes. */
    fun heard(partial: String) = _state.update {
        if (!it.listening) it else it.copy(input = TextFieldValue(partial, TextRange(partial.length)))
    }

    /** The microphone let go: what was heard is asked, or nothing if nothing was. */
    fun listeningEnded(heard: String, about: AgentAbout) {
        _state.update { it.copy(listening = false) }
        if (heard.isNotBlank()) ask(heard, about) else _state.update { it.copy(input = TextFieldValue("")) }
    }

    /**
     * Saves a playlist answer under [title]: each upstream row written into the
     * catalogue first, as every video opened from YouTube is, then added in
     * the answer's order.
     */
    fun savePlaylist(number: Int, title: String) {
        val exchange = _state.value.exchanges.firstOrNull { it.number == number } ?: return
        if (_state.value.save is PlaylistSave.Saving) return
        val name = title.trim().ifEmpty { exchange.playlistTitle.ifEmpty { exchange.question } }
        _state.update { it.copy(save = PlaylistSave.Saving(number)) }
        viewModelScope.launch {
            try {
                val ids = catalogueIds(exchange.cards)
                val playlist = videos.createPlaylist(name)
                ids.forEach { videos.addToPlaylist(playlist.id, it) }
                _state.update { it.copy(save = PlaylistSave.Saved(number, playlist.title)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update { it.copy(save = PlaylistSave.Failed(number)) }
            }
        }
    }

    private suspend fun catalogueIds(cards: List<AgentCard>): List<String> = coroutineScope {
        val gate = Semaphore(WRITES_AT_ONCE)
        cards.map { card ->
            async {
                when (card) {
                    // A channel is not a video: a saved playlist leaves it out.
                    is AgentCard.OfChannel -> ""
                    is AgentCard.OfFilm -> card.film.id
                    // A row that cannot be written fails the save, before any
                    // playlist is made; an empty id is YouTube's refusal, left out.
                    is AgentCard.OfVideo -> {
                        val v = card.video
                        if (v.inLibrary || v.sourceUrl.isEmpty()) v.id
                        else gate.withPermit { videos.ensureExternal(v.sourceUrl) }
                    }
                }
            }
        }.awaitAll().filter { it.isNotEmpty() }
    }

    private fun updateExchange(number: Int, change: (AgentExchange) -> AgentExchange) =
        _state.update { s -> s.copy(exchanges = s.exchanges.map { if (it.number == number) change(it) else it }) }

    private companion object {
        /** Started and not finished: what "carry on watching" means here. */
        val RESUME_RANGE = 0.03..0.9
        const val RESUME_SHOWN = 2
        /** Upstream rows written at once while saving: the gateway asks YouTube for each. */
        const val WRITES_AT_ONCE = 4
        /** A video's chapters still being written are asked for again this often, this many times. */
        const val GUIDE_AGAIN_MILLIS = 15_000L
        const val GUIDE_ASKS = 8
    }
}

/** An exchange with one more event of its answer folded in. */
fun exchangeAfter(exchange: AgentExchange, event: AgentEvent): AgentExchange = when (event) {
    is AgentEvent.Reply -> exchange.copy(reply = event.text, intent = event.intent, playlistTitle = event.playlistTitle)
    is AgentEvent.Answer -> exchange.copy(answer = event.text)
    is AgentEvent.AnswerPiece -> exchange.copy(answer = exchange.answer + event.text)
    is AgentEvent.Cards -> exchange.copy(cards = event.cards)
    is AgentEvent.Shape -> exchange.copy(intent = event.intent, playlistTitle = event.playlistTitle)
    is AgentEvent.Fact -> if (event.fact in exchange.facts) exchange else exchange.copy(facts = exchange.facts + event.fact)
    is AgentEvent.Done -> exchange.copy(
        intent = event.intent,
        // The cards already named it; an end that does not keeps that name.
        playlistTitle = event.playlistTitle.ifEmpty { exchange.playlistTitle },
        moreQuery = event.moreQuery,
        fallback = event.fallback,
        status = ExchangeStatus.Answered,
    )
}

/** The kept turns as answered exchanges, numbered from 1. */
fun exchangesOf(turns: List<AgentTurn>): List<AgentExchange> = turns.mapIndexed { i, t ->
    AgentExchange(
        number = i + 1,
        question = t.question,
        answer = t.answer,
        cards = t.cards,
        intent = t.intent,
        playlistTitle = t.playlistTitle,
        status = ExchangeStatus.Answered,
    )
}

/** A card opened by the agent, and the answer's [cards]: what plays after it, as when it is pressed. */
data class AgentOpening(val card: AgentCard, val cards: List<AgentCard>)

/** The card the agent said to open, when it is among the cards. */
fun autoOpened(cards: List<AgentCard>, openId: String): AgentCard? =
    if (openId.isEmpty()) null else cards.firstOrNull { it.id == openId }

/** The videos of an answer as a queue, in its order; films are opened their own way. */
fun videoQueue(cards: List<AgentCard>): List<QueueItem> =
    cards.filterIsInstance<AgentCard.OfVideo>().map { it.video.asQueueItem() }

/** The hour in Vietnam (UTC+7), where the household is, for the suggestions. */
fun vietnamHour(epochSeconds: Long): Int = (((epochSeconds / 3600) + 7) % 24).toInt()

/** A card's number as the answer writes it: ① to ⑳, then plain. */
fun cardNumeral(number: Int): String = if (number in 1..20) (0x2460 + number - 1).toChar().toString() else "($number)"

/**
 * What the television says aloud for an answer: its words without the
 * pointers at cards (the cards are on the screen) or markdown, or the
 * gateway's short reply when the answer has no words. Nothing for a failure,
 * which the screen says.
 */
fun spokenAnswer(exchange: AgentExchange): String {
    if (exchange.status != ExchangeStatus.Answered) return ""
    return spokenWords(exchange).ifEmpty { exchange.reply.trim() }
}

// Square brackets the voice would take for a sound it cannot make: shown on
// screen ("[Official MV]"), never said.
private val BRACKETED = Regex("\\s*\\[[^\\]]*]")

/**
 * The words of [exchange]'s answer written so far, as they are said: no card
 * pointers, no markdown, no other brackets, and the sound cues the voice can
 * make ("[cười]").
 */
fun spokenWords(exchange: AgentExchange): String =
    answerParts(exchange.answer, exchange.cards.size)
        .joinToString("") {
            when (it) {
                is AnswerPart.Words -> it.text.replace(BRACKETED, "")
                is AnswerPart.Cue -> "[${it.sound}] "
                is AnswerPart.Cite -> ""
                is AnswerPart.Moment -> clockOf(it.seconds)
            }
        }
        .replace(MARKDOWN, "")
        .replace(SPACES, " ")
        .replace(SPACE_BEFORE_MARK, "$1")
        .trim()

private val MARKDOWN = Regex("[*_#`]+")
private val SPACES = Regex("\\s+")
private val SPACE_BEFORE_MARK = Regex(" ([.,!?;:])")

/** A moment as it is said and shown: 12:34, or 1:02:03. */
fun clockOf(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = s / 60 % 60
    val sec = (s % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$sec" else "$m:$sec"
}
