package com.mytube.app

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.media3.common.util.UnstableApi
import com.mytube.app.data.local.AndroidSettingsDataSource
import com.mytube.app.player.AndroidClipPlayers
import com.mytube.app.player.AndroidVideoPlayerFactory
import com.mytube.app.update.AndroidAppUpdater

/**
 * The process-wide container, built on first use.
 *
 * Not an `Application` subclass: that would mean a manifest entry and a class
 * that exists only to hold one field. `applicationContext` is what
 * SharedPreferences needs and it outlives every Activity, so holding a container
 * built from it leaks nothing.
 *
 * `synchronized` rather than `by lazy` on a top-level val, because the first
 * caller is an Activity and Android may create two of them in quick succession
 * during a configuration change.
 */
@UnstableApi
object MytubeApp {
    private var instance: AppContainer? = null

    fun container(context: Context): AppContainer = synchronized(this) {
        instance ?: AppContainer(
            settings = AndroidSettingsDataSource(context),
            playerFactory = AndroidVideoPlayerFactory(context),
            clipPlayers = { AndroidClipPlayers(context) },
            updater = AndroidAppUpdater(context),
            television = context.isTelevision(),
        ).also { instance = it }
    }
}

/**
 * The UI mode, which is what Android itself uses to decide a device is a TV,
 * not the window's size, which a tablet beats. One APK serves both, so this is
 * the only line that knows which one it is running on.
 */
internal fun Context.isTelevision(): Boolean =
    getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
