package com.mytube.app.data.remote.dto

import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentFact
import com.mytube.app.domain.model.AgentIntent
import com.mytube.app.domain.model.AgentSeek
import com.mytube.app.domain.model.GuideStatus
import com.mytube.app.domain.model.VideoChapter
import com.mytube.app.domain.model.VideoGuide
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.AgentTurn
import com.mytube.app.domain.model.Channel
import kotlinx.serialization.Serializable

/**
 * One line of `POST /api/agent/search`: an event, its [type] saying which of
 * the other fields it carries. Every field defaulted, as every DTO here is.
 */
@Serializable
data class AgentEventDto(
    val type: String = "",
    val text: String = "",
    /** answer: the next piece of a streamed answer. */
    val delta: String = "",
    /** reply: what the agent is doing, for this side to word when [text] is empty. */
    val code: String = "",
    val cards: List<AgentCardDto> = emptyList(),
    val fact: String = "",
    val name: String = "",
    val intent: String = "",
    val openId: String = "",
    val playlistTitle: String = "",
    val moreQuery: String = "",
    val fallback: Boolean = false,
    /** done, over a video: the moment asked for. Absent, nowhere. */
    val seekSeconds: Int? = null,
)

/** A video in the search page's shape, or a Plex card: one of the two is set. */
@Serializable
data class AgentCardDto(
    val source: String = "",
    val video: ExternalVideoDto? = null,
    val film: FilmCardDto? = null,
    /** The second a passage is said; omitted at zero. */
    val startSeconds: Int? = null,
    val channel: AgentChannelDto? = null,
    /** The episode it is in a series' list; omitted for any other card. */
    val number: Int = 0,
)

@Serializable
data class AgentChannelDto(
    val id: String = "",
    val name: String = "",
    val handle: String = "",
    val avatarPath: String = "",
    val subscriberCount: Long = 0,
    val subscribed: Boolean = false,
    val videos: Int = 0,
)

/** `GET /api/agent/suggestions`. */
@Serializable
data class AgentSuggestionsDto(val chips: List<String> = emptyList())

/** `POST /api/agent/hear`. */
@Serializable
data class AgentHeardDto(val text: String? = null)

@Serializable
data class AgentRequestDto(
    val question: String,
    /** The video asked over and the second it had reached; empty and 0 for neither. */
    val videoId: String = "",
    val positionSeconds: Int = 0,
)

/** GET /api/videos/{id}/chapters. */
@Serializable
data class VideoChaptersDto(
    val status: String = "",
    val chapters: List<VideoChapterDto> = emptyList(),
    val questions: List<String> = emptyList(),
)

@Serializable
data class VideoChapterDto(val startSeconds: Int = 0, val title: String = "")

fun VideoChaptersDto.toDomain(): VideoGuide = VideoGuide(
    status = when (status) {
        "ready" -> GuideStatus.Ready
        "making" -> GuideStatus.Making
        else -> GuideStatus.None
    },
    chapters = chapters.filter { it.title.isNotBlank() }.map { VideoChapter(it.startSeconds, it.title.trim()) },
    questions = questions.map { it.trim() }.filter { it.isNotEmpty() },
)

/** `GET /api/agent/conversation`. */
@Serializable
data class AgentConversationDto(val turns: List<AgentKeptTurnDto> = emptyList())

@Serializable
data class AgentKeptTurnDto(
    val question: String = "",
    val answer: String = "",
    val intent: String = "",
    val title: String = "",
    val cards: List<AgentCardDto> = emptyList(),
)

fun AgentKeptTurnDto.toDomain(): AgentTurn = AgentTurn(
    question = question,
    answer = answer,
    intent = intentOf(intent),
    playlistTitle = title,
    cards = cards.mapNotNull { it.toDomain() }.distinctBy { it.id },
)

/**
 * The events one line stands for; none for an event this app does not know,
 * since a newer gateway may send more. A cards line that says what kind of
 * answer it is gives that first, so a playlist is drawn as one from the start.
 */
fun AgentEventDto.toDomain(): List<AgentEvent> = when (type) {
    "reply" -> listOf(AgentEvent.Reply(text, intentOf(intent), playlistTitle))
    "answer" -> listOf(if (delta.isNotEmpty()) AgentEvent.AnswerPiece(delta) else AgentEvent.Answer(text))
    "cards" -> {
        val cards = AgentEvent.Cards(cards.mapNotNull { it.toDomain() }.distinctBy { it.id })
        if (intent.isEmpty()) listOf(cards) else listOf(AgentEvent.Shape(intentOf(intent), playlistTitle), cards)
    }
    "fact" -> listOfNotNull(factOf(fact, name)?.let { AgentEvent.Fact(it) })
    "done" -> listOf(
        AgentEvent.Done(
            intent = intentOf(intent),
            openId = openId,
            playlistTitle = playlistTitle,
            moreQuery = moreQuery,
            fallback = fallback,
            seek = seekSeconds?.takeIf { it >= 0 }?.let { AgentSeek.To(it) } ?: AgentSeek.Stay,
        ),
    )
    else -> emptyList()
}

fun AgentCardDto.toDomain(): AgentCard? {
    channel?.takeIf { it.id.isNotEmpty() }?.let {
        return AgentCard.OfChannel(
            Channel(
                id = it.id,
                name = it.name,
                handle = it.handle,
                avatarPath = it.avatarPath,
                subscribed = it.subscribed,
                subscriberCount = it.subscriberCount,
            ),
            videos = it.videos,
        )
    }
    film?.toDomain()?.let { return AgentCard.OfFilm(it, number) }
    val video = video ?: return null
    if (video.id.isEmpty()) return null
    val from = sourceOf(source)
    return AgentCard.OfVideo(video.toDomain(), from, startOf(from, startSeconds), number)
}

/**
 * Where a card opens, decided here once: a passage at its second, zero
 * included (the gateway leaves a zero out), any other card where it was left.
 */
internal fun startOf(source: AgentSource, seconds: Int?): StartAt =
    if (source == AgentSource.Transcript) StartAt.At(seconds ?: 0) else StartAt.Resume

private fun sourceOf(wire: String): AgentSource = when (wire) {
    "films" -> AgentSource.Films
    "library" -> AgentSource.Library
    "channel" -> AgentSource.Channel
    "history" -> AgentSource.History
    "chart" -> AgentSource.Chart
    "transcript" -> AgentSource.Transcript
    else -> AgentSource.YouTube
}

private fun factOf(code: String, name: String): AgentFact? = when (code) {
    "film_found" -> AgentFact.FilmFound(name)
    "film_missing" -> AgentFact.FilmMissing(name)
    "channel_missing" -> AgentFact.ChannelMissing(name)
    "nothing" -> AgentFact.NothingFound
    else -> null
}

private fun intentOf(wire: String): AgentIntent = when (wire) {
    "channel" -> AgentIntent.Channel
    "film" -> AgentIntent.Film
    "playlist" -> AgentIntent.Playlist
    "news" -> AgentIntent.News
    "chat" -> AgentIntent.Chat
    else -> AgentIntent.Find
}
