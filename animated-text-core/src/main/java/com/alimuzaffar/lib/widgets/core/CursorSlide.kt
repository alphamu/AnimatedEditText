package com.alimuzaffar.lib.widgets.core

import androidx.annotation.RestrictTo

/** Eases the cursor to its new place instead of letting it jump there. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public class CursorSlide {
    private var distance = 0f
    private var startTime = 0L
    private var duration = 0f

    /** Starts from wherever the cursor is currently drawn, so fast typing looks continuous. */
    public fun start(from: Float, to: Float, now: Long, durationScale: Float) {
        distance = from + offsetAt(now) - to
        startTime = now
        duration = DURATION_MILLIS * durationScale
    }

    /** How far from its real position to draw the cursor. */
    public fun offsetAt(now: Long): Float =
        if (isActive(now)) distance * (1 - decelerate((now - startTime) / duration)) else 0f

    public fun isActive(now: Long): Boolean = distance != 0f && now - startTime < duration

    public fun cancel() {
        distance = 0f
    }

    private companion object {
        const val DURATION_MILLIS = 150f
    }
}
