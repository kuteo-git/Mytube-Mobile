package com.mytube.app.domain.repository

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipGenre
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.domain.model.ClipWatch

interface ClipRepository {
    /**
     * More clips this profile has never seen. [have] is what the screen holds
     * already; views the server has not heard of yet are added to it here.
     */
    suspend fun next(count: Int, have: List<String>): List<Clip>

    /**
     * Kept on the device until the server has it, under the profile that
     * watched: a view lost is a clip shown twice.
     */
    suspend fun watched(watch: ClipWatch)

    suspend fun react(clipId: String, reaction: ClipReaction)
    suspend fun save(clipId: String, saved: Boolean)

    /** Newest saved first. */
    suspend fun saved(offset: Int): List<Clip>
    suspend fun follow(handle: String, followed: Boolean)
    suspend fun followed(): List<ClipChannel>
    suspend fun genres(): List<ClipGenre>
    suspend fun chooseGenres(keys: List<String>)
}
