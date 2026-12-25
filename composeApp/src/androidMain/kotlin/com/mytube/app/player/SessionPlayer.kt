package com.mytube.app.player

import android.content.ComponentName
import android.content.Context
import android.os.Looper
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.mytube.app.domain.repository.PlayingMedia
import kotlin.math.abs

/**
 * What the system sees of the video playing: Media3's `Player`, describing
 * whichever engine plays, for [PlaybackService]'s session.
 *
 * The session is what keeps the process alive with the screen off: Media3
 * promotes its service to the foreground while the session's player plays,
 * and posts the notification and the lock screen's controls. A film's engine is
 * not a Media3 player, so this one plays nothing: it reports the playing video and
 * hands the controls' presses to it.
 *
 * One for the process, because the service is one. The video that last opened
 * holds it ([describe]); one let go only gives it back if it still holds it.
 */
@UnstableApi
object SessionPlayer : SimpleBasePlayer(Looper.getMainLooper()) {

    /** The presses the session hands on. */
    interface Remote {
        fun play()
        fun pause()
        fun seekTo(seconds: Double)
        fun stop()
    }

    private var remote: Remote? = null
    private var media: PlayingMedia? = null
    private var positionMs = 0L
    private var durationMs = 0L
    private var playing = false
    private var reportedAt = 0L

    /** Held for the life of the process: the binding is what creates the service. */
    private var connection: ListenableFuture<MediaController>? = null

    fun describe(context: Context, by: Remote, playingMedia: PlayingMedia) {
        if (connection == null) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            connection = MediaController.Builder(context.applicationContext, token).buildAsync()
        }
        remote = by
        media = playingMedia
        positionMs = 0
        durationMs = 0
        playing = false
        invalidateState()
    }

    /**
     * Sent four times a second, passed on only when it says something new: a
     * moving position is extrapolated by the session, and every state Media3
     * is handed goes to each controller.
     */
    fun progress(by: Remote, positionSeconds: Double, isPlaying: Boolean, durationSeconds: Double) {
        if (by !== remote) return
        val position = (positionSeconds * 1000).toLong()
        val duration = (durationSeconds * 1000).toLong()
        val expected = if (playing) positionMs + SystemClock.elapsedRealtime() - reportedAt else positionMs
        val news = isPlaying != playing || duration != durationMs || abs(position - expected) > DRIFT_MS
        reportedAt = SystemClock.elapsedRealtime()
        positionMs = position
        if (!news) return
        playing = isPlaying
        durationMs = duration
        invalidateState()
    }

    /** [by] has ended or let go: the notification and its controls go with it. */
    fun leave(by: Remote) {
        if (by !== remote) return
        remote = null
        media = null
        playing = false
        invalidateState()
    }

    override fun getState(): State {
        val builder = State.Builder().setAvailableCommands(COMMANDS)
        val m = media ?: return builder.setPlaybackState(Player.STATE_IDLE).build()
        val metadata = MediaMetadata.Builder()
            .setTitle(m.title)
            .setArtist(m.channel)
            .setArtworkUri(m.artworkUrl.takeIf { it.isNotEmpty() }?.toUri())
            .build()
        val item = MediaItemData.Builder(m.url)
            .setMediaItem(MediaItem.Builder().setMediaId(m.url).setMediaMetadata(metadata).build())
            .setMediaMetadata(metadata)
            .setDurationUs(if (durationMs > 0 && !m.isLive) durationMs * 1000 else C.TIME_UNSET)
            .setIsSeekable(!m.isLive)
            .build()
        return builder
            .setPlaylist(listOf(item))
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setContentPositionMs(PositionSupplier.getExtrapolating(positionMs, if (playing) 1f else 0f))
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        remote?.let { if (playWhenReady) it.play() else it.pause() }
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        remote?.seekTo(positionMs / 1000.0)
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        remote?.stop()
        return Futures.immediateVoidFuture()
    }

    private val COMMANDS = Player.Commands.Builder()
        .addAll(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_STOP,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_GET_TIMELINE,
        )
        .build()

    /** How far the session's extrapolated position may wander before it is told again. */
    private const val DRIFT_MS = 1500L
}
