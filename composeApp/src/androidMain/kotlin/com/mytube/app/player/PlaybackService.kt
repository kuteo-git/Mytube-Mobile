package com.mytube.app.player

import android.content.Intent
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Where the player actually lives.
 *
 * ## Why a service and not the ViewModel
 *
 * This is the whole reason the app exists. The server charter's risk 4 says a
 * native app is the only path to background playback, and on Android that path
 * is exactly this: a `MediaSessionService` owning the player, promoted to the
 * foreground while it is playing.
 *
 * A player held by a ViewModel dies with the screen. It survives the screen
 * turning off — briefly — and then the process is backgrounded and the system
 * takes the audio away, which is the behaviour the browser already has and the
 * reason this app was written.
 *
 * So the service holds the session for the life of the playback. The player in
 * it is [SessionPlayer], which describes the playing engine rather than playing anything: that
 * runs in this process, and the session is what keeps the process alive.
 *
 * ## What the system needs from this
 *
 *  - `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the manifest, and the service
 *    declared with `foregroundServiceType="mediaPlayback"`. Media3 posts the
 *    notification itself; without the type the system refuses the promotion and
 *    kills the service the moment the app is backgrounded.
 *  - Audio focus, asked for by `AndroidVideoPlayer` for either engine: without
 *    it the sound plays over a phone call — the app being a bad citizen in
 *    the one situation where everybody notices.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession.Builder(this, SessionPlayer).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * Swiping the app away stops playback, and that is deliberate.
     *
     * The alternative — audio continuing after somebody has dismissed the app
     * from the recents list — is the behaviour people describe as an app
     * refusing to close. The notification is the way to keep it playing while
     * doing something else; the recents swipe is the way to end it.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!SessionPlayer.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        // The player is the process's, not the service's: only the session goes.
        session?.release()
        session = null
        super.onDestroy()
    }
}
