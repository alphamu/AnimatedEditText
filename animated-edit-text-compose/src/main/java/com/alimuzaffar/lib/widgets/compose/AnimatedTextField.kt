package com.alimuzaffar.lib.widgets.compose

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import com.alimuzaffar.lib.widgets.core.TextAnimation

/**
 * A [BasicTextField] that animates text as it is typed or pasted, and when the field is cleared.
 *
 * Editing, selection, copy and paste are those of [BasicTextField], as are all parameters not
 * listed here.
 *
 * @param animation how the text enters and leaves
 * @param animateClear whether text animates out when the field becomes empty
 * @param animateCursor whether the cursor glides to its new place while typing. Ignored with an
 * [outputTransformation], as that can move the cursor anywhere.
 * @param placeholder shown while the field is empty. Unlike one added by [decorator], it stays
 * hidden until cleared text has animated out.
 * @param decorator as in [BasicTextField]. Text slides in from the edges of the space this gives to
 * the inner text field, so have it fill the width, for example with `propagateMinConstraints`.
 */
@Composable
public fun AnimatedTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    animation: TextAnimation = TextAnimation.POP_IN,
    animateClear: Boolean = true,
    animateCursor: Boolean = true,
    placeholder: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = TextStyle.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    outputTransformation: OutputTransformation? = null,
    decorator: TextFieldDecorator? = null,
    scrollState: ScrollState = rememberScrollState(),
) {
    val interactions = interactionSource ?: remember { MutableInteractionSource() }
    val layout = remember { LayoutHolder() }
    BasicTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        inputTransformation = inputTransformation,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
        onTextLayout = layout.listener(onTextLayout),
        interactionSource = interactions,
        cursorBrush = cursorBrush,
        outputTransformation = outputTransformation,
        decorator = animatingDecorator(
            state = state,
            layout = layout,
            animation = animation,
            animateClear = animateClear,
            animateCursor = animateCursor && enabled && !readOnly && outputTransformation == null,
            placeholder = placeholder,
            cursorBrush = cursorBrush,
            interactionSource = interactions,
            scrollState = scrollState,
            isScrolledHorizontally = lineLimits == TextFieldLineLimits.SingleLine,
            decorator = decorator,
        ),
        scrollState = scrollState,
    )
}

/**
 * A [BasicSecureTextField], for passwords, that animates like [AnimatedTextField].
 *
 * Text can be pasted into it but not copied from it. Characters are hidden right away by default;
 * use [TextObfuscationMode.RevealLastTyped] to show the last one for a moment.
 */
@Composable
public fun AnimatedSecureTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    animation: TextAnimation = TextAnimation.POP_IN,
    animateClear: Boolean = true,
    animateCursor: Boolean = true,
    placeholder: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = TextStyle.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Password,
    ),
    onKeyboardAction: KeyboardActionHandler? = null,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    decorator: TextFieldDecorator? = null,
    textObfuscationMode: TextObfuscationMode = TextObfuscationMode.Hidden,
    textObfuscationCharacter: Char = '\u2022',
    scrollState: ScrollState = rememberScrollState(),
) {
    val interactions = interactionSource ?: remember { MutableInteractionSource() }
    val layout = remember { LayoutHolder() }
    BasicSecureTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        inputTransformation = inputTransformation,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        onTextLayout = layout.listener(onTextLayout),
        interactionSource = interactions,
        cursorBrush = cursorBrush,
        decorator = animatingDecorator(
            state = state,
            layout = layout,
            animation = animation,
            animateClear = animateClear,
            animateCursor = animateCursor && enabled && !readOnly,
            placeholder = placeholder,
            cursorBrush = cursorBrush,
            interactionSource = interactions,
            scrollState = scrollState,
            isScrolledHorizontally = true,
            decorator = decorator,
        ),
        textObfuscationMode = textObfuscationMode,
        textObfuscationCharacter = textObfuscationCharacter,
        scrollState = scrollState,
    )
}

/** Hands the layout of the text field to the modifier drawing the animation. */
internal class LayoutHolder {
    private var getResult: () -> TextLayoutResult? by mutableStateOf({ null })

    val result: TextLayoutResult? get() = getResult()

    fun listener(
        delegate: (Density.(getResult: () -> TextLayoutResult?) -> Unit)?,
    ): Density.(() -> TextLayoutResult?) -> Unit = {
        getResult = it
        delegate?.invoke(this, it)
    }
}

/** Puts the animation around the text itself, inside of what the app's [decorator] adds. */
@Composable
private fun animatingDecorator(
    state: TextFieldState,
    layout: LayoutHolder,
    animation: TextAnimation,
    animateClear: Boolean,
    animateCursor: Boolean,
    placeholder: (@Composable () -> Unit)?,
    cursorBrush: Brush,
    interactionSource: MutableInteractionSource,
    scrollState: ScrollState,
    isScrolledHorizontally: Boolean,
    decorator: TextFieldDecorator?,
): TextFieldDecorator {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val element = AnimatedTextElement(
        state = state,
        layout = layout,
        animation = animation,
        animateClear = animateClear,
        animateCursor = animateCursor && isFocused,
        cursorBrush = cursorBrush,
        scrollState = scrollState,
        isScrolledHorizontally = isScrolledHorizontally,
    )
    return TextFieldDecorator { innerTextField ->
        val animatedTextField = @Composable {
            Box(element, propagateMinConstraints = true) {
                if (placeholder != null && state.text.isEmpty()) placeholder()
                innerTextField()
            }
        }
        if (decorator != null) decorator.Decoration(animatedTextField) else animatedTextField()
    }
}
