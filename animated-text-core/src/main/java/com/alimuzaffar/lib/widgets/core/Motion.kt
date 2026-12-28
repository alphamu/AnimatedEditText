package com.alimuzaffar.lib.widgets.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Where a sprite is at one moment, relative to its resting place in the text. */
internal class Motion {
    var dx = 0f
    var dy = 0f
    var scale = 1f
    var alpha = 1f

    /**
     * @param progress 0 to 1 through the animation
     * @param toLineEnd distance from the resting place to just outside the field, at the end of
     * the line; negative if that is on the left
     * @param toMiddle distance from the resting place to the centre of the field
     * @param toBottom distance from the resting place to the bottom of the field
     * @param popOvershoot how much larger than full size the text gets when it pops in
     */
    fun update(
        animation: TextAnimation,
        progress: Float,
        exiting: Boolean,
        toLineEnd: Float,
        toMiddle: Float,
        toBottom: Float,
        popOvershoot: Float,
    ) {
        dx = 0f
        dy = 0f
        scale = 1f
        alpha = 1f
        when (animation) {
            TextAnimation.NONE -> Unit

            TextAnimation.POP_IN ->
                scale = if (exiting) 1 - progress * progress else pop(progress, popOvershoot)

            TextAnimation.BOTTOM_UP -> {
                dy = toBottom * if (exiting) progress * progress else 1 - overshoot(progress)
                alpha = if (exiting) 1 - progress else progress
            }

            TextAnimation.RIGHT_TO_LEFT ->
                dx = toLineEnd * if (exiting) progress * progress else 1 - decelerate(progress)

            TextAnimation.MIDDLE_UP -> {
                dx = toMiddle * if (exiting) progress * progress else 1 - decelerate(progress)
                dy = toBottom * if (exiting) progress else 1 - progress
                alpha = if (exiting) 1 - progress else progress
            }
        }
    }
}

internal fun decelerate(t: Float): Float = 1 - (1 - t) * (1 - t)

/** Goes slightly past 1 before settling, same curve as Android's OvershootInterpolator. */
internal fun overshoot(t: Float): Float {
    val u = t - 1
    return u * u * (3 * u + 2) + 1
}

/** Grows quickly to 1 + [overshoot] in the first half, and eases back to 1 in the second. */
internal fun pop(t: Float, overshoot: Float): Float =
    if (t < 0.5f) {
        (1 + overshoot) * sin(PI.toFloat() * t)
    } else {
        1 + overshoot * (1 + cos(PI.toFloat() * (2 * t - 1))) / 2
    }

/**
 * A single character gets a third larger. Longer text gets relatively less so, or it would grow
 * far out of the field.
 */
internal fun popOvershoot(width: Int, height: Int): Float = minOf(0.35f, 0.4f * height / width)
