package com.mytube.app.domain.model

/**
 * The TTS voices a device can read narration in.
 *
 * [voices] is empty when the speech service publishes no list (OpenAI's API
 * has none): the device then offers only a typed name. [householdDefault] is
 * what a device reads in until it chooses, and empty when the server did not
 * answer.
 */
data class VoiceCatalogue(val householdDefault: String, val voices: List<String>) {
    val isListed: Boolean get() = voices.isNotEmpty()

    companion object {
        val Unknown = VoiceCatalogue(householdDefault = "", voices = emptyList())
    }
}
