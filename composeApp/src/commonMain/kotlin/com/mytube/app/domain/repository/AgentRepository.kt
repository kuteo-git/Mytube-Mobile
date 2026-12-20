package com.mytube.app.domain.repository

import com.mytube.app.domain.model.AgentAbout
import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentTurn
import com.mytube.app.domain.model.VideoGuide
import kotlinx.coroutines.flow.Flow

/**
 * The gateway's search agent.
 *
 * A flow, not a suspend function: the answer comes in pieces and each is drawn
 * as it lands. Cancelling the collection ends the request, which is how a new
 * question replaces one still being answered.
 */
interface AgentRepository {
    /**
     * The gateway reads the question with the conversation it keeps for this
     * profile, or for this profile over the video [about] names.
     */
    fun ask(question: String, about: AgentAbout): Flow<AgentEvent>

    /** The last turns of the conversation [about] names, oldest first, as the gateway kept them. */
    suspend fun conversation(about: AgentAbout): List<AgentTurn>

    /** A video's chapters and the questions worth asking about it. */
    suspend fun guide(videoId: String): VideoGuide

    /**
     * Things this member might ask now, written by the gateway from what they
     * watch; empty when it has none to give.
     */
    suspend fun suggestions(): List<String>

    /** The words of a question spoken into the remote, a wav; empty when none were made out. Throws when nobody can listen. */
    suspend fun hear(wav: ByteArray): String
}
