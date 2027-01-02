package com.mytube.app

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.ui.i18n.Language
import com.mytube.app.ui.i18n.deviceLanguage
import com.mytube.app.ui.tv.RemoteMicrophone
import com.mytube.app.data.remote.GatewayDataSource
import com.mytube.app.data.remote.ReleaseDataSource
import com.mytube.app.data.repository.AppUpdateRepositoryImpl
import com.mytube.app.data.repository.CastRepositoryImpl
import com.mytube.app.data.repository.AgentRepositoryImpl
import com.mytube.app.data.repository.ChartRepositoryImpl
import com.mytube.app.data.repository.ClipRepositoryImpl
import com.mytube.app.data.repository.FilmRepositoryImpl
import com.mytube.app.data.repository.NarrationRepositoryImpl
import com.mytube.app.data.repository.PreferencesRepositoryImpl
import com.mytube.app.data.repository.SeenCardsRepositoryImpl
import com.mytube.app.data.repository.ServerRepositoryImpl
import com.mytube.app.data.repository.StoryboardRepositoryImpl
import com.mytube.app.data.repository.StreamRepositoryImpl
import com.mytube.app.data.repository.VideoRepositoryImpl
import com.mytube.app.domain.repository.AgentRepository
import com.mytube.app.domain.repository.AppUpdateRepository
import com.mytube.app.domain.update.AppUpdater
import com.mytube.app.domain.repository.ChartRepository
import com.mytube.app.domain.repository.ClipRepository
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.repository.CastRepository
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.domain.repository.SeenCardsRepository
import com.mytube.app.domain.repository.ServerRepository
import com.mytube.app.domain.repository.StoryboardRepository
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.VideoPlayerFactory
import com.mytube.app.domain.player.ClipPlayersFactory
import com.mytube.app.domain.repository.VideoRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * The composition root: the one place the object graph is built.
 *
 * ## Why by hand
 *
 * There is no DI framework here, and that is a decision rather than an omission.
 * The rest of this system wires the same way — the Go services build everything
 * in `main.go`, the web app uses module singletons — but the stronger reason is
 * what a container would cost. Koin resolves at runtime, so a dependency nobody
 * registered is a crash on the screen that needed it. Built this way, the same
 * mistake does not compile.
 *
 * It is also small. When this file becomes hard to read, that is information: it
 * means the graph has grown a shape worth naming, and the answer then is more
 * containers, not a library that hides the shape.
 *
 * ## Why the platform hands in the settings store
 *
 * `SettingsDataSource` is the only thing here that cannot be built from common
 * code — Android needs a `Context`, iOS needs nothing at all. Passing it in
 * keeps every other decision on this side of the boundary.
 */
class AppContainer(
    settings: SettingsDataSource,
    /**
     * Builds a player for the platform this is running on.
     *
     * Handed in for the same reason as the settings store: it is the one thing
     * here that common code cannot construct. Android needs a Context, iOS needs
     * an audio session — and the composition root stays the only place either is
     * mentioned.
     */
    val playerFactory: VideoPlayerFactory,
    val clipPlayers: ClipPlayersFactory,
    /** Installs a release of this app on this device. */
    val updater: AppUpdater,
    television: Boolean,
) {

    /**
     * One client for the whole app, and Coil is given the same one.
     *
     * An `HttpClient` owns a connection pool and a thread pool. Two of them
     * means two, for a phone talking to a single server on the local network.
     */
    val httpClient: HttpClient = HttpClient {
        install(ContentNegotiation) {
            json(
                Json {
                    // The gateway sends fields this app does not model, and adds
                    // more with every release. Refusing to parse an answer
                    // because it grew a key is the strictness nobody wants.
                    ignoreUnknownKeys = true
                    isLenient = true
                },
            )
        }
        install(HttpTimeout) {
            // The library is on the same wifi, so a request that has not
            // answered in this long is not slow — it is the wrong address, or
            // the Mac is asleep. Failing quickly is what lets the screen say so
            // while somebody is still looking at it.
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 5_000
        }
    }

    private val gateway = GatewayDataSource(httpClient)

    val serverRepository: ServerRepository = ServerRepositoryImpl(settings, gateway)

    /** The app's language as the gateway is told it: the one chosen, else the device's. */
    private val appLanguage: suspend () -> String = {
        serverRepository.language().ifEmpty { deviceLanguage().code }.let { Language.forTag(it).code }
    }

    val videoRepository: VideoRepository = VideoRepositoryImpl(gateway, serverRepository)

    val streamRepository: StreamRepository = StreamRepositoryImpl(gateway, serverRepository)

    val storyboardRepository: StoryboardRepository =
        StoryboardRepositoryImpl(gateway, serverRepository)

    /** The household's speakers, through the gateway's cast routes. */
    val castRepository: CastRepository = CastRepositoryImpl(gateway, serverRepository)

    val chartRepository: ChartRepository = ChartRepositoryImpl(gateway, serverRepository)

    val clipRepository: ClipRepository = ClipRepositoryImpl(gateway, serverRepository, settings)

    /** The household's Plex, through the gateway's film routes. */
    val filmRepository: FilmRepository = FilmRepositoryImpl(gateway, serverRepository, appLanguage)

    val preferencesRepository: PreferencesRepository = PreferencesRepositoryImpl(settings, autoplaysUnlessTold = television)
    val seenCardsRepository: SeenCardsRepository = SeenCardsRepositoryImpl(settings)

    /** The television remote's microphone button, pressed (Mytube as its assistant). */
    val remoteMicrophone = RemoteMicrophone()

    /** The search agent, answering in the app's language. */
    val agentRepository: AgentRepository = AgentRepositoryImpl(gateway, serverRepository, appLanguage)

    val narrationRepository: NarrationRepository =
        NarrationRepositoryImpl(gateway, serverRepository)

    /** This app's own releases, from GitHub. */
    val appUpdateRepository: AppUpdateRepository = AppUpdateRepositoryImpl(ReleaseDataSource(httpClient), settings)
}
