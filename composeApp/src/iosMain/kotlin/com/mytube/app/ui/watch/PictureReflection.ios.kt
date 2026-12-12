package com.mytube.app.ui.watch

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.mytube.app.domain.repository.VideoPlayer

/**
 * No reflection on iOS: VLC draws into one view, so there is no second layer
 * to point at the picture as there was with AVPlayer. The band stays the page's
 * black.
 */
@Composable
internal actual fun ReflectedVideo(player: VideoPlayer, picture: LayerBackdrop?, modifier: Modifier) = Unit
