package com.mytube.app.ui.clips

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.settings.TickIcon
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.detailContentPadding
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.pressableCard
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The tab's one way to its pages: the menu in its corner. */
fun clipsMenu(
    strings: Strings,
    onSaved: () -> Unit,
    onFollowed: () -> Unit,
    onGenres: () -> Unit,
    onRegions: () -> Unit,
): List<MenuAction> = listOf(
    MenuAction(strings.clipsSavedTitle, checked = false, onClick = onSaved),
    MenuAction(strings.clipsFollowedTitle, checked = false, onClick = onFollowed),
    MenuAction(strings.clipsGenresTitle, checked = false, onClick = onGenres),
    MenuAction(strings.clipsRegionsTitle, checked = false, onClick = onRegions),
)

@Composable
private fun <T> ClipListPage(
    state: ClipListState<T>,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    ready: @Composable (List<T>) -> Unit,
) {
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize().glassSource()) {
        TabScaffold(
            loading = state is ClipListState.Loading,
            needsServer = state is ClipListState.NeedsServer,
            failure = (state as? ClipListState.Failed)?.message.orEmpty(),
            noServerTitle = strings.noServerTitle,
            setTheAddress = strings.setTheAddress,
            couldNotReach = strings.couldNotReach,
            tryAgain = strings.tryAgain,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
        ) { (state as? ClipListState.Ready)?.let { ready(it.rows) } }
    }
}

@Composable
fun SavedClipsScreen(
    viewModel: ClipListViewModel<Clip>,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onOpen: (List<Clip>, Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    ClipListPage(state, onOpenSettings, viewModel::refresh) { SavedClips(it, mediaBaseUrl) { at -> onOpen(it, at) } }
}

@Composable
private fun SavedClips(clips: List<Clip>, mediaBaseUrl: String, onOpen: (Int) -> Unit) {
    val strings = LocalStrings.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = detailContentPadding(),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) { ScreenTitle(strings.clipsSavedTitle) }
        if (clips.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(strings.clipsNoSaved, strings.clipsNoSavedDetail)
            }
        }
        itemsIndexed(clips, key = { _, clip -> clip.id }) { index, clip ->
            AsyncImage(
                model = coverUrl(mediaBaseUrl, clip),
                contentDescription = clip.text.ifBlank { clip.channelName },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .pressableCard(onLongClick = null) { onOpen(index) }
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(Radius.thumbnail / 2))
                    .background(Tokens.surface),
            )
        }
    }
}

@Composable
fun FollowedClipChannelsScreen(
    viewModel: ClipListViewModel<ClipChannel>,
    onOpenSettings: () -> Unit,
    onUnfollow: suspend (ClipChannel) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    ClipListPage(state, onOpenSettings, viewModel::refresh) { rows ->
        FollowedChannels(rows) { gone -> viewModel.change(rows - gone) { onUnfollow(gone) } }
    }
}

@Composable
private fun FollowedChannels(rows: List<ClipChannel>, onUnfollow: (ClipChannel) -> Unit) {
    val strings = LocalStrings.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = detailContentPadding()) {
        item(key = "title") { ScreenTitle(strings.clipsFollowedTitle) }
        if (rows.isEmpty()) {
            item(key = "empty") { EmptyState(strings.clipsNoFollowed, strings.clipsNoFollowedDetail) }
        }
        items(rows, key = { it.handle }) { channel ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    channel.name,
                    color = Tokens.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = Space.md),
                )
                GlassButton(strings.following, { onUnfollow(channel) })
            }
        }
    }
}

@Composable
fun ClipGenresScreen(
    viewModel: ClipListViewModel<ClipChoice>,
    onOpenSettings: () -> Unit,
    onChoose: suspend (List<String>) -> Unit,
) = with(LocalStrings.current) {
    ClipChoicesScreen(viewModel, clipsGenresTitle, clipsGenresDetail, ::clipGenre, mayBeNone = true, onOpenSettings, onChoose)
}

@Composable
fun ClipRegionsScreen(
    viewModel: ClipListViewModel<ClipChoice>,
    onOpenSettings: () -> Unit,
    onChoose: suspend (List<String>) -> Unit,
) = with(LocalStrings.current) {
    ClipChoicesScreen(viewModel, clipsRegionsTitle, clipsRegionsDetail, ::clipRegion, mayBeNone = false, onOpenSettings, onChoose)
}

@Composable
private fun ClipChoicesScreen(
    viewModel: ClipListViewModel<ClipChoice>,
    title: String,
    detail: String,
    name: (key: String) -> String,
    mayBeNone: Boolean,
    onOpenSettings: () -> Unit,
    onChoose: suspend (List<String>) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    ClipListPage(state, onOpenSettings, viewModel::refresh) { rows ->
        ClipChoices(title, detail, rows, name) { key ->
            val now = ticked(rows, key, mayBeNone)
            if (now != rows) viewModel.change(now) { onChoose(now.filter { it.chosen }.map { it.key }) }
        }
    }
}

/** [rows] with the one named [key] pressed. The last tick stays where there must be one. */
internal fun ticked(rows: List<ClipChoice>, key: String, mayBeNone: Boolean): List<ClipChoice> {
    val now = rows.map { if (it.key == key) it.copy(chosen = !it.chosen) else it }
    return if (mayBeNone || now.any { it.chosen }) now else rows
}

@Composable
private fun ClipChoices(
    title: String,
    detail: String,
    rows: List<ClipChoice>,
    name: (key: String) -> String,
    onPress: (key: String) -> Unit,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = detailContentPadding()) {
    item(key = "title") {
        ScreenTitle(title)
        Text(
            detail,
            color = Tokens.text2,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = Space.lg, end = Space.lg, bottom = Space.sm),
        )
    }
    items(rows, key = { it.key }) { choice ->
        Row(
            Modifier
                .fillMaxWidth()
                .semantics { selected = choice.chosen }
                .pressable { onPress(choice.key) }
                .padding(horizontal = Space.lg, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                name(choice.key),
                color = Tokens.text,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f),
            )
            // Its room is kept: a tick coming and going moves no word.
            Box(Modifier.size(20.dp)) {
                if (choice.chosen) Icon(TickIcon, contentDescription = null, tint = Tokens.brand, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun InVietnamese(content: @Composable () -> Unit) = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        Box(Modifier.fillMaxSize().background(Tokens.bg)) { content() }
    }
}

@Preview
@Composable
private fun SavedClipsEmptyPreview() = InVietnamese { SavedClips(emptyList(), "", {}) }

@Preview
@Composable
private fun FollowedPreview() = MytubeTheme {
    FollowedChannels(listOf(ClipChannel("a", "Kênh Khoa Học"), ClipChannel("b", "WIRED"))) {}
}

@Preview
@Composable
private fun FollowedEmptyPreview() = InVietnamese { FollowedChannels(emptyList()) {} }

@Preview
@Composable
private fun FailedPreview() = InVietnamese { ClipListPage<ClipChoice>(ClipListState.Failed("no answer"), {}, {}) {} }

@Preview
@Composable
private fun GenresPreview() = InVietnamese {
    val rows = listOf(ClipChoice("knowledge", true), ClipChoice("games", false), ClipChoice("tech", true))
    with(LocalStrings.current) { ClipChoices(clipsGenresTitle, clipsGenresDetail, rows, ::clipGenre) {} }
}

private val previewRegions = listOf(ClipChoice("vn", true), ClipChoice("us", true), ClipChoice("kr", false), ClipChoice("jp", false))

@Preview
@Composable
private fun RegionsPreview() = MytubeTheme {
    with(LocalStrings.current) { ClipChoices(clipsRegionsTitle, clipsRegionsDetail, previewRegions, ::clipRegion) {} }
}

@Preview
@Composable
private fun RegionsVietnamesePreview() = InVietnamese {
    with(LocalStrings.current) { ClipChoices(clipsRegionsTitle, clipsRegionsDetail, previewRegions, ::clipRegion) {} }
}
