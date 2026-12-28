package com.alimuzaffar.lib.widgets.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.os.Build
import androidx.annotation.RestrictTo

/**
 * Animates the characters added to a text field.
 *
 * The field keeps drawing its own text, selection and cursor. While characters are animating they
 * are clipped out of what the field draws, and a [Sprite] is drawn in their place. The field itself
 * is never modified, which is why everything the platform offers (copy, paste, selection,
 * autofill, spell checking) keeps working.
 *
 * On every draw call [beforeText], let the field draw, then call [afterText]. All coordinates are
 * those of the text layout.
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public class TextAnimator {
    public var animation: TextAnimation = TextAnimation.NONE

    /** The system wide animation speed; 0 when the user turned animations off. */
    public var durationScale: Float = 1f

    /** Whether there is something to animate or a text change to look at on the next draw. */
    public val isActive: Boolean get() = textChanged || runs.isNotEmpty()

    /** Characters that are animating. */
    private class Run(
        var start: Int,
        var end: Int,
        val sprite: Sprite,
        val animation: TextAnimation,
        val startTime: Long,
        val color: Int,
        val exiting: Boolean,
        val isRightToLeft: Boolean,
        /** Outline of the characters, kept up to date as the text around them changes. */
        val outline: Path = Path(),
    ) {
        val duration = animation.durationMillis(exiting)

        /** Where the characters were when the sprite was taken. */
        var anchorX = 0f
        var anchorY = 0f

        /** How far they moved since. */
        var offsetX = 0f
        var offsetY = 0f
    }

    private val pool = BitmapPool()
    private val runs = ArrayList<Run>()
    private var pendingExit: Run? = null
    private var pendingExitLeft = 0f
    private var pendingExitTop = 0f

    /** The text as last drawn, null before the first draw. */
    private var drawnText: String? = null
    private var textChanged = true

    private val motion = Motion()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bounds = RectF()

    /** The text or its layout changed; it is looked at on the next draw. */
    public fun invalidateText() {
        textChanged = true
    }

    /**
     * Call while the field still has its text if all of it is about to be removed. If the field
     * turns out to be empty on the next draw, the old text animates out.
     */
    public fun prepareExit(source: TextSource, viewport: RectF) {
        discardPendingExit()
        val length = source.text.length
        // Nothing was drawn yet, so there is nothing on screen to animate out.
        if (!canAnimate || length == 0 || drawnText == null) return
        pendingExit = createRun(source, 0, length, viewport, startTime = 0, exiting = true)
        pendingExitLeft = viewport.left
        pendingExitTop = viewport.top
    }

    /**
     * Picks up text changes and hides the characters that are animating from [canvas], until
     * [afterText].
     *
     * @param viewport the part of the layout that is visible in the field
     * @param cursor area of the cursor if the caller draws it itself, hidden as well
     */
    public fun beforeText(
        canvas: Canvas,
        source: TextSource,
        viewport: RectF,
        now: Long,
        cursor: RectF? = null,
    ) {
        removeRuns { now - it.startTime >= it.duration * durationScale }
        if (textChanged) {
            textChanged = false
            onTextChanged(source, viewport, now)
        }

        canvas.save()
        if (drawnText.isNullOrEmpty() && runs.isNotEmpty()) {
            // Keeps the hint from showing through the text that is on its way out.
            canvas.clipOut(viewport)
        }
        for (run in runs) if (!run.exiting) canvas.clipOut(run.outline)
        if (cursor != null) canvas.clipOut(cursor)
    }

    /** Draws the animating characters. */
    public fun afterText(canvas: Canvas, viewport: RectF, now: Long) {
        canvas.restore()
        if (runs.isEmpty()) return
        for (run in runs) {
            canvas.save()
            if (run.animation != TextAnimation.POP_IN) {
                // Slides start at the edges of the field, but may come in from its padding below.
                canvas.clipRect(
                    viewport.left, viewport.top - FAR, viewport.right, viewport.bottom + FAR,
                )
            }
            val resting = run.sprite.bounds
            motion.update(
                run.animation,
                progress = (now - run.startTime) / (run.duration * durationScale),
                exiting = run.exiting,
                toLineEnd = if (run.isRightToLeft) {
                    viewport.left - resting.right - run.offsetX
                } else {
                    viewport.right - resting.left - run.offsetX
                },
                toMiddle = viewport.centerX() - resting.left - run.offsetX,
                toBottom = viewport.bottom - resting.top - run.offsetY,
                popOvershoot = popOvershoot(resting.width(), resting.height()),
            )
            run.sprite.draw(canvas, motion, run.offsetX, run.offsetY, run.color, bitmapPaint)
            canvas.restore()
        }
    }

    private fun finish() {
        discardPendingExit()
        removeRuns { true }
    }

    /** Frees all memory. The text at the next draw is taken as is, without animating it. */
    public fun reset() {
        finish()
        pool.clear()
        drawnText = null
        textChanged = true
    }

    private val canAnimate get() = animation != TextAnimation.NONE && durationScale > 0

    private fun onTextChanged(source: TextSource, viewport: RectF, now: Long) {
        val old = drawnText
        val new = source.text.toString()
        drawnText = new

        val exit = pendingExit
        pendingExit = null
        if (exit != null) {
            if (new.isEmpty()) {
                finish()
                // The field scrolls back to the start when it is emptied, the old text should not.
                exit.offsetX = viewport.left - pendingExitLeft
                exit.offsetY = viewport.top - pendingExitTop
                runs += exit.startingAt(now)
                return
            }
            exit.sprite.release(pool)
        }
        if (old == null) return

        val edit = TextEdit.between(old, new)
        moveRuns(edit, source)
        // Same length means the characters were restyled or corrected rather than typed.
        if (canAnimate && edit.added > 0 && edit.added != edit.removed &&
            !new.substring(edit.start, edit.newEnd).isBlank()
        ) {
            createRun(source, edit.start, edit.newEnd, viewport, now, exiting = false)?.let {
                runs += it
                if (runs.size > MAX_RUNS) runs.removeAt(0).sprite.release(pool)
            }
        }
    }

    /** Keeps runs attached to their characters, and drops those whose characters were replaced. */
    private fun moveRuns(edit: TextEdit, source: TextSource) {
        removeRuns { !it.exiting && it.end > edit.start && it.start < edit.oldEnd }
        for (run in runs) {
            if (run.exiting) continue
            if (run.start >= edit.oldEnd) {
                run.start += edit.newEnd - edit.oldEnd
                run.end += edit.newEnd - edit.oldEnd
            }
            source.outline(run.start, run.end, run.outline)
            run.outline.computeBounds(bounds, true)
            run.offsetX = bounds.left - run.anchorX
            run.offsetY = bounds.top - run.anchorY
        }
    }

    /** Returns null if none of the characters are visible. */
    private fun createRun(
        source: TextSource,
        start: Int,
        end: Int,
        viewport: RectF,
        startTime: Long,
        exiting: Boolean,
    ): Run? {
        val outline = Path()
        source.outline(start, end, outline)
        outline.computeBounds(bounds, true)
        val anchorX = bounds.left
        val anchorY = bounds.top
        // Limits the bitmap to the size of the field, however much text is pasted.
        if (!bounds.intersect(viewport)) return null
        val visible = Rect().also(bounds::roundOut)
        if (visible.isEmpty) return null

        val color = source.solidColor(start, end)
        // One byte per pixel is enough for text in a single color, but not for emoji.
        val config = if (color != null && !mayHaveColorGlyphs(source.text, start, end)) {
            Bitmap.Config.ALPHA_8
        } else {
            Bitmap.Config.ARGB_8888
        }
        val sprite = Sprite.capture(
            source, outline, visible, config, withHalfSize = animation == TextAnimation.POP_IN, pool,
        )
        return Run(
            start, end, sprite, animation, startTime, color ?: 0, exiting,
            source.isRightToLeft(start), outline,
        ).also {
            it.anchorX = anchorX
            it.anchorY = anchorY
        }
    }

    private fun Run.startingAt(now: Long) =
        Run(start, end, sprite, animation, now, color, exiting, isRightToLeft, outline).also {
            it.offsetX = offsetX
            it.offsetY = offsetY
        }

    private fun discardPendingExit() {
        pendingExit?.sprite?.release(pool)
        pendingExit = null
    }

    private inline fun removeRuns(predicate: (Run) -> Boolean) {
        for (i in runs.indices.reversed()) {
            if (predicate(runs[i])) runs.removeAt(i).sprite.release(pool)
        }
    }

    private companion object {
        /** More than fast typing needs; bounds the memory used if text is added in a loop. */
        const val MAX_RUNS = 8

        const val FAR = 10_000f
    }
}

private fun Canvas.clipOut(path: Path) {
    if (Build.VERSION.SDK_INT >= 26) {
        clipOutPath(path)
    } else {
        @Suppress("DEPRECATION")
        clipPath(path, Region.Op.DIFFERENCE)
    }
}

private fun Canvas.clipOut(rect: RectF) {
    if (Build.VERSION.SDK_INT >= 26) {
        clipOutRect(rect)
    } else {
        @Suppress("DEPRECATION")
        clipRect(rect, Region.Op.DIFFERENCE)
    }
}

/** Errs on the side of true, which only costs memory. */
internal fun mayHaveColorGlyphs(text: CharSequence, start: Int, end: Int): Boolean =
    (start until end).any {
        val c = text[it]
        c.isSurrogate() || c == '\u00A9' || c == '\u00AE' || c == '\uFE0F' ||
            (c in '\u203C'..'\u3299' && c != '\u25CF' && !c.isLetter())
    }
