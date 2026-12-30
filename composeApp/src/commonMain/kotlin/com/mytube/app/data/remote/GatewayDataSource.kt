package com.mytube.app.data.remote

import com.mytube.app.domain.model.CastSong
import com.mytube.app.data.remote.dto.ChartDto
import com.mytube.app.data.remote.dto.ClipChannelsDto
import com.mytube.app.data.remote.dto.ClipChoicesBody
import com.mytube.app.data.remote.dto.ClipGenresDto
import com.mytube.app.data.remote.dto.ClipRegionsDto
import com.mytube.app.data.remote.dto.ClipReactionBody
import com.mytube.app.data.remote.dto.ClipViewBody
import com.mytube.app.data.remote.dto.ClipsDto
import com.mytube.app.data.remote.dto.wireName
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.data.remote.dto.FilmDetailDto
import com.mytube.app.data.remote.dto.FilmHomeDto
import com.mytube.app.data.remote.dto.FilmSearchDto
import com.mytube.app.data.remote.dto.PlexErrorDto
import com.mytube.app.data.remote.dto.PlexStatusDto
import com.mytube.app.data.remote.dto.FilmShelfDto
import com.mytube.app.data.remote.dto.TranslationChoiceBody
import com.mytube.app.data.remote.dto.VideoTranslationDto
import com.mytube.app.data.remote.dto.SpeakRequestDto
import com.mytube.app.data.remote.dto.VoiceListDto
import com.mytube.app.data.remote.dto.wireName
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.data.remote.dto.CastDeviceDto
import com.mytube.app.data.remote.dto.CastHandbackDto
import com.mytube.app.data.remote.dto.CastSessionDto
import com.mytube.app.data.remote.dto.ChannelDetailDto
import com.mytube.app.data.remote.dto.ChannelPlaylistVideosDto
import com.mytube.app.data.remote.dto.ChannelPlaylistsDto
import com.mytube.app.data.remote.dto.ChannelVideosDto
import com.mytube.app.data.remote.dto.ChannelsDto
import com.mytube.app.data.remote.dto.MostWatchedDto
import com.mytube.app.data.remote.dto.DiscoverDto
import com.mytube.app.data.remote.dto.EnsureExternalDto
import com.mytube.app.data.remote.dto.EnsureExternalRequest
import com.mytube.app.data.remote.dto.CommentsDto
import com.mytube.app.data.remote.dto.FeedDto
import com.mytube.app.data.remote.dto.NarrationDto
import com.mytube.app.data.remote.dto.PlaylistBody
import com.mytube.app.data.remote.dto.PlaylistDto
import com.mytube.app.data.remote.dto.PlaylistItemBody
import com.mytube.app.data.remote.dto.PlaylistPageDto
import com.mytube.app.data.remote.dto.PlaylistsDto
import com.mytube.app.data.remote.dto.ProfilesDto
import com.mytube.app.data.remote.dto.ResolveChannelDto
import com.mytube.app.data.remote.dto.SpokenLanguageDto
import com.mytube.app.data.remote.dto.StoryboardDto
import com.mytube.app.data.remote.dto.StreamDto
import com.mytube.app.data.remote.dto.TopicsDto
import com.mytube.app.data.remote.dto.VideoDto
import com.mytube.app.data.remote.dto.AgentEventDto
import com.mytube.app.data.remote.dto.AgentConversationDto
import com.mytube.app.data.remote.dto.VideoChaptersDto
import com.mytube.app.data.remote.dto.AgentRequestDto
import com.mytube.app.data.remote.dto.AgentHeardDto
import com.mytube.app.data.remote.dto.AgentSuggestionsDto
import com.mytube.app.data.remote.dto.UnavailableDto
import io.ktor.client.HttpClient
import io.ktor.client.request.preparePost
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.json.Json
import io.ktor.client.plugins.timeout
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.statement.bodyAsText
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.isSuccess

/** Longer than the client's 15 s: the agent may wait on the web and a second model call. */
private const val AGENT_TIMEOUT_MILLIS = 45_000L

/** Lines of the agent's stream are decoded one by one, not by content negotiation. */
private val agentJson = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * The one place this app makes an HTTP request.
 *
 * ## Why one place
 *
 * Every call has to say who is asking. The gateway reads `X-User-Id` and falls
 * back to a configured default when the header is absent, and the web app of
 * this same system spent its whole life without sending it — so every browser in
 * the household was one person, and one id accumulated 39,583 signals. The
 * lesson it wrote down afterwards is the reason this class exists:
 *
 *   *"Attached here rather than at each call site because 'every request' is the
 *   requirement, and a rule that has to be remembered forty times is a rule that
 *   will be forgotten once."*
 *
 * ## Why the address is a parameter and not a constructor argument
 *
 * It can change while the app is running — somebody fixes a typo on the settings
 * screen — and a base URL baked in at construction would mean rebuilding the
 * object graph to correct a mistake. The repository above reads the current one
 * and hands it down.
 */
class GatewayDataSource(private val client: HttpClient) {

    suspend fun feed(
        baseUrl: String,
        userId: String,
        topic: String,
        pageToken: String,
    ): FeedDto = client.get("${baseUrl.trimEnd('/')}/api/feed") {
        identify(userId)
        if (topic.isNotBlank()) parameter("topic", topic)
        if (pageToken.isNotBlank()) parameter("pageToken", pageToken)
    }.orThrow().body()

    /**
     * New uploads from followed channels this viewer has not watched.
     *
     * The same `FeedDto` as [feed], because the gateway deliberately answers
     * with the same shape — a page of videos and a token — so nothing on this
     * side needed a second parser.
     *
     * No `hours`: the window is the server's, read from its own config on every
     * request. Sending one from here would put a number nobody can see in a
     * client that has to be released to change it.
     */
    suspend fun missed(
        baseUrl: String,
        userId: String,
        pageToken: String,
    ): FeedDto = client.get("${baseUrl.trimEnd('/')}/api/feed/missed") {
        identify(userId)
        if (pageToken.isNotBlank()) parameter("pageToken", pageToken)
    }.orThrow().body()

    suspend fun video(baseUrl: String, userId: String, id: String): VideoDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$id") {
            identify(userId)
        }.orThrow().body()

    /**
     * Upstream search.
     *
     * `limit` is on the query string and there is no page token, because the
     * gateway has none to give: yt-dlp's `ytsearchN:` takes a count, so a second
     * page is the same search asked for at a larger size.
     */
    suspend fun discover(
        baseUrl: String,
        userId: String,
        query: String,
        limit: Int,
    ): DiscoverDto =
        client.get("${baseUrl.trimEnd('/')}/api/discover") {
            identify(userId)
            parameter("q", query)
            parameter("limit", limit)
        }.orThrow().body()

    /**
     * The search agent's answer, one event per line as the gateway writes it.
     *
     * Read as it arrives rather than as a body: the agent's line and the
     * library's cards are meant to be on screen while YouTube is still being
     * asked. Its own timeout, longer than the client's: a news question waits
     * on the web and on a second model call.
     *
     * A `channelFlow`, not a `flow`: on iOS Ktor runs `execute`'s block on
     * `Dispatchers.IO`, and a `flow` refuses an emission from there ("Flow
     * invariant is violated"). OkHttp does not switch, so only the iPhone showed it.
     */
    fun agentSearch(
        baseUrl: String,
        userId: String,
        language: String,
        request: AgentRequestDto,
    ): Flow<AgentEventDto> = channelFlow {
        client.preparePost("${baseUrl.trimEnd('/')}/api/agent/search") {
            identify(userId)
            inLanguage(language)
            contentType(ContentType.Application.Json)
            setBody(request)
            timeout { requestTimeoutMillis = AGENT_TIMEOUT_MILLIS }
        }.execute { response ->
            response.orThrow()
            val lines = response.bodyAsChannel()
            while (true) {
                val line = lines.readUTF8Line() ?: break
                if (line.isBlank()) continue
                send(agentJson.decodeFromString(AgentEventDto.serializer(), line))
            }
        }
    }

    /**
     * This member's kept conversation with the agent, or the one over [videoId]
     * when it is not empty, its films titled in [language].
     */
    suspend fun agentConversation(baseUrl: String, userId: String, language: String, videoId: String): AgentConversationDto =
        client.get("${baseUrl.trimEnd('/')}/api/agent/conversation") {
            identify(userId)
            inLanguage(language)
            if (videoId.isNotEmpty()) parameter("video", videoId)
        }.orThrow().body()

    /** A video's chapters and the questions worth asking about it, in [language]. */
    suspend fun videoChapters(baseUrl: String, userId: String, language: String, videoId: String): VideoChaptersDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/chapters") {
            identify(userId)
            inLanguage(language)
        }.orThrow().body()

    /** The agent's suggestion chips for this member, in [language]. */
    suspend fun agentSuggestions(baseUrl: String, userId: String, language: String): AgentSuggestionsDto =
        client.get("${baseUrl.trimEnd('/')}/api/agent/suggestions") {
            identify(userId)
            inLanguage(language)
        }.orThrow().body()

    suspend fun agentHear(baseUrl: String, userId: String, wav: ByteArray): AgentHeardDto =
        client.post("${baseUrl.trimEnd('/')}/api/agent/hear") {
            identify(userId)
            contentType(ContentType("audio", "wav"))
            setBody(wav)
        }.orThrow().body()

    /** The row's id; a 409 is YouTube refusing the video, and says why. */
    suspend fun ensureExternal(baseUrl: String, userId: String, sourceUrl: String): String {
        val response = client.post("${baseUrl.trimEnd('/')}/api/videos/external") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(EnsureExternalRequest(url = sourceUrl))
        }
        if (response.status.value == 409) throw GatewayRefusal(response.body<UnavailableDto>().reason.orEmpty())
        return response.orThrow().body<EnsureExternalDto>().videoId
    }

    /**
     * Which channel a pasted address names, or empty.
     *
     * Cheap for the library's own channels — the gateway answers 1,626 of 1,690
     * of them out of the catalogue with no upstream request at all — and it
     * writes down what it had to ask for, so the channel page has a row to read.
     */
    suspend fun resolveChannel(baseUrl: String, userId: String, query: String): String =
        client.get("${baseUrl.trimEnd('/')}/api/channels/resolve") {
            identify(userId)
            parameter("q", query)
        }.orThrow().body<ResolveChannelDto>().channel.orEmpty()

    suspend fun topics(baseUrl: String, userId: String): TopicsDto =
        client.get("${baseUrl.trimEnd('/')}/api/topics") { identify(userId) }.orThrow().body()

    suspend fun live(baseUrl: String, userId: String): FeedDto =
        client.get("${baseUrl.trimEnd('/')}/api/live") { identify(userId) }.orThrow().body()

    /**
     * The videos this member has kept.
     *
     * `/api/pinned`, not `/api/saved`: the server charter separates the two —
     * Save is a personal shelf and `pinned` is a fact about the disk, derived
     * from it — and settled on sending the *viewer's* answer under the older
     * name. The rename happens at the mapper, not here.
     */
    suspend fun saved(baseUrl: String, userId: String, pageToken: String): FeedDto =
        client.get("${baseUrl.trimEnd('/')}/api/pinned") {
            identify(userId)
            // The most the catalogue gives in one page.
            parameter("pageSize", 100)
            if (pageToken.isNotEmpty()) parameter("pageToken", pageToken)
        }.orThrow().body()

    suspend fun history(baseUrl: String, userId: String, limit: Int): FeedDto =
        client.get("${baseUrl.trimEnd('/')}/api/history") {
            identify(userId)
            // The gateway's name for it. This sent `limit`, which it never
            // read, so every history was its default 24 rows.
            parameter("pageSize", limit)
        }.orThrow().body()

    suspend fun mostWatchedChannels(baseUrl: String, userId: String, days: Int, limit: Int): MostWatchedDto =
        client.get("${baseUrl.trimEnd('/')}/api/channels/most-watched") {
            identify(userId)
            parameter("days", days)
            parameter("limit", limit)
        }.orThrow().body()

    /**
     * The channels this member follows.
     *
     * No page token, and the gateway offers none: the server charter reports one
     * household member following 152 channels and another 8, which is a list to
     * be read whole rather than paged.
     */
    suspend fun subscriptions(baseUrl: String, userId: String): ChannelsDto =
        client.get("${baseUrl.trimEnd('/')}/api/subscriptions") {
            identify(userId)
        }.orThrow().body()

    /**
     * How this video can be played right now.
     *
     * No `prefetch=1`: that flag means the viewer only hovered a card, and it
     * deliberately fetches no captions and queues no transfer. Pressing play is
     * a different question and must ask it properly — the web app spent a
     * release on exactly this confusion, with a hover's answer cached under the
     * player's own key so the real request was never issued.
     */
    suspend fun stream(baseUrl: String, userId: String, videoId: String): StreamDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/stream") {
            identify(userId)
        }.orThrow().body()

    /**
     * The scrub-preview sheets for a video.
     *
     * The gateway answers **404** for a video with no ladder, which is most of
     * this library, so the caller turns a [GatewayException] into "no preview"
     * rather than a failure. It is not an error path being used for control flow:
     * "this video has no sheets" is genuinely what a 404 on this route means, and
     * a 200 carrying an empty list would be the route claiming to have answered.
     *
     * The first ask is slow — the server copies the sheets from YouTube — and
     * every ask after it is answered off the disk in milliseconds.
     */
    suspend fun storyboard(baseUrl: String, userId: String, videoId: String): StoryboardDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/storyboard") {
            identify(userId)
        }.orThrow().body()

    /**
     * What to play after this one.
     *
     * A separate question from the feed, and the server answers it differently:
     * per the charter, up-next damps taste to 0.35 so that *relatedness leads and
     * taste only breaks ties*. Asking the feed for a rail beside a playing video
     * would give a page of what somebody likes rather than of what follows.
     */
    suspend fun upNext(
        baseUrl: String,
        userId: String,
        videoId: String,
        channelId: String,
        pageToken: String,
    ): FeedDto = client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/up-next") {
        identify(userId)
        if (channelId.isNotBlank()) parameter("channel", channelId)
        if (pageToken.isNotBlank()) parameter("pageToken", pageToken)
    }.orThrow().body()

    suspend fun channel(baseUrl: String, userId: String, channelId: String): ChannelDetailDto =
        client.get("${baseUrl.trimEnd('/')}/api/channels/$channelId") {
            identify(userId)
        }.orThrow().body()

    /**
     * A page of a channel's uploads, in whatever order [token] names.
     *
     * **One token, and it goes in `pageToken`.** This used to send the ordering
     * as `sort=` beside a `pageToken`, on the reasoning that picking an order
     * and continuing within one are two different jobs. They are — but the
     * gateway reads only `pageToken`, so `sort=` was dropped in silence and
     * every ordering answered with the default one. Measured against the running
     * server on `UCsT0YIqwnpJCM-mx7-gSA4Q`: `?pageToken=<popular>` answers
     * `GNZBSZD16cY…` while `?sort=<popular>` answers the Latest list.
     *
     * YouTube models it this way and the web app follows it — *"an ordering is
     * just another continuation"* — which is also why a `nextPageToken` needs no
     * ordering sent beside it: measured, page two of Popular is page two **of
     * Popular**.
     */
    suspend fun channelVideos(
        baseUrl: String,
        userId: String,
        channelId: String,
        token: String,
    ): ChannelVideosDto = client.get("${baseUrl.trimEnd('/')}/api/channels/$channelId/videos") {
        identify(userId)
        // Empty is left off rather than sent: the server would be asked to parse
        // "" as a continuation.
        if (token.isNotBlank()) parameter("pageToken", token)
    }.orThrow().body()

    /** A page of the playlists a channel published. */
    suspend fun channelPlaylists(
        baseUrl: String,
        userId: String,
        channelId: String,
        token: String,
    ): ChannelPlaylistsDto = client.get("${baseUrl.trimEnd('/')}/api/channels/$channelId/playlists") {
        identify(userId)
        if (token.isNotBlank()) parameter("pageToken", token)
    }.orThrow().body()

    /** A page of the videos inside one of a channel's playlists. */
    suspend fun channelPlaylistVideos(
        baseUrl: String,
        userId: String,
        channelId: String,
        playlistId: String,
        token: String,
    ): ChannelPlaylistVideosDto =
        client.get("${baseUrl.trimEnd('/')}/api/channels/$channelId/playlists/$playlistId/videos") {
            identify(userId)
            if (token.isNotBlank()) parameter("pageToken", token)
        }.orThrow().body()

    /** One of YouTube's music charts, ranked, as the server last confirmed it. */
    suspend fun chart(baseUrl: String, userId: String, kind: ChartKind, region: ChartRegion): ChartDto =
        client.get("${baseUrl.trimEnd('/')}/api/charts/${kind.wireName}") {
            identify(userId)
            parameter("region", region.wireName)
        }.orThrow().body()

    suspend fun nextClips(baseUrl: String, userId: String, count: Int, have: List<String>): ClipsDto =
        client.get("${baseUrl.trimEnd('/')}/api/clips/next") {
            identify(userId)
            parameter("count", count)
            if (have.isNotEmpty()) parameter("have", have.joinToString(","))
        }.orThrow().body()

    suspend fun clipCovers(baseUrl: String, userId: String, count: Int, keep: List<String>): ClipsDto =
        client.get("${baseUrl.trimEnd('/')}/api/clips/covers") {
            identify(userId)
            parameter("count", count)
            if (keep.isNotEmpty()) parameter("keep", keep.joinToString(","))
        }.orThrow().body()

    suspend fun clipWatched(baseUrl: String, userId: String, clipId: String, watched: ClipViewBody) {
        client.post("${baseUrl.trimEnd('/')}/api/clips/$clipId/view") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(watched)
        }.orThrow()
    }

    suspend fun prepareClipSpeech(baseUrl: String, userId: String, clipId: String, style: String, ttsVoice: String) {
        client.post("${baseUrl.trimEnd('/')}/api/clips/$clipId/speech") {
            identify(userId)
            parameter("style", style)
            ttsVoice(ttsVoice)
        }.orThrow()
    }

    suspend fun reactToClip(baseUrl: String, userId: String, clipId: String, reaction: ClipReaction) {
        client.put("${baseUrl.trimEnd('/')}/api/clips/$clipId/reaction") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(ClipReactionBody(reaction.wireName))
        }.orThrow()
    }

    suspend fun saveClip(baseUrl: String, userId: String, clipId: String, saved: Boolean) {
        val url = "${baseUrl.trimEnd('/')}/api/clips/$clipId/saved"
        (if (saved) client.put(url) { identify(userId) } else client.delete(url) { identify(userId) }).orThrow()
    }

    suspend fun savedClips(baseUrl: String, userId: String, offset: Int): ClipsDto =
        client.get("${baseUrl.trimEnd('/')}/api/clips/saved") {
            identify(userId)
            parameter("offset", offset)
        }.orThrow().body()

    suspend fun followClipChannel(baseUrl: String, userId: String, handle: String, followed: Boolean) {
        val url = "${baseUrl.trimEnd('/')}/api/clip-channels/$handle"
        (if (followed) client.put(url) { identify(userId) } else client.delete(url) { identify(userId) }).orThrow()
    }

    suspend fun clipChannels(baseUrl: String, userId: String): ClipChannelsDto =
        client.get("${baseUrl.trimEnd('/')}/api/clip-channels") { identify(userId) }.orThrow().body()

    suspend fun clipGenres(baseUrl: String, userId: String): ClipGenresDto =
        client.get("${baseUrl.trimEnd('/')}/api/clips/genres") { identify(userId) }.orThrow().body()

    suspend fun chooseClipGenres(baseUrl: String, userId: String, keys: List<String>) =
        chooseOfClips(baseUrl, userId, "genres", keys)

    suspend fun clipRegions(baseUrl: String, userId: String): ClipRegionsDto =
        client.get("${baseUrl.trimEnd('/')}/api/clips/regions") { identify(userId) }.orThrow().body()

    suspend fun chooseClipRegions(baseUrl: String, userId: String, keys: List<String>) =
        chooseOfClips(baseUrl, userId, "regions", keys)

    private suspend fun chooseOfClips(baseUrl: String, userId: String, what: String, keys: List<String>) {
        client.put("${baseUrl.trimEnd('/')}/api/clips/$what") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(ClipChoicesBody(keys))
        }.orThrow()
    }

    /** The Films tab's shelves, from the server's copy of the household's Plex. */
    suspend fun films(baseUrl: String, userId: String, language: String): FilmHomeDto =
        client.get("${baseUrl.trimEnd('/')}/api/films") { identify(userId); inLanguage(language) }.orThrow().body()

    /**
     * The library read again now, then the shelves. Slower than [films]: the
     * server asks Plex for every library before it answers.
     */
    suspend fun syncFilms(baseUrl: String, userId: String, language: String): FilmHomeDto =
        client.post("${baseUrl.trimEnd('/')}/api/films/sync") {
            identify(userId)
            inLanguage(language)
            timeout { requestTimeoutMillis = FILM_SYNC_TIMEOUT_MILLIS }
        }.orThrow().body()

    suspend fun filmShelf(baseUrl: String, userId: String, language: String, key: String): FilmShelfDto =
        client.get("${baseUrl.trimEnd('/')}/api/films/shelf") {
            identify(userId)
            inLanguage(language)
            parameter("key", key)
        }.orThrow().body()

    suspend fun searchFilms(baseUrl: String, userId: String, language: String, query: String): FilmSearchDto =
        client.get("${baseUrl.trimEnd('/')}/api/films/search") {
            identify(userId)
            inLanguage(language)
            parameter("q", query)
        }.orThrow().body()

    suspend fun film(baseUrl: String, userId: String, language: String, id: String): FilmDetailDto =
        client.get("${baseUrl.trimEnd('/')}/api/films/$id") { identify(userId); inLanguage(language) }.orThrow().body()

    /** A movie, an episode, a season or a whole show, marked watched or not. */
    suspend fun setFilmWatched(baseUrl: String, userId: String, id: String, watched: Boolean) {
        client.post("${baseUrl.trimEnd('/')}/api/films/$id/watched") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(FilmWatchedBody(watched))
        }.orThrow()
    }

    /** A movie or an episode deleted through Plex, its file with it. */
    suspend fun deleteFilm(baseUrl: String, userId: String, id: String) {
        client.delete("${baseUrl.trimEnd('/')}/api/films/$id") {
            identify(userId)
        }.orThrow()
    }

    /** Which Plex the gateway reads, and whether it answers now. */
    suspend fun plexServer(baseUrl: String, userId: String): PlexStatusDto =
        client.get("${baseUrl.trimEnd('/')}/api/films/plex") { identify(userId) }.orThrow().body()

    /** The Plex to read; a 422 is Plex not answering with it, and says why. */
    suspend fun setPlexServer(baseUrl: String, userId: String, url: String, token: String): PlexStatusDto {
        val response = client.put("${baseUrl.trimEnd('/')}/api/films/plex") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(PlexServerBody(url, token))
        }
        if (response.status.value == 422) throw GatewayRefusal(response.body<PlexErrorDto>().error)
        return response.orThrow().body()
    }

    suspend fun forgetPlexServer(baseUrl: String, userId: String) {
        client.delete("${baseUrl.trimEnd('/')}/api/films/plex") { identify(userId) }.orThrow()
    }

    suspend fun voices(baseUrl: String, userId: String): VoiceListDto =
        client.get("${baseUrl.trimEnd('/')}/api/tts/voices") {
            identify(userId)
        }.orThrow().body()

    /**
     * [text] said in [voice] (empty: the household's), the wav's bytes as the
     * synthesiser makes them; kept nowhere. A channelFlow for the iPhone's
     * engine, as [agentSearch].
     */
    fun speech(baseUrl: String, userId: String, text: String, voice: String): Flow<ByteArray> = channelFlow {
        client.preparePost("${baseUrl.trimEnd('/')}/api/tts") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(SpeakRequestDto(text = text, voice = voice, stream = true))
        }.execute { response ->
            response.orThrow()
            val body = response.bodyAsChannel()
            val buffer = ByteArray(SPEECH_READ_BYTES)
            while (true) {
                val read = body.readAvailable(buffer, 0, buffer.size)
                if (read < 0) break
                if (read > 0) send(buffer.copyOf(read))
            }
        }
    }

    suspend fun voiceSample(baseUrl: String, userId: String, voice: String): ByteArray =
        client.get("${baseUrl.trimEnd('/')}/api/tts/voices/sample") {
            identify(userId)
            parameter("voice", voice)
        }.orThrow().body()

    /**
     * Ask the server to translate and speak this video.
     *
     * Answers 202 and returns at once — a full pass takes minutes, and a request
     * held open that long dies to a phone locking its screen, taking the pass
     * with it. Progress is read from [narration].
     */
    suspend fun startNarration(
        baseUrl: String,
        userId: String,
        videoId: String,
        fromSeconds: Double,
        /** The voice to read it in from now on; empty keeps the video's own. */
        style: String,
        ttsVoice: String,
    ) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/narration") {
            ttsVoice(ttsVoice)
            identify(userId)
            // Whole seconds, as `wholeSeconds` does for progress: a position is
            // a place in a video and the server rounds to a cue anyway, so
            // sending sixteen decimal places says a precision nobody has.
            parameter("from", wholeSeconds(fromSeconds))
            if (style.isNotEmpty()) parameter("style", style)
        }.orThrow()
    }

    /** The style this video is read in, and how far each style has got. */
    suspend fun translation(baseUrl: String, userId: String, videoId: String): VideoTranslationDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/translation") {
            identify(userId)
        }.orThrow().body()

    suspend fun chooseTranslation(baseUrl: String, userId: String, videoId: String, style: String): VideoTranslationDto =
        client.put("${baseUrl.trimEnd('/')}/api/videos/$videoId/translation") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(TranslationChoiceBody(style))
        }.orThrow().body()

    /** Cancel a running pass. Answers 204 whether or not one was running. */
    suspend fun stopNarration(baseUrl: String, userId: String, videoId: String, ttsVoice: String) {
        client.delete("${baseUrl.trimEnd('/')}/api/videos/$videoId/narration") {
            identify(userId)
            ttsVoice(ttsVoice)
        }.orThrow()
    }

    suspend fun narration(baseUrl: String, userId: String, videoId: String, ttsVoice: String): NarrationDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/narration") {
            identify(userId)
            ttsVoice(ttsVoice)
        }.orThrow().body()

    /**
     * The video's comments, top-level with their replies.
     *
     * Read-only here. The gateway can post one, and this app does not: a
     * comment written from the sofa lands in this household's own catalogue and
     * never reaches YouTube, which is a thing worth building deliberately rather
     * than by putting a text field on a screen.
     */
    /**
     * A caption file, as text.
     *
     * No `identify(userId)`: these are served from `/media`, which the charter
     * leaves unprotected on purpose, and sending a profile header to a static
     * file would imply the answer depends on who is asking.
     */
    /**
     * Who lives here.
     *
     * No `identify`: the list of members is not per member, and sending one
     * member's header to ask who exists would imply the answer depends on it.
     */
    suspend fun profiles(baseUrl: String): ProfilesDto =
        client.get("${baseUrl.trimEnd('/')}/api/profiles").orThrow().body()

    suspend fun subtitleFile(url: String): String =
        // `bodyAsText`, not `body<String>()`. The client installs JSON content
        // negotiation and this file is served as `text/vtt`, so going through
        // the negotiator asks it to deserialize a caption file — which fails,
        // and the caller was swallowing that failure as "no captures found".
        client.get(url).orThrow().bodyAsText()

    suspend fun comments(baseUrl: String, userId: String, videoId: String, pageToken: String): CommentsDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/comments") {
            identify(userId)
            parameter("pageSize", COMMENT_PAGE)
            if (pageToken.isNotEmpty()) parameter("pageToken", pageToken)
        }.orThrow().body()

    /**
     * Ask the server to import this video's comments from YouTube.
     *
     * Answers 200 with `{"imported":0,"unavailable":true}` when upstream
     * declines — never an error status. The server charter is explicit about
     * why: a temporary refusal on the one thing on this page that nothing
     * depends on used to turn the console red over a video that played fine.
     */
    suspend fun importComments(baseUrl: String, userId: String, videoId: String) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/comments/fetch") {
            identify(userId)
        }.orThrow()
    }

    /**
     * Ask the server to fetch this video's metadata from YouTube again.
     *
     * The one field this app asks for is the description, and it is missing for
     * most of the library: only the download path ever wrote one, so a video
     * that arrived through a scan carries an empty string. Measured against the
     * running gateway: 0 of the feed's first 24 videos had one, and 2761 of
     * 43295 rows in the catalogue.
     *
     * **The server refuses before it fetches.** One call is one full metadata
     * fetch upstream, and that library has been blocked once for making too
     * many — a row that already has a description is answered from the row in
     * milliseconds. So this is safe to call on open, and the guard that matters
     * is on the side that can see the row.
     *
     * Nothing is returned. What the caller wants is the *video*, and reading it
     * again is a separate request whose answer is the whole row rather than a
     * claim about one field.
     */
    suspend fun refreshMetadata(baseUrl: String, userId: String, videoId: String) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/metadata") {
            identify(userId)
        }.orThrow()
    }

    /** The language spoken in a video; see `VideoRepository.spokenLanguage`. */
    suspend fun spokenLanguage(baseUrl: String, userId: String, videoId: String): SpokenLanguageDto =
        client.get("${baseUrl.trimEnd('/')}/api/videos/$videoId/spoken-language") {
            identify(userId)
        }.orThrow().body()

    /**
     * Where the viewer has got to.
     *
     * Fire and forget from the caller's point of view — nothing is returned, and
     * a failure must not interrupt playback. What it feeds is Continue watching
     * and the ranker's WATCH signal, both of which tolerate a missing report far
     * better than a viewer tolerates a stutter.
     */
    suspend fun recordProgress(
        baseUrl: String,
        userId: String,
        videoId: String,
        positionSeconds: Double,
        watchedFraction: Double,
    ) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/progress") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(ProgressBody(wholeSeconds(positionSeconds), watchedFraction))
        }.orThrow()
    }

    suspend fun setReaction(baseUrl: String, userId: String, videoId: String, reaction: String) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/reaction") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(ReactionBody(reaction))
        }.orThrow()
    }

    suspend fun setSaved(baseUrl: String, userId: String, videoId: String, saved: Boolean) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/pinned") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(PinnedBody(saved))
        }.orThrow()
    }

    /**
     * Tell the ranker this one was not wanted.
     *
     * A body-less POST: the server takes the video from the path and records a
     * dislike signal against it. Distinct from an actual dislike — the charter
     * keeps the two apart, since a dislike is a statement about the video and
     * this is a statement about the *recommendation*.
     */
    suspend fun setNotInterested(baseUrl: String, userId: String, videoId: String) {
        client.post("${baseUrl.trimEnd('/')}/api/videos/$videoId/not-interested") {
            identify(userId)
        }.orThrow()
    }

    suspend fun setSubscribed(
        baseUrl: String,
        userId: String,
        channelId: String,
        subscribed: Boolean,
    ) {
        client.post("${baseUrl.trimEnd('/')}/api/channels/$channelId/subscription") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(SubscribedBody(subscribed))
        }.orThrow()
    }

    /**
     * The member's playlists, and — when [videoId] is given — which of them
     * already hold that video.
     *
     * One call rather than two, because a screen that knows the lists but not
     * which are ticked cannot be drawn, and a screen that knows only the ticks
     * has nothing to draw them on. `?videoId=` is what the gateway grew for
     * this; without it the flag is absent and every other caller is unaffected.
     */
    suspend fun playlists(baseUrl: String, userId: String, videoId: String): PlaylistsDto =
        client.get("${baseUrl.trimEnd('/')}/api/playlists") {
            identify(userId)
            if (videoId.isNotBlank()) parameter("videoId", videoId)
        }.orThrow().body()

    suspend fun playlist(
        baseUrl: String,
        userId: String,
        playlistId: String,
        pageToken: String,
    ): PlaylistPageDto =
        client.get("${baseUrl.trimEnd('/')}/api/playlists/$playlistId") {
            identify(userId)
            if (pageToken.isNotBlank()) parameter("pageToken", pageToken)
        }.orThrow().body()

    suspend fun createPlaylist(baseUrl: String, userId: String, title: String): PlaylistDto =
        client.post("${baseUrl.trimEnd('/')}/api/playlists") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(PlaylistBody(title))
        }.orThrow().body()

    suspend fun updatePlaylist(
        baseUrl: String,
        userId: String,
        playlistId: String,
        title: String,
        description: String,
    ): PlaylistDto =
        client.patch("${baseUrl.trimEnd('/')}/api/playlists/$playlistId") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(PlaylistBody(title, description))
        }.orThrow().body()

    suspend fun deletePlaylist(baseUrl: String, userId: String, playlistId: String) {
        client.delete("${baseUrl.trimEnd('/')}/api/playlists/$playlistId") {
            identify(userId)
        }.orThrow()
    }

    suspend fun addPlaylistItem(
        baseUrl: String,
        userId: String,
        playlistId: String,
        videoId: String,
    ) {
        client.post("${baseUrl.trimEnd('/')}/api/playlists/$playlistId/items") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(PlaylistItemBody(videoId))
        }.orThrow()
    }

    /**
     * The video is in the path, not in a body: a DELETE carrying one is a
     * request proxies and caches feel free to drop.
     */
    suspend fun removePlaylistItem(
        baseUrl: String,
        userId: String,
        playlistId: String,
        videoId: String,
    ) {
        client.delete("${baseUrl.trimEnd('/')}/api/playlists/$playlistId/items/$videoId") {
            identify(userId)
        }.orThrow()
    }

    /**
     * Whether something that behaves like the gateway answers here.
     *
     * Asks a real endpoint rather than the root: the gateway serves the web
     * bundle at `/`, so a 200 there proves only that *a* web server exists. A
     * feed request that parses is the shortest proof that this is the right one.
     */
    suspend fun reachable(baseUrl: String): Boolean = runCatching {
        client.get("${baseUrl.trimEnd('/')}/api/feed") {
            parameter("limit", 1)
        }.status.isSuccess()
    }.getOrElse { false }

    // --- the household's speakers (gateway cast.go) ---------------------------

    suspend fun castDevices(baseUrl: String, userId: String): List<CastDeviceDto> =
        client.get("${baseUrl.trimEnd('/')}/api/cast/devices") { identify(userId) }.orThrow().body()

    suspend fun castSessions(baseUrl: String, userId: String): List<CastSessionDto> =
        client.get("${baseUrl.trimEnd('/')}/api/cast/sessions") {
            identify(userId)
            // This profile's casts only: another profile's speaker is not this one's to follow.
            parameter("mine", "true")
        }.orThrow().body()

    suspend fun castSession(baseUrl: String, userId: String, id: String): CastSessionDto =
        client.get("${baseUrl.trimEnd('/')}/api/cast/sessions/$id") { identify(userId) }.orThrow().body()

    suspend fun startCast(baseUrl: String, userId: String, body: StartCastBody): CastSessionDto =
        client.post("${baseUrl.trimEnd('/')}/api/cast/sessions") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(body)
        }.orThrow().body()

    /** pause, resume, next, stop, seek, volume, jump: each answers with the session. */
    suspend fun castCommand(
        baseUrl: String,
        userId: String,
        id: String,
        action: String,
        body: CastCommandBody? = null,
    ): CastSessionDto =
        client.post("${baseUrl.trimEnd('/')}/api/cast/sessions/$id/$action") {
            identify(userId)
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }.orThrow().body()

    suspend fun replaceCastQueue(baseUrl: String, userId: String, id: String, body: CastQueueBody): CastSessionDto =
        client.put("${baseUrl.trimEnd('/')}/api/cast/sessions/$id/queue") {
            identify(userId)
            contentType(ContentType.Application.Json)
            setBody(body)
        }.orThrow().body()

    suspend fun castHandoff(baseUrl: String, userId: String, id: String): CastHandbackDto =
        client.post("${baseUrl.trimEnd('/')}/api/cast/sessions/$id/handoff") { identify(userId) }.orThrow().body()

    /**
     * The app's language, for the film routes: the household's Plex holds its
     * titles in Vietnamese, and the gateway writes them in English for an app
     * in English.
     */
    private fun io.ktor.client.request.HttpRequestBuilder.inLanguage(language: String) {
        if (language.isNotBlank()) header("Accept-Language", language)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.identify(userId: String) {
        // Omitted, never sent empty. Absence is what triggers the gateway's
        // fallback to a default profile, and that fallback is what keeps a fresh
        // install working before anybody has chosen who they are. An empty
        // header would be a claim to be nobody.
        if (userId.isNotBlank()) header("X-User-Id", userId)
    }

    // Omitted for the household's default, which the gateway resolves itself.
    private fun io.ktor.client.request.HttpRequestBuilder.ttsVoice(voice: String) {
        if (voice.isNotBlank()) parameter("voice", voice)
    }
}

/**
 * A non-2xx answer is an error, said once.
 *
 * Ktor's default configuration returns the response rather than throwing, which
 * means every call site would have to remember to look. The server charter
 * records what that costs: an upstream status of 400 or more "arrives as a
 * *successful* round trip — `err` is nil, the status carries the bad news — so
 * passing it through left no trace anywhere. A day was spent looking at the
 * player for a fault that never logged a line."
 */
/** A tenth of a second of 48 kHz speech: heard as soon as it arrives, never a byte at a time. */
private const val SPEECH_READ_BYTES = 9_600

private fun HttpResponse.orThrow(): HttpResponse {
    if (!status.isSuccess()) throw GatewayException(status.value, call.request.url.toString())
    return this
}

/**
 * The bodies this app sends.
 *
 * Here rather than in `dto/` with the responses, because they are the shape of
 * *requests* and nothing maps to or from them: they are built from arguments and
 * written once.
 */
@kotlinx.serialization.Serializable
private data class ProgressBody(val positionSeconds: Long, val watchedFraction: Double)

/**
 * The position, as a whole number of seconds.
 *
 * The gateway declares `positionSeconds` as an **int32**, so a fractional value
 * is not a rounding difference — Go refuses the whole body with 400, and this
 * app was swallowing that. Measured: after forty-five seconds of playback the
 * server still held the position it had before the app was opened, and nothing
 * anywhere said why.
 *
 * Kept out of the request builder and given a name so a test can assert it
 * without a network. A player legitimately reports a small negative position
 * before it has loaded, and a negative position is not a thing the catalogue
 * should be asked to store.
 */
internal fun wholeSeconds(value: Double): Long =
    if (value <= 0) 0 else kotlin.math.round(value).toLong()

@kotlinx.serialization.Serializable
private data class ReactionBody(val reaction: String)

@kotlinx.serialization.Serializable
private data class PinnedBody(val pinned: Boolean)

@kotlinx.serialization.Serializable
private data class FilmWatchedBody(val watched: Boolean)

@kotlinx.serialization.Serializable
private data class PlexServerBody(val url: String, val token: String)

@kotlinx.serialization.Serializable
private data class SubscribedBody(val subscribed: Boolean)

class GatewayException(val status: Int, val url: String) :
    Exception("gateway answered $status for $url")

/** A request the gateway understood and would not do, with its own word for why. */
class GatewayRefusal(val error: String) : Exception("gateway refused: $error")

@kotlinx.serialization.Serializable
data class CastIdBody(@kotlinx.serialization.SerialName("video_id") val videoId: String)

/** A song, and what its row says when the library may not hold it. */
@kotlinx.serialization.Serializable
data class CastSongBody(
    @kotlinx.serialization.SerialName("video_id") val videoId: String,
    val title: String? = null,
    @kotlinx.serialization.SerialName("channel_id") val channelId: String? = null,
    val channel: String? = null,
    @kotlinx.serialization.SerialName("duration_s") val durationSeconds: Int? = null,
    @kotlinx.serialization.SerialName("view_count") val viewCount: Long? = null,
    @kotlinx.serialization.SerialName("published_at") val publishedAt: String? = null,
)

internal fun CastSong.toBody(): CastSongBody = when (this) {
    is CastSong.Held -> CastSongBody(videoId)
    is CastSong.Upstream -> CastSongBody(
        videoId = videoId,
        title = video.title,
        channelId = video.channel.id,
        channel = video.channel.name,
        durationSeconds = video.durationSeconds,
        viewCount = video.viewCount,
        publishedAt = video.publishedAt,
    )
}

@kotlinx.serialization.Serializable
data class StartCastBody(
    @kotlinx.serialization.SerialName("device_id") val deviceId: String,
    val items: List<CastSongBody>,
    @kotlinx.serialization.SerialName("start_index") val startIndex: Int,
    @kotlinx.serialization.SerialName("start_position_s") val startPositionSeconds: Int,
    val narration: Boolean,
    val voice: String,
)

/** One body for every command that takes one; the gateway reads the field it needs. */
@kotlinx.serialization.Serializable
data class CastCommandBody(
    @kotlinx.serialization.SerialName("position_s") val positionSeconds: Int? = null,
    val percent: Int? = null,
    val index: Int? = null,
    val on: Boolean? = null,
    val voice: String? = null,
)

@kotlinx.serialization.Serializable
data class CastQueueBody(
    val version: Int,
    val items: List<CastIdBody>,
    @kotlinx.serialization.SerialName("current_index") val currentIndex: Int,
)

/**
 * A sync asks Plex for every library and every show's episodes before the
 * server answers: seconds, against the fifteen the client allows a request
 * on the same wifi.
 */
private const val FILM_SYNC_TIMEOUT_MILLIS = 120_000L

/**
 * Top-level comments in a page: what the gateway reads from YouTube at a time,
 * as they are scrolled to.
 */
private const val COMMENT_PAGE = 20
