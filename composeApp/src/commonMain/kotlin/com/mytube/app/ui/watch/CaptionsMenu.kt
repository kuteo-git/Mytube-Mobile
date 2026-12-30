package com.mytube.app.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.model.offeredSubtitles
import com.mytube.app.domain.model.shownSubtitles
import com.mytube.app.ui.clips.CaptionsOffIcon
import com.mytube.app.ui.clips.CaptionsOnIcon
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.shell.MenuLevel
import com.mytube.app.ui.shell.MenuRows
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** What of a video or a clip can be read, aloud or in writing, and what is. */
data class CaptionsChoice(
    /** A Vietnamese voice can be offered. */
    val narrates: Boolean,
    val narrating: Boolean,
    /** How loud the picture is left while the voice speaks, of its full sound. */
    val videoLevel: Float,
    val subtitles: List<ClipSubtitles>,
    val shown: ClipSubtitles,
    /** The voice it is translated in, or null when it is not translated. */
    val translation: VideoTranslation?,
) {
    /** Whether anything is read of it: the button's glyph is filled. */
    val reads: Boolean get() = narrates && narrating || shown != ClipSubtitles.Off
}

class CaptionsActions(
    val onNarrate: () -> Unit,
    val onVideoLevel: (Float) -> Unit,
    val onSubtitles: (ClipSubtitles) -> Unit,
    val onStyle: (TranslationStyle) -> Unit,
)

/** What is offered over this video, or null for one with no captions and for a broadcast. */
internal fun captionsChoice(state: WatchState.Playing): CaptionsChoice? {
    if (!state.canNarrate) return null
    val languages = state.video.subtitles.map { it.language }
    return CaptionsChoice(
        narrates = true,
        narrating = state.narrating,
        videoLevel = state.duckLevel,
        subtitles = offeredSubtitles(languages),
        shown = shownSubtitles(state.subtitleLanguage, languages),
        translation = state.translation.takeIf { state.isTranslated },
    )
}

/**
 * The voice, the words, and what both are translated in.
 *
 * The voice's row leaves the menu open: pressed, it brings the slider that
 * turns the picture down under the voice, which is what it is reached for next.
 */
internal fun captionsMenu(choice: CaptionsChoice, strings: Strings, actions: CaptionsActions): List<MenuAction> = buildList {
    if (choice.narrates) add(
        MenuAction(
            strings.narration,
            checked = choice.narrating,
            staysOpen = true,
            level = if (choice.narrating) {
                MenuLevel(strings.videoLevelWhileSpeaking, choice.videoLevel, actions.onVideoLevel)
            } else {
                null
            },
            onClick = actions.onNarrate,
        ),
    )
    for (words in choice.subtitles) {
        val label = when (words) {
            ClipSubtitles.Off -> strings.off
            ClipSubtitles.Original -> strings.clipsOriginalWords
            ClipSubtitles.Vietnamese -> strings.languageVietnamese
        }
        add(MenuAction(label, checked = words == choice.shown, section = strings.subtitles) { actions.onSubtitles(words) })
    }
    val translation = choice.translation ?: return@buildList
    for (style in TranslationStyle.entries) {
        val share = translation.progressOf(style).partialPercent
        val name = styleName(style, strings)
        add(
            MenuAction(
                if (share > 0) "$name $share%" else name,
                checked = style == translation.style,
                section = strings.translationStyle,
            ) { actions.onStyle(style) },
        )
    }
}

/** The bubble that opens [captionsMenu], in a pane of the player's glass: filled while anything is read. */
@Composable
internal fun CaptionsItem(
    id: String,
    choice: CaptionsChoice,
    actions: CaptionsActions,
    onOpen: () -> Unit,
    onClosed: () -> Unit,
    width: Dp = 56.dp,
    beside: Boolean = false,
) {
    val strings = LocalStrings.current
    GlassMenuItem(
        id = id,
        symbol = if (choice.reads) "captions.bubble.fill" else "captions.bubble",
        icon = if (choice.reads) CaptionsOnIcon else CaptionsOffIcon,
        label = strings.subtitles,
        rows = captionsMenu(choice, strings, actions),
        onOpen = onOpen,
        onClosed = onClosed,
        width = width,
        beside = beside,
    )
}

internal fun styleName(style: TranslationStyle, strings: Strings): String = when (style) {
    TranslationStyle.Draft -> strings.styleDraft
    TranslationStyle.Standard -> strings.styleStandard
    TranslationStyle.Playful -> strings.stylePlayful
    TranslationStyle.Crude -> strings.styleCrude
}

@Composable
private fun CaptionsMenuPreview(choice: CaptionsChoice, strings: Strings) = Box(
    Modifier.clip(GlassRadius.menu).background(Tokens.surface),
) { MenuRows(captionsMenu(choice, strings, CaptionsActions({}, {}, {}, {}))) }

private val PREVIEW_CHOICE = CaptionsChoice(
    narrates = true, narrating = true, videoLevel = 0.2f,
    subtitles = ClipSubtitles.entries, shown = ClipSubtitles.Vietnamese,
    translation = VideoTranslation(TranslationStyle.Playful, translates = true, styles = listOf(StyleProgress(TranslationStyle.Standard, 4, 10))),
)

@Preview
@Composable
private fun CaptionsMenuNarrating() = CaptionsMenuPreview(PREVIEW_CHOICE, VietnameseStrings)

@Preview
@Composable
private fun CaptionsMenuSilent() =
    CaptionsMenuPreview(PREVIEW_CHOICE.copy(narrating = false, shown = ClipSubtitles.Off), VietnameseStrings)

@Preview
@Composable
private fun CaptionsMenuOfAVietnameseVideo() = CaptionsMenuPreview(
    PREVIEW_CHOICE.copy(subtitles = listOf(ClipSubtitles.Off, ClipSubtitles.Original), shown = ClipSubtitles.Original, translation = null),
    EnglishStrings,
)
