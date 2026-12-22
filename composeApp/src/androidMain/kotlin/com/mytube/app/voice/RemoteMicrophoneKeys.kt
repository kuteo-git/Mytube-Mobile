package com.mytube.app.voice

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.mytube.app.MainActivity

/**
 * The Xiaomi TV's remote microphone, wherever the TV is.
 *
 * That remote sends its microphone button as MENU, and with Mytube as the
 * assistant the TV does nothing else with it (measured 2026-12-22): from the
 * TV's home the press went to the launcher and nowhere. A key filter is the
 * one thing an app may install that hears a key in front of every app, so the
 * press opens the app listening, as the assistant session does on the
 * Chromecast. Switched on by `tools/tv-install.sh`, never by the app.
 */
class RemoteMicrophoneKeys : AccessibilityService() {

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_MENU) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .setAction(AssistantSession.ACTION_LISTEN)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}
}
