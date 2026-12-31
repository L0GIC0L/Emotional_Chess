package com.emotionalchess

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.emotionalchess.net.NearbyPeerLink
import com.emotionalchess.ui.App
import com.emotionalchess.ui.EmotionalChessTheme
import com.emotionalchess.ui.FileStorage
import com.emotionalchess.ui.GameViewModel
import com.emotionalchess.record.GameBook
import com.emotionalchess.ui.JsonGameStore
import com.emotionalchess.ui.LocalDark
import com.emotionalchess.ui.LookModel
import java.io.File

/** Keeps the game alive across rotations and folding. */
class GameHolder(context: Context) : ViewModel() {
    val game = GameViewModel(
        JsonGameStore(FileStorage(File(context.filesDir, "game.json"))),
        linkFactory = { NearbyPeerLink(context) },
        book = GameBook(FileStorage(File(context.filesDir, "games.json"))),
    )

    val look = LookModel(FileStorage(File(context.filesDir, "look.json")))

    override fun onCleared() = game.close()
}

class MainActivity : ComponentActivity() {
    private var game: GameViewModel? = null

    /** Nobody loses on time while the app is out of sight. Turning the phone is not that. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) game?.pauseClock()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Keep the screen awake while the phone sits next to the board.
            val view = LocalView.current
            DisposableEffect(view) {
                view.keepScreenOn = true
                onDispose { view.keepScreenOn = false }
            }
            val holder: GameHolder = viewModel { GameHolder(applicationContext) }
            SideEffect { game = holder.game }
            EmotionalChessTheme(holder.look.prefs) {
                // Android picks the color of the icons in its bars by its own theme, which is not always the app's.
                val dark = LocalDark.current
                LaunchedEffect(dark) {
                    val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(bars, bars)
                }
                App(holder.game, holder.look)
            }
        }
    }
}
