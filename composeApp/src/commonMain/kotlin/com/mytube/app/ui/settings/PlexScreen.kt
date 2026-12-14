package com.mytube.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.PlexRefusal
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.DetailBack
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.GlassTextField
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun PlexScreen(viewModel: PlexViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.load() }
    PlexContent(
        state = state,
        onBack = onBack,
        onUrlChanged = viewModel::urlChanged,
        onTokenChanged = viewModel::tokenChanged,
        onSave = viewModel::save,
        onForget = viewModel::forget,
    )
}

@Composable
fun PlexContent(
    state: PlexState,
    onBack: () -> Unit,
    onUrlChanged: (TextFieldValue) -> Unit,
    onTokenChanged: (String) -> Unit,
    onSave: () -> Unit,
    onForget: () -> Unit,
) {
    val strings = LocalStrings.current
    Surface(color = Tokens.bg, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(strings.settingsPlex, color = Tokens.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(strings.plexSubtitle, color = Tokens.text2, fontSize = 14.sp)

                    Spacer(Modifier.height(24.dp))
                    Text(strings.plexAddressLabel, color = Tokens.text2, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    GlassTextField(
                        value = state.url,
                        onValueChange = onUrlChanged,
                        placeholder = "http://192.168.1.10:32400",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(strings.plexAddressHint, color = Tokens.text2, fontSize = 12.sp, lineHeight = 16.sp)

                    Spacer(Modifier.height(Space.md))
                    Text(strings.plexTokenLabel, color = Tokens.text2, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    GlassTextField(
                        value = state.token,
                        onValueChange = onTokenChanged,
                        placeholder = if (state.saved.hasToken) strings.plexTokenSaved else "",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(strings.plexTokenHint, color = Tokens.text2, fontSize = 12.sp, lineHeight = 16.sp)

                    Spacer(Modifier.height(Space.md))
                    Text(
                        text = plexStatusLine(state, strings),
                        fontSize = 13.sp,
                        color = if (state.status is PlexStatus.Refused || state.status == PlexStatus.NoServer) Tokens.brand else Tokens.text2,
                    )

                    Spacer(Modifier.height(24.dp))
                    GlassButton(
                        label = strings.save,
                        onClick = onSave,
                        enabled = state.canSave,
                        loading = state.status == PlexStatus.Saving,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Nothing to disconnect from a server that holds no Plex.
                    if (state.saved.hasToken) {
                        Spacer(Modifier.height(Space.sm))
                        GlassButton(
                            label = strings.plexDisconnect,
                            onClick = onForget,
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            DetailBack(onBack, strings.back)
        }
    }
}

/** The line under the fields: what the server last said about Plex. */
internal fun plexStatusLine(state: PlexState, strings: Strings): String = when (val status = state.status) {
    PlexStatus.Asking, PlexStatus.Saving -> strings.checkChecking
    PlexStatus.NoServer -> strings.couldNotReach
    is PlexStatus.Refused -> when (status.reason) {
        PlexRefusal.Address -> strings.plexRefusedAddress
        PlexRefusal.Token -> strings.plexRefusedToken
        PlexRefusal.Unreachable -> strings.plexUnreachable
    }
    PlexStatus.Answered -> when {
        state.saved.connected -> "✓ " + strings.plexConnected
        state.saved.hasToken -> strings.plexNotAnswering
        else -> strings.plexNotSet
    }
}

private val connected = PlexState(
    url = TextFieldValue("http://127.0.0.1:32400"),
    token = "",
    saved = PlexServer("http://127.0.0.1:32400", hasToken = true, connected = true),
    status = PlexStatus.Answered,
)

@Preview
@Composable
private fun PlexNotSetPreview() = MytubeTheme {
    PlexContent(PlexState.Initial.copy(status = PlexStatus.Answered), {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun PlexConnectedPreview() = MytubeTheme {
    PlexContent(connected, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun PlexRefusedPreview() = MytubeTheme {
    PlexContent(connected.copy(token = "abc", status = PlexStatus.Refused(PlexRefusal.Token)), {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun PlexVietnamesePreview() = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        PlexContent(connected.copy(status = PlexStatus.Refused(PlexRefusal.Unreachable)), {}, {}, {}, {}, {})
    }
}
