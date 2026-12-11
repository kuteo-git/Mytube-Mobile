package com.mytube.app.ui.watch

import com.mytube.app.ui.home.stroke
import com.mytube.app.ui.home.filled
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The watch screen's glyphs, drawn rather than imported.
 *
 * Same reasoning as `TabIcons`: `material-icons-extended` is several megabytes
 * for a handful of shapes, and the app's set is Lucide's outlines rather than
 * Material's filled ones — mixing the two is visible in a row.
 *
 * Play and pause are the exception and are **filled**. They sit over a moving
 * picture rather than on a surface, and an outline there reads as a shape the
 * video is showing through.
 */
internal val PlayIcon: ImageVector by lazy {
    filled("Play") {
        moveTo(7f, 4f); lineTo(20f, 12f); lineTo(7f, 20f); close()
    }
}

internal val PauseIcon: ImageVector by lazy {
    filled("Pause") {
        moveTo(7f, 4f); lineTo(11f, 4f); lineTo(11f, 20f); lineTo(7f, 20f); close()
        moveTo(13f, 4f); lineTo(17f, 4f); lineTo(17f, 20f); lineTo(13f, 20f); close()
    }
}

internal val BackIcon: ImageVector by lazy {
    stroke("Back") {
        moveTo(20f, 12f); lineTo(4f, 12f)
        moveTo(10f, 6f); lineTo(4f, 12f); lineTo(10f, 18f)
    }
}

/** A thumb, up. Mirrored vertically for the other one. */
internal val ThumbIcon: ImageVector by lazy {
    stroke("Thumb") {
        moveTo(7f, 21f); lineTo(7f, 10f); lineTo(12f, 3f)
        curveTo(13.5f, 3f, 14.5f, 4.2f, 14.2f, 5.6f)
        lineTo(13.4f, 9.4f)
        lineTo(19f, 9.4f)
        curveTo(20.4f, 9.4f, 21.4f, 10.8f, 21f, 12.2f)
        lineTo(19.2f, 18.8f)
        curveTo(18.9f, 20.1f, 17.8f, 21f, 16.5f, 21f)
        close()
        moveTo(7f, 10f); lineTo(3f, 10f); lineTo(3f, 21f); lineTo(7f, 21f)
    }
}

/**
 * The same thumb, filled.
 *
 * The lit state has to be a change of *shape*, not of background. `surface` and
 * `surfaceHover` are 0x212121 and 0x272727 — six units apart, which is a
 * difference the design system uses for a pointer hovering and which is
 * invisible as a state. Measured on the emulator: pressing Like set the
 * reaction on the server and looked like nothing had happened.
 */
internal val ThumbFilledIcon: ImageVector by lazy {
    filled("ThumbFilled") {
        moveTo(7f, 21f); lineTo(7f, 10f); lineTo(12f, 3f)
        curveTo(13.5f, 3f, 14.5f, 4.2f, 14.2f, 5.6f)
        lineTo(13.4f, 9.4f)
        lineTo(19f, 9.4f)
        curveTo(20.4f, 9.4f, 21.4f, 10.8f, 21f, 12.2f)
        lineTo(19.2f, 18.8f)
        curveTo(18.9f, 20.1f, 17.8f, 21f, 16.5f, 21f)
        close()
        moveTo(2f, 10f); lineTo(6f, 10f); lineTo(6f, 21f); lineTo(2f, 21f); close()
    }
}

internal val CloseIcon: ImageVector by lazy {
    stroke("Close") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }
}

/** Four corners pushing outward: fill the screen. */
internal val ExpandIcon: ImageVector by lazy {
    stroke("Expand") {
        moveTo(9f, 4f); lineTo(4f, 4f); lineTo(4f, 9f)
        moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
        moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
        moveTo(9f, 20f); lineTo(4f, 20f); lineTo(4f, 15f)
    }
}

/** The same corners pulled in: give the screen back. */
internal val ShrinkIcon: ImageVector by lazy {
    stroke("Shrink") {
        moveTo(4f, 9f); lineTo(9f, 9f); lineTo(9f, 4f)
        moveTo(20f, 9f); lineTo(15f, 9f); lineTo(15f, 4f)
        moveTo(15f, 20f); lineTo(15f, 15f); lineTo(20f, 15f)
        moveTo(4f, 15f); lineTo(9f, 15f); lineTo(9f, 20f)
    }
}

/** The gear in the control bar: what belongs to *this* video. */
internal val SettingsGearIcon: ImageVector by lazy {
    stroke("PlayerSettings") {
        moveTo(12f, 9.2f)
        curveTo(10.5f, 9.2f, 9.2f, 10.5f, 9.2f, 12f)
        curveTo(9.2f, 13.5f, 10.5f, 14.8f, 12f, 14.8f)
        curveTo(13.5f, 14.8f, 14.8f, 13.5f, 14.8f, 12f)
        curveTo(14.8f, 10.5f, 13.5f, 9.2f, 12f, 9.2f)
        close()
        moveTo(12f, 4.2f)
        curveTo(16.3f, 4.2f, 19.8f, 7.7f, 19.8f, 12f)
        curveTo(19.8f, 16.3f, 16.3f, 19.8f, 12f, 19.8f)
        curveTo(7.7f, 19.8f, 4.2f, 16.3f, 4.2f, 12f)
        curveTo(4.2f, 7.7f, 7.7f, 4.2f, 12f, 4.2f)
        close()
        moveTo(12f, 2.6f); lineTo(12f, 5.4f)
        moveTo(12f, 18.6f); lineTo(12f, 21.4f)
        moveTo(2.6f, 12f); lineTo(5.4f, 12f)
        moveTo(18.6f, 12f); lineTo(21.4f, 12f)
        moveTo(5.4f, 5.4f); lineTo(7.3f, 7.3f)
        moveTo(16.7f, 16.7f); lineTo(18.6f, 18.6f)
        moveTo(18.6f, 5.4f); lineTo(16.7f, 7.3f)
        moveTo(7.3f, 16.7f); lineTo(5.4f, 18.6f)
    }
}

/**
 * A head in profile with its voice coming out of it: narration. Lucide's
 * `speech`. Not a speaker — a speaker over a video reads as its volume, and
 * this switch is somebody talking over the picture, not the picture's sound.
 */
internal val NarrationIcon: ImageVector by lazy {
    stroke("Narration") {
        head()
        voice()
    }
}

/**
 * A character and a Latin A: a translation, and a better one asked for from
 * it. Lucide's `languages`, from the household's own `Frame.svg`. Drawn in
 * line when it can be asked for; while a voice is being written the A's head
 * is filled, a change of kind rather than of shade.
 */
internal val ImproveTranslationIcon: ImageVector by lazy {
    stroke("ImproveTranslation") {
        character()
        latinA()
    }
}

internal val ImproveTranslationFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ImproveTranslationFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            character()
            latinA()
        }
        path(fill = SolidColor(Color.White)) { latinAHead() }
    }.build()
}

/** The left glyph: a stroke-drawn character under a bar and a dot. */
private fun PathBuilder.character() {
    moveTo(5f, 8f); lineTo(10f, 13f)
    moveTo(7.5f, 10.5f); lineTo(4f, 14f)
    moveTo(7.5f, 10.5f); lineTo(10f, 8f); lineTo(12f, 5f)
    moveTo(2f, 5f); lineTo(14f, 5f)
    moveTo(7f, 2f); lineTo(8f, 2f)
}

/** The right glyph: an A, its apex rounded as the SVG draws it. */
private fun PathBuilder.latinA() {
    moveTo(12.913f, 17f); lineTo(20.087f, 17f)
    moveTo(22f, 21f); lineTo(17.2217f, 11.009f)
    curveTo(16.9907f, 10.526f, 16.8753f, 10.2849f, 16.7174f, 10.2086f)
    curveTo(16.5801f, 10.1423f, 16.4199f, 10.1423f, 16.2826f, 10.2086f)
    curveTo(16.1247f, 10.2849f, 16.0093f, 10.526f, 15.7787f, 11.0081f)
    lineTo(11f, 21f)
}

/** The A above its bar, filled while a voice is being written. */
private fun PathBuilder.latinAHead() {
    moveTo(16.5f, 10.16f)
    lineTo(20.087f, 17f)
    lineTo(12.913f, 17f)
    close()
}

/** The same glyph worn on: the head filled, the voice still drawn in line. */
internal val NarrationFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "NarrationFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.White),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineJoin = StrokeJoin.Round,
        ) { head(); close() }
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        ) { voice() }
    }.build()
}

private fun PathBuilder.head() {
    moveTo(8.8f, 20f); verticalLineTo(15.9f); lineTo(10.7f, 16.1f)
    arcTo(2.3f, 2.3f, 0f, false, false, 12.864f, 14f)
    verticalLineTo(8.3f)
    arcTo(5.37f, 5.37f, 0f, false, false, 2f, 8.25f)
    curveTo(2f, 11.05f, 2.656f, 11.304f, 3f, 12.8f)
    arcTo(5.77f, 5.77f, 0f, false, true, 3.029f, 15.558f)
    lineTo(2f, 20f)
}

private fun PathBuilder.voice() {
    moveTo(19.8f, 17.8f); arcTo(7.5f, 7.5f, 0f, false, false, 19.803f, 7.197f)
    moveTo(17f, 15f); arcTo(3.5f, 3.5f, 0f, false, false, 16.975f, 10.025f)
}

/** Three nodes joined by two lines: share. */
internal val ShareIcon: ImageVector by lazy {
    stroke("Share") {
        moveTo(18f, 4.2f)
        curveTo(19.2f, 4.2f, 20.2f, 5.2f, 20.2f, 6.4f)
        curveTo(20.2f, 7.6f, 19.2f, 8.6f, 18f, 8.6f)
        curveTo(16.8f, 8.6f, 15.8f, 7.6f, 15.8f, 6.4f)
        curveTo(15.8f, 5.2f, 16.8f, 4.2f, 18f, 4.2f)
        close()
        moveTo(6f, 9.8f)
        curveTo(7.2f, 9.8f, 8.2f, 10.8f, 8.2f, 12f)
        curveTo(8.2f, 13.2f, 7.2f, 14.2f, 6f, 14.2f)
        curveTo(4.8f, 14.2f, 3.8f, 13.2f, 3.8f, 12f)
        curveTo(3.8f, 10.8f, 4.8f, 9.8f, 6f, 9.8f)
        close()
        moveTo(18f, 15.4f)
        curveTo(19.2f, 15.4f, 20.2f, 16.4f, 20.2f, 17.6f)
        curveTo(20.2f, 18.8f, 19.2f, 19.8f, 18f, 19.8f)
        curveTo(16.8f, 19.8f, 15.8f, 18.8f, 15.8f, 17.6f)
        curveTo(15.8f, 16.4f, 16.8f, 15.4f, 18f, 15.4f)
        close()
        moveTo(8f, 11f); lineTo(16f, 7.4f)
        moveTo(8f, 13f); lineTo(16f, 16.6f)
    }
}

/** A chevron pointing down. Rotated where it needs to point elsewhere. */
internal val ChevronIcon: ImageVector by lazy {
    stroke("Chevron") {
        moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
    }
}

/** A triangle against a bar: the next video. */
internal val NextIcon: ImageVector by lazy {
    filled("Next") {
        moveTo(5f, 5f); lineTo(15f, 12f); lineTo(5f, 19f); close()
        moveTo(17f, 5f); lineTo(19.5f, 5f); lineTo(19.5f, 19f); lineTo(17f, 19f); close()
    }
}

/** A triangle against a bar, mirrored: the previous video. */
internal val PreviousIcon: ImageVector by lazy {
    filled("Previous") {
        moveTo(19f, 5f); lineTo(9f, 12f); lineTo(19f, 19f); close()
        moveTo(7f, 5f); lineTo(4.5f, 5f); lineTo(4.5f, 19f); lineTo(7f, 19f); close()
    }
}

/** The CC box, outlined: subtitles available and off. */
internal val CaptionsIcon: ImageVector by lazy {
    stroke("Captions") {
        moveTo(3.5f, 5.5f); lineTo(20.5f, 5.5f); lineTo(20.5f, 18.5f)
        lineTo(3.5f, 18.5f); close()
        moveTo(10f, 10f); curveTo(8.6f, 10f, 7.5f, 10.9f, 7.5f, 12f)
        curveTo(7.5f, 13.1f, 8.6f, 14f, 10f, 14f)
        moveTo(17f, 10f); curveTo(15.6f, 10f, 14.5f, 10.9f, 14.5f, 12f)
        curveTo(14.5f, 13.1f, 15.6f, 14f, 17f, 14f)
    }
}

/** A bookmark: Save, which keeps the file against the eviction sweep. */
internal val SaveFilledIcon: ImageVector by lazy {
    filled("SaveFilled") {
        moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f); lineTo(12f, 16.5f)
        lineTo(6f, 21f); close()
    }
}

internal val SaveIcon: ImageVector by lazy {
    stroke("Save") {
        moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f); lineTo(12f, 16.5f)
        lineTo(6f, 21f); close()
    }
}

/**
 * One filled triangle, for the double-tap ripple.
 *
 * Drawn pointing right and mirrored for the backward side rather than kept as
 * two vectors: the pair must stay identical, and two copies of a shape are two
 * places for it to stop being.
 */
internal val SeekArrowIcon: ImageVector by lazy {
    filled("SeekArrow") {
        moveTo(7f, 4f); lineTo(18f, 12f); lineTo(7f, 20f); close()
    }
}

/**
 * A speech bubble, for the television's comments panel.
 *
 * A phone reaches its comments by scrolling under the picture; a television's
 * picture fills the screen, so they are a control in the row instead, and a
 * control needs a mark.
 */
internal val CommentsIcon: ImageVector by lazy {
    stroke("Comments") {
        moveTo(5f, 5f); lineTo(19f, 5f)
        curveTo(20.1f, 5f, 21f, 5.9f, 21f, 7f); lineTo(21f, 15f)
        curveTo(21f, 16.1f, 20.1f, 17f, 19f, 17f); lineTo(10f, 17f)
        lineTo(6f, 20.5f); lineTo(6f, 17f); lineTo(5f, 17f)
        curveTo(3.9f, 17f, 3f, 16.1f, 3f, 15f); lineTo(3f, 7f)
        curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f)
        close()
    }
}

/** A lower-case i in a circle, for the television's description panel. */
internal val DescriptionIcon: ImageVector by lazy {
    stroke("Description") {
        moveTo(12f, 3f)
        curveTo(17f, 3f, 21f, 7f, 21f, 12f)
        curveTo(21f, 17f, 17f, 21f, 12f, 21f)
        curveTo(7f, 21f, 3f, 17f, 3f, 12f)
        curveTo(3f, 7f, 7f, 3f, 12f, 3f)
        close()
        moveTo(12f, 11f); lineTo(12f, 16.5f)
        moveTo(12f, 7.5f); lineTo(12f, 7.6f)
    }
}
