package com.mytube.app.domain.repository

import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentTurn
import kotlinx.coroutines.flow.Flow

/**
 * The gateway's search agent.
 *
 * A flow, not a suspend function: the answer comes in pieces and each is drawn
 * as it lands. Cancelling the collection ends the request, which is how a new
 * question replaces one still being answered.
 */
interface AgentRepository {
    /** The gateway reads the question with the conversation it keeps for this profile. */
    fun ask(question: String): Flow<AgentEvent>

    /** This profile's last turns, oldest first, as the gateway kept them. */
    suspend fun conversation(): List<AgentTurn>

    /**
     * Things this member might ask now, written by the gateway from what they
     * watch; empty when it has none to give.
     */
    suspend fun suggestions(): List<String>

    /** The words of a question spoken into the remote, a wav; empty when none were made out. Throws when nobody can listen. */
    suspend fun hear(wav: ByteArray): String
}
