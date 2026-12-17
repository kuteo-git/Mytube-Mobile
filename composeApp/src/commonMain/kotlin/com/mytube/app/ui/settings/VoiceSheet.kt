package com.mytube.app.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import com.mytube.app.ui.shell.LocalKeyboardCover
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.mytube.app.domain.model.VoiceCatalogue
import com.mytube.app.ui.cast.StopIcon
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.theme.MytubeTheme
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.GlassSheet
import com.mytube.app.ui.shell.LocalSheetFoot
import com.mytube.app.ui.shell.SheetFoot
import com.mytube.app.ui.shell.GlassTextField
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.PlayIcon
import kotlinx.coroutines.delay

/**
 * The voices this device may read in, each with its sample beside it.
 *
 * On a phone a row is chosen by a tap and its sample played by the button at
 * its end. A remote has no second target on a row: the sample plays when focus
 * rests on a voice ([TV_SAMPLE_REST_MILLIS]) and OK chooses it. Not on opening,
 * where focus lands on the voice already in use, which is not a question.
 */
@Composable
fun BoxScope.VoiceSheet(
    state: VoicePickerState,
    visible: Boolean,
    backdrop: LayerBackdrop?,
    onChoose: (String) -> Unit,
    onToggleSample: (String) -> Unit,
    onPlaySample: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val television = LocalTelevision.current
    var typing by remember(visible) { mutableStateOf(false) }
    // Spent by the field once it has asked for focus: scrolled out of the
    // list and back it is composed again, and must not ask again.
    var focusField by remember(visible) { mutableStateOf(false) }
    // Above the list, like the flag: a lazy row's own state is gone once it
    // scrolls away, and the name half typed with it. The caret with it, or
    // the field came back with the caret before the first letter.
    var typed by remember(visible) { mutableStateOf(TextFieldValue("")) }
    var fieldFocused by remember(visible) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // A finger scrolling the list puts the keyboard away. Only a finger: the
    // list scrolling itself to bring the field into view must not.
    val dropsKeyboardOnDrag = remember(focusManager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) focusManager.clearFocus()
                return Offset.Zero
            }
        }
    }

    // Remote only: null until focus first lands, which is the opening.
    var rested by remember(visible) { mutableStateOf<String?>(null) }
    var moved by remember(visible) { mutableStateOf(false) }
    val play by rememberUpdatedState(onPlaySample)
    LaunchedEffect(rested, moved) {
        val voice = rested ?: return@LaunchedEffect
        if (!television || !moved) return@LaunchedEffect
        delay(TV_SAMPLE_REST_MILLIS)
        play(voice)
    }

    GlassSheet(
        visible = visible,
        backdrop = backdrop,
        scrim = Color.Transparent,
        onDismiss = onDismiss,
        maxHeightFraction = SHEET_FRACTION,
        foot = SheetFoot.InList,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
            Text(
                strings.voiceName,
                color = Tokens.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = Space.md),
            )
            if (state.loading) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Tokens.text2, strokeWidth = 2.dp)
                }
                return@Column
            }
            if (state.sampleFailed) {
                Text(strings.sampleFailed, color = Tokens.text2, fontSize = 13.sp, modifier = Modifier.padding(bottom = Space.sm))
            }
            // The sheet's floor is padding inside the list, so a row cut by its
            // edge runs down to the glass's edge, under the home indicator,
            // not to a strip above it ([SheetFoot.InList]). With the keyboard
            // over the sheet's foot it is that much more,
            // and the field, the last row, is kept at the end above it — only
            // while it has focus: a finger scrolling has taken that away.
            val list = rememberLazyListState()
            val covered = LocalKeyboardCover.current
            val foot = LocalSheetFoot.current
            LaunchedEffect(covered, fieldFocused) {
                if (fieldFocused && covered > 0.dp) list.scrollToItem(state.rows.size)
            }
            LazyColumn(
                Modifier.heightIn(max = LIST_MAX_HEIGHT).nestedScroll(dropsKeyboardOnDrag),
                state = list,
                contentPadding = PaddingValues(bottom = Space.lg + foot + covered),
            ) {
                items(state.rows, key = { "voice:" + it.voice }) { row ->
                    VoiceRowView(
                        label = rowLabel(row, state.catalogue, strings),
                        detail = if (row.listed) "" else strings.voiceNotListed,
                        chosen = row.voice == state.chosen,
                        sample = state.sample.takeIf { it.voice == row.voice } ?: VoiceSample.Silent,
                        showsSampleButton = !television &&
                            (row.voice.isNotEmpty() || state.catalogue.householdDefault.isNotEmpty()),
                        onChoose = { onChoose(row.voice) },
                        onToggleSample = { onToggleSample(row.voice) },
                        modifier = Modifier.onFocusChanged { focus ->
                            if (!focus.isFocused) return@onFocusChanged
                            if (rested != null && rested != row.voice) moved = true
                            rested = row.voice
                        },
                    )
                }
                item(key = "other") {
                    if (typing || !state.catalogue.isListed) {
                        // Focused when "Other…" was pressed for it, so one press
                        // is the keyboard; not when it is all a service offers.
                        TypedVoice(
                            typed = typed,
                            onType = { typed = it },
                            asksFocus = focusField,
                            onFocusAsked = { focusField = false },
                            onFocus = { fieldFocused = it },
                            onDone = { typed -> if (typed.isNotBlank()) onChoose(typed) },
                        )
                    } else {
                        VoiceRowView(
                            label = strings.otherVoice,
                            detail = "",
                            chosen = false,
                            sample = VoiceSample.Silent,
                            showsSampleButton = false,
                            onChoose = {
                                typing = true
                                focusField = true
                            },
                            onToggleSample = {},
                        )
                    }
                }
            }
        }
    }
}

private fun rowLabel(row: VoiceRow, catalogue: VoiceCatalogue, strings: Strings): String =
    if (row.voice.isEmpty()) strings.householdVoice(catalogue.householdDefault) else row.voice

@Composable
private fun VoiceRowView(
    label: String,
    detail: String,
    chosen: Boolean,
    sample: VoiceSample,
    showsSampleButton: Boolean,
    onChoose: () -> Unit,
    onToggleSample: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val content = if (chosen) Tokens.invertText else Tokens.text
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .height(ROW_HEIGHT)
            .pressableGlassControl(GlassRadius.control, selected = chosen, onClick = onChoose)
            .padding(start = Space.lg, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = content, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) {
                Text(detail, color = content.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1)
            }
        }
        if (chosen) {
            Icon(TickIcon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        }
        if (showsSampleButton) {
            Spacer(Modifier.size(Space.sm))
            SampleButton(sample, content, strings, onToggleSample)
        } else {
            Spacer(Modifier.size(Space.md))
        }
    }
}

@Composable
private fun SampleButton(sample: VoiceSample, tint: Color, strings: Strings, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(Size.iconButton)
            .clip(GlassRadius.control)
            .pressableGlassControl(GlassRadius.control, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        when (sample) {
            is VoiceSample.Fetching -> CircularProgressIndicator(color = tint, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            is VoiceSample.Playing -> Icon(StopIcon, strings.stopSample, tint = tint, modifier = Modifier.size(16.dp))
            VoiceSample.Silent -> Icon(PlayIcon, strings.playSample, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun TypedVoice(
    typed: TextFieldValue,
    onType: (TextFieldValue) -> Unit,
    asksFocus: Boolean,
    onFocusAsked: () -> Unit,
    onFocus: (Boolean) -> Unit,
    onDone: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    if (asksFocus) {
        LaunchedEffect(Unit) {
            focus.requestFocus()
            onFocusAsked()
        }
    }
    GlassTextField(
        value = typed,
        onValueChange = onType,
        placeholder = strings.voiceNameHint,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        // Done always puts the keyboard away; an empty field chooses nothing.
        // A handler of our own replaces the platform's, which hid it.
        keyboardActions = KeyboardActions(onDone = {
            onDone(typed.text.trim())
            focusManager.clearFocus()
        }),
        focusRequester = focus,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .onFocusChanged { onFocus(it.hasFocus) },
    )
}

private val ROW_HEIGHT = 52.dp

/** The list scrolls past this, its floor included; the sheet holds a title above it. */
private val LIST_MAX_HEIGHT = 456.dp

private const val SHEET_FRACTION = 0.7f

/** How long focus rests on a voice before its sample plays on a remote. */
private const val TV_SAMPLE_REST_MILLIS = 500L

private val PreviewVoices = VoiceCatalogue("Đức Trí", listOf("Đức Trí", "Mai Anh", "Ngọc Linh", "Thái Sơn"))

@Composable
private fun VoiceSheetPreview(state: VoicePickerState) {
    MytubeTheme {
        Box(Modifier.fillMaxSize()) {
            VoiceSheet(state, visible = true, backdrop = null, onChoose = {}, onToggleSample = {}, onPlaySample = {}, onDismiss = {})
        }
    }
}

@Preview
@Composable
private fun VoiceSheetLoadingPreview() = VoiceSheetPreview(VoicePickerState.Initial)

@Preview
@Composable
private fun VoiceSheetPlayingPreview() = VoiceSheetPreview(
    VoicePickerState("Mai Anh", PreviewVoices, loading = false, VoiceSample.Playing("Ngọc Linh"), sampleFailed = false),
)

/** A service with no list: the default and a typed name. */
@Preview
@Composable
private fun VoiceSheetUnlistedPreview() = VoiceSheetPreview(
    VoicePickerState("", VoiceCatalogue("Đức Trí", emptyList()), loading = false, VoiceSample.Silent, sampleFailed = true),
)

@Preview
@Composable
private fun VoiceSheetVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        VoiceSheetPreview(VoicePickerState("", PreviewVoices, loading = false, VoiceSample.Fetching("Thái Sơn"), sampleFailed = false))
    }
}
