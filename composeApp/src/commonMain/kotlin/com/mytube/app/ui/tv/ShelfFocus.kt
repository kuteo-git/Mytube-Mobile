package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

/**
 * [key], a frame after it changes: the shelf the remote has just reached grows
 * in the frame after its ring is drawn. Both in the frame of the press were
 * 40 ms of one frame on the Xiaomi.
 */
@Composable
internal fun aFrameLater(key: String): String {
    var last by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        withFrameNanos { }
        last = key
    }
    return last
}

/**
 * Whether a shelf is large: the one the remote is on, the first before any has
 * been, and the one right above it. That one is out of sight, since the shelf
 * the remote is on is at the top, so nobody sees it large; left as it was going
 * down and already so going up, it is not laid out again on either way.
 */
internal fun isLargeShelf(shelfIndex: Int, current: Int): Boolean =
    current.coerceAtLeast(0).let { shelfIndex == it || shelfIndex == it - 1 }
