package com.mytube.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.calf.ui.toggle.AdaptiveSwitch
import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EQ_BANDS_HZ
import com.mytube.app.domain.model.EqPreset
import com.mytube.app.domain.model.MAX_BAND_DB
import com.mytube.app.domain.model.MAX_PREAMP_DB
import com.mytube.app.domain.model.MIN_PREAMP_DB
import com.mytube.app.domain.model.ReverbRoom
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.DetailScaffold
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.GlassSlider
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The equaliser and the room, on a page of their own — iPhone only.
 *
 * The web's controls, laid out for a phone: the ten faders lie on their sides,
 * one row each, so a thumb moves along a band rather than up a column a
 * centimetre wide. Every change is heard at once; there is no Apply.
 *
 * Moving anything is wanting it: a preset, a band or the preamp switches the
 * equaliser on, a room or the mix switches the room on (`AudioEffects.with…`).
 * The switches are how to turn them off.
 */
@Composable
fun AudioScreen(
    effects: AudioEffects,
    onChange: (AudioEffects) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val eq = effects.equalizer
    val reverb = effects.reverb

    DetailScaffold(strings.settingsAudio, onBack, strings.back) {
        SwitchRow(
            label = strings.equalizer,
            value = if (eq.on) presetLabel(eq.preset, strings) else strings.off,
            checked = eq.on,
            onCheckedChange = { onChange(effects.withEqualizer(it)) },
        )
        Choices(
            choices = EqPreset.choices,
            // Custom is lit by nothing: it is not a choice, it is what a curve
            // is called when it is none of them — and the switch row says so.
            selected = eq.preset,
            onSelect = { onChange(effects.withPreset(it)) },
            label = { presetLabel(it, strings) },
        )
        Fader(
            label = strings.preamp,
            readout = dbLabel(eq.preampDb),
            value = eq.preampDb,
            range = MIN_PREAMP_DB..MAX_PREAMP_DB,
            onChange = { onChange(effects.withPreamp(it)) },
        )
        EQ_BANDS_HZ.forEachIndexed { index, hz ->
            Fader(
                label = bandLabel(hz),
                readout = dbLabel(eq.gainsDb[index]),
                value = eq.gainsDb[index],
                range = -MAX_BAND_DB..MAX_BAND_DB,
                onChange = { onChange(effects.withBand(index, it)) },
            )
        }

        Spacer(Modifier.height(Space.lg))

        SwitchRow(
            label = strings.reverbRoom,
            value = if (reverb.on) roomLabel(reverb.room) else strings.off,
            checked = reverb.on,
            onCheckedChange = { onChange(effects.withReverb(it)) },
        )
        Choices(
            choices = ReverbRoom.entries,
            selected = reverb.room,
            onSelect = { onChange(effects.withRoom(it)) },
            label = { roomLabel(it) },
        )
        Fader(
            label = strings.dryWet,
            readout = percentLabel(reverb.wet),
            value = reverb.wet,
            range = 0f..1f,
            onChange = { onChange(effects.withWet(it)) },
        )

        Spacer(Modifier.height(Space.md))
        Text(
            strings.audioNote,
            color = Tokens.text2,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = Space.lg),
        )
        Spacer(Modifier.height(Space.lg))
    }
}

/**
 * A row of choices with one lit — Home's chips, but painted.
 *
 * Not `ChipStrip`: its chips *sample* the backdrop, and this page is inside
 * the recorded layer (`DetailScaffold`), where a sampled pane is a Skia stack
 * overflow — measured, opening this page crashed the app with SIGSEGV. The
 * painted material is the one for anything on the page.
 */
@Composable
private fun <T : Enum<T>> Choices(
    choices: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        // Room for the press to bloom into, as on Home's row.
        contentPadding = PaddingValues(horizontal = Space.md, vertical = PRESS_INSET),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        items(choices, key = { it.name }) { choice ->
            val lit = choice == selected
            Row(
                Modifier
                    .height(Size.chip)
                    .pressableGlassControl(GlassRadius.control, selected = lit) { onSelect(choice) }
                    .padding(horizontal = Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label(choice),
                    color = if (lit) Tokens.invertText else Tokens.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/** A heading with its answer under it and the switch that turns it off. */
@Composable
private fun SwitchRow(
    label: String,
    value: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tick = rememberSelectionTick()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(value, color = Tokens.text2, fontSize = 12.sp)
        }
        Spacer(Modifier.width(Space.md))
        // UIKit's switch on iOS, as on Settings' own rows.
        AdaptiveSwitch(
            checked = checked,
            onCheckedChange = { tick(); onCheckedChange(it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Tokens.brand,
                uncheckedThumbColor = Tokens.text2,
                uncheckedTrackColor = Tokens.surfaceHover,
            ),
        )
    }
}

/**
 * One fader on its side: the band, the slider, the figure.
 *
 * The label and the figure have fixed widths so the ten sliders line up into
 * a curve that can be read as one — the point of an equaliser's faders.
 */
@Composable
private fun Fader(
    label: String,
    readout: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Text(
            label,
            color = Tokens.text,
            fontSize = 13.sp,
            modifier = Modifier.width(FADER_LABEL_WIDTH),
        )
        GlassSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
        )
        Text(
            readout,
            color = Tokens.text2,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(FADER_READOUT_WIDTH),
        )
    }
}

private val FADER_LABEL_WIDTH = 64.dp
private val FADER_READOUT_WIDTH = 56.dp

/**
 * What the Settings row says behind its chevron: what is on, or that nothing is.
 * A named function because the row and this page must agree on the words.
 */
internal fun audioSummary(effects: AudioEffects, strings: Strings): String {
    val parts = buildList {
        if (effects.equalizer.on) add("${strings.equalizer} · ${presetLabel(effects.equalizer.preset, strings)}")
        if (effects.reverb.on) add(roomLabel(effects.reverb.room))
    }
    return if (parts.isEmpty()) strings.off else parts.joinToString(" · ")
}

/**
 * The web's labels, in English in both languages as the web keeps them: they
 * are the names of sounds, like the names of the bands. Custom is not a name,
 * so it is translated.
 */
internal fun presetLabel(preset: EqPreset, strings: Strings): String = when (preset) {
    EqPreset.Flat -> "Flat"
    EqPreset.Bass -> "Bass Boost"
    EqPreset.Vocal -> "Vocal"
    EqPreset.Treble -> "Treble"
    EqPreset.Loudness -> "Loudness"
    EqPreset.Custom -> strings.eqCustom
}

internal fun roomLabel(room: ReverbRoom): String = when (room) {
    ReverbRoom.Room -> "Room"
    ReverbRoom.Plate -> "Plate"
    ReverbRoom.Hall -> "Hall"
    ReverbRoom.Cathedral -> "Cathedral"
}

/** "32 Hz", "1 kHz", "16 kHz" — the web's short labels with their unit. */
internal fun bandLabel(hz: Int): String =
    if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz"

/** "+3.5 dB", "0 dB", "−6 dB": signed, a true minus, a half shown only when there is one. */
internal fun dbLabel(db: Float): String {
    val halves = (db * 2).roundToInt()
    val whole = abs(halves) / 2
    val number = if (abs(halves) % 2 == 1) "$whole.5" else "$whole"
    val sign = when {
        halves > 0 -> "+"
        halves < 0 -> "−"
        else -> ""
    }
    return "$sign$number dB"
}

internal fun percentLabel(fraction: Float): String = "${(fraction * 100).roundToInt()}%"

@Preview
@Composable
private fun AudioOffPreview() {
    MytubeTheme {
        AudioScreen(effects = AudioEffects.Off, onChange = {}, onBack = {})
    }
}

@Preview
@Composable
private fun AudioBassAndHallPreview() {
    MytubeTheme {
        AudioScreen(
            effects = AudioEffects.Off.withPreset(EqPreset.Bass).withRoom(ReverbRoom.Hall),
            onChange = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun AudioCustomPreview() {
    MytubeTheme {
        AudioScreen(
            effects = AudioEffects.Off.withPreset(EqPreset.Vocal).withBand(0, 3.5f),
            onChange = {},
            onBack = {},
        )
    }
}

/** Vietnamese: the note is the longest line here. */
@Preview
@Composable
private fun AudioVietnamesePreview() {
    MytubeTheme {
        CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
            AudioScreen(
                effects = AudioEffects.Off.withPreset(EqPreset.Loudness),
                onChange = {},
                onBack = {},
            )
        }
    }
}
