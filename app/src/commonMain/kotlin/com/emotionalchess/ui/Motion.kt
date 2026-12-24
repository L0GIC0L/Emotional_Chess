package com.emotionalchess.ui

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt

/**
 * How things move, as set in Settings. The springs are those of Material's expressive and standard motion schemes, which
 * this version of Compose Multiplatform does not have yet.
 */
@Immutable
data class Motion(
    val bouncy: Boolean = true,
    /** Length of every animation relative to the default. */
    val length: Float = 1f,
    /** Without it, whatever moves only for its looks stands still. */
    val decorative: Boolean = true,
) {
    /** For things that move or change size: [fast] for small ones, [slow] for the largest. */
    fun <T> fast(): SpringSpec<T> = if (bouncy) of(0.6f, 800f) else of(0.9f, 1400f)
    fun <T> normal(): SpringSpec<T> = if (bouncy) of(0.8f, 380f) else of(0.9f, 700f)
    fun <T> slow(): SpringSpec<T> = if (bouncy) of(0.8f, 200f) else of(0.9f, 300f)

    /** For colors and fades, which never overshoot. */
    fun <T> fade(): SpringSpec<T> = of(1f, 1600f)

    /** [millis] at the chosen speed. */
    fun ms(millis: Int): Int = (millis * length).roundToInt()

    // A spring takes half as long when it is four times as stiff.
    private fun <T> of(damping: Float, stiffness: Float): SpringSpec<T> = spring(damping, stiffness / (length * length))
}

val LocalMotion = staticCompositionLocalOf { Motion() }

/** Goes back and forth or round and round for as long as it is shown; with Reduce motion on it stays at [still]. */
@Composable
fun decorativeLoop(from: Float, to: Float, still: Float, spec: InfiniteRepeatableSpec<Float>): State<Float> =
    if (LocalMotion.current.decorative) rememberInfiniteTransition(label = "loop").animateFloat(from, to, spec, label = "loop")
    else rememberUpdatedState(still)

/** Shrinks to [to] while pressed and springs back. */
@Composable
fun Modifier.pressScale(interaction: InteractionSource, to: Float = 0.94f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) to else 1f, LocalMotion.current.fast(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
