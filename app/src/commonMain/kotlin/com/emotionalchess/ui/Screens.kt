package com.emotionalchess.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.emotionalchess.engine.Action
import com.emotionalchess.engine.GameState
import com.emotionalchess.engine.Kind
import com.emotionalchess.engine.Level
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.ModeGroup
import com.emotionalchess.engine.Mood
import com.emotionalchess.engine.Move
import com.emotionalchess.engine.Perk
import com.emotionalchess.engine.Rules
import com.emotionalchess.engine.Side
import com.emotionalchess.record.Record
import com.emotionalchess.ui.settings.SettingsScreen

@Composable
fun App(vm: GameViewModel, look: LookModel, joinCode: String? = null) {
    var settings by rememberSaveable { mutableStateOf(false) }
    var numbers by rememberSaveable { mutableStateOf(false) }
    val motion = LocalMotion.current
    val screens = rememberSaveableStateHolder()
    val game = vm.game
    // What was typed for a new game is kept while Settings is open, and forgotten once a game starts.
    LaunchedEffect(game != null) { if (game != null) screens.removeState(0) }
    Box(Modifier.fillMaxSize().background(LocalBackdrop.current)) {
        val screen = when {
            settings -> 4
            vm.review != null -> 3
            vm.game != null -> 2
            vm.online != null -> 1
            numbers -> 5
            else -> 0
        }
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                val enter = fadeIn(motion.fade())
                val exit = fadeOut(motion.fade())
                when {
                    !motion.decorative -> enter togetherWith exit
                    // Settings and a game open towards the player; what lies behind them comes back from the front.
                    targetState > initialState -> (enter + scaleIn(motion.normal(), 0.9f)) togetherWith (exit + scaleOut(motion.normal(), 1.06f))
                    else -> (enter + scaleIn(motion.normal(), 1.06f)) togetherWith (exit + scaleOut(motion.normal(), 0.9f))
                }
            },
            label = "screen",
        ) { which ->
            screens.SaveableStateProvider(which) {
                when {
                    which == 4 -> SettingsScreen(look.prefs, look::change) { settings = false }
                    which == 5 -> NumbersScreen(vm) { numbers = false }
                    which == 3 -> vm.review?.let { ReviewScreen(vm, it) }
                    which == 2 && game != null -> GameScreen(vm, game, onSettings = { settings = true })
                    which == 1 && vm.online != null -> LobbyScreen(vm)
                    which == 0 -> NewGameScreen(
                        onStart = vm::newGame, onStartAgainst = vm::newGameAgainst, onHost = vm::hostGame, onJoin = vm::joinGame,
                        twoPhonesAvailable = vm.canLink, joinCode = joinCode, onSettings = { settings = true },
                        games = vm.games, onLookBack = vm::lookBack, onNumbers = if (vm.scores.isEmpty()) null else ({ numbers = true }),
                    )
                }
            }
        }
    }
}

// ======================================================================= new game

@Composable
fun NewGameScreen(
    onStart: (Mode, String, String, Int, Pace) -> Unit,
    onHost: (Mode, String, Int, Side?) -> Unit = { _, _, _, _ -> },
    onJoin: (String, String?) -> Unit = { _, _ -> },
    /** Against the computer: the mode, the player's name and side, how well it plays, hints, and the clock. */
    onStartAgainst: (Mode, String, Side?, Level, Int, Pace) -> Unit = { _, _, _, _, _, _ -> },
    startWithTwoPhones: Boolean = false,
    startWithComputer: Boolean = false,
    twoPhonesAvailable: Boolean = true,
    /** Online: a room code from an invitation link. */
    joinCode: String? = null,
    onSettings: () -> Unit = {},
    /** Games that ended, the newest first. */
    games: List<Record> = emptyList(),
    onNumbers: (() -> Unit)? = null,
    onLookBack: (Record) -> Unit = {},
) {
    var mode by rememberSaveable { mutableStateOf(Mode.STANDARD) }
    var white by rememberSaveable { mutableStateOf("") }
    var black by rememberSaveable { mutableStateOf("") }
    var hints by rememberSaveable { mutableIntStateOf(3) }
    var pace by rememberSaveable { mutableStateOf(Pace.NONE) }
    var twoPhones by rememberSaveable { mutableStateOf(startWithTwoPhones || joinCode != null) }
    var computer by rememberSaveable { mutableStateOf(startWithComputer) }
    var level by rememberSaveable { mutableStateOf(Level.FAIR) }
    var code by rememberSaveable { mutableStateOf(joinCode ?: "") }
    val onlineStyle = linkStyle == LinkStyle.ONLINE
    var myName by rememberSaveable { mutableStateOf("") }
    var mySide by rememberSaveable { mutableStateOf<Side?>(Side.WHITE) }
    var showRules by remember { mutableStateOf(false) }
    val nearby = rememberLinkPermission()

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        val players = !(twoPhones && twoPhonesAvailable)
        val intro = @Composable {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                HeroPieces()
                IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Settings, "Settings") }
            }
            Text("Emotional Chess", style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
            Text(
                "Chess for a real board and a real friend.\nPlain, strange, or full of feelings.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            SectionLabel("Play")
            Choice(
                listOfNotNull(
                    Table.HERE to if (onlineStyle || !twoPhonesAvailable) "One device" else "One phone",
                    (Table.LINKED to if (onlineStyle) "Online" else "Two phones").takeIf { twoPhonesAvailable },
                    Table.COMPUTER to "Computer",
                ),
                if (computer) Table.COMPUTER else if (players) Table.HERE else Table.LINKED,
            ) { computer = it == Table.COMPUTER; twoPhones = it == Table.LINKED }
            if (computer) {
                Text(
                    "The computer plays the other side, by the rules of every mode. Make its moves on your board, or play in the app alone.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(),
                )
                SectionLabel("How well it plays")
                Choice(Level.entries.map { it to it.label }, level) { level = it }
                Text(level.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                SectionLabel("You")
                OutlinedTextField(
                    myName, { myName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    shape = corner(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                Choice(listOf(Side.WHITE to "⚪ White", Side.BLACK to "⚫ Black", null to "🎲 Random"), mySide) { mySide = it }
            }
            if (twoPhones && twoPhonesAvailable) {
                Text(
                    if (onlineStyle) "Play with a friend anywhere. One of you hosts and sends the link or room code; the other joins. Your browsers connect directly – no account needed."
                    else "Each player uses their own phone, linked over Bluetooth / Wi-Fi in the same room. No account needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionLabel("You")
                OutlinedTextField(
                    myName, { myName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    shape = corner(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onlineStyle) {
                    OutlinedTextField(
                        code, { code = it.uppercase().filter(Char::isLetterOrDigit).take(8) },
                        label = { Text("Room code – to join a friend's game") },
                        singleLine = true,
                        shape = corner(16.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("When you host, you play:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                Choice(listOf(Side.WHITE to "⚪ White", Side.BLACK to "⚫ Black", null to "🎲 Random"), mySide) { mySide = it }
            }
        }
        val modes = @Composable {
            for (group in ModeGroup.entries) {
                SectionLabel(group.title)
                val rows = Mode.entries.filter { it.group == group }
                Stack(rows) { i, m -> ModeRow(m, mode == m, i, rows.size, Modifier.arriving(m.ordinal)) { mode = m } }
            }
        }
        val details = @Composable {
            if (players && !computer) {
                SectionLabel("Players")
                PlayerField(white, { white = it }, Side.WHITE, ImeAction.Next)
                PlayerField(black, { black = it }, Side.BLACK, ImeAction.Done)
            }
            SectionLabel("Hints")
            HintChoice(hints) { hints = it }
            if (computer || players) {
                SectionLabel("Clock")
                Choice(Pace.entries.map { it to it.label }, pace) { pace = it }
                Text(pace.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
            }
            if (games.isNotEmpty() || onNumbers != null) LastGames(games, onLookBack, onNumbers)
            nearby.denied?.let { Text("⚠️ $it", color = MaterialTheme.colorScheme.error) }
        }

        @Composable
        fun page(modifier: Modifier, content: @Composable () -> Unit) = Column(
            modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // Unfolded there is room for the modes beside everything else.
            if (maxWidth >= 640.dp) Row(Modifier.widthIn(max = 1040.dp).fillMaxSize()) {
                page(Modifier.weight(1f)) { intro(); details() }
                page(Modifier.weight(1f), modes)
            } else page(Modifier.widthIn(max = 560.dp)) { intro(); modes(); details() }
        }
        Column(
            Modifier.widthIn(max = 560.dp).padding(horizontal = 22.dp).padding(top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (twoPhones && twoPhonesAvailable) {
                StartButton("Host · ${mode.emoji} ${mode.title}") { nearby.run { onHost(mode, myName.trim(), hints, mySide) } }
                Spacer(Modifier.height(8.dp))
                if (onlineStyle) {
                    OutlinedButton(
                        onClick = { onJoin(myName.trim(), code) },
                        enabled = code.length >= 4,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { Text(if (code.length >= 4) "Join room $code" else "Join: enter the room code above", fontSize = 16.sp) }
                } else {
                    OutlinedButton(onClick = { nearby.run { onJoin(myName.trim(), null) } }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Text("Join a friend's game", fontSize = 16.sp)
                    }
                }
            } else {
                StartButton("Begin · ${mode.emoji} ${mode.title}") {
                    if (computer) onStartAgainst(mode, myName.trim(), mySide, level, hints, pace) else onStart(mode, white.trim(), black.trim(), hints, pace)
                }
            }
            TextButton(onClick = { showRules = true }) {
                Icon(AppIcons.MenuBook, null)
                Spacer(Modifier.width(8.dp))
                Text("How to play ${mode.title}")
            }
        }
    }
    if (showRules) RulesSheet(mode) { showRules = false }
}

/** Who sits on the other side: a friend at this device, one at their own, or the computer. */
private enum class Table { HERE, LINKED, COMPUTER }

@Composable
private fun <T> Choice(options: List<Pair<T, String>>, value: T, onChange: (T) -> Unit) =
    ConnectedChoice(options.map { it.second }, options.indexOfFirst { it.first == value }) { onChange(options[it].first) }

@Composable
private fun HintChoice(value: Int, onChange: (Int) -> Unit) = Choice(listOf(0 to "Off", 3 to "3 each", -1 to "Unlimited"), value, onChange)

/** A little board fragment with three pieces wearing their feelings. */
@Composable
private fun HeroPieces() {
    Row(Modifier.clip(corner(16.dp))) {
        HeroTile(Kind.KNIGHT, Side.BLACK, Mood.PSYCHOPATH, light = true)
        HeroTile(Kind.QUEEN, Side.WHITE, Mood.DEVASTATED, light = false)
        HeroTile(Kind.BISHOP, Side.BLACK, Mood.GUILTY, light = true)
    }
}

@Composable
private fun HeroTile(kind: Kind, side: Side, mood: Mood, light: Boolean) {
    // Each feeling moves in its own way: the psychopath beats, the devastated queen shivers, the guilty bishop hangs its head.
    val beat = when (mood) {
        Mood.PSYCHOPATH -> decorativeLoop(1f, 1.1f, still = 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse))
        else -> decorativeLoop(1f, 1f, still = 1f, infiniteRepeatable(tween(1000)))
    }
    val lean = when (mood) {
        Mood.DEVASTATED -> decorativeLoop(-2f, 2f, still = 0f, infiniteRepeatable(tween(140), RepeatMode.Reverse))
        Mood.GUILTY -> decorativeLoop(0f, 9f, still = 0f, infiniteRepeatable(tween(2200), RepeatMode.Reverse))
        else -> decorativeLoop(0f, 0f, still = 0f, infiniteRepeatable(tween(1000)))
    }
    Box(Modifier.size(76.dp).background(if (light) LocalBoardColors.current.light else LocalBoardColors.current.dark), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(64.dp)
                .background(
                    Brush.radialGradient(listOf(moodColor(mood)!!.copy(alpha = 0.85f), Color.Transparent)),
                    CircleShape,
                )
        )
        PieceImage(
            kind, side,
            Modifier.size(62.dp).graphicsLayer {
                scaleX = beat.value; scaleY = beat.value
                rotationZ = lean.value
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
        )
        Text(
            moodEmoji(mood, Mode.EMOTIONAL), fontSize = 20.sp, lineHeight = 22.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
        )
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = 2.sp,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}

@Composable
private fun ModeRow(mode: Mode, selected: Boolean, index: Int, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val container by animateColorAsState(if (selected) scheme.primaryContainer else scheme.surfaceContainer, LocalMotion.current.fade(), label = "container")
    val muted = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = stackShape(index, count, pressed),
        color = container,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        val pop by animateFloatAsState(if (selected) 1.25f else 1f, LocalMotion.current.fast(), label = "pop")
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(mode.emoji, fontSize = 24.sp, modifier = Modifier.graphicsLayer { scaleX = pop; scaleY = pop })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(mode.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(mode.tagline, style = MaterialTheme.typography.bodySmall, color = muted)
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}

@Composable
private fun PlayerField(value: String, onChange: (String) -> Unit, side: Side, ime: ImeAction) {
    OutlinedTextField(
        value, onChange,
        label = { Text("${side.label} player") },
        placeholder = { Text(side.label) },
        leadingIcon = { SideDot(side, 18.dp) },
        singleLine = true,
        shape = corner(16.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ime),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The one thing to do next. It gets squarer and smaller while pressed. */
@Composable
private fun StartButton(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val rounding by animateDpAsState(if (pressed) 16.dp else 29.dp, LocalMotion.current.fast(), label = "rounding")
    Button(
        onClick = onClick,
        interactionSource = interaction,
        shape = corner(rounding.coerceAtLeast(0.dp)),
        modifier = Modifier.fillMaxWidth().height(58.dp).pressScale(interaction, 0.97f),
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun SideDot(side: Side, size: Dp) {
    Box(
        Modifier
            .size(size)
            .background(if (side == Side.WHITE) Color(0xFFF7F1E8) else Color(0xFF0B0810), CircleShape)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
}

// ======================================================================= game

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(vm: GameViewModel, game: GameState, onSettings: () -> Unit = {}) {
    var menu by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var confirmNew by remember { mutableStateOf(false) }
    var confirmResign by remember { mutableStateOf(false) }

    val haptics = rememberHaptics()
    LaunchedEffect(vm.feedback) {
        val f = vm.feedback ?: return@LaunchedEffect
        haptics.buzz(
            when (f.kind) {
                FeedbackKind.MOVE -> Buzz.TICK
                FeedbackKind.CAPTURE -> Buzz.CLICK
                FeedbackKind.CHECK -> Buzz.HEAVY
                FeedbackKind.GAME_OVER -> Buzz.CONFIRM
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Text(
                        "${game.mode.emoji} ${game.mode.title}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (vm.online == null) IconButton(onClick = vm::undo, enabled = vm.canUndo) { Icon(AppIcons.Undo, "Undo") }
                    IconButton(onClick = vm::flip) { Icon(AppIcons.SwapVert, "Flip board") }
                    IconButton(onClick = { showRules = true }) { Icon(AppIcons.MenuBook, "Rules") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            val online = vm.online
                            if (online != null) {
                                DropdownMenuItem(
                                    text = { Text("Offer a draw") },
                                    leadingIcon = { Text("🤝") },
                                    enabled = game.result == null && online.phase == LinkPhase.PLAYING,
                                    onClick = { menu = false; vm.offerDraw() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Resign") },
                                    leadingIcon = { Icon(AppIcons.Flag, null) },
                                    enabled = game.result == null && online.phase == LinkPhase.PLAYING,
                                    onClick = { menu = false; confirmResign = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (linkStyle == LinkStyle.ONLINE) "Leave – keep playing on this device" else "Unlink – keep playing on this phone") },
                                    leadingIcon = { Text("📴") },
                                    onClick = { menu = false; vm.leaveOnline() },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(if (game.rival != null) "Resign" else "Resign / draw…") },
                                    leadingIcon = { Icon(AppIcons.Flag, null) },
                                    enabled = game.result == null,
                                    onClick = { menu = false; confirmResign = true },
                                )
                            }
                            if (vm.canLookBack) DropdownMenuItem(
                                text = { Text("Look back at the game") },
                                leadingIcon = { Icon(AppIcons.Replay, null) },
                                onClick = { menu = false; vm.lookBack() },
                            )
                            DropdownMenuItem(
                                text = { Text("New game") },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = { menu = false; confirmNew = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { menu = false; onSettings() },
                            )
                        }
                    }
                },
            )
        },
    ) { pad ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
            val top = if (vm.flipped) Side.WHITE else Side.BLACK
            val board = @Composable { m: Modifier ->
                ChessBoard(game, vm.selected, vm.targets, vm.flipped, vm::onSquareTapped, m, hint = vm.hint)
            }
            // Wide or near-square windows (unfolded Pixel Fold, tablets, landscape): side by side.
            if (maxWidth >= 600.dp && maxWidth >= maxHeight * 0.9f) {
                val boardSize = minOf(maxHeight - 32.dp, maxWidth * 0.6f)
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    board(Modifier.size(boardSize))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerBar(vm, game, top)
                        StatusBanner(vm, game)
                        SelectionCard(vm, game)
                        MoveLog(game, Modifier.weight(1f))
                        PlayerBar(vm, game, top.other)
                    }
                }
            } else {
                val boardMax = maxHeight * 0.58f
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 10.dp).padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlayerBar(vm, game, top, Modifier.widthIn(max = boardMax))
                    board(Modifier.widthIn(max = boardMax).fillMaxWidth())
                    PlayerBar(vm, game, top.other, Modifier.widthIn(max = boardMax))
                    StatusBanner(vm, game)
                    SelectionCard(vm, game)
                    MoveLog(game, Modifier.weight(1f))
                }
            }
        }
    }

    // ---------------- dialogs
    val mine = vm.myTurn(game)
    if ((game.pendingRoll != null && mine) || vm.rollReveal != null) DiceDialog(game, vm.rollReveal, vm::roll, vm::dismissRoll)
    vm.promotionChoices?.let { PromotionDialog(it, game.toMove, vm::choosePromotion) }
    if (game.pendingPerk != null && mine) {
        Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
            PerkCard(game, suggested = (vm.hint?.action as? Action.Pick)?.perk, onPick = vm::choosePerk, onHint = vm::requestHint, thinking = vm.thinking)
        }
    }
    if (game.result != null && vm.showResult && vm.rollReveal == null) {
        Dialog(onDismissRequest = vm::dismissResult) {
            ReportCard(game, onNewGame = vm::closeGame, onUndo = if (vm.online == null) vm::undo else null, onViewBoard = vm::dismissResult, onLookBack = if (vm.canLookBack) ({ vm.lookBack() }) else null)
        }
    }
    if (confirmNew) AlertDialog(
        onDismissRequest = { confirmNew = false },
        title = { Text("Start a new game?") },
        text = { Text("The current game will be discarded.") },
        confirmButton = { Button(onClick = { confirmNew = false; vm.closeGame() }) { Text("New game") } },
        dismissButton = { TextButton(onClick = { confirmNew = false }) { Text("Cancel") } },
    )
    val online = vm.online
    if (confirmResign && online != null) AlertDialog(
        onDismissRequest = { confirmResign = false },
        title = { Text("Resign?") },
        text = { Text("${online.peerName ?: "Your friend"} wins the game.") },
        confirmButton = { Button(onClick = { confirmResign = false; online.mySide?.let(vm::resign) }) { Text("Resign") } },
        dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Cancel") } },
    )
    if (online?.drawOffered == true) AlertDialog(
        onDismissRequest = {},
        title = { Text("🤝 ${online.peerName ?: "Your friend"} offers a draw") },
        confirmButton = { Button(onClick = { vm.answerDraw(true) }) { Text("Accept") } },
        dismissButton = { TextButton(onClick = { vm.answerDraw(false) }) { Text("Play on") } },
    )
    val notice = online?.notice ?: online?.error
    if (notice != null) AlertDialog(
        onDismissRequest = vm::dismissNotice,
        text = { Text(notice) },
        confirmButton = { TextButton(onClick = vm::dismissNotice) { Text("OK") } },
    )
    if (confirmResign && online == null) AlertDialog(
        onDismissRequest = { confirmResign = false },
        title = { Text("End the game") },
        text = { Text(if (game.rival != null) "The computer wins the game." else "Record a resignation or an agreed draw.") },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                for (side in Side.entries) if (game.rival?.side != side) {
                    TextButton(onClick = { confirmResign = false; vm.resign(side) }) { Text("${game.playerName(side)} (${side.label}) resigns") }
                }
                if (game.rival == null) TextButton(onClick = { confirmResign = false; vm.agreeDraw() }) { Text("Agree a draw") }
                TextButton(onClick = { confirmResign = false }) { Text("Cancel") }
            }
        },
    )
    if (showRules) RulesSheet(game.mode) { showRules = false }
}

private fun value(kind: Kind) = when (kind) {
    Kind.PAWN -> 1
    Kind.KNIGHT, Kind.BISHOP -> 3
    Kind.ROOK -> 5
    Kind.QUEEN -> 9
    Kind.KING -> 0
}

@Composable
private fun PlayerBar(vm: GameViewModel, game: GameState, side: Side, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val active = game.result == null && game.toMove == side
    val bg by animateColorAsState(if (active) scheme.primary.copy(alpha = 0.16f) else Color.Transparent, label = "bg")
    val edge by animateColorAsState(if (active) scheme.primary.copy(alpha = 0.75f) else Color.Transparent, label = "edge")
    val material = game.board.filterNotNull().sumOf { if (it.side == side) value(it.kind) else -value(it.kind) }
    val taken = game.fallen.filter { it.side == side.other }.sortedByDescending { value(it.kind) }

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(corner(14.dp))
            .background(bg)
            .border(1.dp, edge, corner(14.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            SideDot(side, 14.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                game.playerName(side) + if (game.result?.winner == side) "  👑" else "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (game.mode == Mode.THREE_CHECK) {
                Spacer(Modifier.width(6.dp))
                Text("⚡${game.checksBy(side)}/3", style = MaterialTheme.typography.labelLarge, color = scheme.tertiary)
            }
            for (mood in listOf(Mood.PSYCHOPATH, Mood.GUILTY, Mood.DEVASTATED, Mood.INFECTED)) {
                val n = game.board.count { it?.side == side && it.mood == mood }
                if (n > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text("${moodEmoji(mood, game.mode)}$n", style = MaterialTheme.typography.labelLarge, color = moodInk(mood)!!)
                }
            }
        }
        if (taken.isNotEmpty()) {
            Row(
                Modifier
                    .clip(corner(10.dp))
                    .background(LocalBoardColors.current.light.copy(alpha = 0.92f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy((-8).dp),
            ) {
                for (f in taken) {
                    val tint = when {
                        !f.despair -> null
                        game.mode == Mode.PLAGUE -> Color(0xFFB8E07A)
                        else -> Color(0xFF8FC4FF)
                    }
                    PieceImage(f.kind, f.side, Modifier.size(22.dp), tint = tint)
                }
            }
        }
        if (material > 0) {
            Spacer(Modifier.width(6.dp))
            Text("+$material", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        }
        if (vm.clock != null) ClockChip(vm, side, active)
    }
}

/** The time [side] has left. A touch stops both clocks, and starts them again. */
@Composable
private fun ClockChip(vm: GameViewModel, side: Side, active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    // Only a change of the text draws anything again, not every tenth of a second.
    val text by remember(vm, side) { derivedStateOf { clockText(vm.clock?.left(side) ?: 0) } }
    val tight by remember(vm, side) { derivedStateOf { (vm.clock?.left(side) ?: 0) < TIGHT } }
    val runs = active && vm.clockTicking
    val back = when { tight -> scheme.errorContainer; runs -> scheme.primary; else -> scheme.surfaceContainerHighest }
    val ink = when { tight -> scheme.onErrorContainer; runs -> scheme.onPrimary; else -> scheme.onSurfaceVariant }
    Spacer(Modifier.width(8.dp))
    Row(
        Modifier
            .clip(corner(10.dp))
            .background(back)
            .clickable(onClickLabel = if (vm.clockPaused) "Start the clocks" else "Stop the clocks") { vm.pauseClock(!vm.clockPaused) }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (vm.clockPaused && active) Text("⏸ ", color = ink)
        // Figures of one width, so that nothing trembles.
        Text(text, color = ink, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private data class Status(val emoji: String, val title: String, val detail: String, val tone: Color)

@Composable
private fun StatusBanner(vm: GameViewModel, game: GameState) {
    val scheme = MaterialTheme.colorScheme
    val name = game.playerName(game.toMove)
    val result = game.result
    val hint = vm.hint
    val online = vm.online
    val motion = LocalMotion.current
    val mine = vm.myTurn(game)
    val status = when {
        result != null -> Status(
            if (result.winner != null) "👑" else "🤝",
            result.winner?.let { "${game.playerName(it)} wins" } ?: "Draw",
            result.reason, scheme.tertiary,
        )
        online?.phase == LinkPhase.LOST -> Status(
            "📡", "Connection lost",
            if (linkStyle == LinkStyle.ONLINE) "Reconnecting to ${online.peerName ?: "your friend"}. Keep both pages open."
            else "Looking for ${online.peerName ?: "your friend"}'s phone. Keep both apps open, with Bluetooth and Wi-Fi on.",
            scheme.error,
        )
        game.pendingRoll != null -> Status(
            "🎲", if (mine) "Roll the die" else "$name is rolling",
            "${game.board[game.pendingRoll]?.name} made its first capture.", scheme.tertiary,
        )
        game.pendingPerk != null -> Status(
            "⭐", if (mine) "Level up!" else "$name is levelling up",
            "${if (mine) "Pick" else "Picking"} a perk for the ${game.board[game.pendingPerk]?.kind?.label?.lowercase()}.", scheme.tertiary,
        )
        hint != null -> Status("💡", hint.text, "Hint for $name – shown on the board.", scheme.tertiary)
        game.bonusSquare != null -> Status(
            "😈", "$name strikes again",
            "The psychopath on ${Rules.squareName(game.bonusSquare)} must move again.", moodColor(Mood.PSYCHOPATH)!!,
        )
        game.rivalToAct -> Status("🤖", "$name is thinking", "Make your move on the board meanwhile.", scheme.secondary)
        Rules.inCheck(game) -> Status("⚔️", "Check!", vm.rivalMove?.let { "$it. " }.orEmpty() + "$name must protect the king.", scheme.error)
        online != null && !mine -> Status(
            if (game.toMove == Side.WHITE) "⚪" else "⚫",
            "$name to move",
            if (linkStyle == LinkStyle.ONLINE) "Waiting for their move…" else "Waiting for their move on their phone…",
            scheme.secondary,
        )
        else -> Status(
            if (game.toMove == Side.WHITE) "⚪" else "⚫",
            if (online != null || game.rival != null) "Your move" else "$name to move",
            vm.rivalMove?.let { "🤖 $it. " }.orEmpty() + turnDetail(game),
            scheme.secondary,
        )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = status,
                contentKey = { it.emoji + it.title },
                transitionSpec = { (fadeIn(motion.fade()) + slideInVertically(motion.normal()) { it / 4 }) togetherWith fadeOut(motion.fade()) },
                label = "status",
                modifier = Modifier.weight(1f),
            ) { st ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(corner(18.dp))
                        .background(Brush.horizontalGradient(listOf(st.tone.copy(alpha = 0.3f), st.tone.copy(alpha = 0.06f))))
                        .border(1.dp, st.tone.copy(alpha = 0.55f), corner(18.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(st.emoji, fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(st.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (st.detail.isNotEmpty()) {
                            Text(st.detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (game.hintsAllowed != 0 && result == null) {
                Spacer(Modifier.width(8.dp))
                HintButton(vm, game)
            }
        }

        if (online?.phase == LinkPhase.LOST) {
            TextButton(onClick = vm::leaveOnline) {
                Text(if (linkStyle == LinkStyle.ONLINE) "📴 Keep playing on this device instead" else "📴 Keep playing on this phone instead")
            }
        }
    }
}

/** What to tell the player whose turn it is, per mode. */
private fun turnDetail(game: GameState): String {
    val absolve = Rules.legalAbsolutions(game)
    if (absolve.isNotEmpty()) {
        val verb = when (game.mode) {
            Mode.PLAGUE -> "A bishop can cure"
            Mode.CLASSIC -> "A bishop can forgive"
            else -> "A bishop can absolve"
        }
        return "$verb " + absolve.joinToString {
            if (Rules.absolverFor(game, it) == it) "itself on ${Rules.squareName(it)}" else "${game.board[it]!!.kind.label} ${Rules.squareName(it)}"
        } + " – tap it."
    }
    if (game.mode == Mode.ANTICHESS && Rules.allLegalMoves(game).any { Rules.isCapture(game, it) }) return "A capture is possible, so you must take."
    if (game.log.isEmpty()) return when (game.mode) {
        Mode.CHESS960 -> "Set up the back ranks exactly as shown. To castle, tap the king, then the rook."
        Mode.RACING_KINGS -> "Set up as shown. No checks allowed – race your king to the 8th rank."
        Mode.KING_OF_THE_HILL -> "Get your king to a gold centre square to win."
        else -> "Play on the real board, then tap the piece and its square here."
    }
    return when (game.mode) {
        Mode.THREE_CHECK -> "Move ${game.fullmove} · checks ${game.whiteChecks}–${game.blackChecks}"
        Mode.RACING_KINGS -> "Move ${game.fullmove} · no checks allowed"
        else -> "Move ${game.fullmove}"
    }
}

@Composable
private fun HintButton(vm: GameViewModel, game: GameState) {
    val left = game.hintsLeft(game.toMove)
    val enabled = left > 0 && !vm.thinking && game.pendingRoll == null && vm.myTurn(game)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(onClick = vm::requestHint, enabled = enabled, modifier = Modifier.size(52.dp)) {
            if (vm.thinking) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
            else Icon(AppIcons.Lightbulb, "Hint")
        }
        Text(
            if (game.hintsAllowed < 0) "∞" else "$left left",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What is known about the chosen piece. It changes over to the next one instead of jumping. */
@Composable
private fun SelectionCard(vm: GameViewModel, game: GameState) {
    val motion = LocalMotion.current
    AnimatedContent(
        targetState = vm.selected?.takeIf { game.board[it] != null },
        transitionSpec = { (fadeIn(motion.fade()) + scaleIn(motion.normal(), 0.94f)) togetherWith fadeOut(motion.fade()) using SizeTransform(clip = false) { _, _ -> motion.normal() } },
        label = "piece",
    ) { sq -> PieceCard(vm, game, sq) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PieceCard(vm: GameViewModel, game: GameState, sq: Int?) {
    val scheme = MaterialTheme.colorScheme
    val p = sq?.let { game.board[it] }
    if (sq == null || p == null) {
        // Nothing selected: a compact legend of the feelings in play, or the mode's goal.
        val moods = when (game.mode) {
            Mode.EMOTIONAL -> listOf(Mood.UNAFFECTED, Mood.GUILTY, Mood.DEVASTATED, Mood.PSYCHOPATH)
            Mode.CLASSIC -> listOf(Mood.GUILTY)
            Mode.PLAGUE -> listOf(Mood.INFECTED, Mood.IMMUNE)
            else -> emptyList()
        }
        if (moods.isEmpty()) {
            Text(
                "${game.mode.emoji}  ${game.mode.tagline}",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
            return
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            for (m in moods) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(moodColor(m)!!.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(moodEmoji(m, game.mode), fontSize = 14.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(Rules.moodLabel(m, game.mode), style = MaterialTheme.typography.labelMedium, color = moodInk(m)!!)
                }
            }
        }
        return
    }
    val accent = moodColor(p.mood) ?: scheme.outline
    Row(
        Modifier
            .fillMaxWidth()
            .clip(corner(18.dp))
            .background(scheme.surfaceContainer)
            .border(1.dp, accent.copy(alpha = 0.6f), corner(18.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val light = (Rules.file(sq) + Rules.rank(sq)) % 2 == 1
        Box(
            Modifier
                .size(52.dp)
                .clip(corner(12.dp))
                .background(if (light) LocalBoardColors.current.light else LocalBoardColors.current.dark),
            contentAlignment = Alignment.Center,
        ) { PieceImage(p.kind, p.side, Modifier.size(46.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${p.name} · ${Rules.squareName(sq)}", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            val extra = when (p.mood) {
                Mood.DEVASTATED -> " · leaves in ${p.countdown}"
                Mood.INFECTED -> " · dies in ${p.countdown}"
                else -> ""
            }
            val feelings = game.mode == Mode.EMOTIONAL || game.mode == Mode.CLASSIC || game.mode == Mode.PLAGUE
            if (feelings) {
                Text(
                    "${moodEmoji(p.mood, game.mode)} ${Rules.moodLabel(p.mood, game.mode)}$extra",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = moodInk(p.mood) ?: scheme.onSurface,
                )
                Text(Rules.moodDescription(p.mood, game.mode), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            } else if (p.perks.isEmpty()) {
                Text(
                    if (game.mode == Mode.ROGUELIKE && p.kind != Kind.KING) "Capture with it to level up and pick a perk." else "Tap a highlighted square to move it.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
            } else {
                Text("⭐ ${p.perks.size} perk" + if (p.perks.size == 1) "" else "s", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.tertiary)
            }
            for (perk in p.perks) {
                Text("${perk.emoji} ${perk.label}: ${perk.text}", style = MaterialTheme.typography.bodySmall)
            }
        }
        val healer = if (vm.myTurn(game)) Rules.absolverFor(game, sq) else null
        if (healer != null) {
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = vm::absolveSelected,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = scheme.tertiary, contentColor = scheme.onTertiary),
            ) {
                Text(
                    when (game.mode) {
                        Mode.PLAGUE -> "💉 Cure"
                        Mode.CLASSIC -> "✝ Forgive"
                        else -> "✝ Absolve"
                    } + if (healer == sq) " itself" else ""
                )
            }
        }
    }
}

@Composable
internal fun MoveLog(
    game: GameState,
    modifier: Modifier,
    /** How many lines have happened, when an ended game is looked through. */
    until: Int = game.log.size,
    onLine: ((Int) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberLazyListState()
    LaunchedEffect(until) { if (game.log.isNotEmpty()) state.animateScrollToItem((if (onLine == null) until - 1 else until - 3).coerceAtLeast(0)) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(corner(18.dp))
            .background(scheme.surfaceContainerLow.copy(alpha = 0.8f))
            .padding(start = 14.dp, end = 14.dp, top = 10.dp),
    ) {
        Text(if (onLine == null) "THE STORY SO FAR" else "THE STORY", style = MaterialTheme.typography.labelMedium, letterSpacing = 1.5.sp, color = scheme.secondary)
        if (game.log.isEmpty()) {
            Text(
                "Nothing has happened yet. Nobody has hurt anybody.",
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp)) {
            val latest = game.log.take(until).indexOfLast { !it.startsWith(" ") }
            itemsIndexed(game.log, key = { i, _ -> i }) { i, line ->
                if (line.startsWith(" ")) {
                    Text(
                        line.trim(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        modifier = Modifier.animateItem().alpha(if (i < until) 1f else 0.5f).padding(start = 20.dp, bottom = 2.dp),
                    )
                } else {
                    // The latest move stands on a pill.
                    val pill by animateColorAsState(if (i == latest) scheme.secondaryContainer else scheme.secondaryContainer.copy(alpha = 0f), LocalMotion.current.fade(), label = "pill")
                    Text(
                        line, fontFamily = FontFamily.Monospace, fontSize = 14.sp,
                        color = if (i == latest) scheme.onSecondaryContainer else scheme.onSurface,
                        modifier = Modifier.animateItem().clip(CircleShape).background(pill).then(if (onLine != null) Modifier.clickable { onLine(i) } else Modifier).alpha(if (i < until) 1f else 0.5f).padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

// ======================================================================= dialogs

@Composable
private fun PromotionDialog(moves: List<Move>, side: Side, onChoose: (Move?) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoose(null) },
        title = { Text("Promote to") },
        text = {
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                for (m in moves) {
                    PieceTile(m.promotion ?: Kind.QUEEN, side, if (moves.size > 4) 46.dp else 60.dp, Modifier.clickable { onChoose(m) })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onChoose(null) }) { Text("Cancel") } },
    )
}

/** A piece on a light square, so black pieces stay visible on the dark theme. */
@Composable
fun PieceTile(kind: Kind, side: Side, size: Dp, modifier: Modifier = Modifier) {
    Box(
        Modifier
            .size(size)
            .clip(corner(size * 0.2f))
            .background(LocalBoardColors.current.light)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) { PieceImage(kind, side, Modifier.size(size * 0.88f)) }
}

/** End of game: the result plus how everybody felt along the way. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportCard(game: GameState, onNewGame: () -> Unit, onUndo: (() -> Unit)?, onViewBoard: () -> Unit, onLookBack: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val result = game.result ?: return
    Surface(shape = corner(28.dp), color = scheme.surfaceContainerHigh) {
        Column(
            Modifier
                .background(Brush.radialGradient(listOf(scheme.tertiary.copy(alpha = 0.22f), Color.Transparent), radius = 800f))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val motion = LocalMotion.current
            val crown = remember { Animatable(if (motion.decorative) 0f else 1f) }
            LaunchedEffect(Unit) { crown.animateTo(1f, spring(0.42f, 220f)) }
            Text(
                if (result.winner != null) "👑" else "🤝", fontSize = 48.sp, lineHeight = 56.sp,
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.3f + 0.7f * crown.value; scaleY = scaleX
                    translationY = (crown.value - 1f) * 40.dp.toPx()
                    alpha = crown.value.coerceIn(0f, 1f)
                },
            )
            Text(
                result.winner?.let { "${game.playerName(it)} wins" } ?: "Draw",
                style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center,
            )
            Text(result.reason, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Text("THE EMOTIONAL REPORT", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = scheme.secondary)
            Spacer(Modifier.height(8.dp))
            for ((i, side) in listOf(Side.WHITE, Side.BLACK).withIndex()) {
                val captures = game.fallen.count { it.side == side.other && !it.despair }
                val despair = game.fallen.count { it.side == side && it.despair }
                val absolved = game.absolutions.count { it.side == side }
                val rolls = game.rolls.filter { it.side == side }
                Column(
                    Modifier
                        .arriving(i + 3)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(corner(16.dp))
                        .background(scheme.surfaceContainer)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SideDot(side, 14.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(game.playerName(side), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    val parts = buildList {
                        add("⚔️ $captures capture" + if (captures == 1) "" else "s")
                        if (game.mode == Mode.THREE_CHECK) add("⚡ ${game.checksBy(side)} checks")
                        if (absolved > 0) add(
                            when (game.mode) {
                                Mode.PLAGUE -> "💉 $absolved cured"
                                Mode.CLASSIC -> "✝️ $absolved forgiven"
                                else -> "✝️ $absolved absolved"
                            }
                        )
                        if (despair > 0) add(if (game.mode == Mode.PLAGUE) "☠️ $despair lost to plague" else "💧 $despair lost to despair")
                        val perks = game.board.filterNotNull().filter { it.side == side }.sumOf { it.perks.size }
                        if (perks > 0) add("⭐ $perks perks")
                    }
                    Text(parts.joinToString("   "), style = MaterialTheme.typography.bodyMedium)
                    if (rolls.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (r in rolls) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PieceTile(r.kind, r.side, 26.dp)
                                    Spacer(Modifier.width(4.dp))
                                    DieFace(r.roll, 22.dp)
                                    Spacer(Modifier.width(2.dp))
                                    Text(moodEmoji(Rules.moodForRoll(r.roll), game.mode), fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("New game", fontSize = 17.sp) }
            if (onLookBack != null) OutlinedButton(onClick = onLookBack, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp)) { Text("Look back at the game") }
            Row {
                if (onUndo != null) TextButton(onClick = onUndo) { Text("Undo last move") }
                TextButton(onClick = onViewBoard) { Text("View board") }
            }
        }
    }
}

/** Roguelike level-up: the capturing piece picks one of three perks. */
@Composable
fun PerkCard(game: GameState, suggested: Perk?, onPick: (Perk) -> Unit, onHint: () -> Unit, thinking: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val at = game.pendingPerk ?: return
    val p = game.board[at] ?: return
    Surface(
        shape = corner(28.dp),
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.border(1.dp, scheme.tertiary.copy(alpha = 0.7f), corner(28.dp)),
    ) {
        Column(
            Modifier
                .background(Brush.radialGradient(listOf(scheme.tertiary.copy(alpha = 0.22f), Color.Transparent), radius = 700f))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PieceTile(p.kind, p.side, 72.dp)
            Text("Level up!", style = MaterialTheme.typography.displaySmall, color = scheme.tertiary)
            Text(
                "${p.name} on ${Rules.squareName(at)} made a capture. Choose its new power:",
                textAlign = TextAlign.Center, color = scheme.onSurfaceVariant,
            )
            for ((i, perk) in game.perkOffer.withIndex()) {
                val best = perk == suggested
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onPick(perk) },
                    interactionSource = interaction,
                    shape = corner(18.dp),
                    color = scheme.surfaceContainer,
                    contentColor = scheme.onSurface,
                    border = BorderStroke(if (best) 2.dp else 1.dp, if (best) scheme.tertiary else scheme.outlineVariant),
                    modifier = Modifier.arriving(i + 2).fillMaxWidth().pressScale(interaction, 0.96f),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(perk.emoji, fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(perk.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(perk.text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (best) Text("💡", fontSize = 20.sp)
                    }
                }
            }
            if (game.hintsAllowed != 0 && game.hintsLeft(game.toMove) > 0 && suggested == null) {
                TextButton(onClick = onHint, enabled = !thinking) { Text(if (thinking) "Thinking…" else "💡 Which one should I pick?") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesSheet(mode: Mode, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("${mode.emoji} ${mode.title}", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (mode == Mode.STANDARD) "Normal chess. Make each move on the real board, then tap the piece and its destination here."
                else "Normal chess rules apply, with the changes below. Make each move on the real board, then tap the piece and its destination here.",
            )
            HorizontalDivider()
            ModeRules(mode)
            HorizontalDivider()
            Text("Other modes", style = MaterialTheme.typography.titleMedium)
            for (m in Mode.entries.filter { it != mode }) {
                Text("${m.emoji} ${m.title} – ${m.tagline}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (mode == Mode.EMOTIONAL || mode == Mode.CLASSIC) {
                Text(
                    "Remorse rules follow nabous.dev (classic) and remorsechess.com (dice). House rule: a bishop can heal itself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ModeRules(mode: Mode) {
    when (mode) {
        Mode.STANDARD -> {
            Bullet("👑 Checkmate wins. Stalemate, threefold repetition, the 50-move rule and bare kings are draws.")
            Bullet("💡 Stuck? The hint button suggests a move (if hints are on).")
        }
        Mode.CHESS960 -> {
            Bullet("The back rank is shuffled: bishops on opposite colours, the king somewhere between the rooks. Black mirrors White. Set up your board as the app shows.")
            Bullet("Castling ends with the king on g1/c1 and the rook on f1/d1 (g8/c8 and f8/d8 for Black). The squares in between must be empty and the king may not pass through check.")
            Bullet("To castle here, tap the king, then the rook.")
        }
        Mode.KING_OF_THE_HILL -> {
            Bullet("⛰️ Move your king onto d4, e4, d5 or e5 (marked in gold) and you win at once.")
            Bullet("Checkmate still wins too.")
        }
        Mode.THREE_CHECK -> {
            Bullet("⚡ The third check you give wins the game. The player bars count them.")
            Bullet("Checkmate still wins too.")
        }
        Mode.ATOMIC -> {
            Bullet("💥 A capture explodes: the capturing piece, the captured piece and every piece on the 8 squares around them leave the board – except pawns, which only go if they capture or are captured.")
            Bullet("Kings cannot capture.")
            Bullet("Blowing up the enemy king wins. A move that would blow up your own king is illegal.")
            Bullet("While the two kings touch, neither of them can be in check.")
        }
        Mode.ANTICHESS -> {
            Bullet("🙃 If you can capture, you must (you choose which capture).")
            Bullet("There is no check. The king is an ordinary piece and can be captured; pawns may promote to a king. No castling.")
            Bullet("Win by losing all your pieces, or by having no legal move.")
        }
        Mode.RACING_KINGS -> {
            Bullet("🏁 No pawns. All pieces start on the first two ranks as shown; no castling.")
            Bullet("Giving check is not allowed, and neither is moving into check.")
            Bullet("The first king on the 8th rank (marked in gold) wins. If White gets there first and Black can reach it on the very next move, it is a draw.")
        }
        Mode.EMOTIONAL -> {
            Text("The first time a piece captures, roll one die. Each piece rolls only once, ever.")
            DieRule(listOf(1), Mood.DEVASTATED, "Frozen and gives no check. Unless absolved, it leaves the board at the end of its owner's third following turn (the badge counts down). A despairing king loses the game, and so does a departure that exposes your own king.")
            DieRule(listOf(2, 3), Mood.GUILTY, "Moves normally but cannot capture or give check until absolved.")
            DieRule(listOf(4, 5), Mood.UNAFFECTED, "Nothing happens.")
            DieRule(listOf(6), Mood.PSYCHOPATH, "Permanent. Every later capture earns one mandatory extra move with the same piece. A capture made on that extra move earns nothing more. If the extra move can take the enemy king, it wins.")
            Bullet("✝️ Absolution takes your whole turn: a friendly bishop (not devastated) on one of the 8 squares around a guilt-ridden or devastated piece absolves it. A guilt-ridden or devastated bishop can absolve itself. Tap the piece, then Absolve. Not allowed while in check or during a bonus move.")
            Bullet("👑 Win by checkmate, by a psychopath taking the king, or by a despairing king. Draws: stalemate, threefold repetition, 50-move rule, or only kings left.")
        }
        Mode.CLASSIC -> {
            Bullet("😔 A piece that captures becomes remorseful.")
            Bullet("A remorseful piece can move and block, but cannot capture – so it gives no check. A king may walk onto squares it only 'attacks'.")
            Bullet("A friendly bishop that moves onto one of the 8 squares around it forgives it. The piece walking up to a bishop does not count.")
            Bullet("A remorseful bishop can forgive itself; that takes its whole turn. Tap it, then Forgive.")
            Bullet("Promotion keeps the remorse.")
        }
        Mode.PLAGUE -> {
            Bullet("🤢 A piece that captures catches the plague from its victim. The badge counts down its owner's turns.")
            Bullet("🦠 When an infected piece moves, every healthy piece next to its new square catches it too – friend or foe.")
            Bullet("☠️ An infected piece dies at the end of its owner's ${Rules.INCUBATION_TURNS}th turn after catching it. If that is the king, its owner loses.")
            Bullet("💉 A bishop next to an infected friend can spend the turn curing it. Cured pieces are immune (💪) for good. Not allowed while in check.")
            Bullet("Bishops are doctors and never fall ill.")
        }
        Mode.ROGUELIKE -> {
            Bullet("⭐ When a piece other than the king captures, it levels up: pick one of three perks.")
            for (perk in Perk.entries) Bullet("${perk.emoji} ${perk.label}: ${perk.text}")
            Bullet("Perks stack, survive promotion, and count for check: a rook that can leap gives check like a knight.")
            Bullet("The app remembers every perk for you. Tap a piece to see its perks.")
        }
    }
}

@Composable
private fun DieRule(faces: List<Int>, mood: Mood, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Row(Modifier.width(64.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (f in faces) DieFace(f, 28.dp)
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                "${moodEmoji(mood, Mode.EMOTIONAL)} ${Rules.moodLabel(mood, Mode.EMOTIONAL)}",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = moodColor(mood)!!,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row {
        Text("•  ")
        Text(text)
    }
}
