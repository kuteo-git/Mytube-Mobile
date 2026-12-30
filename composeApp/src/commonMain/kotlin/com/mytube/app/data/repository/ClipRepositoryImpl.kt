package com.mytube.app.data.repository

import com.mytube.app.data.local.KeptClipViews
import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.remote.GatewayDataSource
import com.mytube.app.data.remote.dto.ClipViewBody
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.ClipWatch
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.parseWebVtt
import com.mytube.app.domain.repository.ClipRepository
import com.mytube.app.domain.repository.ServerRepository

class ClipRepositoryImpl(
    private val gateway: GatewayDataSource,
    private val server: ServerRepository,
    settings: SettingsDataSource,
) : ClipRepository {
    private val views = KeptClipViews(settings)

    override suspend fun next(count: Int, have: List<String>): List<Clip> {
        send()
        val profile = server.profileId()
        return gateway.nextClips(server.requireBaseUrl(), profile, count, (have + unheard(profile)).distinct()).toDomain()
    }

    override suspend fun covers(count: Int, keep: List<String>): List<Clip> {
        send()
        val profile = server.profileId()
        val clips = gateway.clipCovers(server.requireBaseUrl(), profile, count, keep).toDomain()
        val unheard = unheard(profile)
        return clips.filterNot { it.id in unheard }
    }

    private suspend fun unheard(profile: String): Set<String> =
        views.waiting().filter { it.profile == profile }.mapTo(HashSet()) { it.clip }

    override suspend fun watched(profileId: String, watch: ClipWatch) {
        views.keep(profileId.ifEmpty { server.profileId() }, watch)
        send()
    }

    private suspend fun send() = views.send { view ->
        gateway.clipWatched(server.requireBaseUrl(), view.profile, view.clip, ClipViewBody(view.seconds, view.loops, view.picked))
    }

    override suspend fun captions(path: String): List<SubtitleCue> =
        parseWebVtt(gateway.subtitleFile(server.requireBaseUrl().trimEnd('/') + path))

    override suspend fun prepareSpeech(clipId: String, style: TranslationStyle, ttsVoice: String) =
        gateway.prepareClipSpeech(server.requireBaseUrl(), server.profileId(), clipId, style.wire, ttsVoice)

    override suspend fun react(clipId: String, reaction: ClipReaction) =
        gateway.reactToClip(server.requireBaseUrl(), server.profileId(), clipId, reaction)

    override suspend fun save(clipId: String, saved: Boolean) =
        gateway.saveClip(server.requireBaseUrl(), server.profileId(), clipId, saved)

    override suspend fun saved(offset: Int): List<Clip> =
        gateway.savedClips(server.requireBaseUrl(), server.profileId(), offset).toDomain()

    override suspend fun follow(handle: String, followed: Boolean) =
        gateway.followClipChannel(server.requireBaseUrl(), server.profileId(), handle, followed)

    override suspend fun followed(): List<ClipChannel> =
        gateway.clipChannels(server.requireBaseUrl(), server.profileId()).toDomain()

    override suspend fun genres(): List<ClipChoice> =
        gateway.clipGenres(server.requireBaseUrl(), server.profileId()).toDomain()

    override suspend fun chooseGenres(keys: List<String>) =
        gateway.chooseClipGenres(server.requireBaseUrl(), server.profileId(), keys)

    override suspend fun regions(): List<ClipChoice> =
        gateway.clipRegions(server.requireBaseUrl(), server.profileId()).toDomain()

    override suspend fun chooseRegions(keys: List<String>) =
        gateway.chooseClipRegions(server.requireBaseUrl(), server.profileId(), keys)
}
