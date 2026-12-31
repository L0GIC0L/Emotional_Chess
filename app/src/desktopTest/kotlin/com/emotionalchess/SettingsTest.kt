package com.emotionalchess

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.emotionalchess.engine.GameState
import com.emotionalchess.ui.Clock
import com.emotionalchess.ui.App
import com.emotionalchess.ui.AppColors
import com.emotionalchess.ui.EmotionalChessTheme
import com.emotionalchess.ui.GameStore
import com.emotionalchess.ui.GameViewModel
import com.emotionalchess.ui.LinkSave
import com.emotionalchess.ui.LookModel
import com.emotionalchess.ui.SaveData
import com.emotionalchess.ui.TextStorage
import com.emotionalchess.ui.ThemeMode
import com.emotionalchess.ui.UiPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class MemoryStorage(var text: String? = null) : TextStorage {
    override fun read() = text
    override fun write(text: String) { this.text = text }
}

internal fun testLook(prefs: UiPrefs, storage: MemoryStorage = MemoryStorage()): LookModel {
    storage.text = Json.encodeToString(UiPrefs.serializer(), prefs)
    return LookModel(storage, Dispatchers.Unconfined)
}

/** Taps through the settings as a player would. */
class SettingsTest {
    @get:Rule val rule = createComposeRule()

    private val storage = MemoryStorage()
    // Nothing that loops forever, or the test would wait for it.
    private val look = testLook(UiPrefs(reduceMotion = true), storage)
    private val game = GameViewModel(
        object : GameStore {
            override fun load(): SaveData? = null
            override fun save(game: GameState?, undo: List<GameState>, flipped: Boolean, link: LinkSave?, clock: Clock?) = Unit
        },
        uiContext = Dispatchers.Unconfined,
    )

    private fun open() = rule.setContent { EmotionalChessTheme(look.prefs) { App(game, look) } }

    @Test fun candlelightIsAChoice() {
        open()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Look").performClick()
        rule.onNodeWithText("Material You").assertIsSelected()
        rule.onNodeWithText("Candlelight").performClick()
        assertEquals(AppColors.CANDLELIGHT, look.prefs.colors)
        assertEquals(AppColors.CANDLELIGHT, LookModel(storage).prefs.colors)
        // It is always dark, so the theme can not be chosen.
        rule.onNodeWithText("Light").performScrollTo().performClick()
        assertEquals(ThemeMode.SYSTEM, look.prefs.theme)
        rule.onNodeWithText("Material You").performScrollTo().performClick()
        rule.onNodeWithText("Light").performScrollTo().performClick()
        assertEquals(ThemeMode.LIGHT, look.prefs.theme)
    }

    @Test fun searchFindsASettingOnAnyPage() {
        open()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Search settings").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("reduce")
        rule.onNodeWithText("Reduce motion").performClick()
        assertEquals(false, look.prefs.reduceMotion)
    }

    @Test fun resetAsksFirst() {
        look.change { copy(colors = AppColors.CANDLELIGHT) }
        open()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("About and reset").performClick()
        rule.onNodeWithText("Reset settings").performClick()
        assertEquals(AppColors.CANDLELIGHT, look.prefs.colors)
        rule.mainClock.autoAdvance = false // the default look has loops
        rule.onNodeWithText("Reset").performClick()
        assertEquals(UiPrefs(), look.prefs)
    }

    /** What was typed for a new game must survive a visit to Settings, but not the game itself. */
    @Test fun settingsKeepTheNewGame() {
        open()
        rule.onNode(hasSetTextAction() and hasText("White", substring = true)).performScrollTo().performTextReplacement("Ada")
        rule.onNodeWithContentDescription("Settings").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Ada").performScrollTo().assertIsDisplayed()
        assertEquals(1, rule.onAllNodesWithText("Ada").fetchSemanticsNodes().size)
    }
}
