package com.alimuzaffar.lib.widgets.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35])
class SpriteTest {
    private val pool = BitmapPool(maxIdleBytes = 1000)

    /** Text in which every character is a 10 pixel square. */
    private class Squares(override var text: String) : TextSource {
        var draws = 0
        override fun solidColor(start: Int, end: Int) = Color.RED
        override fun isRightToLeft(offset: Int) = false
        override fun outline(start: Int, end: Int, out: Path) =
            out.run { reset(); addRect(start * 10f, 0f, end * 10f, 10f, Path.Direction.CW) }

        override fun draw(canvas: Canvas) {
            draws++
            canvas.drawColor(Color.RED)
        }
    }

    @Test
    fun `pool reuses memory for other sizes and configs`() {
        val first = pool.acquire(4, 10, Bitmap.Config.ALPHA_8, minBytes = 400)
        pool.release(first)
        assertSame(first, pool.acquire(10, 10, Bitmap.Config.ARGB_8888))
        assertEquals(10, first.width)
        assertNotSame(first, pool.acquire(10, 10, Bitmap.Config.ARGB_8888))
    }

    @Test
    fun `pool does not keep more than its limit`() {
        val bitmaps = List(5) { pool.acquire(20, 20, Bitmap.Config.ALPHA_8) }
        bitmaps.forEach(pool::release)
        assertTrue(pool.idleBytes in 400..1000)
    }

    @Test
    fun `half size bitmap is used up to half size`() {
        val bounds = Rect(0, 0, 10, 10)
        val path = Path().apply { addRect(RectF(bounds), Path.Direction.CW) }
        val sprite =
            Sprite.capture(Squares("a"), path, bounds, Bitmap.Config.ALPHA_8, true, pool)
        assertEquals(5, sprite.bitmapFor(0.1f).width)
        assertEquals(5, sprite.bitmapFor(0.5f).width)
        assertEquals(10, sprite.bitmapFor(0.51f).width)
        assertEquals(10, sprite.bitmapFor(1f).width)
    }

    private val screen = Bitmap.createBitmap(100, 10, Bitmap.Config.ARGB_8888)
    private val viewport = RectF(0f, 0f, 100f, 10f)

    /** Draws a frame, with the field itself drawn in blue. */
    private fun TextAnimator.frame(source: TextSource, now: Long) {
        val canvas = Canvas(screen)
        canvas.drawColor(Color.WHITE)
        beforeText(canvas, source, viewport, now)
        canvas.drawColor(Color.BLUE)
        afterText(canvas, viewport, now)
    }

    @Test
    fun `text is rendered at the start of an animation only`() {
        val animator = TextAnimator().apply { animation = TextAnimation.POP_IN }
        val source = Squares("a")
        animator.frame(source, 0)
        assertFalse(animator.isActive)

        source.text = "ab"
        animator.invalidateText()
        for (now in 1000L..1399L step 16) {
            animator.frame(source, now)
            assertEquals(Color.BLUE, screen.getPixel(5, 5))
        }
        assertEquals("once per size", 2, source.draws)
        assertEquals(Color.RED, screen.getPixel(15, 5))

        animator.frame(source, 1400)
        assertFalse(animator.isActive)
        assertEquals(Color.BLUE, screen.getPixel(15, 5))
    }

    @Test
    fun `characters typed while others animate do not interrupt them`() {
        val animator = TextAnimator().apply { animation = TextAnimation.POP_IN }
        val source = Squares("")
        animator.frame(source, 0)
        for ((i, text) in listOf("a", "ab", "xab").withIndex()) {
            source.text = text
            animator.invalidateText()
            animator.frame(source, i * 50L)
        }
        // x started now and is too small to see, a and b were moved along by it.
        assertEquals(Color.WHITE, screen.getPixel(5, 5))
        assertEquals(Color.RED, screen.getPixel(15, 5))
        assertEquals(Color.RED, screen.getPixel(25, 5))
    }

    @Test
    fun `cleared text animates out, unless it was replaced`() {
        val animator = TextAnimator().apply { animation = TextAnimation.POP_IN }
        val source = Squares("abc")
        animator.frame(source, 0)
        animator.prepareExit(source, viewport)
        source.text = "abc"
        animator.invalidateText()
        animator.frame(source, 10)
        assertFalse(animator.isActive)

        animator.prepareExit(source, viewport)
        source.text = ""
        animator.invalidateText()
        animator.frame(source, 20)
        assertEquals(Color.RED, screen.getPixel(15, 5))
        assertEquals("hint is hidden", Color.WHITE, screen.getPixel(50, 5))
        animator.frame(source, 220)
        assertFalse(animator.isActive)
        assertEquals(Color.BLUE, screen.getPixel(50, 5))
    }

    @Test
    fun `nothing animates when the user turned animations off`() {
        val animator = TextAnimator().apply { animation = TextAnimation.POP_IN; durationScale = 0f }
        val source = Squares("a")
        animator.frame(source, 0)
        source.text = "ab"
        animator.invalidateText()
        animator.frame(source, 1)
        assertFalse(animator.isActive)
        assertEquals(0, source.draws)
    }
}
