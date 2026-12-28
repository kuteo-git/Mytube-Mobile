package com.mytube.app.ui.clips

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mytube.app.domain.player.ClipPlayers

@Composable
actual fun ClipStage(players: ClipPlayers, position: () -> Float, zoom: (page: Int) -> Float, modifier: Modifier) {
    Box(modifier)
}
