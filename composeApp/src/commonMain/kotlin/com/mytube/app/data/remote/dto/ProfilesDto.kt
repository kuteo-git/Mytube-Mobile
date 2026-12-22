package com.mytube.app.data.remote.dto

import com.mytube.app.domain.model.Profile
import com.mytube.app.domain.model.VoiceCatalogue
import kotlinx.serialization.Serializable

@Serializable
data class ProfilesDto(val profiles: List<ProfileDto> = emptyList())

@Serializable
data class ProfileDto(val id: String = "", val name: String = "")

fun ProfileDto.toDomain() = Profile(id = id, name = name)

/** `GET /api/tts/voices`: the household's default and the speech service's list. */
@Serializable
data class SpeakRequestDto(val text: String, val voice: String, val stream: Boolean)

@Serializable
data class VoiceListDto(val default: String? = null, val voices: List<String>? = null)

fun VoiceListDto.toDomain() = VoiceCatalogue(
    householdDefault = default.orEmpty(),
    voices = voices.orEmpty().filter { it.isNotBlank() },
)
