package com.mytube.app.data.remote.dto

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.domain.model.ClipReaction
import kotlinx.serialization.Serializable

@Serializable
data class ClipsDto(val clips: List<ClipDto>? = null)

@Serializable
data class ClipDto(
    val id: String? = null,
    val handle: String? = null,
    val channelName: String? = null,
    val text: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val durationSeconds: Double? = null,
    val likes: Long? = null,
    val viewCount: Long? = null,
    val publishedAt: String? = null,
    val reaction: String? = null,
    val saved: Boolean? = null,
    val followed: Boolean? = null,
    val captions: ClipCaptionsDto? = null,
)

@Serializable
data class ClipCaptionsDto(
    val language: String? = null,
    val videoId: String? = null,
    val url: String? = null,
    val vietnameseUrl: String? = null,
)

@Serializable
data class ClipChannelsDto(val channels: List<ClipChannelDto>? = null)

@Serializable
data class ClipChannelDto(val handle: String? = null, val name: String? = null)

@Serializable
data class ClipGenresDto(val genres: List<ClipChoiceDto>? = null)

@Serializable
data class ClipRegionsDto(val regions: List<ClipChoiceDto>? = null)

@Serializable
data class ClipChoiceDto(val key: String? = null, val chosen: Boolean? = null)

@Serializable
data class ClipViewBody(val watchedSeconds: Double, val loops: Int, val picked: Boolean)

@Serializable
data class ClipReactionBody(val reaction: String)

@Serializable
data class ClipChoicesBody(val keys: List<String>)

/** A clip with no id cannot be asked for, and is left out. */
fun ClipsDto.toDomain(): List<Clip> = clips.orEmpty().mapNotNull { it.toDomain() }

private fun ClipDto.toDomain(): Clip? {
    val id = id?.ifBlank { null } ?: return null
    val width = width ?: 0
    val height = height ?: 0
    return Clip(
        id = id,
        handle = handle.orEmpty(),
        channelName = channelName?.ifBlank { null } ?: handle.orEmpty(),
        text = text.orEmpty(),
        aspect = if (width > 0 && height > 0) width.toFloat() / height else PHONE_ASPECT,
        durationSeconds = durationSeconds ?: 0.0,
        likes = likes ?: 0,
        viewCount = viewCount ?: 0,
        publishedAt = publishedAt.orEmpty(),
        reaction = ClipReaction.entries.firstOrNull { it.wireName == reaction } ?: ClipReaction.None,
        saved = saved ?: false,
        followed = followed ?: false,
        captions = captions?.toDomain() ?: ClipCaptions.None,
    )
}

private fun ClipCaptionsDto.toDomain(): ClipCaptions {
    val path = url?.ifBlank { null } ?: return ClipCaptions.None
    val videoId = videoId?.ifBlank { null } ?: return ClipCaptions.None
    return ClipCaptions.Spoken(language.orEmpty(), videoId, path, vietnameseUrl.orEmpty())
}

/** What nearly every clip is, for one whose size was not said. */
private const val PHONE_ASPECT = 9f / 16f

val ClipReaction.wireName: String
    get() = when (this) {
        ClipReaction.None -> "none"
        ClipReaction.Like -> "like"
        ClipReaction.Dislike -> "dislike"
    }

fun ClipChannelsDto.toDomain(): List<ClipChannel> = channels.orEmpty().mapNotNull { dto ->
    val handle = dto.handle?.ifBlank { null } ?: return@mapNotNull null
    ClipChannel(handle, dto.name?.ifBlank { null } ?: handle)
}

fun ClipGenresDto.toDomain(): List<ClipChoice> = genres.toDomain()

fun ClipRegionsDto.toDomain(): List<ClipChoice> = regions.toDomain()

private fun List<ClipChoiceDto>?.toDomain(): List<ClipChoice> = orEmpty().mapNotNull { dto ->
    ClipChoice(dto.key?.ifBlank { null } ?: return@mapNotNull null, dto.chosen ?: false)
}
