package com.mytube.app

import android.Manifest
import android.app.UiModeManager
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import com.mytube.app.ui.App
import com.mytube.app.voice.AssistantSession

class MainActivity : ComponentActivity() {

    /**
     * Asks once, on launch, and ignores the answer.
     *
     * Not a dialog with an explanation first, deliberately: the permission is
     * for the media notification, and the honest moment to explain it is when
     * somebody notices they cannot pause from the lock screen — not before they
     * have played anything. Refusing costs the notification and nothing else;
     * playback is unaffected, which is why this must not block the app.
     */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
            .launch(Manifest.permission.POST_NOTIFICATIONS)
    }


    /**
     * Whether this is a television, asked of the platform once.
     *
     * The UI mode, which is what Android itself uses to decide a device is a
     * TV — not the window's size, which a tablet beats. One APK serves both, so
     * this is the only line that knows which one it is running on.
     */
    private var television = false

    private fun isTelevision(): Boolean =
        getSystemService(UiModeManager::class.java)?.currentModeType ==
            Configuration.UI_MODE_TYPE_TELEVISION

    /**
     * The container is built once for the process, not once per Activity.
     *
     * An Activity is recreated on every rotation, and rebuilding the HTTP client
     * with it would drop the connection pool each time — a new TCP handshake to
     * the same server for turning the phone sideways.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // These names describe the *background*, not the ink: `dark` means the
        // strip behind the clock, battery and signal is dark, so the system
        // draws them in white. That is what is wanted here — the bar is
        // transparent and every screen behind it is `Tokens.bg` (#0F0F0F), on
        // which the dark glyphs `light` produces are invisible. Measured: that
        // is exactly what shipped for one build.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // **Below Android 11 the keyboard's inset is never dispatched.**
        //
        // `WindowInsets.ime` arrived in API 30. Under it the platform reports
        // nothing, and this app's manifest says `adjustNothing` — which is
        // correct from 30 up, where `imePadding()` does the moving. Together
        // the two mean that on Android 10 *nothing at all* answers the
        // keyboard: measured on an API 29 emulator, every element of the
        // server-address form sat at the same y with the keyboard up as with
        // it down, and the Save button was underneath it. Reported as the
        // search row and this form both being covered, and only there.
        //
        // So on those versions the window is asked to resize instead, which is
        // the mechanism that predates the inset. `imePadding()` then adds zero,
        // because the inset it reads is still empty — the two cannot
        // double-count, which is the fault the search row's own note records
        // from the other direction.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        askForNotifications()
        val container = MytubeApp.container(applicationContext)
        television = isTelevision()
        // On a television the shell paints `Tokens.bg` over the whole screen,
        // so the window's own background under it was a second full-screen
        // fill on every frame — measured with HWUI's overdraw view, the whole
        // page one layer deep before anything was on it, on a GPU the trace
        // showed already holding frames back. The theme's colour still shows
        // as the app opens, before the first frame.
        if (television) window.setBackgroundDrawable(null)
        heardTheMicrophone(intent)
        setContent { App(container, television = television) }
    }

    // singleTask: a press while the app is open arrives here.
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        heardTheMicrophone(intent)
    }

    /**
     * The Xiaomi TV's remote sends its microphone button as MENU, and with an
     * assistant other than Google's the TV does nothing else with it (measured
     * 2026-12-22: each press was one KEY_MENU, and the remote has no menu
     * button). So on a television MENU is the microphone, heard before
     * Compose's focus handlers see it.
     */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (television && event.keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                MytubeApp.container(applicationContext).remoteMicrophone.pressed()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * The remote's microphone: sent here by [com.mytube.app.voice.AssistantSession],
     * or by the system as `ACTION_ASSIST` on a low-RAM television, where no
     * voice interaction service runs.
     */
    private fun heardTheMicrophone(intent: android.content.Intent?) {
        val action = intent?.action
        if (action == AssistantSession.ACTION_LISTEN || action == android.content.Intent.ACTION_ASSIST) {
            MytubeApp.container(applicationContext).remoteMicrophone.pressed()
        }
    }
}
