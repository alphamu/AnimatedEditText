package com.alimuzaffar.lib.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.text.Editable
import android.text.Layout
import android.text.Spanned
import android.text.TextWatcher
import android.text.method.SingleLineTransformationMethod
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import android.view.animation.AnimationUtils
import androidx.annotation.RequiresApi
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.content.withStyledAttributes
import com.alimuzaffar.lib.widgets.core.CursorSlide
import com.alimuzaffar.lib.widgets.core.TextAnimation
import com.alimuzaffar.lib.widgets.core.TextAnimator
import com.alimuzaffar.lib.widgets.core.TextSource

/**
 * An EditText that animates text as it is typed or pasted, and when the field is cleared.
 *
 * The text, selection, copy and paste are all handled by EditText itself. Only while characters
 * are animating are they drawn by this class, see [TextAnimator].
 */
public open class AnimatedEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle,
) : AppCompatEditText(context, attrs, defStyleAttr) {

    // The values are those of the animationType attribute.
    public enum class AnimationType(internal val value: Int, internal val animation: TextAnimation) {
        RIGHT_TO_LEFT(1, TextAnimation.RIGHT_TO_LEFT),
        BOTTOM_UP(0, TextAnimation.BOTTOM_UP),
        MIDDLE_UP(2, TextAnimation.MIDDLE_UP),
        POP_IN(3, TextAnimation.POP_IN),
        NONE(-1, TextAnimation.NONE),
    }

    /** Whether text animates at all. */
    public var isTextAnimated: Boolean = true
        set(value) {
            field = value
            updateAnimation()
        }

    public var animationType: AnimationType = AnimationType.BOTTOM_UP
        set(value) {
            field = value
            updateAnimation()
        }

    /** Whether text animates out when the field becomes empty. */
    public var isTextClearAnimated: Boolean = true

    /** Whether the cursor glides to its new place while typing. Needs Android 10 or later. */
    public var isCursorAnimated: Boolean = true

    private val animator = TextAnimator()
    private val source = LayoutSource()
    private val viewport = RectF()
    private val cursorSlide = CursorSlide()
    private var cursorBeforeChange: CursorPosition? = null
    private var customMask: String? = null

    /** False while the superclass constructor runs, which already calls overridden methods. */
    private var isInitialized = false

    init {
        context.withStyledAttributes(attrs, R.styleable.AnimatedEditText, defStyleAttr) {
            val type = getInt(R.styleable.AnimatedEditText_animationType, animationType.value)
            animationType = AnimationType.entries.first { it.value == type }
            isTextClearAnimated =
                getBoolean(R.styleable.AnimatedEditText_animateTextClear, isTextClearAnimated)
            isCursorAnimated =
                getBoolean(R.styleable.AnimatedEditText_animateCursor, isCursorAnimated)
            customMask = getString(R.styleable.AnimatedEditText_textMask)?.ifEmpty { null }
        }
        updateMask()
        if (Build.VERSION.SDK_INT >= 29) {
            // Goes through the override below, which wraps it.
            textCursorDrawable?.let { setTextCursorDrawable(it) }
        }
        addTextChangedListener(BeforeChangeWatcher())
        isInitialized = true
    }

    private fun updateAnimation() {
        animator.animation = if (isTextAnimated) animationType.animation else TextAnimation.NONE
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.durationScale = Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        )
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.reset()
        cursorSlide.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Text that is animating may have moved.
        animator.invalidateText()
    }

    override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
        super.onTextChanged(text, start, before, count)
        if (isInitialized) animator.invalidateText()
    }

    // region Password masks

    override fun setInputType(type: Int) {
        super.setInputType(type)
        if (isInitialized) updateMask()
    }

    /** Uses this widget's own mask for passwords, which never reveals the last typed character. */
    private fun updateMask() {
        val mask = customMask ?: if (isPasswordInputType(inputType)) DEFAULT_MASK else null
        if (mask != null) {
            transformationMethod = MaskTransformationMethod(mask)
        } else if (transformationMethod is MaskTransformationMethod) {
            // TextView only removes the exact password transformation it has set itself.
            transformationMethod =
                if (isMultiline(inputType)) null else SingleLineTransformationMethod.getInstance()
        }
        animator.invalidateText()
    }

    // endregion

    // region Drawing

    override fun onDraw(canvas: Canvas) {
        val now = AnimationUtils.currentAnimationTimeMillis()
        val layout = layout
        if (layout == null || !(animator.isActive || cursorSlide.isActive(now))) {
            super.onDraw(canvas)
            return
        }

        val originX = compoundPaddingLeft.toFloat()
        val originY = layoutTop(layout).toFloat()
        updateViewport(layout)
        startCursorSlide(now)
        val cursor = slidingCursor()
        cursor?.isDeferred = true

        canvas.save()
        canvas.translate(originX, originY)
        animator.beforeText(canvas, source, viewport, now)
        canvas.translate(-originX, -originY)
        super.onDraw(canvas)
        animator.afterText(canvas, viewport, now) // Also undoes the second translation.
        cursor?.isDeferred = false
        cursor?.drawDeferred(canvas, cursorSlide.offsetAt(now))
        canvas.restore()

        if (animator.isActive || cursorSlide.isActive(now)) postInvalidateOnAnimation()
    }

    /** Where TextView draws the layout, which depends on the vertical gravity. */
    private fun layoutTop(layout: Layout): Int = getLineBounds(0, null) - layout.getLineBaseline(0)

    /** Sets [viewport] to the visible part of the layout, in layout coordinates. */
    private fun updateViewport(layout: Layout) {
        val top = scrollY - layoutTop(layout)
        viewport.set(
            scrollX.toFloat(),
            (top + extendedPaddingTop).toFloat(),
            (scrollX + width - compoundPaddingLeft - compoundPaddingRight).toFloat(),
            (top + height - extendedPaddingBottom).toFloat(),
        )
    }

    private inner class LayoutSource : TextSource {
        /** What the layout draws, so passwords stay masked. */
        override val text: CharSequence get() = layout?.text ?: ""

        override fun solidColor(start: Int, end: Int): Int? {
            val spanned = this@AnimatedEditText.text as? Spanned
            val hasOwnColors = spanned != null && (
                spanned.getSpans(start, end, ForegroundColorSpan::class.java).isNotEmpty() ||
                    spanned.getSpans(start, end, BackgroundColorSpan::class.java).isNotEmpty()
                )
            return if (hasOwnColors) null else currentTextColor
        }

        override fun isRightToLeft(offset: Int): Boolean {
            val layout = layout ?: return false
            return layout.getParagraphDirection(layout.getLineForOffset(offset)) ==
                Layout.DIR_RIGHT_TO_LEFT
        }

        override fun outline(start: Int, end: Int, out: Path) {
            layout?.getSelectionPath(start, end, out)
        }

        override fun draw(canvas: Canvas) {
            // As TextView does before drawing its layout.
            paint.color = currentTextColor
            paint.drawableState = drawableState
            layout?.draw(canvas)
        }
    }

    // endregion

    // region Cursor

    private class CursorPosition(val x: Float, val line: Int)

    private fun cursorPosition(layout: Layout): CursorPosition? {
        val offset = selectionEnd
        if (offset < 0 || offset > layout.text.length) return null
        return CursorPosition(
            layout.getPrimaryHorizontal(offset) - scrollX, layout.getLineForOffset(offset),
        )
    }

    private fun startCursorSlide(now: Long) {
        val from = cursorBeforeChange ?: return
        cursorBeforeChange = null
        val to = layout?.let(::cursorPosition) ?: return
        if (from.line == to.line) {
            cursorSlide.start(from.x, to.x, now, animator.durationScale)
        } else {
            cursorSlide.cancel()
        }
    }

    private fun slidingCursor(): SlidingCursorDrawable? =
        if (Build.VERSION.SDK_INT >= 29) textCursorDrawable as? SlidingCursorDrawable else null

    @RequiresApi(29)
    override fun setTextCursorDrawable(textCursorDrawable: Drawable?) {
        super.setTextCursorDrawable(
            if (textCursorDrawable == null || textCursorDrawable is SlidingCursorDrawable) {
                textCursorDrawable
            } else {
                SlidingCursorDrawable(textCursorDrawable)
            },
        )
    }

    // endregion

    private inner class BeforeChangeWatcher : TextWatcher {
        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
            val layout = layout
            if (layout == null || !isLaidOut) return
            if (isCursorAnimated && isFocused && cursorBeforeChange == null) {
                cursorBeforeChange = cursorPosition(layout)
            }
            if (isTextClearAnimated && after == 0 && count > 0 && count == s.length) {
                updateViewport(layout)
                animator.prepareExit(source, viewport)
            }
        }

        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable) = Unit
    }
}
