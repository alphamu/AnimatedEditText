package com.alimuzaffar.lib.widgets.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF

/**
 * A picture of some characters, taken once and then moved or scaled for the whole animation.
 *
 * Changing the text size on every frame, or drawing text on a scaled canvas, makes Android render
 * and cache the glyphs again for every size. A sprite renders them at two sizes at most.
 */
internal class Sprite private constructor(
    /** Where the picture was taken, in text layout coordinates. */
    val bounds: Rect,
    private val full: Bitmap,
    /** Used up to half size, where scaling down [full] would skip pixels and shimmer. */
    private val half: Bitmap?,
) {
    fun draw(canvas: Canvas, motion: Motion, offsetX: Float, offsetY: Float, color: Int, paint: Paint) {
        val halfWidth = bounds.width() * motion.scale / 2
        val halfHeight = bounds.height() * motion.scale / 2
        if (halfWidth <= 0 || halfHeight <= 0) return
        val centerX = bounds.exactCenterX() + offsetX + motion.dx
        val centerY = bounds.exactCenterY() + offsetY + motion.dy
        destination.set(
            centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight,
        )
        // Tints ALPHA_8 sprites, has no effect on full color ones apart from the alpha.
        paint.color = color or OPAQUE
        paint.alpha = (motion.alpha * 255).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bitmapFor(motion.scale), null, destination, paint)
    }

    fun bitmapFor(scale: Float): Bitmap = if (half != null && scale <= 0.5f) half else full

    fun release(pool: BitmapPool) {
        pool.release(full)
        half?.let(pool::release)
    }

    companion object {
        private const val OPAQUE = 0xFF shl 24
        private val destination = RectF()

        /** Pictures the part of [source] inside [path]; [bounds] says where to look. */
        fun capture(
            source: TextSource,
            path: Path,
            bounds: Rect,
            config: Bitmap.Config,
            withHalfSize: Boolean,
            pool: BitmapPool,
        ): Sprite {
            fun render(width: Int, height: Int): Bitmap {
                // Room for a square character, which nearly all of them fit in.
                val bitmap = pool.acquire(width, height, config, minBytes = height * height)
                val canvas = Canvas(bitmap)
                canvas.scale(width / bounds.width().toFloat(), height / bounds.height().toFloat())
                canvas.translate(-bounds.left.toFloat(), -bounds.top.toFloat())
                canvas.clipPath(path)
                source.draw(canvas)
                return bitmap
            }
            return Sprite(
                bounds = bounds,
                full = render(bounds.width(), bounds.height()),
                half = if (withHalfSize) {
                    render((bounds.width() + 1) / 2, (bounds.height() + 1) / 2)
                } else {
                    null
                },
            )
        }
    }
}
