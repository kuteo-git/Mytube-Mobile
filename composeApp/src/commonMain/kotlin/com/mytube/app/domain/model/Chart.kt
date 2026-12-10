package com.mytube.app.domain.model

/** One of YouTube's music charts, in the order the Charts page shows them. */
enum class ChartKind { TopVideos, DailyVideos, TopSongs }

/** Whose chart: the household's country, everyone's, or one more country's. */
enum class ChartRegion { Vietnam, Global, UnitedStates }

/**
 * Where a row stood before. A sealed type rather than a signed number, because
 * "new on the chart" and "nothing to compare with" are not distances, and a
 * zero would have to mean one of them.
 */
sealed interface RankMove {
    data class Up(val places: Int) : RankMove
    data class Down(val places: Int) : RankMove
    data object Same : RankMove
    /** Not on the previous chart. */
    data object New : RankMove
    /** The chart has no previous order yet, so nothing has moved. Draws nothing. */
    data object Untracked : RankMove
}

data class ChartEntry(
    val rank: Int,
    val move: RankMove,
    val video: Video,
)

data class Chart(
    val kind: ChartKind,
    val region: ChartRegion,
    val title: String,
    /** ISO-8601: when the server last confirmed this order with YouTube. */
    val checkedAt: String,
    val entries: List<ChartEntry>,
)
