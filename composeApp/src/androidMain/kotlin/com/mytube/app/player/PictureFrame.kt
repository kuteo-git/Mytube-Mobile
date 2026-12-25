package com.mytube.app.player

import android.content.Context
import android.view.View
import android.widget.FrameLayout

/**
 * A place on screen for the picture: the frame the surface is moved into.
 *
 * The surface is always the frame's size, with the engine fitting the picture
 * inside it; fill scales the surface about its centre toward the scale at which the
 * fitted picture covers the frame, and the frame clips it. A scale and not a
 * larger surface: grown, the surface made VLC draw the picture again at the new
 * size, so a pinch snapped between the two and showed a frame or two of the
 * wrong one (the Android phone, landscape). A scale can follow the fingers.
 */
class PictureFrame(context: Context) : FrameLayout(context) {
    private var fill = 0f
    private var aspect = 16f / 9f

    fun place(fill: Float, aspect: Float) {
        if (this.fill == fill && this.aspect == aspect) return
        this.fill = fill
        this.aspect = aspect
        scaleSurface()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        scaleSurface()
    }

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        scaleSurface()
    }

    private fun scaleSurface() {
        val scale = 1f + (coverScale(width, height, aspect) - 1f) * fill
        for (i in 0 until childCount) {
            getChildAt(i).scaleX = scale
            getChildAt(i).scaleY = scale
        }
    }
}

/**
 * How much a frame-sized surface with the picture fitted inside it is scaled
 * so the picture covers the frame.
 */
internal fun coverScale(width: Int, height: Int, aspect: Float): Float {
    if (width <= 0 || height <= 0 || aspect <= 0f) return 1f
    val frameAspect = width.toFloat() / height
    return if (frameAspect > aspect) frameAspect / aspect else aspect / frameAspect
}
