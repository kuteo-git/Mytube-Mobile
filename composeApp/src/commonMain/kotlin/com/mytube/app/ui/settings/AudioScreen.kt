package com.mytube.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.calf.ui.toggle.AdaptiveSwitch
import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EQ_BANDS_HZ
import com.mytube.app.domain.model.MAX_BAND_DB
import com.mytube.app.domain.model.MAX_BOOST_DB
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.DetailScaffold
import com.mytube.app.ui.shell.GlassSlider
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The equaliser and its boost, on a page of their own — iPhone only.
 *
 * Laid out like the household's R1 speaker app, which is what they already
 * know: the boost with its warning, the switch, five bands. Painted in this
 * app's material. Every change is heard at once; there is no Apply, and every
 * decibel crossed under a finger is felt.
 *
 * The boost stands apart, heard with the equaliser on or off, as on the R1.
 * The switch is the bands': off, they are not heard and are dimmed. Moving a
 * band is wanting them (`AudioEffects.withBand`), so a dimmed slider still
 * answers.
 */
@Composable
fun AudioScreen(
    effects: AudioEffects,
    onChange: (AudioEffects) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val eq = effects.equalizer
    val shade = if (eq.on) 1f else OFF_ALPHA

    DetailScaffold(strings.settingsAudio, onBack, strings.back) {
        Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    strings.boost,
                    color = Tokens.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Text(dbLabel(eq.boostDb), color = Tokens.text, fontSize = 15.sp)
            }
            GlassSlider(
                value = eq.boostDb,
                onValueChange = { onChange(effects.withBoost(it)) },
                valueRange = 0f..MAX_BOOST_DB,
                notches = MAX_BOOST_DB.toInt(),
            )
            Text(strings.boostNote, color = Tokens.text2, fontSize = 13.sp)
        }

        SwitchRow(
            label = strings.equalizer,
            checked = eq.on,
            onCheckedChange = { onChange(effects.withEqualizer(it)) },
        )

        Column(Modifier.alpha(shade)) {
            EQ_BANDS_HZ.forEachIndexed { index, hz ->
                Fader(
                    label = bandLabel(hz),
                    readout = dbLabel(eq.gainsDb[index]),
                    value = eq.gainsDb[index],
                    onChange = { onChange(effects.withBand(index, it)) },
                )
            }
        }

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

private const val OFF_ALPHA = 0.45f

/** The equaliser's name and its switch, as on Settings' own rows. */
@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tick = rememberSelectionTick()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = Tokens.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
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
 * One band on its side: the frequency, the slider, the figure.
 *
 * The label and the figure have fixed widths so the five sliders line up into
 * a curve that can be read as one — the point of an equaliser's faders. A
 * notch is felt at every decibel.
 */
@Composable
private fun Fader(
    label: String,
    readout: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Text(
            label,
            color = Tokens.text2,
            fontSize = 15.sp,
            modifier = Modifier.width(FADER_LABEL_WIDTH),
        )
        GlassSlider(
            value = value,
            onValueChange = onChange,
            valueRange = -MAX_BAND_DB..MAX_BAND_DB,
            notches = (MAX_BAND_DB * 2).toInt(),
            modifier = Modifier.weight(1f),
        )
        Text(
            readout,
            color = Tokens.text,
            fontSize = 15.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(FADER_READOUT_WIDTH),
        )
    }
}

private val FADER_LABEL_WIDTH = 72.dp
private val FADER_READOUT_WIDTH = 72.dp

/**
 * What the Settings row says behind its chevron: what is on, or that nothing is.
 * A named function because the row and this page must agree on the words.
 */
internal fun audioSummary(effects: AudioEffects, strings: Strings): String {
    val eq = effects.equalizer
    val boost = if (eq.boostDb > 0f) dbLabel(eq.boostDb) else ""
    return when {
        eq.on && boost.isNotEmpty() -> "${strings.equalizer} · $boost"
        eq.on -> strings.equalizer
        boost.isNotEmpty() -> "${strings.boost} · $boost"
        else -> strings.off
    }
}

/** "60 Hz", "3.6 kHz", "14 kHz": the R1's labels. */
internal fun bandLabel(hz: Int): String = when {
    hz < 1000 -> "$hz Hz"
    hz % 1000 == 0 -> "${hz / 1000} kHz"
    else -> "${hz / 1000}.${hz % 1000 / 100} kHz"
}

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

@Preview
@Composable
private fun AudioOffPreview() {
    MytubeTheme {
        AudioScreen(effects = AudioEffects.Off, onChange = {}, onBack = {})
    }
}

/** The R1's own curve from the household's speaker. */
@Preview
@Composable
private fun AudioShapedPreview() {
    MytubeTheme {
        AudioScreen(
            effects = AudioEffects.Off.withBoost(5f).withBand(0, 13f).withBand(1, 5.5f)
                .withBand(2, -3f).withBand(3, 1f).withBand(4, 12f),
            onChange = {},
            onBack = {},
        )
    }
}

/** Vietnamese: the boost's note is the longest line here. */
@Preview
@Composable
private fun AudioVietnamesePreview() {
    MytubeTheme {
        CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
            AudioScreen(
                effects = AudioEffects.Off.withBoost(5f).withBand(0, 6f),
                onChange = {},
                onBack = {},
            )
        }
    }
}
