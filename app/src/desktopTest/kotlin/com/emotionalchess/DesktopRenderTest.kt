package com.emotionalchess

import com.emotionalchess.engine.Level
import com.emotionalchess.engine.Rival
import com.emotionalchess.record.Book
import com.emotionalchess.record.GameBook
import com.emotionalchess.record.Score
import com.emotionalchess.ui.LookModel
import com.emotionalchess.ui.NumbersScreen
import com.emotionalchess.ui.TextStorage
import androidx.compose.runtime.Composable
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.jetbrains.skia.Image
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.emotionalchess.engine.GameState
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.Rules
import com.emotionalchess.engine.Side
import com.emotionalchess.ui.Clock
import com.emotionalchess.ui.Pace
import com.emotionalchess.ui.App
import com.emotionalchess.ui.AppColors
import com.emotionalchess.ui.EmotionalChessTheme
import com.emotionalchess.ui.GameStore
import com.emotionalchess.ui.GameViewModel
import com.emotionalchess.ui.LinkSave
import com.emotionalchess.ui.SaveData
import com.emotionalchess.ui.ThemeMode
import com.emotionalchess.ui.UiPrefs
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Renders the desktop app off-screen, as a smoke test and for the README. */
class DesktopRenderTest {
    private fun sq(name: String) = Rules.sq(name[0] - 'a', name[1] - '1')

    private fun vm(game: GameState?) = GameViewModel(
        object : GameStore {
            override fun load() = SaveData(game = game)
            override fun save(game: GameState?, undo: List<GameState>, flipped: Boolean, link: LinkSave?, clock: Clock?) = Unit
        },
        uiContext = Dispatchers.Unconfined,
        // Another thread must not change the game while a picture is drawn.
        clockRuns = false,
    )

    /**
     * Keeps everything a scene does on the thread of the test. By default a delay in the interface ends on another one,
     * and once in a while the two waited for each other for good.
     */
    private class OneThread : CoroutineDispatcher() {
        private val waiting = ConcurrentLinkedQueue<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { waiting.add(block) }
        fun run() { while (true) (waiting.poll() ?: return).run() }
    }

    private class Stage(width: Int, height: Int, content: @Composable () -> Unit) {
        private val thread = OneThread()
        private val scene = ImageComposeScene(width, height, Density(1f), coroutineContext = thread, content = content)
        fun render(at: Long): Image { thread.run(); return scene.render(at).also { thread.run() } }
        fun close() = scene.close()
    }

    private fun shot(name: String, width: Int, height: Int, game: GameViewModel, prefs: UiPrefs = UiPrefs(theme = ThemeMode.LIGHT), content: @androidx.compose.runtime.Composable (LookModel) -> Unit = { App(game, it) }) {
        val look = testLook(prefs)
        val scene = Stage(width, height) { EmotionalChessTheme(look.prefs) { content(look) } }
        // A few frames so animations and fonts settle.
        var image = scene.render(0)
        for (t in 1..20) image = scene.render(t * 50_000_000L)
        val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/desktop-shots").mkdirs()
        File("build/desktop-shots/$name.png").writeBytes(png)
        scene.close()
        assertTrue(png.size > 10_000)
    }

    private fun midGame(): GameState {
        var g = Rules.newGame(Mode.EMOTIONAL, "Ada", "Grace", seed = 1)
        for ((f, t) in listOf("e2" to "e4", "d7" to "d5", "e4" to "d5")) {
            g = Rules.play(g, Rules.legalMovesFrom(g, sq(f)).first { it.to == sq(t) })
        }
        g = Rules.applyRoll(g, 6)
        for ((f, t) in listOf("g8" to "f6", "b1" to "c3")) {
            g = Rules.play(g, Rules.legalMovesFrom(g, sq(f)).first { it.to == sq(t) })
        }
        return g
    }

    @Test fun newGame() = shot("new-game", 1180, 1500, vm(null))

    /** Ada thinks, and Grace has little time left. */
    private fun timed() = vm(null).also {
        it.newGame(Mode.STANDARD, "Ada", "Grace", pace = Pace.QUICK)
        it.onSquareTapped(sq("e2")); it.onSquareTapped(sq("e4"))
        it.tick(286_000)
        it.onSquareTapped(sq("e7")); it.onSquareTapped(sq("e5"))
    }

    @Test fun timedGame() = shot("game-clock", 1180, 820, timed())

    @Test fun timedGameOnAPhone() = shot("game-clock-phone", 412, 900, timed(), UiPrefs(theme = ThemeMode.DARK))

    @Test fun wideGame() = shot("game-wide", 1180, 820, vm(midGame()).also { it.onSquareTapped(sq("d5")) })

    @Test fun wideGameDark() = shot("game-wide-dark", 1180, 820, vm(midGame()).also { it.onSquareTapped(sq("d5")) }, UiPrefs(theme = ThemeMode.DARK))

    @Test fun wideGameCandlelight() = shot("game-wide-candlelight", 1180, 820, vm(midGame()).also { it.onSquareTapped(sq("d5")) }, UiPrefs(colors = AppColors.CANDLELIGHT))

    /** With everything moving: a knight that was just chosen, its moves still springing out, and then at rest. */
    @Test fun chosenPiece() {
        val game = vm(midGame())
        val look = testLook(UiPrefs(theme = ThemeMode.LIGHT))
        val scene = Stage(1180, 820) { EmotionalChessTheme(look.prefs) { App(game, look) } }
        var now = 0L
        fun run(millis: Int) { repeat(millis / 10) { now += 10_000_000L; scene.render(now) } }
        fun picture(name: String) = scene.render(now).encodeToData(EncodedImageFormat.PNG)!!.bytes.also { File("build/desktop-shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(it) }
        run(1000)
        game.onSquareTapped(sq("f6"))
        run(90)
        val early = picture("chosen-early")
        run(1000)
        val rest = picture("chosen")
        scene.close()
        assertTrue(!early.contentEquals(rest))
    }

    @Test fun narrowGame() = shot("game-narrow", 440, 900, vm(midGame()))

    /** Two games that ended, the second of them open to look through. */
    private fun ended() = vm(null).also { vm ->
        fun play(moves: String) = moves.split(" ").forEach { vm.onSquareTapped(sq(it.take(2))); vm.onSquareTapped(sq(it.drop(2))) }
        vm.newGame(Mode.EMOTIONAL, "Ada", "Grace")
        play("e2e4 d7d5 e4d5"); vm.roll(3); vm.dismissRoll(); play("d8d5"); vm.roll(6); vm.dismissRoll(); vm.resign(Side.WHITE)
        vm.newGame(Mode.STANDARD, "Ada", "Grace")
        play("e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7")
    }

    @Test fun report() = shot("report", 412, 900, ended())

    @Test fun lookingBack() = shot("review-phone", 412, 900, ended().also { it.lookBack(); it.lookAt(5) })

    @Test fun lookingBackWide() = shot("review-wide", 1180, 820, ended().also { it.lookBack(); it.lookAt(5) }, UiPrefs(theme = ThemeMode.DARK))

    @Test fun lastGames() = shot("last-games", 1180, 1700, ended().also { it.closeGame() })

    /** A year of games between friends and against the computer. */
    private fun counted(): GameViewModel {
        val random = kotlin.random.Random(5)
        val scores = List(64) { i ->
            val computer = i % 4 == 0
            val mode = listOf(Mode.EMOTIONAL, Mode.STANDARD, Mode.EMOTIONAL, Mode.PLAGUE, Mode.ATOMIC)[random.nextInt(5)]
            Score(
                mode, "Ada", if (computer) "Computer" else listOf("Grace", "Linus")[random.nextInt(2)], listOf(Side.WHITE, Side.BLACK, Side.WHITE, null)[random.nextInt(4)],
                random.nextInt(20, 120), i + 1L, if (computer) Rival(Side.BLACK, Level.FAIR) else null, random.nextInt(4, 24), if (mode == Mode.EMOTIONAL) random.nextInt(4) else 0, random.nextInt(3),
                if (mode == Mode.EMOTIONAL) List(6) { random.nextInt(4) } else emptyList(),
            )
        }
        val text = kotlinx.serialization.json.Json.encodeToString(Book.serializer(), Book(scores = scores))
        val storage = object : TextStorage { override fun read() = text; override fun write(text: String) = Unit }
        return GameViewModel(object : GameStore {
            override fun load(): SaveData? = null
            override fun save(game: GameState?, undo: List<GameState>, flipped: Boolean, link: LinkSave?, clock: Clock?) = Unit
        }, book = GameBook(storage))
    }

    @Test fun numbers() = counted().let { vm -> shot("numbers", 412, 1500, vm) { NumbersScreen(vm) {} } }

    @Test fun numbersDark() = counted().let { vm -> shot("numbers-dark", 1180, 1400, vm, UiPrefs(theme = ThemeMode.DARK)) { NumbersScreen(vm) {} } }
}
