package com.mytube.app.ui.clips

import androidx.compose.ui.graphics.vector.ImageVector
import com.mytube.app.ui.home.stroke

/** Three lines, the last short: the list of what was kept and chosen. */
internal val ClipsMenuIcon: ImageVector by lazy {
    stroke("ClipsMenu") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(14f, 17f)
    }
}
