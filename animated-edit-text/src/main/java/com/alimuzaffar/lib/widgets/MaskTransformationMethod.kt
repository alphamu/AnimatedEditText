package com.alimuzaffar.lib.widgets

import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.View

internal const val DEFAULT_MASK = "\u25CF"

/**
 * Shows [mask] instead of the text, repeated if it has several characters.
 *
 * Extending the platform's password transformation makes Android treat the field as a password:
 * it can be pasted into, but not copied from, and is not read out loud.
 */
internal class MaskTransformationMethod(mask: String) : PasswordTransformationMethod() {
    // The mask needs one character per character of text, which emoji are not.
    private val mask = if (mask.any(Char::isSurrogate)) DEFAULT_MASK else mask

    override fun getTransformation(source: CharSequence, view: View?): CharSequence = Masked(source)

    /** A live view of [source], it changes along with it. */
    private inner class Masked(private val source: CharSequence) : CharSequence {
        override val length get() = source.length
        override fun get(index: Int) = mask[index % mask.length]
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            toString().substring(startIndex, endIndex)
        override fun toString() = String(CharArray(length, ::get))
    }
}

internal fun isMultiline(inputType: Int): Boolean =
    inputType and (InputType.TYPE_MASK_CLASS or InputType.TYPE_TEXT_FLAG_MULTI_LINE) ==
        (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)

internal fun isPasswordInputType(inputType: Int): Boolean {
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return when (inputType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}
