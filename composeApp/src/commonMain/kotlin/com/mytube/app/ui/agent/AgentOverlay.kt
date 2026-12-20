package com.mytube.app.ui.agent

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentFact
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.AnswerPart
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.answerMoments
import com.mytube.app.domain.model.answerParts
import com.mytube.app.ui.home.ChipStrip
import com.mytube.app.ui.home.DurationBadge
import com.mytube.app.ui.home.OpeningOverlay
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.WatchedBar
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.home.formatDuration
import com.mytube.app.ui.home.formatRelative
import com.mytube.app.ui.home.formatViews
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.BackdropRecordings
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.GlassTextField
import com.mytube.app.ui.shell.LocalBackdrop
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.pressableCard
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.CloseIcon
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Over a video: a moment an answer names goes there, and its row shows a
 * still of it.
 */
class MomentActions(
    val onMoment: (seconds: Int) -> Unit,
    val still: @Composable (seconds: Int, modifier: Modifier) -> Unit,
)

/** What the overlay can be asked to do; one object so the call site stays readable. */
class AgentActions(
    val onInput: (TextFieldValue) -> Unit,
    val onSend: () -> Unit,
    val onAsk: (String) -> Unit,
    val onRetry: (Int) -> Unit,
    /** A card, with the answer it was among. */
    val onOpenCard: (AgentCard, List<AgentCard>) -> Unit,
    val onPlayAll: (List<AgentCard>) -> Unit,
    val onSave: (Int) -> Unit,
    val onSeeMore: (String) -> Unit,
    val onOpenVideo: (Video) -> Unit,
    val onDismiss: () -> Unit,
)

/**
 * The search agent, over whatever page is showing.
 *
 * Not a sheet: the whole screen frosts, the page still there under it, and
 * the conversation sits on the frost at the bottom, over the chips and the
 * field, the newest answer last, as a chat reads. Drawn from `App.kt` with
 * the sheets, so the frost samples the page and no recording holds it.
 * The X at the top right, a tap above the conversation, a pull down past
 * its start, or Back puts
 * it away; the conversation stays.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun BoxScope.AgentOverlay(
    state: AgentState,
    visible: Boolean,
    backdrop: LayerBackdrop?,
    mediaBaseUrl: String,
    /** Counts the taps that opened it: each one puts the cursor in the field. */
    focusRequest: Int,
    /** The hour now, 0–23, for the chips before the gateway's arrive. */
    hour: Int,
    /** The id of a card being opened, or empty. */
    opening: String,
    actions: AgentActions,
) {
    val focusManager = LocalFocusManager.current
    // The keyboard goes with the overlay: a field no longer drawn keeps focus.
    LaunchedEffect(visible) { if (!visible) focusManager.clearFocus() }
    // Through a transition state, so the fade plays both ways (see GlassSheet).
    // Composed already visible (a Preview), it shows at once.
    val shown = remember { MutableTransitionState(visible) }
    shown.targetState = visible
    if (!shown.targetState && !shown.currentState) return
    BackHandler(visible) { actions.onDismiss() }

    AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.matchParentSize()) {
        Box(Modifier.fillMaxSize()) {
            Frost(backdrop, Modifier.matchParentSize())
            val strings = LocalStrings.current
            val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                // The conversation runs to the top of the screen, under the X
                // and fading out under the status bar, rather than ending at a
                // hard edge below the X.
                Conversation(state, mediaBaseUrl, opening, actions, moments = null, topFade = statusBar, Modifier.weight(1f))
                // Painted chips, not sampled: under them is the frost, and
                // a chip sampling the page would show it sharp through a hole.
                CompositionLocalProvider(LocalBackdrop provides null) {
                    ChipStrip(
                        chips = state.chips.ifEmpty { strings.agentSuggestions(hour) }.distinct(),
                        selected = NO_CHIP,
                        onSelect = actions.onAsk,
                        key = { it },
                        label = { it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                InputRow(state, focusRequest, strings.agentHint, actions)
            }
        }
    }
}

/** The page under the overlay, blurred and darkened; a plain wash where nothing samples it. */
@Composable
internal fun Frost(backdrop: LayerBackdrop?, modifier: Modifier) {
    if (backdrop == null) {
        Box(modifier.background(Tokens.bg.copy(alpha = FROST_WASH)))
        return
    }
    Box(
        modifier.drawBackdrop(
            backdrop = backdrop,
            highlight = { null },
            shape = { RectangleShape },
            effects = {
                vibrancy()
                blur(FROST_BLUR.toPx())
            },
            onDrawSurface = { with(BackdropRecordings) { follow() }; drawRect(Tokens.bg.copy(alpha = FROST_TINT)) },
        ),
    )
}

/**
 * The answers, oldest first, resting on the chips. A new question, and each
 * piece of its answer as it lands, brings the newest exchange's top into
 * view: the start of a long answer, or the whole of a short one.
 */
@Composable
internal fun Conversation(
    state: AgentState,
    mediaBaseUrl: String,
    opening: String,
    actions: AgentActions,
    /** Over a video, what its moments do; null elsewhere. */
    moments: MomentActions?,
    topFade: Dp,
    modifier: Modifier,
) {
    val strings = LocalStrings.current
    val list = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val hideKeyboard = remember(focusManager) { hideKeyboardOnScroll { focusManager.clearFocus() } }
    // Laid out from the bottom (`reverseLayout`), the newest first: the list
    // rests on its end, as a chat does. An answer being written grows upward
    // from there with no scrolling at all, the conversation read when the
    // overlay opens is shown at its end, and the keyboard rising keeps the
    // end above the field. It used to follow the newest answer's top with an
    // animation restarted on every piece: the cards went on under the chips,
    // and the restarts were the stutter while it streamed.
    val newest = state.exchanges.lastOrNull()?.number
    // A new question is the end again, even after scrolling up to read.
    LaunchedEffect(newest) { if (newest != null) list.scrollToItem(0) }
    // Over a video the answer is what is read, not its row of moments: a
    // finished answer longer than the list rests on its beginning, once, as
    // it finishes or when the panel opens on it. Resting on the end put the
    // moments in sight and the summary up out of it.
    val finished = state.exchanges.lastOrNull()?.takeIf { it.status != ExchangeStatus.Asking }?.number
    if (moments != null) {
        LaunchedEffect(finished) {
            if (finished == null) return@LaunchedEffect
            withFrameNanos {}
            val info = list.layoutInfo
            val newestRow = info.visibleItemsInfo.firstOrNull { it.index == 0 } ?: return@LaunchedEffect
            val room = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
            val over = newestRow.size - room
            if (over > 0) list.scrollToItem(0, over)
        }
    }
    val dismiss by rememberUpdatedState(actions.onDismiss)
    val pullToClose = rememberPullToClose(LocalDensity.current.run { PULL_TO_CLOSE.toPx() }) { dismiss() }
    LazyColumn(
        modifier
            .fillMaxWidth()
            .nestedScroll(pullToClose)
            .nestedScroll(hideKeyboard)
            .fadingTop(topFade)
            .pointerInput(Unit) {
                // focus-guard: a tap on the empty frost closes the overlay; Back does the same from a key.
                detectTapGestures { tap -> if (tap.y < contentTop(list)) dismiss() }
            },
        state = list,
        // The list's start clears the status bar.
        contentPadding = PaddingValues(top = topFade + Space.xs),
        reverseLayout = true,
        verticalArrangement = Arrangement.Bottom,
    ) {
        // Newest first: the list is laid out from the bottom.
        items(state.exchanges.asReversed(), key = { it.number }) { exchange ->
            ExchangeView(
                exchange = exchange,
                save = state.save,
                mediaBaseUrl = mediaBaseUrl,
                opening = opening,
                actions = actions,
                moments = moments,
            )
        }
        if (state.exchanges.isEmpty() && state.resume.isNotEmpty()) {
            items(state.resume.asReversed(), key = { "resume-${it.id}" }) { video ->
                SmallRow(
                    video.thumbnailPath,
                    video.title,
                    listOf(video.channel.name),
                    mediaBaseUrl,
                    opening = false,
                    durationSeconds = video.durationSeconds,
                    watched = video.watchedFraction,
                    number = 0,
                ) {
                    actions.onOpenVideo(video)
                }
            }
            item(key = "resume") {
                Text(
                    strings.agentResume,
                    color = Tokens.text2,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.sm),
                )
            }
        }
    }
}

/** A finger dragging the conversation up or down puts the keyboard away. */
private fun hideKeyboardOnScroll(hide: () -> Unit) = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y != 0f) hide()
        return Offset.Zero
    }
}

/** What scrolls under the status bar fades out there instead of being cut. */
private fun Modifier.fadingTop(height: Dp): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val bar = height.toPx()
        if (bar > 0f) {
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = bar * 0.7f, endY = bar + TOP_FADE.toPx()),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/**
 * Where the conversation's top row starts, or 0 once it is fuller than the
 * list. Rows rest on the bottom, so with every row in sight the top is the
 * height they leave free; read from sizes alone, whichever way the list runs.
 */
private fun contentTop(list: LazyListState): Float {
    val info = list.layoutInfo
    val rows = info.visibleItemsInfo
    if (rows.isEmpty()) return Float.MAX_VALUE
    if (rows.size < info.totalItemsCount) return 0f
    return (info.viewportSize.height - rows.sumOf { it.size }).toFloat().coerceAtLeast(0f)
}

/**
 * A pull down that the list has no more to scroll for, carried far enough or
 * let go with a flick, closes the overlay.
 */
@Composable
private fun rememberPullToClose(distance: Float, onClose: () -> Unit): NestedScrollConnection {
    val close by rememberUpdatedState(onClose)
    return remember(distance) {
        object : NestedScrollConnection {
            var pulled = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                pulled = if (available.y > 0f) pulled + available.y else 0f
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val closes = pulled >= distance || (pulled > 0f && available.y > CLOSING_FLING)
                pulled = 0f
                if (closes) close()
                return Velocity.Zero
            }
        }
    }
}

@Composable
private fun ExchangeView(
    exchange: AgentExchange,
    save: PlaylistSave,
    mediaBaseUrl: String,
    opening: String,
    actions: AgentActions,
    moments: MomentActions?,
) {
    val strings = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(bottom = Space.lg)) {
        // The question, on the right, as a message one sent.
        Box(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm), contentAlignment = Alignment.CenterEnd) {
            Text(
                exchange.question,
                color = Tokens.text,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Tokens.surfaceHover)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
        // The quick line is what the agent is doing, grey, until the answer
        // written from what it found takes its place.
        if (exchange.answer.isEmpty() && exchange.reply.isNotEmpty()) Line(exchange.reply, Tokens.text2, 15.sp)
        if (exchange.answer.isNotEmpty()) AnswerText(exchange, moments) { card -> actions.onOpenCard(card, exchange.cards) }
        // The moments it named, a still of each, once the answer is whole.
        if (moments != null && exchange.status == ExchangeStatus.Answered) {
            answerMoments(exchange.answer, exchange.cards.size).forEach { (seconds, line) ->
                MomentRow(seconds, line, moments)
            }
        }
        exchange.facts.forEach { Line(factText(it, strings), Tokens.text2, 13.sp) }
        if (exchange.fallback) Line(strings.agentFallback, Tokens.text2, 12.sp)

        when (exchange.status) {
            ExchangeStatus.Asking -> if (exchange.cards.isEmpty()) Thinking(strings.agentThinking)
            ExchangeStatus.Failed -> {
                Line(strings.agentFailed, Tokens.text2, 14.sp)
                GlassButton(
                    strings.tryAgain,
                    { actions.onRetry(exchange.number) },
                    modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
                )
            }
            ExchangeStatus.Answered -> Unit
        }

        if (exchange.isPlaylist) {
            PlaylistDraft(exchange, save, mediaBaseUrl, opening, actions)
        } else if (exchange.cards.isNotEmpty()) {
            CardPager(exchange, mediaBaseUrl, opening, actions)
        }
    }
}

@Composable
private fun Line(text: String, color: Color, size: TextUnit) {
    Text(
        text,
        color = color,
        fontSize = size,
        lineHeight = size * 1.4f,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = 4.dp),
    )
}

/**
 * The answer, each card it points at a number that opens that card, and
 * over a video each moment it names a time that goes there.
 */
@Composable
private fun AnswerText(exchange: AgentExchange, moments: MomentActions?, onCite: (AgentCard) -> Unit) {
    val tick = rememberSelectionTick()
    val citeStyle = TextLinkStyles(SpanStyle(color = Tokens.link, fontWeight = FontWeight.SemiBold))
    val momentStyle = TextLinkStyles(SpanStyle(color = Tokens.link, fontWeight = FontWeight.SemiBold, background = Tokens.surfaceHover))
    val text = buildAnnotatedString {
        answerParts(exchange.answer, exchange.cards.size).forEach { part ->
            when (part) {
                is AnswerPart.Words -> append(part.text)
                is AnswerPart.Cite -> {
                    val card = exchange.cards[part.number - 1]
                    val link = LinkAnnotation.Clickable("cite-${part.number}", citeStyle) {
                        tick()
                        onCite(card)
                    }
                    withLink(link) { append(cardNumeral(part.number)) }
                }
                // Heard on the TV, never shown.
                is AnswerPart.Cue -> Unit
                is AnswerPart.Moment -> if (moments == null) {
                    append(clockOf(part.seconds))
                } else {
                    val link = LinkAnnotation.Clickable("moment-${part.seconds}-$length", momentStyle) {
                        tick()
                        moments.onMoment(part.seconds)
                    }
                    withLink(link) { append("\u2009▶ ${clockOf(part.seconds)}\u2009") }
                }
            }
        }
    }
    Text(
        text,
        color = Tokens.text,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = 4.dp),
    )
}

/** A moment an answer named: a still of it, its time, and what the answer said of it. */
@Composable
private fun MomentRow(seconds: Int, line: String, moments: MomentActions) {
    val tick = rememberSelectionTick()
    Row(
        Modifier
            .fillMaxWidth()
            .pressableCard(onLongClick = null, onClick = {
                tick()
                moments.onMoment(seconds)
            })
            .padding(horizontal = Space.lg, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(MOMENT_STILL_WIDTH).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(Tokens.surfaceHover)) {
            moments.still(seconds, Modifier.matchParentSize())
            Text(
                clockOf(seconds),
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
        Spacer(Modifier.width(Space.md))
        Text(
            line.ifEmpty { clockOf(seconds) },
            color = Tokens.text,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A card's number in its corner, matching the answer's pointer at it. */
@Composable
private fun BoxScope.NumberBadge(number: Int) {
    Text(
        number.toString(),
        color = Tokens.text,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
private fun Thinking(label: String) {
    Row(Modifier.padding(horizontal = Space.lg, vertical = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(16.dp), color = Tokens.text2, strokeWidth = 2.dp)
        Spacer(Modifier.width(Space.sm))
        Text(label, color = Tokens.text2, fontSize = 14.sp, lineHeight = 18.sp)
    }
}

/** The answer's cards, large, the next one showing at the edge; See more last. */
@Composable
private fun CardPager(exchange: AgentExchange, mediaBaseUrl: String, opening: String, actions: AgentActions) {
    val strings = LocalStrings.current
    val more = exchange.moreQuery.isNotEmpty() && exchange.status == ExchangeStatus.Answered
    val pages = exchange.cards.size + if (more) 1 else 0
    val pager = rememberPagerState { pages }
    HorizontalPager(
        state = pager,
        // Smaller than the width: a full-width card filled half the screen.
        pageSize = CARD_PAGE_SIZE,
        // The margin inside the pager, so a card runs to the glass's edge as
        // it is swiped, and the next one shows beyond the current.
        contentPadding = PaddingValues(horizontal = Space.lg),
        pageSpacing = Space.md,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
    ) { page ->
        val card = exchange.cards.getOrNull(page)
        if (card == null) {
            SeeMore(strings.agentSeeMore) { actions.onSeeMore(exchange.moreQuery) }
        } else {
            BigCard(card, mediaBaseUrl, opening = card.id == opening, number = if (exchange.cites) page + 1 else 0, strings) {
                actions.onOpenCard(card, exchange.cards)
            }
        }
    }
}

@Composable
private fun BigCard(card: AgentCard, mediaBaseUrl: String, opening: Boolean, number: Int, strings: Strings, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().pressableCard(onLongClick = null, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(CARD_RADIUS))
                .background(Tokens.surface),
            contentAlignment = Alignment.Center,
        ) {
            when (card) {
                is AgentCard.OfVideo -> {
                    AsyncImage(
                        model = imageModel(mediaBaseUrl, card.video.thumbnailPath),
                        contentDescription = card.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (card.video.durationSeconds > 0) DurationBadge(card.video.durationSeconds)
                    if (card.video.watchedFraction > 0.01) WatchedBar(card.video.watchedFraction)
                }
                // A channel's face, round, in the middle.
                is AgentCard.OfChannel -> AsyncImage(
                    model = imageModel(mediaBaseUrl, card.channel.avatarPath),
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxHeight(0.7f).aspectRatio(1f).clip(CircleShape),
                )
                // A poster is upright: shown whole in the middle, not cropped
                // to a strip of it.
                is AgentCard.OfFilm -> AsyncImage(
                    model = imageModel(mediaBaseUrl, card.film.posterPath),
                    contentDescription = card.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxHeight().aspectRatio(2f / 3f),
                )
            }
            if (number > 0) NumberBadge(number)
            if (opening) OpeningOverlay()
        }
        Spacer(Modifier.height(Space.sm))
        Text(
            card.title,
            color = Tokens.text,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        MetaLine(cardMeta(card, strings, Clock.System.now()), 13.sp, 18.sp)
    }
}

/** A card's grey line. The first part (a channel's name) gives way, so a long name never cuts off the views or when the video came out. */
@Composable
private fun MetaLine(parts: List<String>, size: TextUnit, lineHeight: TextUnit) {
    Row {
        parts.forEachIndexed { index, part ->
            Text(
                if (index == 0) part else " · $part",
                color = Tokens.text2,
                fontSize = size,
                lineHeight = lineHeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (index == 0) Modifier.weight(1f, fill = false) else Modifier,
            )
        }
    }
}

@Composable
private fun SeeMore(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .pressableCard(onLongClick = null, onClick = onClick)
            .clip(RoundedCornerShape(CARD_RADIUS))
            .background(Tokens.surface),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Tokens.text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    }
}

/** A playlist answer: its name, Play all and Save, and the songs in order. */
@Composable
private fun PlaylistDraft(
    exchange: AgentExchange,
    save: PlaylistSave,
    mediaBaseUrl: String,
    opening: String,
    actions: AgentActions,
) {
    val strings = LocalStrings.current
    val mine = save.numberOrZero() == exchange.number
    Text(
        exchange.playlistTitle.ifEmpty { exchange.question },
        color = Tokens.text,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.sm),
    )
    Text(
        strings.agentCount(exchange.cards.size),
        color = Tokens.text2,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(horizontal = Space.lg),
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        // The songs still arriving: playing or saving now would take half the list.
        val whole = exchange.status == ExchangeStatus.Answered
        GlassButton(strings.agentPlayAll, { actions.onPlayAll(exchange.cards) }, primary = true, enabled = whole)
        val saved = mine && save is PlaylistSave.Saved
        GlassButton(
            if (saved) strings.agentSaved((save as PlaylistSave.Saved).title) else strings.agentSave,
            { actions.onSave(exchange.number) },
            enabled = whole && !saved,
            loading = mine && save is PlaylistSave.Saving,
        )
    }
    if (mine && save is PlaylistSave.Failed) Line(strings.agentSaveFailed, Tokens.text2, 13.sp)
    val now = Clock.System.now()
    exchange.cards.forEachIndexed { index, card ->
        val picture = when (card) {
            is AgentCard.OfVideo -> card.video.thumbnailPath
            is AgentCard.OfFilm -> card.film.posterPath
            is AgentCard.OfChannel -> card.channel.avatarPath
        }
        val video = (card as? AgentCard.OfVideo)?.video
        SmallRow(
            picture,
            card.title,
            cardMeta(card, strings, now),
            mediaBaseUrl,
            opening = card.id == opening,
            durationSeconds = video?.durationSeconds ?: 0,
            watched = video?.watchedFraction ?: 0.0,
            number = if (exchange.cites) index + 1 else 0,
        ) {
            actions.onOpenCard(card, exchange.cards)
        }
    }
}

@Composable
private fun SmallRow(
    picture: String,
    title: String,
    meta: List<String>,
    mediaBaseUrl: String,
    opening: Boolean,
    durationSeconds: Int,
    watched: Double,
    number: Int,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressableCard(onLongClick = null, onClick = onClick)
            .padding(horizontal = Space.lg, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(112.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Tokens.surface),
        ) {
            AsyncImage(
                model = imageModel(mediaBaseUrl, picture),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (durationSeconds > 0) DurationBadge(durationSeconds)
            if (watched > 0.01) WatchedBar(watched)
            if (number > 0) NumberBadge(number)
            if (opening) OpeningOverlay()
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(title, color = Tokens.text, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            MetaLine(meta, 12.sp, 16.sp)
        }
    }
}

@Composable
internal fun InputRow(state: AgentState, focusRequest: Int, hint: String, actions: AgentActions) {
    val strings = LocalStrings.current
    val focus = remember { FocusRequester() }
    // Once per tap on the search button, never on being composed again.
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            withFrameNanos { }
            runCatching { focus.requestFocus() }
        }
    }
    Row(
        // No room on top: the chips' own bloom room is the gap above the
        // field, as it is the gap below the list.
        Modifier.fillMaxWidth().padding(start = Space.md, end = Space.md, bottom = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassTextField(
            value = state.input,
            onValueChange = actions.onInput,
            placeholder = when {
                state.listening -> strings.agentListening
                state.micRefused -> strings.agentMicRefused
                else -> hint
            },
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { actions.onSend() }),
            focusRequester = focus,
            onClear = { actions.onInput(TextFieldValue("")) },
            clearLabel = strings.clear,
        )
        // Send once something is typed, else the way out, where the eye
        // already is: nothing sits over the conversation's top. Speaking is
        // the search button held.
        Spacer(Modifier.width(Space.sm))
        if (state.input.text.isNotBlank() && !state.listening) {
            RoundButton(SendIcon, strings.agentSend, lit = true, onClick = actions.onSend)
        } else {
            RoundButton(CloseIcon, strings.close, lit = false, onClick = actions.onDismiss)
        }
    }
}

@Composable
private fun RoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    lit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(ROUND_BUTTON)
            .pressable(onClick = onClick)
            .clip(CircleShape)
            .background(if (lit) Tokens.invertBg else Tokens.surfaceHover),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (lit) Tokens.bg else Tokens.text, modifier = Modifier.size(22.dp))
    }
}

private fun PlaylistSave.numberOrZero(): Int = when (this) {
    PlaylistSave.Idle -> 0
    is PlaylistSave.Saving -> number
    is PlaylistSave.Saved -> number
    is PlaylistSave.Failed -> number
}

/** A fact, in this phone's words. */
fun factText(fact: AgentFact, strings: Strings): String = when (fact) {
    is AgentFact.FilmFound -> strings.agentFilmFound(fact.name)
    is AgentFact.FilmMissing -> strings.agentFilmMissing(fact.name)
    is AgentFact.ChannelMissing -> strings.agentChannelMissing(fact.name)
    AgentFact.NothingFound -> strings.agentNothing
}

/** The grey line under a card, in parts: who made it, its views, when it came out, and where it came from when that is not YouTube. */
fun cardMeta(card: AgentCard, strings: Strings, now: Instant): List<String> = when (card) {
    is AgentCard.OfChannel -> listOfNotNull(
        strings.agentChannel,
        "${formatCount(card.channel.subscriberCount, strings)} ${strings.subscribers}".takeIf { card.channel.subscriberCount > 0 },
        strings.agentChannelVideos(card.videos).takeIf { card.videos > 0 },
    )
    is AgentCard.OfFilm -> listOfNotNull(
        strings.agentFilm,
        card.film.year.takeIf { it > 0 }?.toString(),
        (card.film as? FilmCard.Episode)?.let { "S${it.season} E${it.number}" },
    )
    is AgentCard.OfVideo -> listOfNotNull(
        card.video.channel.name.ifEmpty { null },
        formatViews(card.video.viewCount, strings).takeIf { card.video.viewCount > 0 },
        formatRelative(card.video.publishedAt, strings, now).takeIf { card.video.hasPublishedDate && it.isNotEmpty() },
        when (card.source) {
            AgentSource.Library, AgentSource.Channel -> strings.agentFromLibrary.takeIf { card.video.inLibrary }
            AgentSource.History -> strings.agentFromHistory
            AgentSource.Chart -> strings.agentFromChart
            AgentSource.Transcript -> (card.start as? StartAt.At)?.let { strings.agentSaysAt(formatDuration(it.seconds)) }
            AgentSource.Films, AgentSource.YouTube -> null
        },
    )
}

/** No chip is lit: they are things to ask, not a choice being made. */
internal const val NO_CHIP = ""

/** How far a pull down past the conversation's start closes the overlay. */
private val PULL_TO_CLOSE = 96.dp

/** A flick down this fast closes it from any distance, px/s. */
private const val CLOSING_FLING = 1200f

/** The frost: blurred well past the bars' glass, since nothing on it is meant to be read but the overlay's own. */
private val FROST_BLUR = 24.dp
private const val FROST_TINT = 0.62f

/** With nothing to sample: nearly the page's own colour. */
private const val FROST_WASH = 0.94f

/** How far below the status bar the conversation is fully drawn again. */
private val TOP_FADE = 16.dp

/** A big card is this much of the pager's width. */
private const val CARD_WIDTH_FRACTION = 0.68f
private val CARD_PAGE_SIZE = object : PageSize {
    override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int =
        (availableSpace * CARD_WIDTH_FRACTION).toInt()
}
private val CARD_RADIUS = 14.dp
private val ROUND_BUTTON = 48.dp

/** A moment row's still, beside what the answer said of it. */
private val MOMENT_STILL_WIDTH = 96.dp

private val PreviewActions = AgentActions(
    onInput = {}, onSend = {}, onAsk = {}, onRetry = {},
    onOpenCard = { _, _ -> }, onPlayAll = {}, onSave = {}, onSeeMore = {}, onOpenVideo = {},
    onDismiss = {},
)

private fun previewVideo(id: String, title: String) = Video(
    id = id,
    title = title,
    channel = com.mytube.app.domain.model.Channel(id = "", name = "Chill Lofi", handle = "", avatarPath = ""),
    durationSeconds = 215,
    viewCount = 1_200_000,
    publishedAt = "",
    thumbnailPath = "",
)

private val PreviewCards = listOf(
    AgentCard.OfVideo(previewVideo("a", "Nhạc mưa êm dịu cho buổi tối"), AgentSource.Library, StartAt.Resume),
    AgentCard.OfVideo(previewVideo("b", "Lofi piano khi trời mưa"), AgentSource.Transcript, StartAt.At(754)),
)

@Composable
private fun AgentOverlayPreview(state: AgentState) {
    com.mytube.app.ui.theme.MytubeTheme {
        Box(Modifier.fillMaxSize()) {
            AgentOverlay(state, visible = true, backdrop = null, mediaBaseUrl = "", focusRequest = 0, hour = 20, opening = "", actions = PreviewActions)
        }
    }
}

/** Opened, nothing asked yet: things to ask, and what was being watched. */
@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable
private fun AgentOverlayEmptyPreview() = AgentOverlayPreview(
    AgentState(resume = listOf(previewVideo("r", "Review iPhone Air sau 1 năm").copy(watchedFraction = 0.4))),
)

@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable
private fun AgentOverlayAskingPreview() = AgentOverlayPreview(
    AgentState(exchanges = listOf(AgentExchange(number = 1, question = "nhạc mưa êm dịu", reply = "Có liền nè!"))),
)

@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable
private fun AgentOverlayCardsPreview() = AgentOverlayPreview(
    AgentState(
        exchanges = listOf(
            AgentExchange(
                number = 1, question = "something calm for the rain", reply = "Here you go.",
                cards = PreviewCards, moreQuery = "rain music", status = ExchangeStatus.Answered,
            ),
        ),
    ),
)

@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable
private fun AgentOverlayFailedPreview() = AgentOverlayPreview(
    AgentState(exchanges = listOf(AgentExchange(number = 1, question = "phim hay tối nay", status = ExchangeStatus.Failed))),
)

@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable
private fun AgentOverlayVietnamesePreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStrings provides com.mytube.app.ui.i18n.VietnameseStrings) {
        AgentOverlayPreview(
            AgentState(
                exchanges = listOf(
                    AgentExchange(
                        number = 1, question = "trời mưa, cho mình nhạc êm", reply = "Mình gom playlist nhạc mưa cho bạn nè.",
                        cards = PreviewCards, intent = com.mytube.app.domain.model.AgentIntent.Playlist,
                        playlistTitle = "Mưa êm", status = ExchangeStatus.Answered,
                    ),
                ),
            ),
        )
    }
}
