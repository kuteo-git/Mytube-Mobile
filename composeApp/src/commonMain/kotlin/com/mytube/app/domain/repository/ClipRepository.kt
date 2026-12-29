package com.mytube.app.domain.repository

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.ClipWatch
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.TranslationStyle

interface ClipRepository {
    /**
     * More clips this profile has never seen. [have] is what the screen holds
     * already; views the server has not heard of yet are added to it here.
     */
    suspend fun next(count: Int, have: List<String>): List<Clip>

    /**
     * Up to [count] clips to pick from by their covers: those of [keep] this
     * profile may still be shown, in that order, then others. None is one whose
     * view is on its way to the server. Being here is not being seen.
     */
    suspend fun covers(count: Int, keep: List<String>): List<Clip>

    /**
     * Kept on the device until the server has it, under [profileId], the one that
     * watched: a view lost is a clip shown twice. Empty is the one this device
     * has stored, for a clip watched before the screen has read it.
     */
    suspend fun watched(profileId: String, watch: ClipWatch)

    /** The captions at [path], one of [ClipCaptions.Spoken]'s two. */
    suspend fun captions(path: String): List<SubtitleCue>

    /** Has the server speak the start of a clip not yet swiped to. */
    suspend fun prepareSpeech(clipId: String, style: TranslationStyle, ttsVoice: String)

    suspend fun react(clipId: String, reaction: ClipReaction)
    suspend fun save(clipId: String, saved: Boolean)

    /** Newest saved first. */
    suspend fun saved(offset: Int): List<Clip>
    suspend fun follow(handle: String, followed: Boolean)
    suspend fun followed(): List<ClipChannel>
    suspend fun genres(): List<ClipChoice>
    suspend fun chooseGenres(keys: List<String>)
    suspend fun regions(): List<ClipChoice>

    /** Never none: there would be no clip to give. */
    suspend fun chooseRegions(keys: List<String>)
}

/** Every saved clip: the server gives them a page at a time. */
suspend fun ClipRepository.everySaved(): List<Clip> {
    val all = mutableListOf<Clip>()
    do {
        val page = saved(all.size)
        all += page
    } while (page.isNotEmpty())
    return all.distinctBy { it.id }
}
