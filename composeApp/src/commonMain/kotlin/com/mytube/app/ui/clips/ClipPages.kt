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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipGenre
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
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
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.shell.rememberMenuAnchor
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The tab's one way to its pages: the button in its corner. */
@Composable
fun ClipsCorner(onSaved: () -> Unit, onFollowed: () -> Unit, onGenres: () -> Unit) {
    val strings = LocalStrings.current
    val (anchor, show) = rememberMenuAnchor()
    Box(
        anchor
            .size(48.dp)
            .pressableGlassControl(CircleShape) {
                show(
                    listOf(
                        MenuAction(strings.clipsSavedTitle, checked = false, onClick = onSaved),
                        MenuAction(strings.clipsFollowedTitle, checked = false, onClick = onFollowed),
                        MenuAction(strings.clipsGenresTitle, checked = false, onClick = onGenres),
                    ),
                )
            }
            .darkOverPicture(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(ClipsMenuIcon, contentDescription = strings.clipsMenu, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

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
    viewModel: ClipListViewModel<ClipGenre>,
    onOpenSettings: () -> Unit,
    onChoose: suspend (List<String>) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    ClipListPage(state, onOpenSettings, viewModel::refresh) { rows ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = detailContentPadding()) {
            genreRows(rows) { pressed ->
                val now = rows.map { if (it.key == pressed.key) it.copy(chosen = !it.chosen) else it }
                viewModel.change(now) { onChoose(now.filter { it.chosen }.map { it.key }) }
            }
        }
    }
}

private fun LazyListScope.genreRows(rows: List<ClipGenre>, onPress: (ClipGenre) -> Unit) {
    item(key = "title") {
        val strings = LocalStrings.current
        ScreenTitle(strings.clipsGenresTitle)
        Text(
            strings.clipsGenresDetail,
            color = Tokens.text2,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = Space.lg, end = Space.lg, bottom = Space.sm),
        )
    }
    items(rows, key = { it.key }) { genre ->
        Row(
            Modifier.fillMaxWidth().pressable { onPress(genre) }.padding(horizontal = Space.lg, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                LocalStrings.current.clipGenre(genre.key),
                color = Tokens.text,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f),
            )
            if (genre.chosen) {
                Icon(TickIcon, contentDescription = null, tint = Tokens.brand, modifier = Modifier.size(20.dp))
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
private fun FailedPreview() = InVietnamese { ClipListPage<ClipGenre>(ClipListState.Failed("no answer"), {}, {}) {} }

@Preview
@Composable
private fun GenresPreview() = InVietnamese {
    LazyColumn { genreRows(listOf(ClipGenre("knowledge", true), ClipGenre("games", false), ClipGenre("tech", true))) {} }
}
