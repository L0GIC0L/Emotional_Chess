package com.emotionalchess.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emotionalchess.engine.Kind
import com.emotionalchess.engine.Side
import com.emotionalchess.ui.AppIcons
import com.emotionalchess.ui.LocalBoardColors
import com.emotionalchess.ui.LocalMotion
import com.emotionalchess.ui.PieceImage
import com.emotionalchess.ui.ShapeBadge
import com.emotionalchess.ui.UiPrefs
import com.emotionalchess.ui.corner
import kotlinx.coroutines.delay

/*
 * The card on top of a Settings page: a small working model of what the page changes. TalkBack skips
 * those that only show how something looks.
 */

@Composable
private fun PreviewCard(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerHigh, content: @Composable () -> Unit) {
    Surface(shape = corner(28.dp), color = color, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = modifier.fillMaxWidth()) { content() }
}

/** Whose turn it is beside a corner of the board: colors, contrast and corners at a glance. */
@Composable
internal fun LookPreview() {
    val scheme = MaterialTheme.colorScheme
    val board = LocalBoardColors.current
    PreviewCard(Modifier.clearAndSetSemantics {}, scheme.background) {
        Row(Modifier.height(168.dp).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().clip(corner(18.dp)).background(scheme.primaryContainer).padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("Ada to move", style = MaterialTheme.typography.titleLarge, color = scheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Move 14", style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimaryContainer)
                }
                Row(Modifier.height(44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (color in listOf(scheme.primary, scheme.secondary, scheme.tertiary)) Box(Modifier.weight(1f).fillMaxHeight().background(color, corner(14.dp)))
                }
            }
            Column(Modifier.size(148.dp).clip(corner(14.dp))) {
                val pieces = listOf(null, Kind.KNIGHT to Side.BLACK, Kind.PAWN to Side.BLACK, Kind.PAWN to Side.WHITE, null, null, null, Kind.BISHOP to Side.WHITE, Kind.KING to Side.WHITE)
                for (row in 0..2) Row(Modifier.weight(1f)) {
                    for (column in 0..2) Box(Modifier.weight(1f).fillMaxHeight().background(if ((row + column) % 2 == 0) board.light else board.dark), contentAlignment = Alignment.Center) {
                        pieces[row * 3 + column]?.let { (kind, side) -> PieceImage(kind, side, Modifier.fillMaxSize().padding(3.dp)) }
                    }
                }
            }
        }
    }
}

/** Plays a page that opens and a piece that moves. It plays again after every change, and on a tap. */
@Composable
internal fun MotionPreview(prefs: UiPrefs) {
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(prefs.motion, prefs.motionSpeed, prefs.reduceMotion) { round++ }
    PreviewCard {
        Box(Modifier.clickable(onClickLabel = "Play again") { round++ }) {
            Row(Modifier.height(168.dp).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ScreenModel(round)
                Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    SpringModel(round)
                    PieceModel(round)
                }
            }
            IconButton(onClick = { round++ }, modifier = Modifier.align(Alignment.TopEnd)) { Icon(AppIcons.Replay, contentDescription = "Play again") }
        }
    }
}

/** A small phone on which a page slides in over the list. */
@Composable
private fun ScreenModel(round: Int) {
    val scheme = MaterialTheme.colorScheme
    val spec = LocalMotion.current.normal<Float>()
    val open = remember { Animatable(1f) }
    LaunchedEffect(round) {
        open.snapTo(0f)
        delay(350)
        open.animateTo(1f, spec)
    }
    Box(Modifier.width(80.dp).fillMaxHeight().clearAndSetSemantics {}.clip(corner(16.dp)).background(scheme.surfaceContainerLowest)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0..3) Box(Modifier.fillMaxWidth().height(24.dp).background(if (i == 1) scheme.primary else scheme.primaryContainer, corner(8.dp)))
        }
        Column(
            Modifier.fillMaxSize().graphicsLayer { translationX = (1f - open.value) * size.width }.background(scheme.primary, corner(16.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.width(36.dp).height(8.dp).background(scheme.onPrimary, corner(4.dp)))
            for (i in 0..2) Box(Modifier.fillMaxWidth().height(20.dp).background(scheme.onPrimary.copy(alpha = 0.25f), corner(6.dp)))
        }
    }
}

/** A badge that jumps from one end of a track to the other. */
@Composable
private fun SpringModel(round: Int) {
    val scheme = MaterialTheme.colorScheme
    val at by animateFloatAsState(if (round % 2 == 0) 0f else 1f, LocalMotion.current.slow(), label = "spring")
    BoxWithConstraints(Modifier.padding(end = 40.dp).fillMaxWidth().height(48.dp).clearAndSetSemantics {}, contentAlignment = Alignment.CenterStart) {
        val run = maxWidth - 44.dp
        Box(Modifier.fillMaxWidth().height(6.dp).background(scheme.primaryContainer, corner(3.dp)))
        ShapeBadge(Icons.Default.Favorite, scheme.primary, scheme.onPrimary, Modifier.graphicsLayer { translationX = run.toPx() * at }, size = 44.dp)
    }
}

/** A knight that slides to another square. */
@Composable
private fun PieceModel(round: Int) {
    val board = LocalBoardColors.current
    val at by animateFloatAsState(if (round % 2 == 0) 0f else 3f, LocalMotion.current.slow(), label = "piece")
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        val cell = minOf(maxWidth / 4, 64.dp)
        Row(Modifier.clip(corner(14.dp))) {
            for (i in 0..3) Box(Modifier.size(cell).background(if (i % 2 == 0) board.light else board.dark))
        }
        PieceImage(Kind.KNIGHT, Side.WHITE, Modifier.graphicsLayer { translationX = cell.toPx() * at }.size(cell).padding(3.dp))
    }
}
