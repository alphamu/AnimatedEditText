package com.alimuzaffar.lib.widgets.core

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Keeps the bitmaps of finished animations so that typing does not allocate.
 *
 * A bitmap is reused for any size and config that fits in its memory.
 */
internal class BitmapPool(private val maxIdleBytes: Int = 256 * 1024) {
    private val idle = ArrayList<Bitmap>()

    val idleBytes: Int get() = idle.sumOf { it.allocationByteCount }

    /**
     * @param minBytes smallest allocation to make, so that a bitmap made for a narrow character
     * can later hold a wide one
     */
    fun acquire(width: Int, height: Int, config: Bitmap.Config, minBytes: Int = 0): Bitmap {
        val bytesPerPixel = if (config == Bitmap.Config.ALPHA_8) 1 else 4
        val needed = width * height * bytesPerPixel
        val reused = idle.filter { it.allocationByteCount >= needed }
            .minByOrNull { it.allocationByteCount }
        if (reused != null) {
            idle.remove(reused)
            reused.reconfigure(width, height, config)
            reused.eraseColor(Color.TRANSPARENT)
            return reused
        }
        val rowBytes = height * bytesPerPixel
        val allocatedWidth = maxOf(width, (minBytes + rowBytes - 1) / rowBytes)
        return Bitmap.createBitmap(allocatedWidth, height, config).apply {
            if (allocatedWidth != width) reconfigure(width, height, config)
        }
    }

    fun release(bitmap: Bitmap) {
        idle += bitmap
        while (idleBytes > maxIdleBytes) idle.remove(idle.maxBy { it.allocationByteCount })
    }

    fun clear() = idle.clear()
}
