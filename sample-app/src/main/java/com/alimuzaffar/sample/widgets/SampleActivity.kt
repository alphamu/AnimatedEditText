package com.alimuzaffar.sample.widgets

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.AnimatedEditText
import com.alimuzaffar.lib.widgets.TextDrawable
import com.alimuzaffar.lib.widgets.compose.AnimatedSecureTextField
import com.alimuzaffar.lib.widgets.compose.AnimatedTextField
import com.alimuzaffar.lib.widgets.core.TextAnimation

private const val SAMPLE_TEXT = "Hello World"

class SampleActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Sample() }
    }
}

@Composable
private fun Sample() {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Title("Compose")
        ComposeFields()
        Title("Views")
        ViewFields()
    }
}

@Composable
private fun ComposeFields() {
    val fields = listOf(
        TextAnimation.POP_IN to "Pop in",
        TextAnimation.BOTTOM_UP to "Bottom up",
        TextAnimation.RIGHT_TO_LEFT to "Right to left",
        TextAnimation.MIDDLE_UP to "Middle up",
    ).map { (animation, name) -> Triple(animation, name, rememberTextFieldState()) }
    val style = TextStyle(fontSize = 18.sp)
    val hintStyle = style.copy(color = Color.Gray)
    val cursor = SolidColor(colorResource(R.color.colorAccent))
    val outline = TextFieldDecorator { field ->
        Box(
            Modifier.border(1.dp, Color.LightGray).padding(12.dp),
            // Makes the text area as wide as the field, so that text slides in from its edge.
            propagateMinConstraints = true,
        ) { field() }
    }

    for ((animation, name, state) in fields) {
        AnimatedTextField(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            animation = animation,
            placeholder = { BasicText(name, style = hintStyle) },
            textStyle = style,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = cursor,
            decorator = outline,
        )
    }
    AnimatedSecureTextField(
        state = rememberTextFieldState(),
        modifier = Modifier.fillMaxWidth(),
        placeholder = { BasicText("Password", style = hintStyle) },
        textStyle = style,
        cursorBrush = cursor,
        decorator = outline,
    )
    BasicText(
        "TOGGLE TEXT",
        Modifier
            .clickable {
                for ((_, _, state) in fields) {
                    if (state.text.isEmpty()) {
                        state.setTextAndPlaceCursorAtEnd(SAMPLE_TEXT)
                    } else {
                        state.clearText()
                    }
                }
            }
            .padding(12.dp),
        style = TextStyle(fontWeight = FontWeight.Bold),
    )
}

/** The same fields from an XML layout, for apps that do not use Compose. */
@Composable
private fun ViewFields() {
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            val parent = LayoutInflater.from(context).inflate(R.layout.view_fields, null) as ViewGroup
            val regular = parent.findViewById<EditText>(R.id.txt_regular)
            regular.setCompoundDrawables(
                TextDrawable(regular, "+61 "), null, TextDrawable(regular, "\u2605"), null,
            )
            parent.findViewById<android.view.View>(R.id.btn_toggle).setOnClickListener {
                for (i in 0 until parent.childCount) {
                    val field = parent.getChildAt(i) as? AnimatedEditText ?: continue
                    field.setText(if (field.text.isNullOrEmpty()) SAMPLE_TEXT else null)
                }
            }
            parent
        },
    )
}

@Composable
private fun Title(text: String) {
    BasicText(text, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold))
}
