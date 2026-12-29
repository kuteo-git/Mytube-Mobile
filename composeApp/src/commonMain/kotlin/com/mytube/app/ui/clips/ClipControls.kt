package com.mytube.app.ui.clips

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.clipSubtitles
import com.mytube.app.ui.home.ChannelAvatar
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.playlist.PlusIcon
import com.mytube.app.ui.settings.TickIcon
import com.mytube.app.ui.shell.GLASS_MARGIN
import com.mytube.app.ui.shell.GlassItem
import com.mytube.app.ui.shell.GlassPane
import com.mytube.app.ui.shell.GlassPaneShape
import com.mytube.app.ui.shell.LocalGlassDrift
import com.mytube.app.ui.shell.LocalGlassVisible
import com.mytube.app.ui.shell.LocalNativeGlass
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.shell.MenuHost
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.ActionItem
import com.mytube.app.ui.watch.CONTROLS_FADE_MILLIS
import com.mytube.app.ui.watch.CaptionsIcon
import com.mytube.app.ui.watch.ClockPane
import com.mytube.app.ui.watch.ClockReadout
import com.mytube.app.ui.watch.DiscButton
import com.mytube.app.ui.watch.GlassMenuItem
import com.mytube.app.ui.watch.HIDE_AFTER_MILLIS
import com.mytube.app.ui.watch.PauseIcon
import com.mytube.app.ui.watch.PlayIcon
import com.mytube.app.ui.watch.SaveFilledIcon
import com.mytube.app.ui.watch.SaveIcon
import com.mytube.app.ui.watch.SeekBar
import com.mytube.app.ui.watch.ShareIcon
import com.mytube.app.ui.watch.ThumbFilledIcon
import com.mytube.app.ui.watch.ThumbIcon
import com.mytube.app.ui.watch.hidesOnItsOwn
import com.mytube.app.ui.watch.styleName
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** What the controls over a clip can do. */
class ClipActions(
    val onPlayPause: () -> Unit,
    /** Two fingers have left the clip filling the screen, or whole. */
    val onFill: (Boolean) -> Unit,
    val onSeek: (Double) -> Unit,
    val onReact: (Clip, ClipReaction) -> Unit,
    val onSave: (Clip) -> Unit,
    val onFollow: (Clip) -> Unit,
    val onShare: (Clip) -> Unit,
    val onNarrate: () -> Unit,
    val onSubtitles: (ClipSubtitles) -> Unit,
    val onStyle: (TranslationStyle) -> Unit,
)

/** How far the controls go as they fade, each towards the edge it stands by. */
private val DRIFT = 40.dp

/**
 * Everything over a clip but the tab bar: the words and the menu at the top,
 * the channel and its buttons at the right, the time and the seek line above
 * the bar, pause in the middle.
 *
 * One for all the clips and outside the pager: the glass is the platform's on
 * iOS 26, a layer that follows no scroll. Hidden, it is not placed, so it
 * takes no touch, and it keeps the last clip's words until it is up again: a
 * run of swipes lays none of it out.
 */
@Composable
internal fun ClipControls(
    /** Tells this screen's glass from that of another composed under it. */
    name: String,
    chrome: ClipChrome,
    /** The clip on the screen, or null on the page after the last. */
    clip: Clip?,
    reading: ClipReading,
    mediaBaseUrl: String,
    /** On the screen and at rest, so the platform may draw its glass. */
    active: Boolean,
    paused: Boolean,
    /** Where the clip has got to, in seconds. */
    position: () -> Double,
    menu: List<MenuAction>,
    bottomInset: Dp,
    actions: ClipActions,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val shown = chrome.shown
    val held = remember { mutableStateOf(clip) }
    if (shown) held.value = clip
    val current = held.value

    LaunchedEffect(shown, chrome.touches, chrome.standing, menuOpen) {
        if (!hidesOnItsOwn(shown, !chrome.standing, menuOpen)) return@LaunchedEffect
        delay(HIDE_AFTER_MILLIS.milliseconds)
        chrome.show(false)
    }

    val fade = animateFloatAsState(if (shown) 1f else 0f, tween(CONTROLS_FADE_MILLIS))
    val gone by remember { derivedStateOf { fade.value == 0f } }
    val onMenu = remember(chrome) {
        MenuEvents(
            opened = { menuOpen = true; chrome.touched() },
            closed = { menuOpen = false; chrome.touched() },
        )
    }

    CompositionLocalProvider(LocalGlassVisible provides (LocalGlassVisible.current && active && shown)) {
        Box(Modifier.fillMaxSize().placedUnless { gone }) {
            TopWords(name, current?.text.orEmpty(), menu, fade, onMenu)
            if (current != null) {
                ClipButtons(name, current, reading, mediaBaseUrl, fade, chrome, onMenu, actions)
                // Out of the menu's way, as the player's are: the platform draws it over every Compose pixel.
                CompositionLocalProvider(LocalGlassVisible provides (LocalGlassVisible.current && !MenuHost.open)) {
                    Box(Modifier.align(Alignment.Center).leaving(fade, DpOffset.Zero)) {
                        DiscButton(
                            id = "$name-play",
                            symbol = if (paused) "play.fill" else "pause.fill",
                            icon = if (paused) PlayIcon else PauseIcon,
                            label = if (paused) LocalStrings.current.play else LocalStrings.current.pause,
                            enabled = true,
                            size = 64.dp,
                            onClick = { actions.onPlayPause(); chrome.touched() },
                        )
                    }
                }
                ClipTime(name, current, shown && active, position, fade, bottomInset, chrome, actions.onSeek)
            }
        }
    }
}

private class MenuEvents(val opened: () -> Unit, val closed: () -> Unit)

/** Measured always, and placed unless [gone]: coming back asks for no layout but its own. */
private fun Modifier.placedUnless(gone: () -> Boolean) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { if (!gone()) placeable.place(0, 0) }
}

/** Fades with [fade] and drifts by [drift] as it goes. */
private fun Modifier.leaving(fade: State<Float>, drift: DpOffset) = graphicsLayer {
    alpha = fade.value
    translationX = (1f - fade.value) * drift.x.toPx()
    translationY = (1f - fade.value) * drift.y.toPx()
}

/** [leaving] for a pane of glass, which the platform moves itself where it draws it. */
@Composable
private fun GlassLeaving(fade: State<Float>, drift: DpOffset, content: @Composable (Modifier) -> Unit) {
    val native = LocalNativeGlass.current
    CompositionLocalProvider(LocalGlassDrift provides drift) {
        // Painted glass is lost on a white shirt, and brings its own dark.
        content(if (native) Modifier else Modifier.leaving(fade, drift).background(Color.Black.copy(alpha = 0.35f), CircleShape))
    }
}

@Composable
private fun BoxScope.TopWords(
    name: String,
    text: String,
    menu: List<MenuAction>,
    fade: State<Float>,
    onMenu: MenuEvents,
) {
    val up = DpOffset(0.dp, -DRIFT)
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
        if (text.isNotBlank()) Box(
            Modifier
                .matchParentSize()
                .leaving(fade, up)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))),
        )
        Row(
            // The gradient goes on under the words, to nothing.
            Modifier.fillMaxWidth().padding(start = GLASS_MARGIN, end = Space.md, top = status + Space.xs, bottom = Space.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).heightIn(min = 20.dp).leaving(fade, up),
            )
            if (menu.isNotEmpty()) GlassLeaving(fade, up) { leaving ->
                Box(Modifier.padding(start = Space.md)) {
                    GlassPane("$name-corner", GlassPaneShape.Capsule, leaving) {
                        GlassMenuItem(
                            id = "$name-menu",
                            symbol = "line.3.horizontal",
                            icon = ClipsMenuIcon,
                            label = LocalStrings.current.clipsMenu,
                            rows = menu,
                            marked = false,
                            onOpen = onMenu.opened,
                            onClosed = onMenu.closed,
                            width = 48.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.ClipButtons(
    name: String,
    clip: Clip,
    reading: ClipReading,
    mediaBaseUrl: String,
    fade: State<Float>,
    chrome: ClipChrome,
    onMenu: MenuEvents,
    actions: ClipActions,
) {
    val strings = LocalStrings.current
    val aside = DpOffset(DRIFT, 0.dp)
    Column(
        Modifier.align(Alignment.CenterEnd).padding(end = Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        FollowedAvatar(
            clip,
            mediaBaseUrl,
            Modifier.leaving(fade, aside),
        ) { actions.onFollow(clip); chrome.touched() }
        GlassLeaving(fade, aside) { leaving ->
            GlassPane("$name-actions", GlassPaneShape.Capsule, leaving) {
                Column(Modifier.padding(vertical = Space.xs), horizontalAlignment = Alignment.CenterHorizontally) {
                    val liked = clip.reaction == ClipReaction.Like
                    val disliked = clip.reaction == ClipReaction.Dislike
                    ActionItem(
                        id = "$name-like",
                        symbol = if (liked) "hand.thumbsup.fill" else "hand.thumbsup",
                        icon = if (liked) ThumbFilledIcon else ThumbIcon,
                        label = strings.like,
                        width = BUTTON,
                        onPress = { actions.onReact(clip, if (liked) ClipReaction.None else ClipReaction.Like); chrome.touched() },
                    )
                    LikeCount("$name-likes", formatCount(clip.likes + if (liked) 1 else 0, strings))
                    ActionItem(
                        id = "$name-dislike",
                        symbol = if (disliked) "hand.thumbsdown.fill" else "hand.thumbsdown",
                        icon = if (disliked) ThumbFilledIcon else ThumbIcon,
                        label = strings.dislike,
                        flipped = true,
                        width = BUTTON,
                        onPress = { actions.onReact(clip, if (disliked) ClipReaction.None else ClipReaction.Dislike); chrome.touched() },
                    )
                    ActionItem(
                        id = "$name-save",
                        symbol = if (clip.saved) "bookmark.fill" else "bookmark",
                        icon = if (clip.saved) SaveFilledIcon else SaveIcon,
                        label = if (clip.saved) strings.savedVideo else strings.saveVideo,
                        width = BUTTON,
                        onPress = { actions.onSave(clip); chrome.touched() },
                    )
                    ActionItem(
                        id = "$name-share",
                        symbol = "square.and.arrow.up",
                        icon = ShareIcon,
                        label = strings.share,
                        width = BUTTON,
                        onPress = { actions.onShare(clip); chrome.touched() },
                    )
                    val captions = clip.captions
                    if (captions is ClipCaptions.Spoken) {
                        val reads = readsAnything(reading, captions)
                        GlassMenuItem(
                            id = "$name-captions",
                            symbol = if (reads) "captions.bubble.fill" else "captions.bubble",
                            icon = if (reads) CaptionsOnIcon else CaptionsIcon,
                            label = strings.subtitles,
                            rows = captionsMenu(reading, captions, strings, actions),
                            marked = false,
                            onOpen = onMenu.opened,
                            onClosed = onMenu.closed,
                            width = BUTTON,
                        )
                    }
                }
            }
        }
    }
}

private val BUTTON = 48.dp

/** Tucked up under its thumb, which is taller to press than to look at. */
@Composable
private fun LikeCount(id: String, count: String) = Box(Modifier.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val tuck = 10.dp.roundToPx()
    layout(placeable.width, (placeable.height - tuck).coerceAtLeast(0)) { placeable.place(0, -tuck) }
}) {
    GlassItem(id = id, text = count, pointSize = 11.0) {
        Text(count, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** The channel, with a plus on its picture until it is followed and a tick after. */
@Composable
internal fun FollowedAvatar(clip: Clip, mediaBaseUrl: String, modifier: Modifier, onFollow: () -> Unit) {
    val strings = LocalStrings.current
    val says = "${clip.channelName}, ${if (clip.followed) strings.following else strings.follow}"
    Box(
        modifier.pressable(rimShape = CircleShape, onClick = onFollow).semantics { contentDescription = says },
        contentAlignment = Alignment.BottomCenter,
    ) {
        ChannelAvatar(clip.channelName, "", clipUrl(mediaBaseUrl, clip, "avatar"), BUTTON, Modifier.padding(bottom = 9.dp))
        Box(
            Modifier.size(20.dp).background(if (clip.followed) Color.White else Tokens.brand, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (clip.followed) TickIcon else PlusIcon,
                contentDescription = null,
                tint = if (clip.followed) Color.Black else Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** Reads the picture of a clip on its way, unseen, so that it is there when [FollowedAvatar] turns to it. */
@Composable
internal fun AvatarAhead(mediaBaseUrl: String, clip: Clip) =
    ChannelAvatar(clip.channelName, "", clipUrl(mediaBaseUrl, clip, "avatar"), BUTTON, Modifier.alpha(0f).clearAndSetSemantics {})

/** Whether anything is read of a clip with [captions], in sound or in writing. */
internal fun readsAnything(reading: ClipReading, captions: ClipCaptions.Spoken): Boolean =
    clipSubtitles(reading.subtitleLanguage, captions) != ClipSubtitles.Off || reading.narrating && captions.isTranslated

/** The voice, the words, and what both are translated in; a clip in Vietnamese has its own words only. */
internal fun captionsMenu(
    reading: ClipReading,
    captions: ClipCaptions.Spoken,
    strings: Strings,
    actions: ClipActions,
): List<MenuAction> = buildList {
    if (captions.isTranslated) add(MenuAction(strings.narration, checked = reading.narrating, onClick = actions.onNarrate))
    val written = clipSubtitles(reading.subtitleLanguage, captions)
    for (choice in ClipSubtitles.entries) {
        if (choice == ClipSubtitles.Vietnamese && !captions.isTranslated) continue
        val label = when (choice) {
            ClipSubtitles.Off -> strings.off
            ClipSubtitles.Original -> strings.clipsOriginalWords
            ClipSubtitles.Vietnamese -> strings.languageVietnamese
        }
        add(MenuAction(label, checked = choice == written, section = strings.subtitles) { actions.onSubtitles(choice) })
    }
    if (captions.isTranslated) for (style in TranslationStyle.entries) {
        add(
            MenuAction(styleName(style, strings), checked = style == reading.style, section = strings.translationStyle) {
                actions.onStyle(style)
            },
        )
    }
}

/** The time in its pill, and the line it moves along, as wide as the bar under it. */
@Composable
private fun BoxScope.ClipTime(
    name: String,
    clip: Clip,
    follows: Boolean,
    position: () -> Double,
    fade: State<Float>,
    bottomInset: Dp,
    chrome: ClipChrome,
    onSeek: (Double) -> Unit,
) {
    val down = DpOffset(0.dp, DRIFT)
    val place = rememberPlace(clip.id, follows, position)
    val scrub = remember(clip.id) { mutableFloatStateOf(-1f) }
    val length = clip.durationSeconds
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(start = GLASS_MARGIN, end = GLASS_MARGIN, bottom = bottomInset),
    ) {
        GlassLeaving(fade, down) { leaving ->
            Box(leaving) {
                ClockPane("$name-clock") {
                    val seconds = if (scrub.floatValue >= 0f) scrub.floatValue * length else place.value
                    ClockReadout("$name-time", seconds.coerceAtMost(length), length)
                }
            }
        }
        SeekBar(
            progress = if (length > 0) (place.value / length).toFloat().coerceIn(0f, 1f) else 0f,
            marks = emptyList(),
            enabled = length > 0,
            expanded = true,
            scrub = scrub.floatValue,
            onScrub = { scrub.floatValue = it },
            onSeekFraction = {
                onSeek(it * length)
                place.value = it * length
            },
            onInteract = chrome::touched,
            // Down to the tab bar: a drag begun there would turn to another tab.
            reachBelow = Space.sm,
            modifier = Modifier.leaving(fade, down),
        )
    }
}

/**
 * Where the clip is, read ten times a second while [follows] and kept
 * otherwise. No player says: a report from it would be a composition of the
 * whole screen. From 0, as a clip begins: a player asked as it opens one
 * answers late.
 */
@Composable
internal fun rememberPlace(clipId: String, follows: Boolean, position: () -> Double) =
    remember(clipId) { mutableDoubleStateOf(0.0) }.also { place ->
        LaunchedEffect(place, follows) {
            while (follows) {
                place.value = position()
                delay(PLACE_MILLIS.milliseconds)
            }
        }
    }

private const val PLACE_MILLIS = 100L
