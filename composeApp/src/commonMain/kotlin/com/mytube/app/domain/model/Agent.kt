package com.mytube.app.domain.model

/**
 * The search agent: a question asked in somebody's own words, answered by the
 * gateway as a stream of [AgentEvent]s.
 *
 * The gateway asks a model which sources to look in, runs them, and has the
 * model choose among what was really found, so the answer arrives in pieces:
 * a quick line, the chosen cards once, the answer as it is written (citing the
 * cards by number), and an end that says what kind of question it was.
 * The gateway keeps the conversation, per profile.
 */

/** Where a card came from, the household's own sources first. */
enum class AgentSource { Films, Library, Channel, History, Chart, YouTube, Transcript }

/** One result: a video, from the library or YouTube, or a Plex movie or show. */
sealed interface AgentCard {
    val id: String
    val title: String

    data class OfVideo(
        val video: Video,
        val source: AgentSource,
        /** Where it opens: at the second a passage is said, else where it was left. */
        val start: StartAt,
    ) : AgentCard {
        override val id: String get() = video.id
        override val title: String get() = video.title
    }

    /** A channel suggested for a topic; [videos] of the library's videos on it are theirs. */
    data class OfChannel(val channel: Channel, val videos: Int) : AgentCard {
        override val id: String get() = "channel:" + channel.id
        override val title: String get() = channel.name
    }

    data class OfFilm(val film: FilmCard) : AgentCard {
        override val id: String get() = film.id
        override val title: String get() = film.title
    }
}

/**
 * What the cards cannot say on their own. Codes, worded on this side: the
 * server does not know which language this phone reads.
 */
sealed interface AgentFact {
    data class FilmFound(val name: String) : AgentFact
    data class FilmMissing(val name: String) : AgentFact
    data class ChannelMissing(val name: String) : AgentFact
    data object NothingFound : AgentFact
}

/** What kind of question it was, read from the end of the answer. */
enum class AgentIntent { Find, Channel, Film, Playlist, News, Chat }

sealed interface AgentEvent {
    /**
     * The agent's line, written before any result is known, and what kind of
     * answer follows: a playlist is drawn as one from its first song.
     */
    data class Reply(val text: String, val intent: AgentIntent, val playlistTitle: String) : AgentEvent

    /** Every card so far, merged and in order; replaces the last [Cards]. */
    data class Cards(val cards: List<AgentCard>) : AgentEvent

    /** What kind of answer the cards are, sent with them: a playlist is drawn as one. */
    data class Shape(val intent: AgentIntent, val playlistTitle: String) : AgentEvent

    /** The whole answer in words (an older gateway's news answer). */
    data class Answer(val text: String) : AgentEvent

    /**
     * The next piece of the answer as it is written. The cards it points at
     * are written ⟦n⟧, n counting the cards from 1 ([answerParts]).
     */
    data class AnswerPiece(val text: String) : AgentEvent

    data class Fact(val fact: AgentFact) : AgentEvent

    data class Done(
        val intent: AgentIntent,
        /** The card to open without being chosen; empty when nothing is that sure. */
        val openId: String,
        /** A playlist's suggested name; empty unless [intent] is a playlist. */
        val playlistTitle: String,
        /** What the plain search page is asked for, from the last card. */
        val moreQuery: String,
        /** The model did not answer in time, so the question was searched as typed. */
        val fallback: Boolean,
    ) : AgentEvent
}

/** One earlier turn of the conversation, as the gateway kept it. */
data class AgentTurn(
    val question: String,
    /** The answer in words, cards cited as in [AgentEvent.AnswerPiece]. */
    val answer: String,
    val intent: AgentIntent,
    val playlistTitle: String,
    val cards: List<AgentCard>,
)

/** A piece of an answer: words, or a pointer at a card. */
sealed interface AnswerPart {
    data class Words(val text: String) : AnswerPart

    /** The [number]th card of the answer, counted from 1. */
    data class Cite(val number: Int) : AnswerPart

    /**
     * A sound the voice makes, as the R1's does: one of [SOUND_CUES], or ""
     * for a cue it cannot make. Heard, never shown.
     */
    data class Cue(val sound: String) : AnswerPart
}

/** What the narration voice (VieNeu v3) can do when it reads "[cười]". */
val SOUND_CUES = listOf("cười", "thở dài", "hắng giọng")

// A cue is letters and spaces in square brackets, and the spaces after it.
private val MARK = Regex("⟦(\\d+)⟧|\\[\\s*([\\p{L} ]{1,20}?)\\s*]\\s*")
private val CUE_ARRIVING = Regex("\\[[\\p{L} ]{0,20}$")

/**
 * An answer cut into words and pointers at cards. A pointer at a card the
 * answer does not have is left out; one still arriving (half a marker at the
 * end) is held back rather than shown as a stray bracket.
 */
fun answerParts(text: String, cards: Int): List<AnswerPart> {
    val open = text.lastIndexOf('⟦')
    val cited = if (open > text.lastIndexOf('⟧')) text.substring(0, open) else text
    val whole = CUE_ARRIVING.find(cited)?.let { cited.substring(0, it.range.first) } ?: cited
    val parts = mutableListOf<AnswerPart>()
    var at = 0
    for (match in MARK.findAll(whole)) {
        if (match.range.first > at) parts += AnswerPart.Words(whole.substring(at, match.range.first))
        val number = match.groupValues[1]
        if (number.isNotEmpty()) {
            if (number.toInt() in 1..cards) parts += AnswerPart.Cite(number.toInt())
        } else {
            val sound = match.groupValues[2].trim().lowercase().replace(Regex("\\s+"), " ")
            parts += AnswerPart.Cue(sound.takeIf { it in SOUND_CUES }.orEmpty())
        }
        at = match.range.last + 1
    }
    if (at < whole.length) parts += AnswerPart.Words(whole.substring(at))
    return parts
}
