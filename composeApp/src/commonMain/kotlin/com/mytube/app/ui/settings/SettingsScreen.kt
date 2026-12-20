package com.mytube.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.mytube.app.ui.tv.ReturnsToTop
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.calf.ui.toggle.AdaptiveSwitch
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.Language
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.Effects
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.on
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.shell.pressSquish
import com.mytube.app.ui.shell.rememberGlassPress
import com.mytube.app.ui.shell.tabContentPadding
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The reduced settings this app carries.
 *
 * ## What is deliberately not here
 *
 * Storage, Activity, the feed mix, the ranking constants and the proxy. Those
 * are screens for *fixing the server*, and people fix a server sitting in front
 * of a computer — the web app has them and keeps them. Putting them on a phone
 * would be carrying six screens of machinery across for a case that is better
 * served by the machine they are already on.
 *
 * What is left is what belongs to this device: where its library is, what
 * language it reads in, and how the Vietnamese voice sounds.
 *
 * ## Why the voice is here and not on the player
 *
 * It was on the player's own sheet first, beside the switch that turns the voice
 * on — which put it one tap from where it is heard, and made it a control
 * somebody scrolls past every time they open that sheet to change a subtitle
 * track. These are set once: how loud the reader is against the film, and which
 * voice reads. Once-a-month settings belong on the once-a-month screen.
 *
 * The two levels are this device's; **the voice is the household's**, because it
 * lives on the server that synthesises the speech. Changing it changes the
 * television too, and stops every clip already made from being reused. That is
 * worth knowing and is why they are not presented as one group of three.
 */
@Composable
fun SettingsScreen(
    baseUrl: String,
    language: Language,
    onOpenServer: () -> Unit,
    /** The Plex the server reads, for the row's line; empty when none is set. */
    plexUrl: String,
    /** Null on a television, which has no Films tab yet: no row. */
    onOpenPlex: (() -> Unit)?,
    onOpenProfile: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenLanguage: () -> Unit,
    /** Whether blur, glass and the reflection are drawn, and whether this device can. */
    effects: Effects,
    onEffectsChange: (Boolean) -> Unit,
    /** Whether search is the agent, on this device; null on a television, which has no agent yet: no row. */
    agentSearch: Boolean?,
    onAgentSearchChange: (Boolean) -> Unit,
    /** This device's TTS voice, or empty for the household's default. */
    voice: String = "",
    /** Who this device is watching as, or empty before the server has answered. */
    profileName: String = "",
    /**
     * What the equaliser and the room are doing, for the row's line; null
     * where the player cannot shape sound, which draws no row at all.
     */
    audio: String?,
    onOpenAudio: () -> Unit,
) {
    val strings = LocalStrings.current
    val television = LocalTelevision.current
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    // On a television, the rail's Settings picked again.
    ReturnsToTop(focus) { listState.scrollToItem(0) }

    Surface(color = Tokens.bg, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().focusRequester(focus),
            state = listState,
            contentPadding = tabContentPadding(),
        ) {
            // The tab is its own title on the phone, as Films and History are.
            if (television) item(key = "title") { ScreenTitle(strings.navSettings) }

            item(key = "server") {
                SettingRow(
                    label = strings.settingsServer,
                    // The address itself, not "Configured". Somebody opening
                    // this is checking *which* machine, usually because it
                    // stopped answering.
                    value = baseUrl.ifEmpty { strings.setTheAddress },
                    onClick = onOpenServer,
                )
            }

            // Under the server, because it is the server's: the household's
            // Plex, set once for everyone, and the Films tab with it.
            if (onOpenPlex != null) {
                item(key = "plex") {
                    SettingRow(
                        label = strings.settingsPlex,
                        value = plexUrl.ifEmpty { strings.plexNotSet },
                        onClick = onOpenPlex,
                    )
                }
            }

            // Who is watching. It was the avatar in the top bar, which is where
            // YouTube puts it and where it was wrong for this app: that corner
            // is the most-looked-at part of the screen and this is a question
            // answered about once a month, in a household of four people who all
            // know which one they are. Here it states its own answer — the row
            // reads the member's name without anybody pressing it.
            item(key = "profile") {
                SettingRow(
                    label = strings.settingsProfile,
                    value = profileName.ifEmpty { strings.profileTitle },
                    onClick = onOpenProfile,
                )
            }

            // The playlists, a tab until the Films tab took its place: opened
            // far less than Home, Films or History, so a row under who is
            // watching, whose playlists they are.
            item(key = "playlists") {
                SettingRow(
                    label = strings.playlists,
                    value = strings.playlistsDetail,
                    onClick = onOpenPlaylists,
                )
            }

            // Subscriptions, which used to be a tab and is a row here.
            //
            // It is a list somebody scans for one channel, and the reason it
            // came off the tab bar is how *often*: collections are opened many
            // times a sitting and the list of who this household follows is
            // opened when somebody is looking for a channel — which is what a
            // menu of answers is for. New uploads from those channels already
            // have their own fixed share of Home, so nothing about the feed
            // changed by moving this.
            item(key = "subscriptions") {
                SettingRow(
                    label = strings.subscriptionsTitle,
                    value = strings.subscriptionsDetail,
                    onClick = onOpenSubscriptions,
                )
            }

            // The Home feed mix is deliberately absent here.
            //
            // It is one setting for the whole household, three sliders that
            // divide a page between shares whose meaning takes a paragraph to
            // explain, and the server charter's own advice for tuning it is to
            // read `/api/feed/explain` first. That is a thing to do sitting at
            // the machine, like Storage and Activity — both of which this app
            // leaves on the web for the same reason.

            item(key = "voice") {
                SettingRow(
                    label = strings.narration,
                    // This device's voice; empty reads in the household's default.
                    value = voice.ifEmpty { strings.householdVoice("") },
                    onClick = onOpenVoice,
                )
            }

            // The equaliser and the room, under the voice: both are about how
            // a video sounds on this device.
            if (audio != null) {
                item(key = "audio") {
                    SettingRow(
                        label = strings.settingsAudio,
                        value = audio,
                        onClick = onOpenAudio,
                    )
                }
            }

            item(key = "language") {
                SettingRow(
                    label = strings.settingsLanguage,
                    // Named in its own words, on the row as well as in the list
                    // behind it. Somebody who set the wrong one is looking at an
                    // interface they cannot read, and this is the line that says
                    // which one they are in.
                    value = when (language) {
                        Language.English -> strings.languageEnglish
                        Language.Vietnamese -> strings.languageVietnamese
                    },
                    onClick = onOpenLanguage,
                )
            }

            if (agentSearch != null) item(key = "agent-search") {
                SwitchRow(
                    label = strings.settingsAgentSearch,
                    value = strings.settingsAgentSearchDetail,
                    checked = agentSearch,
                    enabled = true,
                    onToggle = { onAgentSearchChange(!agentSearch) },
                )
            }

            item(key = "effects") {
                SwitchRow(
                    label = strings.settingsEffects,
                    // Why it cannot be pressed, where it cannot.
                    value = if (effects == Effects.Unavailable) {
                        strings.settingsEffectsUnavailable
                    } else {
                        strings.settingsEffectsDetail
                    },
                    // Unavailable shows off, not as stored.
                    checked = effects.on,
                    enabled = effects != Effects.Unavailable,
                    onToggle = { onEffectsChange(!effects.on) },
                )
            }
        }
    }
}

/**
 * A row whose value is a switch. The row ticks for itself; the switch inside
 * it does not. UIKit's switch on iOS, Material's on Android, as on the
 * player's sheet.
 */
@Composable
private fun SwitchRow(label: String, value: String, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val tick = rememberSelectionTick()
    SettingRow(label = label, value = value, onClick = onToggle, enabled = enabled) {
        AdaptiveSwitch(
            checked = checked,
            onCheckedChange = { tick(); onToggle() },
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Tokens.brand,
                uncheckedThumbColor = Tokens.text2,
                uncheckedTrackColor = Tokens.surfaceHover,
            ),
        )
    }
}

@Composable
internal fun SettingRow(label: String, value: String, onClick: () -> Unit) {
    SettingRow(label, value, onClick, enabled = true) {
        Icon(
            imageVector = ChevronRightIcon,
            contentDescription = null,
            tint = Tokens.text2,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** A row with its own trailing control; a disabled one neither presses nor answers a key. */
@Composable
private fun SettingRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    enabled: Boolean,
    trailing: @Composable () -> Unit,
) {
    // A chevron and a fill while pressed, because nothing else here says this
    // is a button. Two rows down there is a language list whose rows are also
    // tappable and look identical, so a row that opens a whole screen and a row
    // that sets a value were indistinguishable until you pressed one.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // The bloom as well as the wash. A row is wide, so the distance the bloom
    // is measured in barely moves it — one per cent against a small circle's
    // fifth — and that is the point: one rule, and the shape decides how much
    // of it it gets.
    val press = rememberGlassPress(interaction)
    val tick = rememberSelectionTick()

    Row(
        Modifier
            .fillMaxWidth()
            .pressSquish(press)
            .background(if (pressed) Tokens.surfaceHover else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = { tick(); onClick() })
            .padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                color = Tokens.text2,
                fontSize = 12.sp,
                // Two lines, not one. The saved-videos description was cut off
                // mid-sentence on a phone, and a description that stops before
                // it has said anything is worse than no description.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Space.md))
        trailing()
    }
}

/** The chevron every row that opens another screen carries. */
private val ChevronRightIcon: ImageVector
    get() = ImageVector.Builder(
        name = "ChevronRight",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(stroke = SolidColor(Color.White), strokeLineWidth = 2f) {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
    }.build()

// --- previews ---------------------------------------------------------------

@Preview
@Composable
private fun SettingsPreview() {
    MytubeTheme {
        SettingsScreen(
            baseUrl = "http://192.168.1.42:8180",
            language = Language.English,
            onOpenServer = {},
            plexUrl = "http://127.0.0.1:32400",
            onOpenPlex = {},
            onOpenProfile = {},
            onOpenPlaylists = {},
            onOpenVoice = {},
            audio = "Equalizer · Bass Boost",
            onOpenAudio = {},
            onOpenLanguage = {},
            onOpenSubscriptions = {},
            effects = Effects.On,
            onEffectsChange = {},
            agentSearch = true,
            onAgentSearchChange = {},
        )
    }
}

/** Nothing configured, which is what a fresh install shows. */
@Preview
@Composable
private fun SettingsUnconfiguredPreview() {
    MytubeTheme {
        SettingsScreen(
            baseUrl = "",
            language = Language.English,
            onOpenServer = {},
            plexUrl = "http://127.0.0.1:32400",
            onOpenPlex = {},
            onOpenProfile = {},
            onOpenPlaylists = {},
            onOpenVoice = {},
            audio = null,
            onOpenAudio = {},
            onOpenLanguage = {},
            onOpenSubscriptions = {},
            effects = Effects.On,
            onEffectsChange = {},
            agentSearch = true,
            onAgentSearchChange = {},
        )
    }
}

@Preview
@Composable
private fun SettingsVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        MytubeTheme {
            SettingsScreen(
                baseUrl = "http://192.168.1.42:8180",
                language = Language.Vietnamese,
                onOpenServer = {},
            plexUrl = "http://127.0.0.1:32400",
            onOpenPlex = {},
            onOpenProfile = {},
            onOpenPlaylists = {},
                onOpenVoice = {},
                audio = null,
                onOpenAudio = {},
                onOpenLanguage = {},
                onOpenSubscriptions = {},
                effects = Effects.Off,
                onEffectsChange = {},
                agentSearch = true,
                onAgentSearchChange = {},
            )
        }
    }
}


/** A device that cannot blur: the switch shows off and cannot be pressed. */
@Preview
@Composable
private fun SettingsEffectsUnavailablePreview() {
    MytubeTheme {
        SettingsScreen(
            baseUrl = "http://192.168.1.42:8180",
            language = Language.English,
            onOpenServer = {},
            plexUrl = "http://127.0.0.1:32400",
            onOpenPlex = {},
            onOpenProfile = {},
            onOpenPlaylists = {},
            onOpenVoice = {},
            audio = null,
            onOpenAudio = {},
            onOpenLanguage = {},
            onOpenSubscriptions = {},
            effects = Effects.Unavailable,
            onEffectsChange = {},
            agentSearch = true,
            onAgentSearchChange = {},
        )
    }
}
