package com.mytube.app.data.remote.dto

import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.InstallFile
import com.mytube.app.domain.model.InstallProfile
import com.mytube.app.domain.model.ReleaseNotes
import kotlinx.serialization.Serializable

/** `latest.json`, written by `tools/release-manifest.py` and attached to every release. */
@Serializable
data class AppReleaseDto(
    val version: String? = null,
    val versionCode: Int? = null,
    val notes: NotesDto? = null,
    val android: ApkDto? = null,
    val ios: IosDto? = null,
) {
    @Serializable
    data class NotesDto(val en: String? = null, val vi: String? = null)

    @Serializable
    data class ApkDto(
        val url: String? = null,
        val sha256: String? = null,
        val size: Long? = null,
        val profiles: List<ProfileDto>? = null,
    )

    @Serializable
    data class ProfileDto(
        val minApi: Int? = null,
        val maxApi: Int? = null,
        val url: String? = null,
        val sha256: String? = null,
        val size: Long? = null,
    )

    @Serializable
    data class IosDto(val source: String? = null, val ipa: String? = null)
}

/** Throws [IllegalArgumentException] for an answer that names no version. */
fun AppReleaseDto.toDomain(): AppRelease = AppRelease(
    version = requireNotNull(version?.takeIf { it.isNotBlank() }) { "latest.json names no version" },
    code = requireNotNull(versionCode) { "latest.json names no versionCode" },
    notes = ReleaseNotes(english = notes?.en.orEmpty(), vietnamese = notes?.vi.orEmpty()),
    apk = installFile(android?.url, android?.sha256, android?.size),
    profiles = android?.profiles.orEmpty().map {
        InstallProfile(it.minApi ?: 0, it.maxApi ?: Int.MAX_VALUE, installFile(it.url, it.sha256, it.size))
    },
    iosSource = ios?.source.orEmpty(),
    ipa = ios?.ipa.orEmpty(),
)

private fun installFile(url: String?, sha256: String?, size: Long?) =
    InstallFile(url.orEmpty(), sha256.orEmpty().lowercase(), size ?: 0L)
