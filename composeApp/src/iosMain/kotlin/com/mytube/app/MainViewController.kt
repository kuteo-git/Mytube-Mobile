package com.mytube.app

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import com.mytube.app.data.local.IosSettingsDataSource
import com.mytube.app.player.VlcVideoPlayerFactory
import com.mytube.app.player.VlcEngineFactory
import com.mytube.app.ui.App
import platform.UIKit.UIViewController

/**
 * The iOS entry point, called from `ContentView.swift`.
 *
 * The counterpart of `MainActivity`, and the same shape: build the container
 * once for the process, then hand it to `App`. Everything above this line is
 * Swift because iOS needs an entry point; nothing below it is.
 *
 * The container is a process-wide singleton for the reason the Android side
 * gives: it owns an `HttpClient`, which owns a connection pool, and rebuilding
 * it means a fresh TCP handshake to the same server on the same wifi.
 *
 * `nativeGlass` is true only on iOS 26, where SwiftUI draws the player's panes
 * system's Liquid Glass. It is a parameter rather than a check inside Kotlin
 * because the availability test belongs where the SwiftUI view is written —
 * `#available` has no Kotlin equivalent that means the same thing.
 *
 * `vlcEngines` is VLC, which plays every video.
 */
fun MainViewController(nativeGlass: Boolean, vlcEngines: VlcEngineFactory): UIViewController {
    // The container is built once, on first use; the first view controller
    // decides what it is built with, and there is only ever one.
    vlc = vlcEngines
    // The keyboard is answered in layout, by `imePadding` where a field can
    // sit under it, as on Android (`adjustNothing`). The default pans the whole
    // window until the focused field's edge clears the keyboard, which left the
    // voice sheet's field touching it and the padding below it unused.
    //
    // No overscroll anywhere (2026-12-18, the household's word): a list, row
    // or pager pulled past its end stays put rather than stretching and
    // springing back. Pull to refresh is a nested scroll, not an overscroll.
    return ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) {
        CompositionLocalProvider(LocalOverscrollFactory provides null) {
            App(container, nativeGlass = nativeGlass, television = false)
        }
    }
}

/**
 * VLC, built in Swift (`VlcEngine.swift`) because MobileVLCKit is linked into
 * the app rather than this framework.
 */
private lateinit var vlc: VlcEngineFactory

private val container: AppContainer by lazy {
    AppContainer(
        settings = IosSettingsDataSource(),
        playerFactory = VlcVideoPlayerFactory(vlc),
    )
}
