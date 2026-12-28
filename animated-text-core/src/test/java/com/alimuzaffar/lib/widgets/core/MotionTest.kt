package com.alimuzaffar.lib.widgets.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionTest {
    private fun motion(animation: TextAnimation, progress: Float, exiting: Boolean) =
        Motion().apply { update(animation, progress, exiting, 100f, 50f, 20f, popOvershoot = 0.35f) }

    @Test
    fun `entering ends and exiting starts at rest`() {
        for (animation in TextAnimation.entries) {
            for (m in listOf(motion(animation, 1f, false), motion(animation, 0f, true))) {
                assertEquals(0f, m.dx, 0.001f)
                assertEquals(0f, m.dy, 0.001f)
                assertEquals(1f, m.scale, 0.001f)
                assertEquals(1f, m.alpha, 0.001f)
            }
        }
    }

    @Test
    fun `pop in starts and ends at nothing`() {
        assertEquals(0f, motion(TextAnimation.POP_IN, 0f, false).scale, 0.001f)
        assertEquals(0f, motion(TextAnimation.POP_IN, 1f, true).scale, 0.001f)
    }

    @Test
    fun `pop in grows past full size`() {
        assertEquals(1.35f, motion(TextAnimation.POP_IN, 0.5f, false).scale, 0.001f)
        assertEquals("one character", 0.35f, popOvershoot(width = 28, height = 56), 0.001f)
        assertEquals("a line", 0.04f, popOvershoot(width = 560, height = 56), 0.001f)
    }

    @Test
    fun `slides start at the edge they come from`() {
        assertEquals(100f, motion(TextAnimation.RIGHT_TO_LEFT, 0f, false).dx, 0.001f)
        assertEquals(20f, motion(TextAnimation.BOTTOM_UP, 0f, false).dy, 0.001f)
        assertEquals(50f, motion(TextAnimation.MIDDLE_UP, 0f, false).dx, 0.001f)
    }
}
