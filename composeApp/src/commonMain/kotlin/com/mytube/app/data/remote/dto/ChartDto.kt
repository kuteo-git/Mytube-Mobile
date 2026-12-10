package com.mytube.app.data.remote.dto

import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartEntry
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.RankMove
import kotlinx.serialization.Serializable

/** `GET /api/charts/{chart}?region=` */
@Serializable
data class ChartDto(
    val title: String = "",
    val checkedAt: String = "",
    val hasPrevious: Boolean = false,
    val entries: List<ChartEntryDto> = emptyList(),
)

@Serializable
data class ChartEntryDto(
    val rank: Int = 0,
    /** Zero when the video was not on the previous order. */
    val previousRank: Int = 0,
    val video: ExternalVideoDto = ExternalVideoDto(),
)

val ChartKind.wireName: String
    get() = when (this) {
        ChartKind.TopVideos -> "top-videos"
        ChartKind.DailyVideos -> "daily-videos"
        ChartKind.TopSongs -> "top-songs"
    }

val ChartRegion.wireName: String
    get() = when (this) {
        ChartRegion.Vietnam -> "vn"
        ChartRegion.Global -> "global"
        ChartRegion.UnitedStates -> "us"
    }

fun rankMove(rank: Int, previousRank: Int, hasPrevious: Boolean): RankMove = when {
    !hasPrevious -> RankMove.Untracked
    previousRank == 0 -> RankMove.New
    previousRank > rank -> RankMove.Up(previousRank - rank)
    previousRank < rank -> RankMove.Down(rank - previousRank)
    else -> RankMove.Same
}

fun ChartDto.toDomain(kind: ChartKind, region: ChartRegion): Chart = Chart(
    kind = kind,
    region = region,
    title = title,
    checkedAt = checkedAt,
    entries = entries.map { ChartEntry(it.rank, rankMove(it.rank, it.previousRank, hasPrevious), it.video.toDomain()) },
)
