package com.mytube.app.ui.agent

import androidx.compose.ui.graphics.vector.ImageVector
import com.mytube.app.ui.home.stroke

/** A microphone: hold to ask aloud. Lucide's, in the outlined set. */
internal val MicIcon: ImageVector by lazy {
    stroke("Mic") {
        moveTo(12f, 2f)
        arcToRelative(3f, 3f, 0f, false, false, -3f, 3f)
        verticalLineToRelative(7f)
        arcToRelative(3f, 3f, 0f, false, false, 6f, 0f)
        verticalLineTo(5f)
        arcToRelative(3f, 3f, 0f, false, false, -3f, -3f)
        close()
        moveTo(19f, 10f)
        verticalLineToRelative(2f)
        arcToRelative(7f, 7f, 0f, false, true, -14f, 0f)
        verticalLineToRelative(-2f)
        moveTo(12f, 19f)
        verticalLineToRelative(3f)
    }
}

/** An arrow up: send what is typed. */
internal val SendIcon: ImageVector by lazy {
    stroke("Send") {
        moveTo(12f, 19f)
        verticalLineTo(5f)
        moveTo(5f, 12f)
        lineTo(12f, 5f)
        lineTo(19f, 12f)
    }
}

/** A four-pointed spark and a small one: ask the agent. */
internal val SparkIcon: ImageVector by lazy {
    stroke("Spark") {
        moveTo(12f, 3f)
        curveTo(12.6f, 8.4f, 15.6f, 11.4f, 21f, 12f)
        curveTo(15.6f, 12.6f, 12.6f, 15.6f, 12f, 21f)
        curveTo(11.4f, 15.6f, 8.4f, 12.6f, 3f, 12f)
        curveTo(8.4f, 11.4f, 11.4f, 8.4f, 12f, 3f)
        close()
        moveTo(19f, 2f)
        verticalLineToRelative(4f)
        moveTo(17f, 4f)
        horizontalLineToRelative(4f)
    }
}
