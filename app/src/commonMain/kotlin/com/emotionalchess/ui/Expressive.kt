package com.emotionalchess.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The shapes and controls of Material 3 Expressive that the app shares with the other apps, drawn by hand because this
 * version of Compose Multiplatform does not have them yet.
 */

/** Rounding set in Settings, as a factor on every corner; see [corner]. */
val LocalCorners = staticCompositionLocalOf { 1f }

/** A rounded corner of [size], scaled by the Corners setting. */
@Composable
@ReadOnlyComposable
fun corner(size: Dp): RoundedCornerShape = RoundedCornerShape(size * LocalCorners.current)

/** The shape of row [index] of [count] in a stack: large corners outside the stack, small ones inside it, which open up while [pressed]. */
@Composable
fun stackShape(index: Int, count: Int, pressed: Boolean = false): Shape {
    val big = 24.dp * LocalCorners.current
    val small = 6.dp * LocalCorners.current
    val moving by animateDpAsState(if (pressed) big else small, LocalMotion.current.fast(), label = "rowShape")
    val inner = moving.coerceAtLeast(0.dp)
    val top = if (index == 0) big else inner
    val bottom = if (index == count - 1) big else inner
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** Rows in a stack of rounded cards with a small gap between them, as in Android's Settings. */
@Composable
fun <T> Stack(items: List<T>, content: @Composable (Int, T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { i, item -> content(i, item) }
    }
}

/** A circle with [petals] waves in its edge, [depth] of its radius deep. At depth 0 it is a plain circle. */
class CookieShape(private val petals: Int, private val depth: Float, private val degrees: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val steps = 180
        for (i in 0 until steps) {
            val a = 2 * PI * i / steps
            val r = 0.5 * (1 - depth / 2 + depth / 2 * cos(a * petals))
            val turned = a + degrees * PI / 180
            val x = (size.width * (0.5 + r * cos(turned))).toFloat()
            val y = (size.height * (0.5 + r * sin(turned))).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** An icon on a cookie, which turns and becomes a circle while [active]. */
@Composable
fun ShapeBadge(icon: ImageVector, container: Color, content: Color, modifier: Modifier = Modifier, size: Dp = 48.dp, active: Boolean = false, petals: Int = 9) {
    val progress by animateFloatAsState(if (active) 1f else 0f, LocalMotion.current.fast(), label = "badge")
    Box(modifier.size(size).background(container, CookieShape(petals, 0.16f * (1f - progress).coerceAtLeast(0f), progress * 30f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.52f))
    }
}

/**
 * One choice out of a few, as Material's connected button group: the chosen button turns into a pill and the others keep
 * squarer corners.
 */
@Composable
fun ConnectedChoice(options: List<String>, selected: Int, modifier: Modifier = Modifier, icons: List<ImageVector>? = null, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, label ->
            val chosen = i == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val inner by animateDpAsState(if (chosen) 24.dp else if (pressed) 4.dp else 8.dp, motion.fast(), label = "corner")
            val container by animateColorAsState(if (chosen) scheme.primary else scheme.surfaceContainerHighest, motion.fade(), label = "container")
            val content by animateColorAsState(if (chosen) scheme.onPrimary else scheme.onSurfaceVariant, motion.fade(), label = "content")
            val rounding = inner.coerceAtLeast(0.dp)
            val start = if (i == 0) 24.dp else rounding
            val end = if (i == options.lastIndex) 24.dp else rounding
            Surface(
                selected = chosen,
                onClick = { onSelect(i) },
                enabled = enabled,
                interactionSource = interaction,
                shape = RoundedCornerShape(start, end, end, start),
                color = container,
                contentColor = content,
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
            ) {
                Row(
                    Modifier.defaultMinSize(minHeight = 44.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icons != null) {
                        Icon(icons[i], contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Rises into place with a spring when its screen opens, each [index] a moment after the one before.
 * It plays once: not again after turning the phone or coming back to the screen.
 */
@Composable
fun Modifier.arriving(index: Int): Modifier {
    var played by rememberSaveable { mutableStateOf(false) }
    val animate = remember { !played }
    val motion = LocalMotion.current
    if (!animate || !motion.decorative) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // Past the first screenful everything arrives together, so a scroll never meets blank rows.
        delay(35L * index.coerceAtMost(10))
        progress.animateTo(1f, motion.slow())
        played = true
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 36.dp.toPx()
        scaleX = 0.94f + 0.06f * p
        scaleY = scaleX
    }
}
