package com.alimuzaffar.lib.widgets

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.widget.TextView
import java.lang.ref.WeakReference

/** Draws text as a drawable, for example as a prefix or icon in a TextView. */
public class TextDrawable private constructor(
    paint: Paint,
    text: String,
    view: TextView?,
    private val bindToViewsPaint: Boolean,
) : Drawable(), TextWatcher {
    private val viewRef = WeakReference(view)
    private var isFillingText = false
    private var textSizeBeforeFill = 0f

    public var text: String = text
        set(value) {
            field = value
            updateSize()
        }

    public var paint: Paint = Paint(paint)
        set(value) {
            field = Paint(value)
            updateSize()
        }

    init {
        updateSize()
    }

    /** Draws [s] with a copy of [paint]. */
    public constructor(paint: Paint, s: String) : this(paint, s, null, false)

    /**
     * Draws text in the style of a TextView.
     *
     * @param initialText the text to draw, also useful to reserve space for compound drawables
     * @param bindToViewsText mirror the text of the view from its next change on
     * @param bindToViewsPaint mirror the color, typeface, etc. of the view. This overrides
     * [setColorFilter] and [setAlpha].
     */
    @JvmOverloads
    public constructor(
        tv: TextView,
        initialText: String,
        bindToViewsText: Boolean = false,
        bindToViewsPaint: Boolean = false,
    ) : this(tv.paint, initialText, tv, bindToViewsPaint) {
        if (bindToViewsText) tv.addTextChangedListener(this)
    }

    /** Draws the text of a TextView, in its style. */
    @JvmOverloads
    public constructor(
        tv: TextView,
        bindToViewsText: Boolean = false,
        bindToViewsPaint: Boolean = false,
    ) : this(tv, tv.text.toString(), bindToViewsText, bindToViewsPaint)

    /**
     * Sizes the text so that it is as wide as the view it was created with. Has no effect when
     * bound to the view's paint.
     */
    public fun setFillText(fitText: Boolean) {
        if (fitText == isFillingText) return
        isFillingText = fitText
        if (fitText) textSizeBeforeFill = paint.textSize else paint.textSize = textSizeBeforeFill
        updateSize()
    }

    override fun draw(canvas: Canvas) {
        val viewPaint = if (bindToViewsPaint) viewRef.get()?.paint else null
        // The view may not have had a width yet when the text was set.
        if (isFillingText) fitToView()
        canvas.drawText(text, 0f, bounds.height().toFloat(), viewPaint ?: paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int): Unit = Unit
    override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int): Unit = Unit
    override fun afterTextChanged(s: Editable) {
        text = s.toString()
    }

    private fun updateSize() {
        if (isFillingText) fitToView()
        // The height of a digit, so that text such as "..." is not centered vertically.
        val digit = Rect()
        paint.getTextBounds("1", 0, 1, digit)
        setBounds(0, digit.top, paint.measureText(text).toInt(), digit.bottom)
        invalidateSelf()
    }

    private fun fitToView() {
        val viewWidth = viewRef.get()?.width ?: return
        val textWidth = paint.measureText(text)
        if (viewWidth > 0 && textWidth > 0) paint.textSize *= viewWidth / textWidth
    }
}
