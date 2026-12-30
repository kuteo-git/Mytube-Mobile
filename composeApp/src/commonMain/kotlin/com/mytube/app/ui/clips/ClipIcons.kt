package com.mytube.app.ui.clips

import androidx.compose.ui.graphics.vector.ImageVector
import com.mytube.app.ui.home.filled
import com.mytube.app.ui.home.stroke

/** Three lines, the last short: the list of what was kept and chosen. */
internal val ClipsMenuIcon: ImageVector by lazy {
    stroke("ClipsMenu") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(14f, 17f)
    }
}

/** The same bubble in outline: nothing is read. */
internal val CaptionsOffIcon: ImageVector by lazy {
    stroke("CaptionsOff") {
        moveTo(4.5f, 5.5f); lineTo(19.5f, 5.5f); lineTo(19.5f, 17f)
        lineTo(12f, 17f); lineTo(8f, 20.2f); lineTo(8f, 17f); lineTo(4.5f, 17f); close()
        moveTo(8f, 9.5f); lineTo(16f, 9.5f)
        moveTo(8f, 13f); lineTo(13f, 13f)
    }
}

/** A bubble with two lines cut out of it: a video's or a clip's words are being read. */
internal val CaptionsOnIcon: ImageVector by lazy {
    filled("CaptionsOn") {
        moveTo(3.5f, 4.5f); lineTo(20.5f, 4.5f); lineTo(20.5f, 17.5f)
        lineTo(12f, 17.5f); lineTo(7.5f, 21f); lineTo(7.5f, 17.5f); lineTo(3.5f, 17.5f); close()
        moveTo(6.5f, 8f); lineTo(6.5f, 9.8f); lineTo(17.5f, 9.8f); lineTo(17.5f, 8f); close()
        moveTo(6.5f, 12f); lineTo(6.5f, 13.8f); lineTo(13.5f, 13.8f); lineTo(13.5f, 12f); close()
    }
}
