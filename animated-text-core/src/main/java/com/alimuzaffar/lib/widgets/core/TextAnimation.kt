package com.alimuzaffar.lib.widgets.core

/** How characters enter the field, and leave it when it is cleared. */
public enum class TextAnimation(
    private val enterMillis: Long,
    private val exitMillis: Long = enterMillis,
) {
    /** Text appears and disappears without animating. */
    NONE(0),

    /** Slides up from below the line while fading in. */
    BOTTOM_UP(300),

    /**
     * Slides in from the end of the line: the right edge of the field, or the left edge for text
     * written from right to left, like Arabic.
     */
    RIGHT_TO_LEFT(300),

    /** Slides from the bottom centre of the field to its place in the text while fading in. */
    MIDDLE_UP(200),

    /** Grows from nothing to larger than full size, then settles. */
    POP_IN(400, exitMillis = 200);

    internal fun durationMillis(exiting: Boolean): Long = if (exiting) exitMillis else enterMillis
}
