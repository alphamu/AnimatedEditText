package com.alimuzaffar.lib.widgets.core

/**
 * The smallest replacement that turns one text into another: `[start, oldEnd)` became
 * `[start, newEnd)`.
 *
 * Comparing the texts, rather than trusting the ranges reported by the keyboard, matters because
 * keyboards with suggestions replace the whole word on every key press.
 */
internal data class TextEdit(val start: Int, val oldEnd: Int, val newEnd: Int) {
    val removed get() = oldEnd - start
    val added get() = newEnd - start

    companion object {
        fun between(old: String, new: String): TextEdit {
            val shortest = minOf(old.length, new.length)
            var prefix = 0
            while (prefix < shortest && old[prefix] == new[prefix]) prefix++
            // Never split a surrogate pair, half an emoji can not be drawn.
            if (prefix > 0 && old[prefix - 1].isHighSurrogate()) prefix--

            var suffix = 0
            while (suffix < shortest - prefix &&
                old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
            ) {
                suffix++
            }
            if (suffix > 0 && old[old.length - suffix].isLowSurrogate()) suffix--
            return TextEdit(prefix, old.length - suffix, new.length - suffix)
        }
    }
}
