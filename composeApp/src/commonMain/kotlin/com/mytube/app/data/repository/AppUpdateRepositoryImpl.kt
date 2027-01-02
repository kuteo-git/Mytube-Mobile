package com.mytube.app.data.repository

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.local.SettingsKeys
import com.mytube.app.data.remote.ReleaseDataSource
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.repository.AppUpdateRepository

class AppUpdateRepositoryImpl(
    private val releases: ReleaseDataSource,
    private val settings: SettingsDataSource,
) : AppUpdateRepository {

    override suspend fun latest(): AppRelease = releases.latest().toDomain()

    override suspend fun answeredCode(): Int = settings.get(SettingsKeys.UPDATE_ANSWERED)?.toIntOrNull() ?: 0

    override suspend fun setAnsweredCode(code: Int) = settings.set(SettingsKeys.UPDATE_ANSWERED, code.toString())
}
