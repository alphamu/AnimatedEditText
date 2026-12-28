package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Robolectric can not render on these versions, this checks that no newer API is called. It does not
 * support API 23, which is left to lint.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class OldestAndroidTest {
    @Test
    fun `types, animates and clears`() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val field = AnimatedEditText(activity)
        activity.setContentView(field)
        val canvas = Canvas(Bitmap.createBitmap(600, 100, Bitmap.Config.ARGB_8888))
        for (type in AnimatedEditText.AnimationType.entries) {
            field.animationType = type
            for (text in listOf("a", "ab", "", "pasted", "")) {
                field.setText(text)
                repeat(4) {
                    field.measure(
                        View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.UNSPECIFIED,
                    )
                    field.layout(0, 0, 600, 100)
                    field.draw(canvas)
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
                }
                assertEquals(text, field.text.toString())
            }
        }
    }
}
