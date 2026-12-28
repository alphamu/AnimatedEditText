package com.alimuzaffar.lib.widgets.core

import android.graphics.Canvas
import android.graphics.Path
import androidx.annotation.RestrictTo

/** Laid out text that [TextAnimator] can take pictures of. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public interface TextSource {
    /** The text on screen, so with any password mask already applied. */
    public val text: CharSequence

    /** The color of all characters in the range, or null if they do not share a single one. */
    public fun solidColor(start: Int, end: Int): Int?

    /** Whether the paragraph around [offset] is written from right to left, like Arabic. */
    public fun isRightToLeft(offset: Int): Boolean

    /** Puts the outline of the area taken up by a range in [out], in layout coordinates. */
    public fun outline(start: Int, end: Int, out: Path)

    /** Draws all the text, with the layout's top left corner at the canvas origin. */
    public fun draw(canvas: Canvas)
}
