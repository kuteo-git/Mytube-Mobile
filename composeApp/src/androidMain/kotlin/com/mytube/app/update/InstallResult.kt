package com.mytube.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import com.mytube.app.MytubeApp

/** Android's answer about an update's install session; see [AndroidAppUpdater]. */
@UnstableApi
class InstallResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (MytubeApp.container(context.applicationContext).updater as? AndroidAppUpdater)?.answered(intent)
    }
}
