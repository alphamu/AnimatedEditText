package com.alimuzaffar.lib.widgets.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alimuzaffar.lib.widgets.core.TextAnimation
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class AnimatedTextFieldTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val state = TextFieldState()
    private val plainState = TextFieldState()

    private fun setContent(
        animation: TextAnimation = TextAnimation.POP_IN,
        align: TextAlign = TextAlign.Start,
        isSecure: Boolean = false,
    ) {
        val style = TextStyle(fontSize = 24.sp, color = Color.Blue, textAlign = align)
        val modifier = Modifier.width(300.dp).background(Color.White)
        rule.setContent {
            Column {
                if (isSecure) {
                    AnimatedSecureTextField(state, modifier.testTag("field"), textStyle = style)
                } else {
                    AnimatedTextField(
                        state, modifier.testTag("field"), animation,
                        placeholder = { BasicText("Hint", style = style) },
                        textStyle = style,
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
                BasicTextField(
                    plainState, modifier.testTag("plain"), textStyle = style,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
        }
    }

    private fun picture(tag: String): Bitmap {
        val bounds = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
        return rule.runOnUiThread {
            val width = bounds.width.toInt()
            val height = bounds.height.toInt()
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.translate(-bounds.left, -bounds.top)
                rule.activity.window.decorView.draw(canvas)
            }
        }
    }

    /** Frames from 64 to 512 ms below each other, to look at after the test. */
    private fun filmStrip(name: String, count: Int = 8, step: Long = 64, change: () -> Unit): List<Bitmap> {
        rule.waitForIdle()
        picture("field") // Text that was never on screen does not animate.
        rule.mainClock.autoAdvance = false
        change()
        val frames = List(count) { rule.mainClock.advanceTimeBy(step); picture("field") }
        rule.mainClock.autoAdvance = true
        val strip = Bitmap.createBitmap(
            frames[0].width, frames.sumOf { it.height }, Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(strip)
        frames.forEachIndexed { i, it ->
            canvas.drawBitmap(it, 0f, i * it.height.toFloat(), null)
        }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${android.os.Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return frames
    }

    private fun endsLikePlainField(animation: TextAnimation, align: TextAlign) {
        state.setTextAndPlaceCursorAtEnd("Hell")
        plainState.setTextAndPlaceCursorAtEnd("Hello")
        setContent(animation, align)
        rule.waitForIdle()
        val frames = filmStrip("$animation-$align") {
            rule.runOnUiThread { state.setTextAndPlaceCursorAtEnd("Hello") }
        }
        val expected = picture("plain")
        assertTrue(frames.last().sameAs(expected))
        assertFalse(frames[1].sameAs(expected))
    }

    @Test fun `pop in`() = endsLikePlainField(TextAnimation.POP_IN, TextAlign.Start)
    @Test fun `bottom up`() = endsLikePlainField(TextAnimation.BOTTOM_UP, TextAlign.Center)
    @Test fun `right to left`() = endsLikePlainField(TextAnimation.RIGHT_TO_LEFT, TextAlign.Start)
    @Test fun `middle up`() = endsLikePlainField(TextAnimation.MIDDLE_UP, TextAlign.End)

    private fun rightToLeft(
        name: String,
        before: String,
        added: String,
        animation: TextAnimation = TextAnimation.POP_IN,
    ): List<Bitmap> {
        val style = TextStyle(fontSize = 24.sp, color = Color.Blue)
        val modifier = Modifier.width(300.dp).background(Color.White)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column {
                    AnimatedTextField(
                        state, modifier.testTag("field"), animation, textStyle = style,
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                    BasicTextField(
                        plainState, modifier.testTag("plain"), textStyle = style,
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
            }
        }
        // Arabic is taller than an empty field, so give both their final height first.
        rule.onNodeWithTag("plain").performTextInput(before)
        rule.onNodeWithTag("field").performTextInput(before)
        rule.waitForIdle()
        picture("field")
        rule.mainClock.advanceTimeBy(1000)
        picture("field")
        val frames = filmStrip(name) { rule.onNodeWithTag("field").performTextInput(added) }
        assertFalse(frames[1].sameAs(frames.last()))
        // Focusing the other field gives it the cursor, so that both look the same.
        rule.onNodeWithTag("plain").performTextInput(added)
        rule.waitForIdle()
        val expected = picture("plain")
        assertTrue(frames.last().sameAs(expected))
        return frames
    }

    @Test
    fun `arabic letters that join`() {
        rightToLeft("arabic", "\u0645\u0631\u062D\u0628", "\u0627")
    }

    @Test
    fun `arabic, scrolled`() {
        rightToLeft("arabic-scrolled", "\u0645\u0631\u062D\u0628\u0627 ".repeat(12), "\u0645")
    }

    @Test
    fun `arabic slides in from the left`() {
        val frames = rightToLeft(
            "arabic-slide", "\u0645\u0631\u062D\u0628", "\u0627", TextAnimation.RIGHT_TO_LEFT,
        )
        fun leftmostInk(frame: Bitmap) = (0 until frame.width).first { x ->
            (0 until frame.height).any { frame.getPixel(x, it) == Color.Blue.toArgb() }
        }
        assertTrue(leftmostInk(frames[1]) < leftmostInk(frames.last()) - 50)
    }

    @Test
    fun `focused field animates typing and the cursor`() {
        setContent()
        rule.onNodeWithTag("field").performTextInput("Hell")
        val frames = filmStrip("focused", count = 32, step = 16) {
            rule.onNodeWithTag("field").performTextInput("o")
        }
        val cursor = frames.map { frame ->
            (0 until frame.width).last { frame.getPixel(it, 2) == Color.Black.toArgb() }
        }
        assertTrue("$cursor", cursor.first() < cursor.last())
        assertEquals("$cursor", cursor.sorted(), cursor)
        // The glide is over by then, and BasicTextField takes over drawing the cursor after 400 ms.
        assertEquals("$cursor", 1, cursor.drop(11).distinct().size)
        assertEquals("Hello", state.text.toString())
    }

    @Test
    fun `clearing animates out before the placeholder shows`() {
        state.setTextAndPlaceCursorAtEnd("Hello")
        setContent()
        rule.waitForIdle()
        val frames = filmStrip("clear") { rule.runOnUiThread { state.clearText() } }
        assertEquals("", state.text.toString())
        assertFalse(frames.first().sameAs(frames.last()))
    }

    @Test
    fun `copies and pastes`() {
        setContent()
        val field = rule.onNodeWithTag("field")
        field.performTextInput("copy ")
        field.performTextInputSelection(TextRange(0, 5))
        field.performSemanticsAction(SemanticsActions.CopyText)
        rule.waitForIdle()
        field.performTextInputSelection(TextRange(5))
        field.performSemanticsAction(SemanticsActions.PasteText)
        rule.waitForIdle()
        assertEquals("copy copy ", state.text.toString())
    }

    @Test
    fun `secure field can not be copied from`() {
        setContent(isSecure = true)
        val field = rule.onNodeWithTag("field")
        field.performTextInput("secret")
        field.performTextInputSelection(TextRange(0, 6))
        val config = field.fetchSemanticsNode().config
        assertFalse(SemanticsActions.CopyText in config)
        assertTrue(SemanticsProperties.Password in config)
        assertEquals("secret", state.text.toString())
    }
}
