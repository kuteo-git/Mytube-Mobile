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

/**
 * What a question is asked over: nothing in particular, or the video being
 * watched, at the second it had reached. A video has a conversation of its
 * own, kept by the gateway per profile and video.
 */
sealed interface AgentAbout {
    data object Anything : AgentAbout

    data class Video(val id: String, val atSeconds: Int) : AgentAbout
}

/** Where the answer sends the video asked over: nowhere, or to a moment of it. */
sealed interface AgentSeek {
    data object Stay : AgentSeek

    data class To(val seconds: Int) : AgentSeek
}

/** One part of a long video, as the gateway's model or its uploader named it. */
data class VideoChapter(val startSeconds: Int, val title: String)

/** Whether a video's chapters are known, being written, or not to be had. */
enum class GuideStatus { Ready, Making, None }

/**
 * What the agent knows of a video before it is asked anything: its chapters
 * and a couple of questions worth asking about it.
 */
data class VideoGuide(
    val status: GuideStatus,
    val chapters: List<VideoChapter>,
    val questions: List<String>,
) {
    companion object {
        val Empty = VideoGuide(GuideStatus.None, emptyList(), emptyList())
    }
}

/** The chapter playing at [seconds]: the last that starts at or before it, or -1 with none. */
fun chapterAt(chapters: List<VideoChapter>, seconds: Double): Int =
    chapters.indexOfLast { it.startSeconds <= seconds }

/**
 * Where the seek bar is broken between chapters, as fractions of the video:
 * every chapter's start but the first, and none past the end. None for a
 * video whose length is not known yet.
 */
fun chapterMarks(chapters: List<VideoChapter>, durationSeconds: Double): List<Float> =
    if (durationSeconds <= 0) emptyList()
    else chapters.drop(1).map { (it.startSeconds / durationSeconds).toFloat() }.filter { it > 0f && it < 1f }

/** Where a card came from, the household's own sources first. */
enum class AgentSource { Films, Library, Channel, History, Chart, YouTube, Transcript }

/** One result: a video, from the library or YouTube, or a Plex movie or show. */
sealed interface AgentCard {
    val id: String
    val title: String

    /** Its episode in a whole series' list, worn in place of its position; 0 for a card of no list. */
    val number: Int

    data class OfVideo(
        val video: Video,
        val source: AgentSource,
        /** Where it opens: at the second a passage is said, else where it was left. */
        val start: StartAt,
        override val number: Int,
    ) : AgentCard {
        override val id: String get() = video.id
        override val title: String get() = video.title
    }

    /** A channel suggested for a topic; [videos] of the library's videos on it are theirs. */
    data class OfChannel(val channel: Channel, val videos: Int) : AgentCard {
        override val id: String get() = "channel:" + channel.id
        override val number: Int get() = 0
        override val title: String get() = channel.name
    }

    data class OfFilm(val film: FilmCard, override val number: Int) : AgentCard {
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
        /** Over a video: the one moment asked for, to go to at once. */
        val seek: AgentSeek,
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
     * A sound the voice makes, as the R1's does: one of [SOUND_CUES]. Heard,
     * never shown.
     */
    data class Cue(val sound: String) : AnswerPart

    /** A moment of the video asked over, written ⟦@754⟧: a button that goes there. */
    data class Moment(val seconds: Int) : AnswerPart
}

/** What the narration voice (VieNeu v3) can do when it reads "[cười]". */
val SOUND_CUES = listOf("cười", "thở dài", "hắng giọng")

// A cue is one of [SOUND_CUES] in square brackets, and the spaces after it;
// any other bracket is the answer's own words ("[Official MV]"). A moment is
// ⟦@seconds⟧.
private val MARK = Regex("⟦(@?)(\\d+)⟧|\\[\\s*([\\p{L} ]{1,20}?)\\s*]\\s*")

// A cue taken out before a sentence's punctuation takes the space before it too.
private val PUNCTUATION = Regex("^[.,!?…;:]")

/**
 * The sound a bracket names, or null when it is the answer's own words. A
 * model varies the cue ("[cười nhẹ]", "[Hắng giọng một cái]"), and every
 * variant is the same sound to the voice: one that begins with a cue is it.
 */
private fun cueOf(inside: String): String? {
    val said = inside.trim().lowercase().replace(Regex("\\s+"), " ")
    return SOUND_CUES.firstOrNull { said == it || said.startsWith("$it ") }
}
private val CUE_ARRIVING = Regex("\\[[\\p{L} ]{0,20}$")

/**
 * The moments an answer names, each once, in the order it names them, each
 * with the phrase that names it: the rows under the answer, a picture of each.
 */
fun answerMoments(text: String, cards: Int): List<Pair<Int, String>> {
    val parts = answerParts(text, cards)
    val out = mutableListOf<Pair<Int, String>>()
    val seen = mutableSetOf<Int>()
    parts.forEachIndexed { i, part ->
        if (part !is AnswerPart.Moment || !seen.add(part.seconds)) return@forEachIndexed
        out += part.seconds to momentLabel(parts, i)
    }
    return out
}

// Where a phrase ends: a sentence's end, or a comma, semicolon or colon,
// never the colon of "0:00" or the point of "21.000".
private val PHRASE_END = Regex("[!?…\\n;]|[.,:](?!\\d)")

// A time written out as words before the button that says it again.
private val WRITTEN_TIME = Regex("\\d{1,2}(:\\d{2}){1,2}")

// The fewest words a phrase before a moment needs to say what it is.
private const val PHRASE_WORDS = 3

// Words that join a phrase to the one before it, and words left pointing at
// the time that was taken out ("ở", "at").
private val LEADING_JOINS = setOf("và", "rồi", "còn", "hoặc", "and", "then", "or")
private val TRAILING_POINTERS = setOf("ở", "tại", "lúc", "từ", "vào", "khoảng", "at", "in", "from", "around", "on")

/**
 * The phrase naming the moment at [index]: what comes before it back to the
 * last comma or full stop (one sentence often names several); when that is
 * too short to say anything, the phrase after it ("rồi ⟦@62⟧ Manhattan
 * Project"), or both when neither says enough ("Đến đoạn ⟦@890⟧ thì căng").
 * Moments side by side share a phrase.
 */
private fun momentLabel(parts: List<AnswerPart>, index: Int): String {
    val before = StringBuilder()
    for (j in index - 1 downTo 0) {
        when (val p = parts[j]) {
            is AnswerPart.Moment -> if (before.isNotBlank()) break
            is AnswerPart.Words -> {
                val cut = PHRASE_END.findAll(p.text).lastOrNull()
                if (cut != null) {
                    before.insert(0, p.text.substring(cut.range.last + 1))
                    if (before.isNotBlank()) break
                } else {
                    before.insert(0, p.text)
                }
            }
            else -> Unit
        }
    }
    val label = tidyPhrase(before.toString())
    if (label.split(' ').count { it.isNotEmpty() } >= PHRASE_WORDS) return label
    val after = StringBuilder()
    for (j in index + 1 until parts.size) {
        val p = parts[j]
        if (p is AnswerPart.Moment) break
        if (p !is AnswerPart.Words) continue
        val cut = PHRASE_END.find(p.text)
        if (cut != null) {
            after.append(p.text.substring(0, cut.range.first))
            break
        }
        after.append(p.text)
    }
    val following = tidyPhrase(after.toString())
    if (following.split(' ').count { it.isNotEmpty() } >= PHRASE_WORDS) return following
    return tidyPhrase(before.toString() + " " + after.toString())
}

private fun tidyPhrase(raw: String): String {
    val words = raw.replace(Regex("[*_#`]+"), "").split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
    while (words.isNotEmpty() && (words.first().lowercase() in LEADING_JOINS || WRITTEN_TIME.matches(words.first()))) {
        words.removeAt(0)
    }
    while (words.isNotEmpty() && words.last().lowercase() in TRAILING_POINTERS) words.removeAt(words.lastIndex)
    val phrase = words.joinToString(" ").trim(',', ';', ':', '-', '–', ' ')
    return phrase.replaceFirstChar { it.uppercaseChar() }
}

/**
 * A line as it is shown: its sound cues are for the voice that reads it,
 * never read on screen (the quick line before an answer, "[cười] Mình tìm…").
 */
fun withoutCues(text: String): String =
    answerParts(text, cards = 0).joinToString("") { (it as? AnswerPart.Words)?.text.orEmpty() }.trim()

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
        val bracket = match.groups[3]?.value
        val cue = bracket?.let(::cueOf)
        if (bracket != null && cue == null) continue
        val end = match.range.last + 1
        if (match.range.first > at) {
            val words = whole.substring(at, match.range.first)
            val beforePunctuation = bracket != null && PUNCTUATION.containsMatchIn(whole.substring(end))
            parts += AnswerPart.Words(if (beforePunctuation) words.trimEnd() else words)
        }
        val number = match.groupValues[2]
        if (number.isNotEmpty()) {
            val n = number.toIntOrNull() ?: 0
            if (match.groupValues[1] == "@") parts += AnswerPart.Moment(n)
            else if (n in 1..cards) parts += AnswerPart.Cite(n)
        } else {
            parts += AnswerPart.Cue(cue.orEmpty())
        }
        at = end
    }
    if (at < whole.length) parts += AnswerPart.Words(whole.substring(at))
    return parts
}
