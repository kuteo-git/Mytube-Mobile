package com.mytube.app.domain.repository

import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion

/**
 * YouTube's music charts, as the server keeps them.
 *
 * Its own port rather than more of [VideoRepository]: that one answers about the
 * catalogue and the videos a person opens, this about a ranking somebody else
 * publishes, and the Charts page and the television's shelves need nothing else.
 */
interface ChartRepository {
    /** Throws when the server cannot be reached or has never fetched the chart. */
    suspend fun chart(kind: ChartKind, region: ChartRegion): Chart
}
