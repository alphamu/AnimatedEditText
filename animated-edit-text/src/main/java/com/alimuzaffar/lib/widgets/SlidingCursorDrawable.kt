package com.alimuzaffar.lib.widgets

import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper

/**
 * Lets [AnimatedEditText] draw the platform's cursor somewhere else than the platform would.
 *
 * TextView still decides when the cursor is visible and where it belongs, so blinking, the
 * selection handles and the paste menu work as usual.
 */
internal class SlidingCursorDrawable(cursor: Drawable) : DrawableWrapper(cursor) {
    /** While true, [draw] only takes note that the cursor is visible. */
    var isDeferred = false
    private var isPending = false

    override fun draw(canvas: Canvas) {
        if (isDeferred) isPending = true else super.draw(canvas)
    }

    fun drawDeferred(canvas: Canvas, offsetX: Float) {
        if (!isPending) return
        isPending = false
        canvas.translate(offsetX, 0f)
        super.draw(canvas)
        canvas.translate(-offsetX, 0f)
    }
}
