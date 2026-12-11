package com.mytube.app.ui.more

import com.mytube.app.ui.shell.rememberMenuAnchor
import com.mytube.app.ui.shell.MenuAction
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartEntry
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.RankMove
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.home.ChipStrip
import com.mytube.app.ui.playlist.PlayIcon
import com.mytube.app.ui.home.DurationBadge
import com.mytube.app.ui.home.OpeningOverlay
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatRelative
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.home.stroke
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.DetailBack
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.pressableLiquidGlass
import com.mytube.app.ui.shell.detailTopChrome
import com.mytube.app.ui.shell.collapsingListPadding
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.LocalCollapsingTopInset
import com.mytube.app.ui.shell.CollapsingTabPager
import com.mytube.app.ui.shell.GlassPill
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.skeletonShade
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * YouTube's music charts, opened from the More page: one chip per chart, a
 * pager under them like Home's, and the region in the corner of the title row.
 */
@Composable
fun ChartScreen(
    viewModel: ChartsViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideo: (String, List<QueueItem>) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()
    val openFailed by viewModel.openFailed.collectAsStateWithLifecycle()

    ChartContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        opening = opening,
        openFailed = openFailed,
        onBack = onBack,
        onOpenSettings = onOpenSettings,
        onSelectRegion = viewModel::selectRegion,
        onRetry = viewModel::retry,
        onOpenRow = { video, chart -> viewModel.openVideo(video, chart, onOpenVideo) },
    )
}

@Composable
fun ChartContent(
    state: ChartsState,
    mediaBaseUrl: String,
    opening: String,
    openFailed: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectRegion: (ChartRegion) -> Unit,
    onRetry: (ChartKind) -> Unit,
    onOpenRow: (Video, Chart) -> Unit,
    pager: PagerState = rememberPagerState { ChartKind.entries.size },
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    // A region's chart is a different list from the other region's, so it
    // opens at its own top rather than at the other one's scroll.
    val lists = remember(state.region) { ChartKind.entries.associateWith { LazyListState() } }

    // Only the pager records. The chips and the region pill are sampled glass,
    // and a sampled pane inside the layer it samples overflows the render
    // thread's stack.
    Box(Modifier.fillMaxSize().background(Tokens.bg)) {
        val current = ChartKind.entries[pager.currentPage]
        CollapsingTabPager(
            state = pager,
            topInset = detailTopChrome(),
            quickReturn = true,
            strip = {
                ChipStrip(
                    chips = ChartKind.entries,
                    selected = current,
                    onSelect = { kind ->
                        scope.launch {
                            if (kind == current) lists.getValue(kind).animateScrollToItem(0)
                            else pager.animateScrollToPage(kind.ordinal)
                        }
                    },
                    key = { it.name },
                    label = { chartLabel(it, strings) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            // Its own ground: with quick return it comes back over rows.
            header = {
                Row(
                    Modifier.fillMaxWidth().background(Tokens.bg).padding(end = Space.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScreenTitle(strings.chartTitle, Modifier.weight(1f))
                    RegionPill(state.region, strings, onSelectRegion)
                }
            },
            modifier = Modifier.fillMaxSize(),
            pagerModifier = Modifier.glassSource(),
        ) { page ->
            val kind = ChartKind.entries[page]
            ChartPage(
                page = state.page(kind),
                listState = lists.getValue(kind),
                mediaBaseUrl = mediaBaseUrl,
                opening = opening,
                openFailed = openFailed,
                onOpenSettings = onOpenSettings,
                onRetry = { onRetry(kind) },
                onOpenRow = onOpenRow,
            )
        }
        DetailBack(onBack, strings.back)
    }
}

fun chartLabel(kind: ChartKind, strings: Strings): String = when (kind) {
    ChartKind.TopVideos -> strings.chartTopVideos
    ChartKind.DailyVideos -> strings.chartDailyVideos
    ChartKind.TopSongs -> strings.chartTopSongs
}

/**
 * Shows the region in use; a press opens a menu of the others. A chip's size
 * and material, so it reads as one of the choices beside the title rather
 * than a button louder than it.
 */
@Composable
private fun RegionPill(region: ChartRegion, strings: Strings, onSelect: (ChartRegion) -> Unit) {
    val (anchor, show) = rememberMenuAnchor()
    Row(
        anchor
            .height(Size.chip)
            .pressableLiquidGlass(GlassRadius.control) {
                show(regionChoices(region).map { MenuAction(regionLabel(it, strings), checked = false) { onSelect(it) } })
            }
            .padding(horizontal = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(GlobeIcon, contentDescription = null, tint = Tokens.text, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Space.xs))
        Text(regionLabel(region, strings), color = Tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** Every region but the one on screen, in the order the page knows them: choosing the current one does nothing. */
internal fun regionChoices(current: ChartRegion): List<ChartRegion> = ChartRegion.entries.filter { it != current }

private fun regionLabel(region: ChartRegion, strings: Strings): String = when (region) {
    ChartRegion.Vietnam -> strings.chartVietnam
    ChartRegion.Global -> strings.chartGlobal
    ChartRegion.UnitedStates -> strings.chartUnitedStates
}

@Composable
private fun ChartPage(
    page: ChartPageState,
    listState: LazyListState,
    mediaBaseUrl: String,
    opening: String,
    openFailed: Boolean,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onOpenRow: (Video, Chart) -> Unit,
) {
    val strings = LocalStrings.current
    TabScaffold(
        loading = page is ChartPageState.Loading,
        needsServer = page is ChartPageState.NeedsServer,
        failure = (page as? ChartPageState.Failed)?.message.orEmpty(),
        noServerTitle = strings.noServerTitle,
        setTheAddress = strings.setTheAddress,
        couldNotReach = strings.couldNotReach,
        tryAgain = strings.tryAgain,
        onOpenSettings = onOpenSettings,
        onRetry = onRetry,
        skeleton = { ChartSkeleton() },
        skeletonTop = LocalCollapsingTopInset.current,
    ) {
        val chart = (page as? ChartPageState.Ready)?.chart ?: return@TabScaffold
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = collapsingListPadding(),
        ) {
            item(key = "header") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.chartChecked(formatRelative(chart.checkedAt, strings)),
                        color = Tokens.text2,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    chart.entries.firstOrNull()?.let { first ->
                        GlassPill(PlayIcon, strings.chartPlayAll, { onOpenRow(first.video, chart) })
                    }
                }
            }
            if (openFailed) {
                item(key = "open-failed") {
                    Text(
                        text = strings.youtubeUnreachable,
                        color = Tokens.text2,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
                    )
                }
            }
            items(chart.entries, key = { it.video.id }) { entry ->
                ChartRow(
                    entry = entry,
                    mediaBaseUrl = mediaBaseUrl,
                    opening = opening == entry.video.id,
                    onClick = { onOpenRow(entry.video, chart) },
                )
            }
        }
    }
}

private val RankColumn = 40.dp
private val ThumbnailWidth = 120.dp

@Composable
private fun ChartRow(entry: ChartEntry, mediaBaseUrl: String, opening: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(enabled = !opening, onClick = onClick)
            .padding(start = Space.sm, end = Space.lg, top = Space.xs, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(RankColumn), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = entry.rank.toString(),
                color = Tokens.text,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            MoveMark(entry.move)
        }
        Box(Modifier.width(ThumbnailWidth).aspectRatio(16f / 9f).clip(RoundedCornerShape(Radius.thumbnail / 2))) {
            AsyncImage(
                model = imageModel(mediaBaseUrl, entry.video.thumbnailPath),
                contentDescription = entry.video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(Tokens.surface),
            )
            if (entry.video.durationSeconds > 0) DurationBadge(entry.video.durationSeconds)
            if (opening) OpeningOverlay()
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.video.title,
                color = Tokens.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.video.channel.name,
                color = Tokens.text2,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val RiseColor = Color(0xFF2BA640)

/** ▲ and ▼ are drawn, not typed: a different shape for each way, a number beside. */
@Composable
private fun MoveMark(move: RankMove) {
    val strings = LocalStrings.current
    Box(Modifier.heightIn(min = 16.dp), contentAlignment = Alignment.Center) {
        when (move) {
            is RankMove.Up -> Movement(UpIcon, move.places, RiseColor, strings.chartUp(move.places))
            is RankMove.Down -> Movement(DownIcon, move.places, Tokens.brand, strings.chartDown(move.places))
            RankMove.Same -> Box(
                Modifier
                    .size(width = 8.dp, height = 2.dp)
                    .background(Tokens.text2)
                    .semantics { contentDescription = strings.chartSame },
            )
            RankMove.New -> Text(
                text = strings.chartNew,
                color = Tokens.link,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            RankMove.Untracked -> Unit
        }
    }
}

@Composable
private fun Movement(icon: ImageVector, places: Int, color: Color, spoken: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(8.dp))
        Spacer(Modifier.width(2.dp))
        Text(places.toString(), color = color, fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** The rows as [ChartRow] lays them out, while the chart is on its way. */
@Composable
private fun ChartSkeleton() {
    val shade = skeletonShade()
    Column(Modifier.fillMaxWidth().padding(top = Space.sm)) {
        repeat(8) {
            Row(
                Modifier.fillMaxWidth().padding(start = Space.sm, end = Space.lg, top = Space.xs, bottom = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(RankColumn), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(shade))
                }
                Box(
                    Modifier.width(ThumbnailWidth).aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(Radius.thumbnail / 2)).background(shade),
                )
                Spacer(Modifier.width(Space.md))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(4.dp)).background(shade))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(96.dp).height(12.dp).clip(RoundedCornerShape(4.dp)).background(shade))
                }
            }
        }
    }
}

private val UpIcon: ImageVector by lazy { triangle("Up", pointsUp = true) }
private val DownIcon: ImageVector by lazy { triangle("Down", pointsUp = false) }

private fun triangle(name: String, pointsUp: Boolean) =
    ImageVector.Builder(name, 8.dp, 8.dp, 8f, 8f).path(fill = SolidColor(Color.White)) {
        if (pointsUp) {
            moveTo(4f, 1f); lineTo(8f, 7f); lineTo(0f, 7f); close()
        } else {
            moveTo(0f, 1f); lineTo(8f, 1f); lineTo(4f, 7f); close()
        }
    }.build()

/** A globe: a circle, its equator and one meridian's outline. */
private val GlobeIcon: ImageVector by lazy {
    stroke("Globe") {
        moveTo(3f, 12f)
        curveTo(3f, 7f, 7f, 3f, 12f, 3f); curveTo(17f, 3f, 21f, 7f, 21f, 12f)
        curveTo(21f, 17f, 17f, 21f, 12f, 21f); curveTo(7f, 21f, 3f, 17f, 3f, 12f); close()
        moveTo(3f, 12f); lineTo(21f, 12f)
        moveTo(12f, 3f); curveTo(9.5f, 6f, 9.5f, 18f, 12f, 21f)
        moveTo(12f, 3f); curveTo(14.5f, 6f, 14.5f, 18f, 12f, 21f)
    }
}

// --- previews ---------------------------------------------------------------

private fun sampleVideo(id: String, title: String, artist: String, inLibrary: Boolean = false) = Video(
    id = id,
    title = title,
    channel = Channel(id = "", name = artist, handle = "", avatarPath = ""),
    durationSeconds = 200,
    viewCount = 30_000_000,
    publishedAt = "",
    thumbnailPath = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
    sourceUrl = "https://www.youtube.com/watch?v=$id",
    inLibrary = inLibrary,
)

private fun sampleChart(kind: ChartKind) = Chart(
    kind = kind,
    region = ChartRegion.Vietnam,
    title = "Top 100 Music Videos Vietnam",
    checkedAt = "2026-12-10T04:19:32Z",
    entries = listOf(
        ChartEntry(1, RankMove.Up(2), sampleVideo("hGu7BVQy5G0", "Như Một Người Rưng | Official M/V", "OSAD Official")),
        ChartEntry(2, RankMove.Same, sampleVideo("L-m02SZQtTI", "500K NHẠC LỘN XỘN SIÊU PEAK", "Việt Mino")),
        ChartEntry(3, RankMove.Down(2), sampleVideo("KIvToUOc2Tc", "SON TUNG M-TP | SUPERCAR | OFFICIAL MUSIC VIDEO", "Sơn Tùng M-TP Official", true)),
        ChartEntry(4, RankMove.New, sampleVideo("hdG28jrzjmU", "TRÚC NHÂN ft. MIN | CHUYỆN TÌNH TỨ CỨ TỪ TỪ TÍNH", "Trúc Nhân")),
    ),
)

private fun stateWith(page: (ChartKind) -> ChartPageState) =
    ChartsState(ChartRegion.Vietnam, ChartKind.entries.associateWith(page))

@Composable
private fun preview(state: ChartsState) = MytubeTheme {
    ChartContent(
        state = state,
        mediaBaseUrl = "",
        opening = "",
        openFailed = false,
        onBack = {},
        onOpenSettings = {},
        onSelectRegion = {},
        onRetry = {},
        onOpenRow = { _, _ -> },
    )
}

@Preview
@Composable
private fun ChartPreview() = preview(stateWith { ChartPageState.Ready(sampleChart(it)) })

@Preview
@Composable
private fun ChartLoadingPreview() = preview(stateWith { ChartPageState.Loading })

@Preview
@Composable
private fun ChartFailedPreview() = preview(stateWith { ChartPageState.Failed("gateway answered 502") })

@Preview
@Composable
private fun ChartNoServerPreview() = preview(stateWith { ChartPageState.NeedsServer })

@Preview
@Composable
private fun ChartVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        preview(stateWith { ChartPageState.Ready(sampleChart(it)) })
    }
}
