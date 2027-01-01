package com.emotionalchess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emotionalchess.engine.Mode
import com.emotionalchess.record.GameBook
import com.emotionalchess.record.Numbers
import com.emotionalchess.record.Tally

/** Who won how often, in which mode, and what the pieces went through. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumbersScreen(vm: GameViewModel, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val all = remember(vm.scores) { Numbers(vm.scores) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val mode = Mode.entries.firstOrNull { it.name == chosen }
    val n = remember(all, mode) { all.of(mode) }
    var clearing by remember { mutableStateOf(false) }
    BackHandler { onBack() }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = scheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Numbers", style = MaterialTheme.typography.titleLarge) },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (all.games == 0) {
                    Text("Nothing to count yet. Every game that ends is counted from now on.", color = scheme.onSurfaceVariant)
                    return@Column
                }
                if (all.modes.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(mode == null, { chosen = null }, { Text("All modes") })
                    for ((m, _) in all.modes) FilterChip(mode == m, { chosen = m.name }, { Text("${m.emoji} ${m.title}") })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure("${n.games}", if (n.games == 1) "game" else "games", Modifier.weight(1f))
                    Figure("${n.averageMoves}", "moves on average", Modifier.weight(1f))
                    Figure("${n.white.drawn}", if (n.white.drawn == 1) "draw" else "draws", Modifier.weight(1f))
                }

                if (n.players.isNotEmpty()) {
                    SectionLabel("Players")
                    Stack(n.players.take(MOST_PLAYERS)) { i, who ->
                        Surface(shape = stackShape(i, minOf(n.players.size, MOST_PLAYERS)), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Outcome(who, "won", "lost", Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                        }
                    }
                }

                SectionLabel("White and Black")
                Surface(shape = corner(24.dp), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Outcome(n.white, "won by White", "by Black", Modifier.padding(horizontal = 16.dp, vertical = 12.dp), heading = false)
                }

                if (mode == null && n.modes.size > 1) {
                    SectionLabel("Modes")
                    Surface(shape = corner(24.dp), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((m, count) in n.modes) Bar("${m.emoji} ${m.title}", count, n.modes.first().second)
                        }
                    }
                }

                SectionLabel("Feelings")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure("${n.fallen}", "pieces lost", Modifier.weight(1f))
                    Figure("${n.despaired}", "of despair or plague", Modifier.weight(1f))
                    Figure("${n.absolved}", "forgiven or cured", Modifier.weight(1f))
                }
                if (n.rolls.sum() > 0) Surface(shape = corner(24.dp), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        n.rolls.forEachIndexed { i, count -> Bar("🎲 ${i + 1}  ${DieMeans[i]}", count, n.rolls.max()) }
                    }
                }

                Text(
                    "Counted are games with at least two moves, up to the last ${GameBook.MOST_SCORES}. They stay counted when a game is deleted.",
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
                TextButton(onClick = { clearing = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Start again from zero") }
            }
        }
    }
    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text("Start again from zero?") },
        text = { Text("The numbers of ${all.games} ${if (all.games == 1) "game" else "games"} are deleted and cannot be brought back. The last games stay to look at.") },
        confirmButton = { Button(onClick = { clearing = false; chosen = null; vm.clearScores() }) { Text("Delete the numbers") } },
        dismissButton = { TextButton(onClick = { clearing = false }) { Text("Cancel") } },
    )
}

private const val MOST_PLAYERS = 12
private val DieMeans = listOf("devastated", "guilty", "guilty", "unaffected", "unaffected", "psychopath")

@Composable
private fun Figure(number: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = corner(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(number, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Won, drawn and lost as one bar of three parts, and in words. */
@Composable
private fun Outcome(t: Tally, won: String, lost: String, modifier: Modifier, heading: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (heading) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${(t.won * 100 + t.games / 2) / t.games} %", style = MaterialTheme.typography.titleSmall, color = scheme.primary)
        }
        Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for ((count, color) in listOf(t.won to scheme.primary, t.drawn to scheme.outlineVariant, t.lost to scheme.tertiary))
                if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
        }
        Text("${t.won} $won · ${t.drawn} drawn · ${t.lost} $lost", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun Bar(label: String, count: Int, most: Int) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label: $count" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(scheme.surfaceContainerHighest)) {
            if (count > 0) Box(Modifier.fillMaxWidth(count / most.toFloat()).fillMaxHeight().clip(CircleShape).background(scheme.primary))
        }
        Text("$count", Modifier.widthIn(min = 28.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
    }
}
