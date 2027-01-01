package com.emotionalchess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emotionalchess.engine.Side
import com.emotionalchess.record.Pgn
import com.emotionalchess.record.Record

/** How a game ended, in a few words. */
private fun Record.end(): String {
    val r = result ?: return "Not finished"
    return (r.winner?.let { "${if (it == Side.WHITE) white else black} won" } ?: "Draw") + " · " + r.reason
}

private fun Record.length(): String = ((moves + 1) / 2).let { "$it move" + if (it == 1) "" else "s" }

/** The last games on the start screen: three of them, and the rest when asked for. */
@Composable
internal fun LastGames(games: List<Record>, onOpen: (Record) -> Unit, onNumbers: (() -> Unit)?) {
    var all by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val shown = if (all) games else games.take(3)
    SectionLabel("Last games")
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        shown.forEachIndexed { i, g ->
            Surface(onClick = { onOpen(g) }, shape = stackShape(i, shown.size, false), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(g.mode.emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${g.white} – ${g.black}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${g.end()} · ${g.length()}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
    Row {
        if (games.size > 3) TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${games.size}") }
        if (onNumbers != null) TextButton(onClick = onNumbers) { Text("Who won how often") }
    }
}

/** An ended game, position by position. Nothing on the board can be moved here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(vm: GameViewModel, review: Review) {
    val record = review.record
    val last = review.positions.lastIndex
    val scheme = MaterialTheme.colorScheme
    var flipped by rememberSaveable { mutableStateOf(record.rival?.side == Side.WHITE) }
    var shared by remember { mutableStateOf<String?>(null) }
    var forgetting by remember { mutableStateOf(false) }
    BackHandler { vm.stopLookingBack() }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = scheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = { IconButton(onClick = vm::stopLookingBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("${record.mode.emoji} ${record.mode.title}", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    IconButton(onClick = { flipped = !flipped }) { Icon(AppIcons.SwapVert, "Flip board") }
                    IconButton(onClick = { shared = shareText(Pgn.share(record)) ?: "The game could not be shared here." }) { Icon(Icons.Default.Share, "Share the game as text") }
                    if (record in vm.games) IconButton(onClick = { forgetting = true }) { Icon(Icons.Default.Delete, "Delete this game") }
                },
            )
        },
    ) { pad ->
        val board = @Composable { m: Modifier -> ChessBoard(review.now, null, emptyList(), flipped, {}, m) }
        val heading = @Composable {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${record.white} – ${record.black}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(record.end(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                shared?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = scheme.tertiary) }
            }
        }
        val steps = @Composable {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                if (last > 0) Slider(
                    review.at.toFloat(), { vm.lookAt((it + 0.5f).toInt()) }, valueRange = 0f..last.toFloat(),
                    modifier = Modifier.semantics { contentDescription = "Position ${review.at} of $last" },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.lookAt(0) }, enabled = review.at > 0) { Icon(AppIcons.FirstPage, "To the beginning") }
                    FilledTonalIconButton(onClick = { vm.lookAt(review.at - 1) }, enabled = review.at > 0, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "One back", Modifier.size(32.dp))
                    }
                    Text("${review.at} / $last", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.width(84.dp))
                    FilledTonalIconButton(onClick = { vm.lookAt(review.at + 1) }, enabled = review.at < last, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "One further", Modifier.size(32.dp))
                    }
                    IconButton(onClick = { vm.lookAt(last) }, enabled = review.at < last) { Icon(AppIcons.LastPage, "To the end") }
                }
            }
        }
        val story = @Composable { m: Modifier ->
            // A line leads to the position it brought about.
            MoveLog(review.positions[last], m, until = review.now.log.size) { line -> vm.lookAt(review.positions.indexOfFirst { it.log.size > line }) }
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
            if (maxWidth >= 600.dp && maxWidth >= maxHeight * 0.9f) {
                val boardSize = minOf(maxHeight - 32.dp, maxWidth * 0.6f)
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    board(Modifier.size(boardSize))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        heading()
                        story(Modifier.weight(1f))
                        steps()
                    }
                }
            } else {
                val boardMax = maxHeight * 0.58f
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 10.dp).padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    heading()
                    board(Modifier.widthIn(max = boardMax).fillMaxWidth())
                    steps()
                    story(Modifier.weight(1f))
                }
            }
        }
    }
    if (forgetting) AlertDialog(
        onDismissRequest = { forgetting = false },
        title = { Text("Delete this game?") },
        text = { Text("${record.white} – ${record.black}, ${record.length()}. It cannot be brought back.") },
        confirmButton = { Button(onClick = { forgetting = false; vm.forget(record) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { forgetting = false }) { Text("Cancel") } },
    )
}
