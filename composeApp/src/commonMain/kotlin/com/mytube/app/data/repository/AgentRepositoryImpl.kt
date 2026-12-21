package com.mytube.app.data.repository

import com.mytube.app.data.remote.GatewayDataSource
import com.mytube.app.data.remote.dto.AgentRequestDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.AgentAbout
import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentTurn
import com.mytube.app.domain.model.VideoGuide
import com.mytube.app.domain.repository.AgentRepository
import com.mytube.app.domain.repository.ServerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class AgentRepositoryImpl(
    private val gateway: GatewayDataSource,
    private val server: ServerRepository,
    /** The app's language: the agent answers in it, and Plex titles come in it. */
    private val language: suspend () -> String,
) : AgentRepository {

    override fun ask(question: String, about: AgentAbout): Flow<AgentEvent> = flow {
        val request = when (about) {
            AgentAbout.Anything -> AgentRequestDto(question = question)
            is AgentAbout.Video -> AgentRequestDto(question = question, videoId = about.id, positionSeconds = about.atSeconds)
        }
        val events = gateway.agentSearch(
            server.requireBaseUrl(),
            server.profileId(),
            language(),
            request,
        )
        events.collect { line -> line.toDomain().forEach { emit(it) } }
    }

    override suspend fun conversation(about: AgentAbout): List<AgentTurn> {
        val videoId = (about as? AgentAbout.Video)?.id.orEmpty()
        return gateway.agentConversation(server.requireBaseUrl(), server.profileId(), language(), videoId).turns.map { it.toDomain() }
    }

    override suspend fun guide(videoId: String): VideoGuide =
        gateway.videoChapters(server.requireBaseUrl(), server.profileId(), language(), videoId).toDomain()

    override suspend fun suggestions(): List<String> =
        gateway.agentSuggestions(server.requireBaseUrl(), server.profileId(), language())
            .chips.map { it.trim() }.filter { it.isNotEmpty() }

    override suspend fun hear(wav: ByteArray): String =
        gateway.agentHear(server.requireBaseUrl(), server.profileId(), wav).text?.trim().orEmpty()
}
