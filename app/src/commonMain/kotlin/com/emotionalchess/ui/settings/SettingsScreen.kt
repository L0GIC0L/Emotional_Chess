package com.emotionalchess.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.emotionalchess.ui.AppIcons
import com.emotionalchess.ui.BackHandler
import com.emotionalchess.ui.LocalMotion
import com.emotionalchess.ui.ShapeBadge
import com.emotionalchess.ui.Stack
import com.emotionalchess.ui.UiPrefs
import com.emotionalchess.ui.arriving
import com.emotionalchess.ui.corner
import com.emotionalchess.ui.pressScale
import com.emotionalchess.ui.stackShape
import com.emotionalchess.ui.tint

/** Settings: the list of its pages, one of them, or a search through every setting. */
@Composable
fun SettingsScreen(prefs: UiPrefs, change: (UiPrefs.() -> UiPrefs) -> Unit, onClose: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    // Null while the search is closed.
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var about by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val pages = settingsPages(prefs, SettingsActions(change, reset = { asking = true }, about = { about = true }))
    val back = { if (open != null) open = null else if (query != null) query = null else onClose() }
    BackHandler(onBack = back)
    val motion = LocalMotion.current
    AnimatedContent(
        pages.indexOfFirst { it.id == open },
        transitionSpec = {
            val side = if (targetState > initialState) 1 else -1
            (slideInHorizontally(motion.normal()) { side * it / 3 } + fadeIn(motion.fade())) togetherWith
                (slideOutHorizontally(motion.normal()) { -side * it / 3 } + fadeOut(motion.fade())) using SizeTransform(clip = false)
        },
        label = "page",
    ) { at ->
        val page = pages.getOrNull(at)
        if (page == null) PageList(pages, query, { query = it }, back) { open = it } else SettingsPageScreen(page, back)
    }
    if (about) AboutDialog { about = false }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        icon = { Icon(AppIcons.Reset, contentDescription = null) },
        title = { Text("Reset settings?") },
        text = { Text("Puts every setting back to its default. Your game stays.") },
        confirmButton = { TextButton({ change { UiPrefs() }; asking = false }) { Text("Reset") } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel") } },
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val links = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emotional Chess") },
        text = { Text("A companion for a real board and a real friend: plain chess, its best known variants, and modes where the pieces have feelings, diseases and powers.") },
        confirmButton = { TextButton(onDismiss) { Text("Close") } },
        dismissButton = { TextButton({ runCatching { links.openUri("https://github.com/L0GIC0L/Emotional_Chess") } }) { Text("Source code") } },
    )
}

/** A screen with a back arrow and a large title that shrinks into the bar as the page scrolls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints {
        // A phone held sideways has no height to spare for a large title.
        val large = maxHeight >= 600.dp
        val behavior = if (large) TopAppBarDefaults.exitUntilCollapsedScrollBehavior() else TopAppBarDefaults.pinnedScrollBehavior()
        val back = @Composable { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
        val colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        Scaffold(
            modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (large) MediumTopAppBar(title = { Text(title) }, navigationIcon = back, scrollBehavior = behavior, colors = colors)
                else TopAppBar(title = { Text(title) }, navigationIcon = back, scrollBehavior = behavior, colors = colors)
            },
        ) { padding -> Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) { content() } }
    }
}

/** The scrolling column a page's cards sit in, no wider than is good to read. */
@Composable
private fun PageColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

@Composable
private fun PageList(pages: List<SettingPage>, query: String?, onQuery: (String?) -> Unit, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val motion = LocalMotion.current
    AnimatedContent(query != null, transitionSpec = { fadeIn(motion.fade()) togetherWith fadeOut(motion.fade()) }, label = "settings") { searching ->
        if (searching) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), horizontalAlignment = Alignment.CenterHorizontally) {
                SearchField(query.orEmpty(), onChange = onQuery, onClose = { onQuery(null) })
                FoundSettings(pages, query.orEmpty(), Modifier.weight(1f))
            }
        } else {
            PageScaffold("Settings", onBack) {
                PageColumn {
                    SearchPill { onQuery("") }
                    Stack(pages) { i, page -> PageRow(page, i, pages.size, Modifier.arriving(i)) { onOpen(page.id) } }
                }
            }
        }
    }
}

/** Looks like a search field and opens the search. */
@Composable
private fun SearchPill(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = corner(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().pressScale(interaction, 0.97f),
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, contentDescription = null)
            Spacer(Modifier.width(14.dp))
            Text("Search settings", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        }
    }
}

/** Takes the keyboard as soon as it opens. */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        query, onChange,
        placeholder = { Text("Search settings") },
        leadingIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search") } },
        trailingIcon = if (query.isEmpty()) null else ({ IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, contentDescription = "Clear search") } }),
        singleLine = true,
        shape = corner(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(16.dp).focusRequester(focus),
    )
}

/** One page of Settings. On a phone its preview stays put while the settings scroll below it, on a wide screen it stands beside them. */
@Composable
private fun SettingsPageScreen(page: SettingPage, onBack: () -> Unit) {
    PageScaffold(page.title, onBack) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val preview = page.preview
            when {
                preview != null && maxWidth >= 700.dp -> Row(Modifier.widthIn(max = 1100.dp)) {
                    Box(Modifier.weight(0.42f).verticalScroll(rememberScrollState()).padding(start = 16.dp, bottom = 16.dp)) { preview() }
                    PageRows(page, Modifier.weight(0.58f))
                }
                preview != null && maxHeight >= 480.dp -> Column {
                    Box(Modifier.widthIn(max = 720.dp).padding(horizontal = 16.dp).padding(bottom = 4.dp).align(Alignment.CenterHorizontally)) { preview() }
                    PageRows(page, Modifier.weight(1f))
                }
                else -> PageRows(page, Modifier, preview)
            }
        }
    }
}

@Composable
private fun PageRows(page: SettingPage, modifier: Modifier, first: (@Composable () -> Unit)? = null) {
    CompositionLocalProvider(LocalPageTint provides tint(page.turn)) {
        PageColumn(modifier) {
            first?.invoke()
            page.groups.forEachIndexed { i, group ->
                Column(Modifier.arriving(i)) {
                    if (group.title != null) GroupTitle(group.title)
                    SettingStack(group.rows)
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp))
}

@Composable
private fun SettingStack(rows: List<SettingRow>) = Stack(rows) { i, row ->
    Surface(shape = stackShape(i, rows.size), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) { row.content() }
}

/** A page in the list: its badge changes shape while it is pressed. */
@Composable
private fun PageRow(page: SettingPage, index: Int, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val colors = tint(page.turn)
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = stackShape(index, count, pressed),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 84.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(page.icon, colors.strong, colors.onStrong, size = 54.dp, active = pressed, petals = if (index % 2 == 0) 9 else 7)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(page.title, style = MaterialTheme.typography.titleLarge)
                Text(page.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Every setting whose name or description has all the words of [query], ready to change on the spot. */
@Composable
private fun FoundSettings(pages: List<SettingPage>, query: String, modifier: Modifier) {
    val found = findSettings(pages, query)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (query.isNotBlank() && found.isEmpty()) {
            Text("Nothing matches \"${query.trim()}\"", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 56.dp, start = 24.dp, end = 24.dp))
        }
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(found, key = { it.first.id }) { (page, rows) ->
                CompositionLocalProvider(LocalPageTint provides tint(page.turn)) {
                    Column(Modifier.animateItem()) {
                        GroupTitle(page.title)
                        SettingStack(rows)
                    }
                }
            }
        }
    }
}

internal fun findSettings(pages: List<SettingPage>, query: String): List<Pair<SettingPage, List<SettingRow>>> {
    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return pages.map { page ->
        page to page.groups.flatMap { it.rows }.filter { row ->
            // American and British spellings of color both find it.
            val text = "${row.title} ${row.words} ${page.title}".lowercase().let { "$it ${it.replace("color", "colour")}" }
            words.all { it in text }
        }
    }.filter { it.second.isNotEmpty() }
}
