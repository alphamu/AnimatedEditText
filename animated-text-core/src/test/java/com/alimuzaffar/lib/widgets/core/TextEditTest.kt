package com.alimuzaffar.lib.widgets.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextEditTest {
    @Test
    fun `finds the changed range`() {
        assertEquals(TextEdit(2, 2, 3), TextEdit.between("he", "hey"))
        assertEquals(TextEdit(0, 0, 5), TextEdit.between("", "hello"))
        assertEquals(TextEdit(3, 3, 5), TextEdit.between("oneend", "onexyend"))
        assertEquals(TextEdit(2, 3, 2), TextEdit.between("hey", "he"))
        assertEquals(TextEdit(0, 3, 0), TextEdit.between("hey", ""))
        assertEquals(TextEdit(2, 2, 2), TextEdit.between("he", "he"))
    }

    @Test
    fun `repeated characters count as added at the end`() {
        assertEquals(TextEdit(3, 3, 4), TextEdit.between("\u25CF\u25CF\u25CF", "\u25CF\u25CF\u25CF\u25CF"))
    }

    @Test
    fun `does not split emoji`() {
        // Same first half, then the same second half.
        assertEquals(TextEdit(0, 2, 2), TextEdit.between("\uD83D\uDE00", "\uD83D\uDE01"))
        assertEquals(TextEdit(0, 2, 2), TextEdit.between("\uD83D\uDE00", "\uD83C\uDE00"))
    }

    @Test
    fun `only text that may have color needs color`() {
        assertFalse(mayHaveColorGlyphs("a\u00E9\u4E2D\u3042\u25CF", 0, 5))
        assertTrue(mayHaveColorGlyphs("a\uD83D\uDE00", 0, 3))
        assertTrue(mayHaveColorGlyphs("\u2764", 0, 1))
    }
}
