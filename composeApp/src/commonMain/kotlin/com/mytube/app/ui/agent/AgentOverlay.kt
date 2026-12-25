package com.mytube.app.ui.agent

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.graphics.isSpecified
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
import com.mytube.app.domain.model.withoutCues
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
 * The answers, oldest first, the newest question at the top with its
 * answer written in under it, nothing scrolled as it arrives.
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
    // As in Claude's app: a question sent goes to the top, and its answer
    // grows down under it with nothing scrolled by its arrival, what is read
    // staying where it is. The newest exchange is given the list's height at
    // least (`room` after it), so it can rest with its question at the top.
    // It was laid out from the bottom, the newest first: every piece of an
    // answer pushed what was being read up, then out of sight.
    val newest = state.exchanges.lastOrNull()?.number
    var newestHeight by remember { mutableIntStateOf(0) }
    val viewport by remember { derivedStateOf { list.layoutInfo.viewportSize.height - list.layoutInfo.beforeContentPadding } }
    // A new question goes to the top, even after scrolling up to read; so
    // does the newest when the conversation is drawn on opening.
    // Once the room under it has its height: asked for before, the list
    // clamped the scroll to an end that the room then moved.
    LaunchedEffect(newest) {
        if (newest == null) return@LaunchedEffect
        snapshotFlow { viewport }.first { it > 0 }
        repeat(2) { withFrameNanos { } }
        list.scrollToItem(state.exchanges.lastIndex)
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
                detectTapGestures { tap -> if (onEmptyFrost(list, tap.y)) dismiss() }
            },
        state = list,
        // The list's start clears the status bar.
        contentPadding = PaddingValues(top = topFade + Space.xs),
        // Rows rest on the bottom only with no exchange: the videos to resume.
        verticalArrangement = Arrangement.Bottom,
    ) {
        items(state.exchanges, key = { it.number }) { exchange ->
            ExchangeView(
                modifier = if (exchange.number == newest) Modifier.onSizeChanged { newestHeight = it.height } else Modifier,
                exchange = exchange,
                save = state.save,
                mediaBaseUrl = mediaBaseUrl,
                opening = opening,
                actions = actions,
                moments = moments,
            )
        }
        if (newest != null) {
            item(key = ROOM) {
                Spacer(Modifier.height(with(LocalDensity.current) { (viewport - newestHeight).coerceAtLeast(0).toDp() }))
            }
        }
        if (state.exchanges.isEmpty() && state.resume.isNotEmpty()) {
            item(key = "resume") {
                Text(
                    strings.agentResume,
                    color = Tokens.text2,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.sm),
                )
            }
            items(state.resume, key = { "resume-${it.id}" }) { video ->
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
        }
    }
}

/** The space under the newest exchange that lets its question rest at the top. */
private const val ROOM = "room"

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
 * Whether [y], in the list, is on frost with nothing over it: the room under
 * the newest exchange, or above rows that rest on the bottom without filling
 * the list.
 */
private fun onEmptyFrost(list: LazyListState, y: Float): Boolean {
    val info = list.layoutInfo
    val rows = info.visibleItemsInfo
    if (rows.isEmpty()) return true
    val top = { row: androidx.compose.foundation.lazy.LazyListItemInfo -> (row.offset - info.viewportStartOffset).toFloat() }
    rows.firstOrNull { it.key == ROOM }?.let { return y >= top(it) }
    if (rows.size < info.totalItemsCount) return false
    return y < top(rows.first())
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
    modifier: Modifier,
    exchange: AgentExchange,
    save: PlaylistSave,
    mediaBaseUrl: String,
    opening: String,
    actions: AgentActions,
    moments: MomentActions?,
) {
    val strings = LocalStrings.current
    Column(modifier.fillMaxWidth().padding(bottom = Space.lg)) {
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
        val quickLine = withoutCues(exchange.reply)
        if (exchange.answer.isEmpty() && quickLine.isNotEmpty()) Line(quickLine, Tokens.text2, 15.sp)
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
        revealed(exchange, text),
        color = Tokens.text,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = 4.dp),
    )
}

/**
 * How many characters of an answer of [length] are shown a frame after
 * [shown]: an eighth of what is still to come, and never fewer than
 * [REVEAL_MIN_STEP], so a large piece lands in about half a second and a
 * trickle is written at once.
 */
internal fun revealedAfterFrame(shown: Float, length: Int): Float =
    (shown + ((length - shown) / 8f).coerceAtLeast(REVEAL_MIN_STEP)).coerceAtMost(length.toFloat())

/**
 * [text], an answer's, written in as it arrives, as Claude's app does: the
 * shown part chases what has come, and its last characters fade in. An
 * answer already written when it is drawn is shown whole.
 */
@Composable
internal fun revealed(exchange: AgentExchange, text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.AnnotatedString {
    // Saveable, not remembered: a lazy item's remember is gone when it scrolls
    // away, and an answer still coming would be written in again from nothing.
    var shown by rememberSaveable(exchange.number) {
        mutableFloatStateOf(if (exchange.status == ExchangeStatus.Asking) 0f else text.length.toFloat())
    }
    LaunchedEffect(exchange.number, text.length) {
        while (shown < text.length) {
            withFrameNanos { }
            shown = revealedAfterFrame(shown, text.length)
        }
    }
    return if (shown >= text.length) text else fadingIn(text, shown.toInt())
}

/** The answer's first [shown] characters, the last [REVEAL_FADE] of them fading in. */
private fun fadingIn(text: androidx.compose.ui.text.AnnotatedString, shown: Int): androidx.compose.ui.text.AnnotatedString {
    val cut = text.subSequence(0, shown.coerceIn(0, text.length))
    return buildAnnotatedString {
        append(cut)
        val from = (cut.length - REVEAL_FADE).coerceAtLeast(0)
        for (i in from until cut.length) {
            val alpha = (cut.length - i).toFloat() / (REVEAL_FADE + 1)
            // A pointer or a moment keeps its own colour as it fades in.
            val own = cut.spanStyles.lastOrNull { i >= it.start && i < it.end && it.item.color.isSpecified }?.item?.color
            addStyle(SpanStyle(color = (own ?: Tokens.text).copy(alpha = 1f - alpha)), i, i + 1)
        }
    }
}

private const val REVEAL_MIN_STEP = 1.5f
private const val REVEAL_FADE = 12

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
            BigCard(card, mediaBaseUrl, opening = card.id == opening, number = exchange.numberAt(page), strings) {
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
            number = exchange.numberAt(index),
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
    AgentCard.OfVideo(previewVideo("a", "Nhạc mưa êm dịu cho buổi tối"), AgentSource.Library, StartAt.Resume, number = 0),
    AgentCard.OfVideo(previewVideo("b", "Lofi piano khi trời mưa"), AgentSource.Transcript, StartAt.At(754), number = 0),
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
