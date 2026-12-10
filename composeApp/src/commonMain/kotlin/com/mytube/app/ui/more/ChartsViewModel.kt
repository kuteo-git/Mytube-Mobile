package com.mytube.app.ui.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChartRepository
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.domain.repository.VideoRepository
import com.mytube.app.ui.UpstreamOpener
import com.mytube.app.ui.toScreenState
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ChartPageState {
    data object Loading : ChartPageState
    data object NeedsServer : ChartPageState
    data class Failed(val message: String) : ChartPageState
    data class Ready(val chart: Chart) : ChartPageState
}

data class ChartsState(
    val region: ChartRegion,
    /** One answer per chart of [region], in [ChartKind] order. */
    val pages: Map<ChartKind, ChartPageState>,
) {
    fun page(kind: ChartKind): ChartPageState = pages.getValue(kind)
}

/**
 * The Charts page: three charts of one region, the region remembered per device.
 *
 * Answers are kept per chart *and* region, so switching back to a region shows
 * what was already fetched, and an answer that lands after the region changed
 * goes to the region it was asked for rather than onto the screen.
 */
class ChartsViewModel(
    private val charts: ChartRepository,
    private val preferences: PreferencesRepository,
    videos: VideoRepository,
) : ViewModel() {

    private val region = MutableStateFlow<ChartRegion?>(null)
    private val answers = MutableStateFlow<Map<Pair<ChartKind, ChartRegion>, ChartPageState>>(emptyMap())

    val state: StateFlow<ChartsState> = combine(region, answers) { region, answers -> stateOf(region, answers) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, stateOf(null, emptyMap()))

    private val opener = UpstreamOpener(videos, viewModelScope)
    val opening: StateFlow<String> = opener.opening
    val openFailed: StateFlow<Boolean> = opener.openFailed

    init {
        viewModelScope.launch {
            val stored = preferences.chartRegion()
            // A region picked while the stored one was being read is the newer question.
            if (region.value == null) show(stored)
        }
    }

    fun selectRegion(picked: ChartRegion) {
        if (picked == region.value) return
        show(picked)
        viewModelScope.launch { preferences.setChartRegion(picked) }
    }

    fun retry(kind: ChartKind) {
        val shown = region.value ?: return
        load(kind, shown)
    }

    /** Opens a row with the rest of its chart, in rank order, as up next. */
    fun openVideo(video: Video, chart: Chart, onOpened: (String, List<QueueItem>) -> Unit) =
        opener.open(video, chart.entries.map { QueueItem(it.video) }, onOpened)

    private fun show(picked: ChartRegion) {
        region.value = picked
        ChartKind.entries
            .filter { answers.value[it to picked] !is ChartPageState.Ready }
            .forEach { load(it, picked) }
    }

    private fun load(kind: ChartKind, region: ChartRegion) {
        answers.update { it + ((kind to region) to ChartPageState.Loading) }
        viewModelScope.launch {
            val answer = runCatching { charts.chart(kind, region) }.fold(
                onSuccess = { ChartPageState.Ready(it) },
                onFailure = {
                    if (it is CancellationException) throw it
                    it.toScreenState(ChartPageState.NeedsServer, ChartPageState::Failed)
                },
            )
            answers.update { it + ((kind to region) to answer) }
        }
    }

    private fun stateOf(region: ChartRegion?, answers: Map<Pair<ChartKind, ChartRegion>, ChartPageState>) =
        ChartsState(
            region = region ?: ChartRegion.Vietnam,
            pages = ChartKind.entries.associateWith { kind ->
                region?.let { answers[kind to it] } ?: ChartPageState.Loading
            },
        )
}
