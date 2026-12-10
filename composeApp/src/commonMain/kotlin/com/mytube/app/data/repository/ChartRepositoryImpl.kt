package com.mytube.app.data.repository

import com.mytube.app.data.remote.GatewayDataSource
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.Chart
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.repository.ChartRepository
import com.mytube.app.domain.repository.ServerRepository

class ChartRepositoryImpl(
    private val gateway: GatewayDataSource,
    private val server: ServerRepository,
) : ChartRepository {

    override suspend fun chart(kind: ChartKind, region: ChartRegion): Chart =
        gateway.chart(server.requireBaseUrl(), server.profileId(), kind, region).toDomain(kind, region)
}
