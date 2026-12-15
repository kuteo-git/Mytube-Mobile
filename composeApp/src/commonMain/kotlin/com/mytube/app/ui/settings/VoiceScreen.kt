package com.mytube.app.ui.settings

import com.mytube.app.domain.model.MAX_LEVEL
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.DetailScaffold
import com.mytube.app.ui.shell.GlassSlider
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import kotlin.math.roundToInt

/**
 * How the Vietnamese voice sounds on this device: its two levels, and which
 * voice reads. All three are this device's; the voice is chosen from a sheet
 * drawn by the app's root, outside every recording.
 */
@Composable
fun VoiceScreen(
    voiceLevel: Float,
    duckLevel: Float,
    /** This device's TTS voice, or empty for the household's default. */
    voice: String,
    onVoiceLevel: (Float) -> Unit,
    onDuckLevel: (Float) -> Unit,
    onOpenVoices: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current

    DetailScaffold(strings.narration, onBack, strings.back) {
        Level(strings.voiceLevel, voiceLevel, onVoiceLevel)
        Level(strings.videoLevelWhileSpeaking, duckLevel, onDuckLevel)

        Spacer(Modifier.height(Space.lg))

        SettingRow(strings.voiceName, voice.ifEmpty { strings.householdVoice("") }, onOpenVoices)
        Text(
            strings.deviceVoiceHint,
            color = Tokens.text2,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = Space.lg),
        )
    }
}

/**
 * One level, named, with its figure beside it.
 *
 * The number is shown as a percentage because that is what the control means — a
 * fraction of the video's own volume — and because a slider with no readout
 * cannot be returned to a setting somebody liked. It goes above 100%:
 * synthesised speech is quieter than film audio and the voice legitimately needs
 * to sit over it.
 *
 * Continuous rather than stepped. This is a level matched by ear, and a notched
 * control makes the one setting that sounds right unreachable.
 */
@Composable
private fun Level(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.xs)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = Tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("${(value * 100).roundToInt()}%", color = Tokens.text2, fontSize = 13.sp)
        }
        GlassSlider(value = value, onValueChange = onChange, valueRange = 0f..MAX_LEVEL)
    }
}

@Preview
@Composable
private fun VoicePreview() {
    MytubeTheme {
        VoiceScreen(
            voiceLevel = 1.2f,
            duckLevel = 0.3f,
            voice = "alloy",
            onVoiceLevel = {},
            onDuckLevel = {},
            onOpenVoices = {},
            onBack = {},
        )
    }
}

/** The one that matters: Vietnamese copy is longer, and these labels are long. */
@Preview
@Composable
private fun VoiceVietnamesePreview() {
    MytubeTheme {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalStrings provides VietnameseStrings,
        ) {
            VoiceScreen(
                voiceLevel = 1f,
                duckLevel = 0.25f,
                voice = "",
                onVoiceLevel = {},
                onDuckLevel = {},
                onOpenVoices = {},
                onBack = {},
            )
        }
    }
}
