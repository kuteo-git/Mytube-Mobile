package com.mytube.app.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.AppVersion
import com.mytube.app.domain.model.InstallFile
import com.mytube.app.domain.model.ReleaseNotes
import com.mytube.app.domain.update.UpdateFailure
import com.mytube.app.domain.update.UpdateStep
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.DetailScaffold
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** This app's own version, opened from Settings: what is new, and the button that installs it. */
@Composable
fun UpdateScreen(
    state: AppUpdateState,
    onUpdate: () -> Unit,
    onCheck: () -> Unit,
) {
    val strings = LocalStrings.current
    DetailScaffold(strings.settingsUpdate) {
        Column(Modifier.widthIn(max = MAX_WIDTH).padding(horizontal = Space.lg)) {
            Text(strings.updateVersion(state.current.name), color = Tokens.text2, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(Space.md))
            Text(
                text = updateStatusLine(state, strings),
                color = if (state.step is UpdateStep.Failed) Tokens.brand else Tokens.text,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            )
            (state.step as? UpdateStep.Downloading)?.let {
                Spacer(Modifier.height(Space.md))
                DownloadBar(downloadFraction(it))
            }
            if (state.release != null) {
                Spacer(Modifier.height(Space.md))
                ReleaseSummary(state.release, state.installsItself)
            }
            Spacer(Modifier.height(Space.lg))
            // Never disabled at work: on a television a disabled button gives
            // the remote's focus away. A press then changes nothing.
            if (state.release != null) {
                GlassButton(strings.updateNow, onUpdate, Modifier.fillMaxWidth(), primary = true)
            } else {
                GlassButton(strings.updateCheck, onCheck, Modifier.fillMaxWidth(), loading = state.checking)
            }
        }
    }
}

/** What [release] brings, and what installing it does to what is playing. Shared with the alert. */
@Composable
fun ReleaseSummary(release: AppRelease, installsItself: Boolean) {
    val strings = LocalStrings.current
    val notes = strings.releaseNotes(release.notes)
    if (notes.isNotEmpty()) {
        Text(notes, color = Tokens.text, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(Space.md))
    }
    Text(if (installsItself) strings.updateHowAndroid else strings.updateHowIphone, color = Tokens.text2, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
private fun DownloadBar(fraction: Float) {
    val round = RoundedCornerShape(percent = 50)
    Box(Modifier.fillMaxWidth().height(BAR_HEIGHT).clip(round).background(Tokens.surfaceHover)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(round).background(Tokens.brand))
    }
}

private val MAX_WIDTH = 560.dp
private val BAR_HEIGHT = 4.dp

// --- previews ---------------------------------------------------------------

private val upToDate = AppUpdateState(AppVersion("0.3.35", 74), installsItself = true)
private val offered = upToDate.copy(
    release = AppRelease(
        version = "0.3.36",
        code = 75,
        notes = ReleaseNotes("Mytube updates itself.", "Mytube tự cập nhật."),
        apk = InstallFile("", "", 59_305_288),
        profiles = emptyList(),
        iosSource = "",
        ipa = "",
    ),
)

@Preview
@Composable
private fun UpdateNewestPreview() = MytubeTheme { UpdateScreen(upToDate, {}, {}) }

@Preview
@Composable
private fun UpdateOfferedPreview() = MytubeTheme { UpdateScreen(offered, {}, {}) }

@Preview
@Composable
private fun UpdateDownloadingVietnamesePreview() = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        UpdateScreen(offered.copy(step = UpdateStep.Downloading(20_000_000, 59_305_288)), {}, {})
    }
}

@Preview
@Composable
private fun UpdateFailedPreview() = MytubeTheme {
    UpdateScreen(offered.copy(step = UpdateStep.Failed(UpdateFailure.Download)), {}, {})
}
