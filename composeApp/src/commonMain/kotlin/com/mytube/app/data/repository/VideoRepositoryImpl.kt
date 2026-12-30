package com.mytube.app.data.repository

import com.mytube.app.domain.repository.ServerNotConfigured
import com.mytube.app.data.remote.GatewayDataSource
import com.mytube.app.data.remote.GatewayRefusal
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Topic
import com.mytube.app.domain.model.Comment
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.parseWebVtt
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Reaction
import com.mytube.app.domain.model.SpokenLanguage
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.WatchedChannel
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.repository.CommentPage
import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.repository.ChannelPage
import com.mytube.app.domain.repository.ChannelPlaylistsPage
import com.mytube.app.domain.repository.PlaylistVideosPage
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.ServerRepository
import com.mytube.app.domain.repository.PlaylistPage
import com.mytube.app.domain.repository.SortOption
import com.mytube.app.domain.repository.ChannelMissing
import com.mytube.app.data.remote.GatewayException
import com.mytube.app.domain.repository.VideoRefused
import com.mytube.app.domain.repository.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Videos, fetched from the gateway and handed over as domain types.
 *
 * ## Why it depends on ServerRepository rather than on a base URL
 *
 * The address can change while the app runs, and the profile changes when
 * somebody switches who they are — which, per the server charter, must clear
 * everything cached under the previous person. Reading both per call means there
 * is no stale copy to invalidate, and the cost is two key reads against a
 * request that is about to cross the network anyway.
 *
 * ## What is deliberately absent
 *
 * No caching. It belongs above this — a screen knows when it is asking again for
 * the same page and a repository does not — and the server charter has a
 * cautionary tale about the alternative: the web app's hover prefetch wrote its
 * answer under the player's own cache key, so hovering a card and then opening
 * it meant the real request was never issued at all.
 */
class NarrationRepositoryImpl(
    private val gateway: GatewayDataSource,
    private val server: ServerRepository,
) : NarrationRepository {

    override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) =
        gateway.startNarration(server.requireBaseUrl(), server.profileId(), videoId, fromSeconds, style = "", ttsVoice)

    override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) =
        gateway.startNarration(server.requireBaseUrl(), server.profileId(), videoId, fromSeconds, style = style.wire, ttsVoice)

    override suspend fun chooseStyle(videoId: String, style: TranslationStyle): VideoTranslation =
        gateway.chooseTranslation(server.requireBaseUrl(), server.profileId(), videoId, style.wire).toDomain()

    override suspend fun translation(videoId: String): VideoTranslation =
        gateway.translation(server.requireBaseUrl(), server.profileId(), videoId).toDomain()

    override suspend fun stop(videoId: String, ttsVoice: String) =
        gateway.stopNarration(server.requireBaseUrl(), server.profileId(), videoId, ttsVoice)

    override suspend fun state(videoId: String, ttsVoice: String): Narration {
        val base = server.requireBaseUrl()
        return gateway.narration(base, server.profileId(), videoId, ttsVoice).toDomain(base)
    }
}

class VideoRepositoryImpl(
    private val gateway: GatewayDataSource,
    private val server: ServerRepository,
) : VideoRepository {

    override suspend fun feed(topic: String, pageToken: String): FeedPage {
        val dto = gateway.feed(server.requireBaseUrl(), server.profileId(), topic, pageToken)
        return FeedPage(
            videos = dto.videos.map { it.toDomain() },
            // The wire's null and the wire's blank string mean the same thing —
            // no more pages — and the domain has one way of saying it.
            nextPageToken = dto.nextPageToken.orEmpty().trim(),
        )
    }

    override suspend fun missed(pageToken: String): FeedPage {
        val dto = gateway.missed(server.requireBaseUrl(), server.profileId(), pageToken)
        return FeedPage(
            videos = dto.videos.map { it.toDomain() },
            nextPageToken = dto.nextPageToken.orEmpty().trim(),
        )
    }

    override suspend fun video(id: String): Video =
        gateway.video(server.requireBaseUrl(), server.profileId(), id).toDomain()

    override suspend fun discover(query: String, limit: Int): List<Video> =
        gateway.discover(server.requireBaseUrl(), server.profileId(), query, limit)
            .videos.map { it.toDomain() }

    override suspend fun ensureExternal(sourceUrl: String): String = try {
        gateway.ensureExternal(server.requireBaseUrl(), server.profileId(), sourceUrl)
    } catch (e: GatewayRefusal) {
        throw VideoRefused(e.error)
    }

    override suspend fun resolveChannel(query: String): String =
        gateway.resolveChannel(server.requireBaseUrl(), server.profileId(), query)

    override suspend fun topics(): List<Topic> =
        gateway.topics(server.requireBaseUrl(), server.profileId()).topics.map { it.toDomain() }

    override suspend fun live(): List<Video> =
        gateway.live(server.requireBaseUrl(), server.profileId()).videos.map { it.toDomain() }

    /**
     * A page of history is enough for the rail.
     *
     * The rail shows at most a dozen and history comes back newest first, so a
     * deeper read would be pages fetched to be thrown away. 24 is one page and
     * leaves room for the finished videos that get filtered out of it.
     */
    override suspend fun history(limit: Int): List<Video> =
        gateway.history(server.requireBaseUrl(), server.profileId(), limit = limit)
            .videos.map { it.toDomain() }

    override suspend fun mostWatchedChannels(days: Int, limit: Int): List<WatchedChannel> =
        gateway.mostWatchedChannels(server.requireBaseUrl(), server.profileId(), days, limit).toDomain()

    override suspend fun subscriptions(): List<Channel> =
        gateway.subscriptions(server.requireBaseUrl(), server.profileId())
            .channels.map { it.toDomain() }

    /** The whole shelf: it plays through, and it showed its first 24 as if they were all. */
    override suspend fun saved(): List<Video> {
        val rows = mutableListOf<Video>()
        var token = ""
        do {
            val page = gateway.saved(server.requireBaseUrl(), server.profileId(), token)
            rows += page.videos.map { it.toDomain() }
            token = page.nextPageToken.orEmpty().takeIf { it != token }.orEmpty()
        } while (token.isNotEmpty())
        return rows.distinctBy { it.id }
    }

    override suspend fun subtitleCues(url: String): List<SubtitleCue> {
        val file = gateway.subtitleFile(url)
        // Parsed off the main thread. A film's machine-written captions run to
        // thousands of lines, and this is asked as the video opens — on the
        // caller's dispatcher it was a stall on the UI thread at the moment
        // playback starts.
        return withContext(Dispatchers.Default) { parseWebVtt(file) }
    }

    override suspend fun comments(videoId: String, pageToken: String): CommentPage =
        gateway.comments(server.requireBaseUrl(), server.profileId(), videoId, pageToken).toDomain()

    override suspend fun importComments(videoId: String) =
        gateway.importComments(server.requireBaseUrl(), server.profileId(), videoId)

    override suspend fun spokenLanguage(videoId: String): SpokenLanguage =
        gateway.spokenLanguage(server.requireBaseUrl(), server.profileId(), videoId).toDomain()

    override suspend fun refreshMetadata(videoId: String) =
        gateway.refreshMetadata(server.requireBaseUrl(), server.profileId(), videoId)

    override suspend fun upNext(videoId: String, channelId: String, pageToken: String): FeedPage {
        val dto = gateway.upNext(server.requireBaseUrl(), server.profileId(), videoId, channelId, pageToken)
        return FeedPage(
            videos = dto.videos.map { it.toDomain() },
            nextPageToken = dto.nextPageToken.orEmpty().trim(),
        )
    }

    override suspend fun recordProgress(
        videoId: String,
        positionSeconds: Double,
        watchedFraction: Double,
    ) = gateway.recordProgress(
        server.requireBaseUrl(), server.profileId(), videoId, positionSeconds, watchedFraction,
    )

    override suspend fun setReaction(videoId: String, reaction: Reaction) =
        gateway.setReaction(
            server.requireBaseUrl(),
            server.profileId(),
            videoId,
            // The server's own three words. Mapped here rather than by naming
            // the enum constants after the wire, so a server rename touches this
            // line and nothing else.
            when (reaction) {
                Reaction.Like -> "LIKE"
                Reaction.Dislike -> "DISLIKE"
                Reaction.None -> "NONE"
            },
        )

    override suspend fun setSaved(videoId: String, saved: Boolean) =
        gateway.setSaved(server.requireBaseUrl(), server.profileId(), videoId, saved)

    override suspend fun setNotInterested(videoId: String) =
        gateway.setNotInterested(server.requireBaseUrl(), server.profileId(), videoId)

    override suspend fun setSubscribed(channelId: String, subscribed: Boolean) =
        gateway.setSubscribed(server.requireBaseUrl(), server.profileId(), channelId, subscribed)

    override suspend fun channelPage(
        channelId: String,
        sortToken: String,
        pageToken: String,
    ): ChannelPage {
        val base = server.requireBaseUrl()
        val user = server.profileId()
        // Asked together, mapped after: the videos cannot be mapped without the
        // channel, since the listing carries none of its own — but the two
        // requests do not depend on each other, and in sequence every open,
        // sort and page waited for two round trips.
        val (detail, page) = try {
            coroutineScope {
                val detail = async { gateway.channel(base, user, channelId) }
                val page = gateway.channelVideos(base, user, channelId, channelToken(sortToken, pageToken))
                detail.await() to page
            }
        } catch (e: GatewayException) {
            // The gateway asks YouTube about a channel the library has never
            // met before it answers, so a 404 here is YouTube's answer: there
            // is no such channel. Not "could not reach the library".
            if (e.status == 404) throw ChannelMissing(channelId) else throw e
        }
        val channel = detail.channel.toDomain()
        return ChannelPage(
            channel = channel,
            videoCount = detail.videoCount,
            videos = page.videos.map { it.toDomain(channel) },
            sortOptions = page.sortOptions.map { SortOption(it.label, it.token) },
            nextPageToken = page.nextPageToken,
        )
    }

    override suspend fun channelPlaylists(
        channelId: String,
        pageToken: String,
    ): ChannelPlaylistsPage {
        val page = gateway.channelPlaylists(
            server.requireBaseUrl(), server.profileId(), channelId, pageToken,
        )
        return ChannelPlaylistsPage(
            playlists = page.playlists.map { it.toDomain() },
            nextPageToken = page.nextPageToken,
        )
    }

    override suspend fun playlistVideos(
        channelId: String,
        playlistId: String,
        pageToken: String,
    ): PlaylistVideosPage {
        val page = gateway.channelPlaylistVideos(
            server.requireBaseUrl(), server.profileId(), channelId, playlistId, pageToken,
        )
        return PlaylistVideosPage(
            title = page.title,
            // Each row carries its own uploader, so it maps itself rather than
            // being handed the page's channel the way a channel's uploads are.
            videos = page.videos.map { it.toDomain() },
            nextPageToken = page.nextPageToken,
        )
    }

    override suspend fun playlists(videoId: String): List<Playlist> =
        gateway.playlists(server.requireBaseUrl(), server.profileId(), videoId)
            .playlists.map { it.toDomain() }

    override suspend fun playlist(playlistId: String, pageToken: String): PlaylistPage {
        val page = gateway.playlist(server.requireBaseUrl(), server.profileId(), playlistId, pageToken)
        return PlaylistPage(
            playlist = page.playlist.toDomain(),
            videos = page.videos.map { it.toDomain() },
            nextPageToken = page.nextPageToken,
        )
    }

    override suspend fun createPlaylist(title: String): Playlist =
        gateway.createPlaylist(server.requireBaseUrl(), server.profileId(), title).toDomain()

    override suspend fun updatePlaylist(
        playlistId: String,
        title: String,
        description: String,
    ): Playlist =
        gateway.updatePlaylist(server.requireBaseUrl(), server.profileId(), playlistId, title, description)
            .toDomain()

    override suspend fun deletePlaylist(playlistId: String) =
        gateway.deletePlaylist(server.requireBaseUrl(), server.profileId(), playlistId)

    override suspend fun addToPlaylist(playlistId: String, videoId: String) =
        gateway.addPlaylistItem(server.requireBaseUrl(), server.profileId(), playlistId, videoId)

    override suspend fun removeFromPlaylist(playlistId: String, videoId: String) =
        gateway.removePlaylistItem(server.requireBaseUrl(), server.profileId(), playlistId, videoId)
}

/**
 * The one token a channel listing is asked for, from the two the caller has.
 *
 * The caller genuinely has two intentions to express — *"show me this ordering,
 * from the top"* and *"show me more of what I am reading"* — and the screen has
 * to keep them apart, because the first replaces the list and the second appends
 * to it. The wire has one slot for both, since YouTube models an ordering as a
 * continuation like any other.
 *
 * So they are folded here, at the edge, where the shapes are allowed to differ:
 * a continuation wins when there is one, because it already carries the ordering
 * it was handed out inside.
 *
 * A named function rather than an expression at the call site, so
 * [com.mytube.app.data.ChannelTokenTest] can hold it to the three cases without
 * a server: no order and no cursor, an order from the top, and a cursor inside
 * an order.
 */
internal fun channelToken(sortToken: String, pageToken: String): String =
    pageToken.ifEmpty { sortToken }

/**
 * The address, refusing early with a distinct type.
 *
 * Before anybody has set an address there is nothing to request, and the
 * honest answer is not a network failure — the network is fine. A screen that
 * catches this can send somebody to the settings; one that sees a connection
 * error will tell them to check their wifi.
 */
internal suspend fun ServerRepository.requireBaseUrl(): String =
    baseUrl().ifBlank { throw ServerNotConfigured() }
