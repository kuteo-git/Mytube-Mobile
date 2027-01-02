package com.mytube.app.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import com.mytube.app.ui.tv.OnlyIntoSight
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRestorer
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.lazy.items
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
    /** Whether the TikTok tab is on the bar, or the television's rail. */
    clipsTab: Boolean,
    onClipsTabChange: (Boolean) -> Unit,
    /** Whether Back keeps the video playing in the corner; null on a phone, whose miniplayer has no switch: no row. */
    miniPlayer: Boolean?,
    onMiniPlayerChange: (Boolean) -> Unit,
    /** This device's TTS voice, or empty for the household's default. */
    voice: String = "",
    /** Who this device is watching as, or empty before the server has answered. */
    profileName: String = "",
    /** The Update row's line: this version, or the one waiting. */
    update: String,
    /** A newer version is waiting: its row comes first, where a television's dot leads. */
    updateWaits: Boolean,
    onOpenUpdate: () -> Unit,
) {
    val strings = LocalStrings.current
    val television = LocalTelevision.current
    val updateRow = SettingEntry.Opens("update", strings.settingsUpdate, update, onOpenUpdate)
    val entries = buildList {
        if (updateWaits) add(updateRow)
        add(SettingEntry.Opens("server", strings.settingsServer, baseUrl.ifEmpty { strings.setTheAddress }, onOpenServer))
        if (onOpenPlex != null) add(SettingEntry.Opens("plex", strings.settingsPlex, plexUrl.ifEmpty { strings.plexNotSet }, onOpenPlex))
        add(SettingEntry.Opens("profile", strings.settingsProfile, profileName.ifEmpty { strings.profileTitle }, onOpenProfile))
        add(SettingEntry.Opens("playlists", strings.playlists, strings.playlistsDetail, onOpenPlaylists))
        add(SettingEntry.Opens("subscriptions", strings.subscriptionsTitle, strings.subscriptionsDetail, onOpenSubscriptions))
        add(SettingEntry.Opens("voice", strings.narration, voice.ifEmpty { strings.householdVoice("") }, onOpenVoice))
        add(
            SettingEntry.Opens(
                "language",
                strings.settingsLanguage,
                when (language) {
                    Language.English -> strings.languageEnglish
                    Language.Vietnamese -> strings.languageVietnamese
                },
                onOpenLanguage,
            ),
        )
        if (agentSearch != null) {
            add(
                SettingEntry.Switch(
                    "agent-search", strings.settingsAgentSearch, strings.settingsAgentSearchDetail,
                    checked = agentSearch, enabled = true, onToggle = { onAgentSearchChange(!agentSearch) },
                ),
            )
        }
        add(
            SettingEntry.Switch(
                "clips-tab", strings.settingsClips, strings.settingsClipsDetail,
                checked = clipsTab, enabled = true, onToggle = { onClipsTabChange(!clipsTab) },
            ),
        )
        if (miniPlayer != null) {
            add(
                SettingEntry.Switch(
                    "mini-player", strings.settingsMiniPlayer, strings.settingsMiniPlayerDetail,
                    checked = miniPlayer, enabled = true, onToggle = { onMiniPlayerChange(!miniPlayer) },
                ),
            )
        }
        add(
            SettingEntry.Switch(
                "effects",
                strings.settingsEffects,
                if (effects == Effects.Unavailable) strings.settingsEffectsUnavailable else strings.settingsEffectsDetail,
                // Unavailable shows off, not as stored.
                checked = effects.on,
                enabled = effects != Effects.Unavailable,
                onToggle = { onEffectsChange(!effects.on) },
            ),
        )
        if (!updateWaits) add(updateRow)
    }
    if (television) TvSettings(entries) else PhoneSettings(entries)
}

/** One line of Settings: a page it opens, or a switch it flips where it stands. */
internal sealed interface SettingEntry {
    val key: String
    val label: String
    val value: String

    data class Opens(
        override val key: String,
        override val label: String,
        override val value: String,
        val onClick: () -> Unit,
    ) : SettingEntry

    data class Switch(
        override val key: String,
        override val label: String,
        override val value: String,
        val checked: Boolean,
        val enabled: Boolean,
        val onToggle: () -> Unit,
    ) : SettingEntry
}

@Composable
private fun PhoneSettings(entries: List<SettingEntry>) {
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    ReturnsToTop(focus) { listState.scrollToItem(0) }
    Surface(color = Tokens.bg, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().focusRequester(focus),
            state = listState,
            contentPadding = tabContentPadding(),
        ) {
            items(entries, key = { it.key }) { entry -> EntryRow(entry) }
        }
    }
}

@Composable
private fun EntryRow(entry: SettingEntry) = when (entry) {
    is SettingEntry.Opens -> SettingRow(entry.label, entry.value, entry.onClick)
    is SettingEntry.Switch -> SwitchRow(entry.label, entry.value, entry.checked, entry.enabled, entry.onToggle)
}

/**
 * Settings on a television, in two columns as YouTube's TV app has them:
 * the lines on the left, and on the right what the one the remote rests on
 * is set to and what it does. OK opens it, or flips its switch.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvSettings(entries: List<SettingEntry>) {
    val strings = LocalStrings.current
    val focus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    ReturnsToTop(focus) { listState.scrollToItem(0) }
    var shownKey by remember { mutableStateOf(entries.firstOrNull()?.key.orEmpty()) }
    val shown = entries.firstOrNull { it.key == shownKey } ?: entries.firstOrNull()
    Row(Modifier.fillMaxSize().background(Tokens.bg)) {
        Column(Modifier.width(TV_LIST_WIDTH).fillMaxHeight()) {
            Box(Modifier.padding(start = FOCUS_MAX_OUTSET)) { ScreenTitle(strings.navSettings) }
            // Entered at its first line, never the one level with the rail's
            // item, and scrolled only to keep the line in sight: the pivot
            // pushed Server and Plex off the top on the way in.
            val first = remember { FocusRequester() }
            CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyIntoSight) {
                LazyColumn(
                    Modifier.fillMaxSize().focusRequester(focus).focusRestorer(first),
                    state = listState,
                ) {
                    itemsIndexed(entries, key = { _, entry -> entry.key }) { index, entry ->
                        Box(
                            Modifier
                                .padding(horizontal = FOCUS_MAX_OUTSET - Space.lg)
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                .onFocusChanged { if (it.hasFocus) shownKey = entry.key },
                        ) { EntryRow(entry) }
                    }
                }
            }
        }
        if (shown != null) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = Space.xl, top = TV_DETAIL_TOP, end = FOCUS_MAX_OUTSET),
            ) {
                Text(shown.label, color = Tokens.text, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(Space.md))
                Text(shown.value, color = Tokens.text2, fontSize = 17.sp, lineHeight = 24.sp)
            }
        }
    }
}

private val TV_LIST_WIDTH = 400.dp

/** Level with the list's first line, under the page's title. */
private val TV_DETAIL_TOP = 72.dp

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
            onOpenLanguage = {},
            onOpenSubscriptions = {},
            effects = Effects.On,
            onEffectsChange = {},
            agentSearch = true,
            onAgentSearchChange = {},
            clipsTab = true,
            onClipsTabChange = {},
            miniPlayer = null,
            onMiniPlayerChange = {},
            update = "0.3.35",
            updateWaits = false,
            onOpenUpdate = {},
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
            onOpenLanguage = {},
            onOpenSubscriptions = {},
            effects = Effects.On,
            onEffectsChange = {},
            agentSearch = true,
            onAgentSearchChange = {},
            clipsTab = true,
            onClipsTabChange = {},
            miniPlayer = null,
            onMiniPlayerChange = {},
            update = "0.3.35",
            updateWaits = false,
            onOpenUpdate = {},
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
                onOpenLanguage = {},
                onOpenSubscriptions = {},
                effects = Effects.Off,
                onEffectsChange = {},
                agentSearch = true,
                onAgentSearchChange = {},
                clipsTab = true,
                onClipsTabChange = {},
                miniPlayer = null,
                onMiniPlayerChange = {},
                update = "0.3.35",
                updateWaits = false,
                onOpenUpdate = {},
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
            onOpenLanguage = {},
            onOpenSubscriptions = {},
            effects = Effects.Unavailable,
            onEffectsChange = {},
            agentSearch = true,
            onAgentSearchChange = {},
            clipsTab = true,
            onClipsTabChange = {},
            miniPlayer = null,
            onMiniPlayerChange = {},
            update = "0.3.35",
            updateWaits = false,
            onOpenUpdate = {},
        )
    }
}

/** The television's two columns. */
@Preview
@Composable
private fun SettingsTelevisionPreview() {
    MytubeTheme {
        CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides VietnameseStrings) {
            SettingsScreen(
                baseUrl = "http://192.168.1.42:8180",
                language = Language.Vietnamese,
                onOpenServer = {},
                plexUrl = "",
                onOpenPlex = null,
                onOpenProfile = {},
                onOpenPlaylists = {},
                onOpenVoice = {},
                onOpenLanguage = {},
                onOpenSubscriptions = {},
                effects = Effects.Unavailable,
                onEffectsChange = {},
                agentSearch = null,
                onAgentSearchChange = {},
                clipsTab = true,
                onClipsTabChange = {},
                miniPlayer = true,
                onMiniPlayerChange = {},
                update = "Đã có bản 0.3.36",
                updateWaits = true,
                onOpenUpdate = {},
            )
        }
    }
}
