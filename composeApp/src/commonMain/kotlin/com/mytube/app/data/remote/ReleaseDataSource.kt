package com.mytube.app.data.remote

import com.mytube.app.data.remote.dto.AppReleaseDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

/**
 * The newest release's `latest.json`, straight from GitHub: the one address
 * this app asks outside the house.
 *
 * The release's own file, not `api.github.com`, which answers sixty questions
 * an hour for the whole house.
 */
class ReleaseDataSource(private val client: HttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): AppReleaseDto {
        val answer = client.get(LATEST)
        check(answer.status.isSuccess()) { "GitHub answered ${answer.status.value}" }
        // Read as text: GitHub serves it as a plain download, not as JSON.
        return json.decodeFromString(answer.bodyAsText())
    }

    private companion object {
        const val LATEST = "https://github.com/kuteo-git/Mytube-Mobile/releases/latest/download/latest.json"
    }
}
