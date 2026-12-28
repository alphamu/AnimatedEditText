package com.alimuzaffar.lib.widgets.compose

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextPainter
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alimuzaffar.lib.widgets.core.CursorSlide
import com.alimuzaffar.lib.widgets.core.TextAnimation
import com.alimuzaffar.lib.widgets.core.TextAnimator
import com.alimuzaffar.lib.widgets.core.TextSource
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Goes around the inner text field and animates the text that it draws, see [TextAnimator]. */
internal data class AnimatedTextElement(
    val state: TextFieldState,
    val layout: LayoutHolder,
    val animation: TextAnimation,
    val animateClear: Boolean,
    val animateCursor: Boolean,
    val cursorBrush: Brush,
    val scrollState: ScrollState,
    val isScrolledHorizontally: Boolean,
) : ModifierNodeElement<AnimatedTextNode>() {
    override fun create() = AnimatedTextNode(this)

    override fun update(node: AnimatedTextNode) {
        node.params = this
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "animatedText"
    }
}

internal class AnimatedTextNode(var params: AnimatedTextElement) : Modifier.Node(), DrawModifierNode {
    private val animator = TextAnimator()
    private val viewport = RectF()

    private val cursorSlide = CursorSlide()

    /** Where BasicTextField draws the cursor, in layout coordinates. */
    private val cursor = RectF()

    /** The same in our own coordinates, as of the last draw. */
    private var cursorX = 0f
    private var cursorTop = 0f

    private var drawnLayout: TextLayoutResult? = null
    private var ticker: Job? = null

    /** Advances only while animating, so that animations start at their first frame. */
    private var clock = 0L

    override fun onDetach() {
        animator.reset()
        cursorSlide.cancel()
        drawnLayout = null
        ticker = null
    }

    override fun ContentDrawScope.draw() {
        val layout = params.layout.result
        if (layout == null) {
            drawContent()
            return
        }
        animator.animation = params.animation
        animator.durationScale =
            coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f

        val source = LayoutSource(layout)
        val previousLayout = drawnLayout
        if (layout !== previousLayout) {
            if (params.animateClear && previousLayout != null &&
                source.text.isEmpty() && previousLayout.layoutInput.text.isNotEmpty()
            ) {
                // The viewport is still that of the previous draw.
                animator.prepareExit(LayoutSource(previousLayout), viewport)
            }
            animator.invalidateText()
            drawnLayout = layout
        }

        val origin = textOrigin(layout)
        viewport.set(-origin.x, -origin.y, size.width - origin.x, size.height - origin.y)
        val hasCursor = updateCursor(layout, origin, isNewLayout = layout !== previousLayout)

        if (animator.isActive || cursorSlide.isActive(clock)) {
            drawAnimated(source, origin, hasCursor)
            keepTicking()
        } else {
            drawContent()
        }
    }

    private fun ContentDrawScope.drawAnimated(
        source: LayoutSource,
        origin: Offset,
        hasCursor: Boolean,
    ) {
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.translate(origin.x, origin.y)
        animator.beforeText(canvas, source, viewport, clock, cursor.takeIf { hasCursor })
        canvas.translate(-origin.x, -origin.y)
        drawContent()
        animator.afterText(canvas, viewport, clock) // Also undoes the second translation.
        canvas.restore()

        if (hasCursor) {
            translate(cursorX + cursorSlide.offsetAt(clock), cursorTop) {
                drawRect(params.cursorBrush, size = Size(cursor.width(), cursor.height()))
            }
        }
    }

    /** Where BasicTextField places the layout, given how far it is scrolled. */
    private fun ContentDrawScope.textOrigin(layout: TextLayoutResult): Offset {
        val scroll = params.scrollState.value.toFloat()
        return when {
            !params.isScrolledHorizontally -> Offset(0f, -scroll)
            layoutDirection == LayoutDirection.Ltr -> Offset(-scroll, 0f)
            else -> Offset(size.width - layout.size.width + scroll, 0f)
        }
    }

    /** Returns whether there is a cursor for us to draw. */
    private fun ContentDrawScope.updateCursor(
        layout: TextLayoutResult,
        origin: Offset,
        isNewLayout: Boolean,
    ): Boolean {
        if (!params.animateCursor || !params.state.selection.collapsed) {
            cursorSlide.cancel()
            return false
        }
        placeCursor(layout)
        val x = cursor.left + origin.x
        val top = cursor.top + origin.y
        if (x != cursorX || top != cursorTop) {
            // Only typing moves the cursor smoothly, tapping somewhere else does not.
            if (isNewLayout && top == cursorTop) {
                cursorSlide.start(cursorX, x, clock, animator.durationScale)
            } else {
                cursorSlide.cancel()
            }
            cursorX = x
            cursorTop = top
        }
        return true
    }

    /** Sets [cursor] the way BasicTextField does, so that ours does not jump when it takes over. */
    private fun ContentDrawScope.placeCursor(layout: TextLayoutResult) {
        val offset = params.state.selection.end.coerceAtMost(layout.layoutInput.text.length)
        val rect = layout.getCursorRect(offset)
        val width = floor(2.dp.toPx()).coerceAtLeast(1f)
        val isLtr = layout.layoutInput.layoutDirection == LayoutDirection.Ltr
        val left = (if (isLtr) rect.left else rect.right - width)
            .coerceAtMost(layout.size.width - width)
            .coerceAtLeast(0f)
            .roundToInt().toFloat()
        cursor.set(left, rect.top, left + width, rect.bottom)
    }

    private fun keepTicking() {
        if (ticker?.isActive == true) return
        ticker = coroutineScope.launch {
            val start = withFrameMillis { it } - clock
            do {
                withFrameMillis { clock = it - start }
                invalidateDraw()
            } while (animator.isActive || cursorSlide.isActive(clock))
        }
    }

    private class LayoutSource(private val layout: TextLayoutResult) : TextSource {
        override val text: CharSequence get() = layout.layoutInput.text.text

        override fun solidColor(start: Int, end: Int): Int? {
            val style = layout.layoutInput.style
            val hasOwnColors = style.brush != null || layout.layoutInput.text.spanStyles.any {
                it.start < end && it.end > start && (
                    it.item.color.isSpecified || it.item.brush != null ||
                        it.item.background.isSpecified
                    )
            }
            return if (hasOwnColors) null else style.color.takeOrElse { Color.Black }.toArgb()
        }

        override fun isRightToLeft(offset: Int) =
            layout.getParagraphDirection(offset) == ResolvedTextDirection.Rtl

        override fun outline(start: Int, end: Int, out: Path) {
            out.set(layout.getPathForRange(start, end).asAndroidPath())
        }

        override fun draw(canvas: Canvas) {
            TextPainter.paint(androidx.compose.ui.graphics.Canvas(canvas), layout)
        }
    }
}
