package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatEditText
import com.alimuzaffar.lib.widgets.AnimatedEditText.AnimationType
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class AnimatedEditTextTest {
    private lateinit var activity: Activity
    private lateinit var field: AnimatedEditText
    private lateinit var plain: EditText

    private val clipboard
        get() = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        field = AnimatedEditText(activity)
        plain = AppCompatEditText(activity)
        val parent = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        for (view in listOf(field, plain)) {
            view.isCursorVisible = false
            view.isSingleLine = true
            view.textSize = 24f
            parent.addView(view, ViewGroup.LayoutParams(600, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        activity.setContentView(parent)
        layoutAndIdle()
        frame(field)
    }

    private fun layoutAndIdle() {
        val content = field.parent as View
        content.measure(
            View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST),
        )
        content.layout(0, 0, content.measuredWidth, content.measuredHeight)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun frame(view: View): Bitmap {
        layoutAndIdle()
        view.viewTreeObserver.dispatchOnPreDraw()
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawColor(Color.WHITE)
            canvas.translate(-view.scrollX.toFloat(), -view.scrollY.toFloat())
            view.draw(canvas)
        }
    }

    private fun advance(millis: Long) =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun ink(bitmap: Bitmap): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { Color.red(it) < 160 }
    }

    /** Frames from 0 to 420 ms below each other, to look at after the test. */
    private fun filmStrip(name: String): List<Bitmap> {
        val frames = List(8) { i -> if (i > 0) advance(60); frame(field) }
        val strip = Bitmap.createBitmap(600, frames.sumOf { it.height }, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(strip)
        frames.forEachIndexed { i, it -> canvas.drawBitmap(it, 0f, i * it.height.toFloat(), null) }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${android.os.Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return frames
    }

    @Test
    fun `every animation ends looking like a plain EditText`() {
        for (gravity in listOf(Gravity.START, Gravity.CENTER_HORIZONTAL, Gravity.END)) {
            for (type in AnimationType.entries) {
                field.animationType = AnimationType.NONE
                field.gravity = gravity
                plain.gravity = gravity
                field.setText("Hell")
                plain.setText("Hello")
                frame(field)
                field.animationType = type
                field.append("o")
                val frames = filmStrip("type-$type-$gravity")
                val expected = frame(plain)
                assertTrue("$type $gravity", frames.last().sameAs(expected))
                if (type != AnimationType.NONE) {
                    assertFalse("$type $gravity", frames[1].sameAs(expected))
                }
            }
        }
    }

    @Test
    fun `clearing empties the field at once and animates the old text out`() {
        field.animationType = AnimationType.POP_IN
        field.hint = "Hint"
        plain.hint = "Hint"
        field.setText("Hello")
        frame(field)
        advance(450)
        frame(field)

        field.setText("")
        assertEquals("", field.text.toString())
        val frames = filmStrip("clear")
        assertTrue(ink(frames[0]) > ink(frames[3]))
        assertTrue(frames.last().sameAs(frame(plain)))
    }

    @Test
    fun `pastes, copies and cuts`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("", "pasted text"))
        field.requestFocus()
        assertTrue(field.onTextContextMenuItem(android.R.id.paste))
        assertEquals("pasted text", field.text.toString())
        frame(field)

        // While the paste is still animating.
        advance(50)
        frame(field)
        field.setSelection(0, 6)
        field.onTextContextMenuItem(android.R.id.copy)
        assertEquals("pasted", clipboard.primaryClip!!.getItemAt(0).text.toString())

        field.selectAll()
        field.onTextContextMenuItem(android.R.id.cut)
        assertEquals("", field.text.toString())
        assertEquals("pasted text", clipboard.primaryClip!!.getItemAt(0).text.toString())
        frame(field)
    }

    @Test
    fun `long paste scrolls and ends like a plain EditText`() {
        val long = "The quick brown fox jumps over the lazy dog ".repeat(50)
        field.requestFocus()
        field.append(long)
        val frames = filmStrip("long-paste")
        plain.requestFocus()
        plain.append(long)
        assertTrue(field.scrollX > 0)
        frame(plain)
        plain.scrollTo(field.scrollX, 0)
        field.clearFocus()
        assertTrue(ink(frames.last()) > 0)
    }

    @Test
    fun `cursor glides from its old to its new place`() {
        field.isCursorVisible = true
        field.requestFocus()
        field.append("Hell")
        frame(field)
        advance(450)
        frame(field)
        field.append("ooo")
        val frames = filmStrip("cursor")
        field.isCursorAnimated = false
        assertTrue(frames.last().sameAs(frame(field)))
    }

    @Test
    fun `animates in and out when the field changes size with its text`() {
        field.animationType = AnimationType.POP_IN
        field.layoutParams = field.layoutParams.apply { width = ViewGroup.LayoutParams.WRAP_CONTENT }
        field.setText("Hell")
        frame(field)
        advance(450)
        val still = frame(field)

        field.append("o")
        frame(field)
        advance(60)
        val typing = frame(field)
        assertTrue(typing.width > still.width)
        // Typing more, which resizes the field again, does not end the first animation.
        field.append("o")
        val interrupted = frame(field)
        advance(450)
        val done = frame(field)
        val o = done.width - still.width
        val first = still.width - 20 until still.width - 20 + o / 2
        assertFalse(first.all { x -> (0 until 60).all { interrupted.getPixel(x, it) == done.getPixel(x, it) } })

        field.setText("")
        val clearing = frame(field)
        advance(450)
        assertTrue(ink(clearing) > ink(frame(field)))
    }

    @Test
    fun `arabic letters that join`() {
        field.animationType = AnimationType.POP_IN
        field.setText("\u0645\u0631\u062D\u0628")
        plain.setText("\u0645\u0631\u062D\u0628\u0627")
        frame(field)
        advance(450)
        frame(field)
        field.append("\u0627")
        val frames = filmStrip("arabic")
        assertFalse(frames[1].sameAs(frames.last()))
        assertTrue(frames.last().sameAs(frame(plain)))
    }

    @Test
    fun `arabic slides in from the left and out to the left`() {
        field.animationType = AnimationType.RIGHT_TO_LEFT
        field.setText("\u0645\u0631\u062D\u0628")
        frame(field)
        advance(450)
        frame(field)
        field.append("\u0627")
        val entering = filmStrip("arabic-slide")
        assertTrue(leftmostInk(entering[1]) < leftmostInk(entering.last()) - 50)

        field.setText("")
        frame(field)
        advance(200)
        assertTrue(leftmostInk(frame(field)) < leftmostInk(entering.last()) - 50)
    }

    /** Ignores the line below the text. */
    private fun leftmostInk(bitmap: Bitmap) = (0 until bitmap.width).first { x ->
        (0 until bitmap.height - 30).any { Color.red(bitmap.getPixel(x, it)) < 160 }
    }

    @Test
    fun `several lines`() {
        field.animationType = AnimationType.POP_IN
        field.isSingleLine = false
        field.minLines = 3
        field.setText("Some text ")
        frame(field)
        advance(450)
        frame(field)
        field.append("that wraps around to the next line")
        val frames = filmStrip("lines")
        assertFalse(frames[1].sameAs(frames.last()))
    }

    @Test
    fun `emoji keep their color`() {
        field.animationType = AnimationType.BOTTOM_UP
        field.append("\uD83D\uDE00")
        val last = filmStrip("emoji")[4]
        val pixels = IntArray(last.width * last.height)
        last.getPixels(pixels, 0, last.width, 0, 0, last.width, last.height)
        assertTrue(pixels.any { Color.red(it) - Color.blue(it) > 60 })
    }

    @Test
    fun `passwords are masked and can not be copied`() {
        field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        field.setText("secret")
        frame(field)
        assertEquals("\u25CF".repeat(6), field.layout.text.toString())
        assertEquals("secret", field.text.toString())
        assertTrue(field.transformationMethod is PasswordTransformationMethod)

        field.inputType = InputType.TYPE_CLASS_TEXT
        frame(field)
        assertEquals("secret", field.layout.text.toString())
    }
}
