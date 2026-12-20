package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.basicMarquee
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.AnswerPart
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.answerParts
import com.mytube.app.ui.agent.AgentExchange
import com.mytube.app.ui.agent.AgentState
import com.mytube.app.ui.agent.ExchangeStatus
import com.mytube.app.ui.agent.clockOf
import com.mytube.app.ui.agent.MicIcon
import com.mytube.app.ui.agent.cardNumeral
import com.mytube.app.ui.agent.factText
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.awaitPlaced
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.shell.tvModal
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** What the television's agent is doing, the one line at its top. */
enum class TvAgentStatus { Idle, Listening, Hearing, Asking, NotHeard, Failed, Answered }

fun tvAgentStatus(state: AgentState): TvAgentStatus {
    val last = state.exchanges.lastOrNull()
    return when {
        state.listening -> TvAgentStatus.Listening
        state.hearing -> TvAgentStatus.Hearing
        state.notHeard -> TvAgentStatus.NotHeard
        last == null -> TvAgentStatus.Idle
        last.status == ExchangeStatus.Asking -> TvAgentStatus.Asking
        last.status == ExchangeStatus.Failed -> TvAgentStatus.Failed
        else -> TvAgentStatus.Answered
    }
}

/**
 * The search agent on the television: the whole screen, dimmed, over
 * whatever was showing, for the remote. The microphone first, the last
 * question and its answer, then the answer's cards in a row. Opened by the
 * remote's microphone (Mytube as the television's assistant) or Search on the
 * rail, both listening at once; Back closes it.
 *
 * No sampled glass on the television (charter §3): a dark ground is painted.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun TvAgentOverlay(
    state: AgentState,
    visible: Boolean,
    mediaBaseUrl: String,
    /** The id of a YouTube card being written into the library, or empty. */
    opening: String,
    /** Null where nothing can record: then no microphone is drawn. */
    onListen: (() -> Unit)?,
    onAsk: (String) -> Unit,
    /** The keyboard search, for a question better typed than said. */
    onType: () -> Unit,
    onRetry: (Int) -> Unit,
    onOpenCard: (AgentCard, List<AgentCard>) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    BackHandler(true) { onDismiss() }
    val strings = LocalStrings.current
    val status = tvAgentStatus(state)
    val last = state.exchanges.lastOrNull()
    val firstCard = remember { FocusRequester() }
    // The answer's cards arriving take focus from the microphone, so OK plays
    // the first; the microphone is one press up.
    val cardsShown = last?.takeIf { it.status == ExchangeStatus.Answered }?.cards.orEmpty()
    LaunchedEffect(last?.number, cardsShown.isNotEmpty()) {
        if (cardsShown.isNotEmpty()) {
            awaitPlaced()
            runCatching { firstCard.requestFocus() }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Tokens.bg.copy(alpha = GROUND_ALPHA))
            .tvModal(visible),
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            StatusRow(status, last, strings, onListen, onType)
            // The cards keep their size and the words give way: measured on the
            // Chromecast, a four-line answer pushed the cards' titles off the
            // bottom of the screen.
            if (last != null) Exchange(last, strings, Modifier.weight(1f, fill = false))
            when {
                status == TvAgentStatus.Failed && last != null ->
                    GlassButton(label = strings.tryAgain, onClick = { onRetry(last.number) }, modifier = Modifier.padding(start = FOCUS_MAX_OUTSET))
                cardsShown.isNotEmpty() -> CardRow(last!!, mediaBaseUrl, opening, strings, firstCard, onOpenCard)
                last == null && state.chips.isNotEmpty() -> Chips(state.chips, onAsk)
            }
        }
    }
}

@Composable
private fun StatusRow(status: TvAgentStatus, last: AgentExchange?, strings: Strings, onListen: (() -> Unit)?, onType: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = FOCUS_MAX_OUTSET)) {
        if (onListen != null) {
            val listening = status == TvAgentStatus.Listening
            Box(
                Modifier
                    .size(MIC_SIZE)
                    .pressableGlassControl(CircleShape, onClick = onListen),
                contentAlignment = Alignment.Center,
            ) {
                if (listening) Box(Modifier.size(MIC_SIZE).background(Tokens.brand, CircleShape))
                Icon(MicIcon, strings.voiceSearch, tint = Tokens.text, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(Space.lg))
        }
        val line = when (status) {
            TvAgentStatus.Idle -> strings.tvAgentHint
            TvAgentStatus.Listening -> strings.agentListening
            TvAgentStatus.Hearing -> strings.tvAgentHearing
            TvAgentStatus.NotHeard -> strings.tvAgentNotHeard
            TvAgentStatus.Asking -> last?.reply?.ifEmpty { null } ?: strings.agentThinking
            TvAgentStatus.Failed -> strings.agentFailed
            TvAgentStatus.Answered -> ""
        }
        if (status == TvAgentStatus.Hearing || status == TvAgentStatus.Asking) {
            CircularProgressIndicator(color = Tokens.text2, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(Space.md))
        }
        Text(
            line,
            color = Tokens.text2,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(Space.lg))
        GlassButton(label = strings.tvAgentType, onClick = onType)
    }
}

/** The last question, and its answer as it arrives, the cards' numbers in the link colour. */
@Composable
private fun Exchange(exchange: AgentExchange, strings: Strings, modifier: Modifier) {
    Column(modifier.padding(start = FOCUS_MAX_OUTSET).widthIn(max = 1100.dp), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text("“${exchange.question}”", color = Tokens.text2, fontSize = 20.sp, lineHeight = 26.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val answer = buildAnnotatedString {
            answerParts(exchange.answer, exchange.cards.size).forEach { part ->
                when (part) {
                    is AnswerPart.Words -> append(part.text)
                    is AnswerPart.Cite -> withStyle(SpanStyle(color = Tokens.link, fontWeight = FontWeight.SemiBold)) {
                        append(cardNumeral(part.number))
                    }
                    // Heard, never shown.
                    is AnswerPart.Cue -> Unit
                    is AnswerPart.Moment -> append(clockOf(part.seconds))
                }
            }
        }
        // Over cards, one line that travels when it is longer than the screen,
        // as the phone's miniplayer title does: three lines and an ellipsis
        // cut the answer short over the cards. Faster than the default so it
        // keeps near the voice reading it (about 15 letters a second). With
        // nothing under it (the weather, a light at home) it is shown whole.
        if (answer.isNotEmpty()) {
            val travels = answerTravels(exchange)
            Text(
                answer,
                color = Tokens.text,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                maxLines = if (travels) 1 else Int.MAX_VALUE,
                modifier = if (!travels) Modifier else Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = ANSWER_MARQUEE_DELAY_MILLIS,
                    repeatDelayMillis = ANSWER_MARQUEE_DELAY_MILLIS,
                    velocity = ANSWER_MARQUEE_VELOCITY,
                ),
            )
        }
        exchange.facts.forEach { fact ->
            Text(factText(fact, strings), color = Tokens.text, fontSize = 22.sp, lineHeight = 30.sp)
        }
    }
}

@Composable
private fun CardRow(
    exchange: AgentExchange,
    mediaBaseUrl: String,
    opening: String,
    strings: Strings,
    firstCard: FocusRequester,
    onOpenCard: (AgentCard, List<AgentCard>) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = FOCUS_MAX_OUTSET),
        horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
    ) {
        itemsIndexed(exchange.cards, key = { _, card -> card.id }) { index, card ->
            val modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier
            val open = { onOpenCard(card, exchange.cards) }
            Box {
                when (card) {
                    is AgentCard.OfVideo -> TvVideoCard(
                        video = card.video,
                        mediaBaseUrl = mediaBaseUrl,
                        strings = strings,
                        onClick = open,
                        withMeta = true,
                        opening = opening.isNotEmpty() && opening == card.video.id,
                        menu = emptyList(),
                        rank = NO_RANK,
                        modifier = modifier,
                    )
                    is AgentCard.OfFilm -> TvPosterCard(
                        card = card.film,
                        mediaBaseUrl = mediaBaseUrl,
                        strings = strings,
                        onClick = open,
                        width = POSTER_WIDTH,
                        modifier = modifier,
                    )
                    is AgentCard.OfChannel -> TvCard(
                        thumbnail = imageModel(mediaBaseUrl, card.channel.avatarPath),
                        title = card.channel.name,
                        channel = strings.agentChannelVideos(card.videos),
                        meta = "",
                        durationSeconds = 0,
                        watchedFraction = 0.0,
                        opening = false,
                        onClick = open,
                        menu = emptyList(),
                        withMeta = true,
                        modifier = modifier,
                        width = TV_CARD_WIDTH,
                    )
                }
                if (exchange.cites) NumberBadge(index + 1)
            }
        }
    }
}

/** The answer is one travelling line only when cards sit under it; alone it is shown whole. */
internal fun answerTravels(exchange: AgentExchange): Boolean = exchange.cards.isNotEmpty()

/** A card's number in its corner, matching the answer's pointer at it. */
@Composable
private fun BoxScope.NumberBadge(number: Int) {
    Text(
        number.toString(),
        color = Tokens.text,
        fontSize = 16.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp)
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

/** Things to ask, before anything has been: each a button, for a household without a voice to spare. */
@Composable
private fun Chips(chips: List<String>, onAsk: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = FOCUS_MAX_OUTSET),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        itemsIndexed(chips, key = { _, chip -> chip }) { _, chip ->
            GlassButton(label = chip, onClick = { onAsk(chip) })
        }
    }
}

private const val GROUND_ALPHA = 0.94f
private val MIC_SIZE = 56.dp
private val POSTER_WIDTH = 148.dp

@Composable
private fun preview(state: AgentState, vietnamese: Boolean = false) = MytubeTheme {
    CompositionLocalProvider(
        LocalTelevision provides true,
        LocalStrings provides if (vietnamese) VietnameseStrings else LocalStrings.current,
    ) {
        Box(Modifier.fillMaxSize().background(Tokens.bg)) {
            TvAgentOverlay(
                state = state,
                visible = true,
                mediaBaseUrl = "",
                opening = "",
                onListen = {},
                onAsk = {},
                onType = {},
                onRetry = {},
                onOpenCard = { _, _ -> },
                onDismiss = {},
            )
        }
    }
}

private fun previewCard(id: String, title: String) = AgentCard.OfVideo(
    video = Video(
        id = id,
        title = title,
        channel = Channel(id = "c", name = "Bolero Channel", handle = "", avatarPath = ""),
        durationSeconds = 312,
        viewCount = 120_000,
        publishedAt = "2026-10-01T08:00:00Z",
        thumbnailPath = "",
        sourceUrl = "",
        inLibrary = true,
    ),
    source = AgentSource.Library,
    start = StartAt.Resume,
)

private val answered = AgentState(
    exchanges = listOf(
        AgentExchange(
            number = 1,
            question = "bolero hay nhất",
            answer = "Đây là mấy bài bolero được nghe nhiều nhất ⟦1⟧ ⟦2⟧.",
            cards = listOf(previewCard("a", "Đắp mộ cuộc tình"), previewCard("b", "Sầu tím thiệp hồng")),
            status = ExchangeStatus.Answered,
        ),
    ),
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvAgentIdlePreview() = preview(AgentState(chips = listOf("Bolero hay nhất", "Tin tức hôm nay")))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvAgentListeningPreview() = preview(AgentState(listening = true))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvAgentAnsweredPreview() = preview(answered)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvAgentFailedPreview() = preview(
    AgentState(exchanges = listOf(AgentExchange(number = 1, question = "bolero", status = ExchangeStatus.Failed))),
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvAgentVietnamesePreview() = preview(AgentState(notHeard = true), vietnamese = true)

private const val ANSWER_MARQUEE_DELAY_MILLIS = 1_500
private val ANSWER_MARQUEE_VELOCITY = 120.dp
