package com.emotionalchess.ui

import com.emotionalchess.engine.Engine
import com.emotionalchess.engine.GameResult
import com.emotionalchess.engine.GameState
import com.emotionalchess.engine.Kind
import com.emotionalchess.engine.Level
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.Mood
import com.emotionalchess.engine.Piece
import com.emotionalchess.engine.Rival
import com.emotionalchess.engine.Rules
import com.emotionalchess.engine.Side
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class GameViewModelTest {
    private fun sq(name: String) = Rules.sq(name[0] - 'a', name[1] - '1')

    private class MemoryStore(var data: SaveData? = null) : GameStore {
        override fun load() = data
        override fun save(game: GameState?, undo: List<GameState>, flipped: Boolean, link: LinkSave?, clock: Clock?) {
            data = SaveData(game, undo = undo, flipped = flipped, link = link, clock = clock)
        }
    }

    private fun GameViewModel.tap(from: String, to: String) {
        onSquareTapped(sq(from))
        onSquareTapped(sq(to))
    }

    @Test
    fun tapPieceThenSquareMoves() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.EMOTIONAL, "Ada", "Grace")
        vm.tap("e2", "e4")
        val g = vm.game!!
        assertNotNull(g.board[sq("e4")])
        assertEquals(Side.BLACK, g.toMove)
        assertEquals(FeedbackKind.MOVE, vm.feedback?.kind)
        assertTrue(vm.canUndo)
    }

    @Test
    fun captureRollRevealAndUndo() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.EMOTIONAL, "", "")
        vm.tap("e2", "e4"); vm.tap("d7", "d5"); vm.tap("e4", "d5")
        assertEquals(sq("d5"), vm.game!!.pendingRoll)
        assertEquals(FeedbackKind.CAPTURE, vm.feedback?.kind)

        vm.roll(6)
        val reveal = vm.rollReveal!!
        assertEquals(Mood.PSYCHOPATH, reveal.mood)
        assertFalse("a typed-in roll is revealed without the tumble", reveal.animated)
        assertNull(vm.game!!.pendingRoll)
        assertEquals(Mood.PSYCHOPATH, vm.game!!.board[sq("d5")]!!.mood)

        vm.dismissRoll()
        assertNull(vm.rollReveal)

        vm.undo()
        assertEquals("undo goes back to the pending roll", sq("d5"), vm.game!!.pendingRoll)
    }

    @Test
    fun appRollIsAnimated() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.EMOTIONAL, "", "")
        vm.tap("e2", "e4"); vm.tap("d7", "d5"); vm.tap("e4", "d5")
        vm.roll(null)
        assertTrue(vm.rollReveal!!.animated)
        assertTrue(vm.rollReveal!!.roll in 1..6)
    }

    @Test
    fun fileStoreRoundTripKeepsUndoHistory() {
        val dir = Files.createTempDirectory("ec").toFile()
        val file = File(dir, "game.json")
        val vm = GameViewModel(JsonGameStore(FileStorage(file)), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.CLASSIC, "Ada", "Grace")
        val initial = vm.game!!
        vm.tap("e2", "e4"); vm.tap("d7", "d5"); vm.tap("e4", "d5")
        vm.flip()

        // Saves happen in the background; wait for the last one to land.
        val expected = vm.game!!
        val deadline = System.currentTimeMillis() + 5000
        var restored: GameViewModel
        do {
            Thread.sleep(50)
            restored = GameViewModel(JsonGameStore(FileStorage(file)), uiContext = Dispatchers.Unconfined)
        } while ((restored.game != expected || !restored.flipped) && System.currentTimeMillis() < deadline)

        assertEquals(expected, restored.game)
        assertTrue(restored.flipped)
        restored.undo(); restored.undo(); restored.undo()
        assertEquals(initial, restored.game)
        assertFalse(restored.canUndo)
        dir.deleteRecursively()
    }

    @Test
    fun oldSaveFormatStillLoads() {
        val dir = Files.createTempDirectory("ec").toFile()
        val file = File(dir, "game.json")
        val start = Rules.newGame(Mode.EMOTIONAL)
        val next = Rules.play(start, Rules.legalMovesFrom(start, sq("e2")).first { it.to == sq("e4") })
        file.writeText(Json.encodeToString(SaveData.serializer(), SaveData(game = next, undo = listOf(start))))
        val vm = GameViewModel(JsonGameStore(FileStorage(file)), uiContext = Dispatchers.Unconfined)
        assertEquals(next, vm.game)
        vm.undo()
        assertEquals(start, vm.game)
        dir.deleteRecursively()
    }

    private fun GameViewModel.awaitHint() {
        val deadline = System.currentTimeMillis() + 10_000
        while (thinking && System.currentTimeMillis() < deadline) Thread.sleep(10)
    }

    @Test
    fun hintsAreFoundAndCounted() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.STANDARD, "", "", hints = 1)
        vm.requestHint()
        vm.awaitHint()
        assertNotNull(vm.hint)
        assertEquals(1, vm.game!!.whiteHints)
        assertEquals(0, vm.game!!.hintsLeft(Side.WHITE))

        vm.requestHint() // none left
        assertFalse(vm.thinking)

        val m = (vm.hint!!.action as com.emotionalchess.engine.Action.Play).move
        vm.onSquareTapped(m.from); vm.onSquareTapped(m.to)
        assertNull("a move clears the hint", vm.hint)
        assertEquals(Side.BLACK, vm.game!!.toMove)
    }

    @Test
    fun hintsOffMeansNoHints() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.STANDARD, "", "", hints = 0)
        vm.requestHint()
        assertFalse(vm.thinking)
        assertNull(vm.hint)
    }

    @Test
    fun chess960CastlesByTappingTheRook() {
        val board = MutableList<com.emotionalchess.engine.Piece?>(64) { null }
        board[sq("g1")] = com.emotionalchess.engine.Piece(Side.WHITE, com.emotionalchess.engine.Kind.KING, id = 1)
        board[sq("h1")] = com.emotionalchess.engine.Piece(Side.WHITE, com.emotionalchess.engine.Kind.ROOK, id = 2)
        board[sq("g8")] = com.emotionalchess.engine.Piece(Side.BLACK, com.emotionalchess.engine.Kind.KING, id = 3)
        val vm = GameViewModel(MemoryStore(SaveData(game = GameState(Mode.CHESS960, board = board))), uiContext = Dispatchers.Unconfined)
        vm.tap("g1", "h1")
        assertEquals(com.emotionalchess.engine.Kind.ROOK, vm.game!!.board[sq("f1")]?.kind)
        assertEquals(com.emotionalchess.engine.Kind.KING, vm.game!!.board[sq("g1")]?.kind)
    }

    @Test
    fun roguelikePerkPick() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined)
        vm.newGame(Mode.ROGUELIKE, "", "")
        vm.tap("e2", "e4"); vm.tap("d7", "d5"); vm.tap("e4", "d5")
        val offer = vm.game!!.perkOffer
        assertEquals(3, offer.size)
        vm.choosePerk(offer[1])
        assertEquals(listOf(offer[1]), vm.game!!.board[sq("d5")]!!.perks)
        assertNull(vm.game!!.pendingPerk)
    }

    /** Waits for the computer, which thinks on another thread. */
    private fun GameViewModel.await(what: String, done: (GameState) -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!done(game!!)) { assertTrue("the computer did not $what", System.currentTimeMillis() < end); Thread.sleep(10) }
    }

    private fun against(store: GameStore = MemoryStore()) = GameViewModel(store, uiContext = Dispatchers.Unconfined, rivalPauseMs = 0)

    @Test
    fun theComputerAnswersAndUndoGoesBackToThePlayer() {
        val vm = against()
        vm.newGameAgainst(Mode.STANDARD, "Ada", Side.WHITE, Level.GENTLE)
        assertEquals(GameViewModel.COMPUTER, vm.game!!.blackName)
        assertFalse(vm.flipped)
        vm.tap("e2", "e4")
        vm.await("answer") { it.toMove == Side.WHITE && it.fullmove == 2 }
        assertNotNull(vm.rivalMove)
        vm.undo()
        assertEquals("the player's own move is taken back too", 1, vm.game!!.fullmove)
        assertEquals(Side.WHITE, vm.game!!.toMove)
        assertNull(vm.rivalMove)
    }

    @Test
    fun theComputerBeginsAsWhiteAndItsPiecesCannotBeMoved() {
        val vm = GameViewModel(MemoryStore(), uiContext = Dispatchers.Unconfined, rivalPauseMs = 600)
        vm.newGameAgainst(Mode.STANDARD, "", Side.BLACK, Level.GENTLE)
        assertTrue("Black sits below", vm.flipped)
        vm.tap("e2", "e4")
        assertEquals("only the computer moves White", 0, vm.game!!.log.size)
        vm.await("begin") { it.toMove == Side.BLACK }
        vm.resign(Side.WHITE); vm.agreeDraw()
        assertNull("the computer neither resigns nor agrees by the player's hand", vm.game!!.result)
        vm.resign(Side.BLACK)
        assertEquals(Side.WHITE, vm.game!!.result!!.winner)
    }

    @Test
    fun theComputerGoesOnAfterTheAppWasClosed() {
        val g = Rules.newGame(Mode.STANDARD, "Ada", "Computer").copy(rival = Rival(Side.WHITE, Level.FAIR))
        val vm = against(MemoryStore(SaveData(game = g)))
        vm.await("go on") { it.toMove == Side.BLACK }
    }

    /** Every mode, with dice and perks: the computer plays itself out of nothing the rules do not allow. */
    @Test
    fun theComputerKnowsEveryMode() {
        for (mode in Mode.entries) {
            val vm = against()
            vm.newGameAgainst(mode, "", Side.WHITE, Level.GENTLE)
            repeat(12) {
                vm.await("finish its turn in $mode") { it.result != null || !it.rivalToAct || vm.rollReveal != null }
                if (vm.rollReveal != null) { vm.dismissRoll(); return@repeat }
                val g = vm.game!!
                when {
                    g.result != null -> return@repeat
                    g.pendingRoll != null -> { vm.roll(4); vm.dismissRoll() }
                    g.pendingPerk != null -> vm.choosePerk(g.perkOffer.first())
                    else -> { val m = Rules.allLegalMoves(g).let { all -> all.firstOrNull { Rules.isCapture(g, it) } ?: all.first() }; vm.onSquareTapped(m.from); vm.onSquareTapped(m.rookFrom ?: m.to); vm.choosePromotion(vm.promotionChoices?.first()) }
                }
            }
            vm.close()
        }
    }

    @Test
    fun gentleVariesItsMoves() {
        var g = Rules.newGame(Mode.STANDARD, seed = 1)
        for ((f, t) in listOf("e2" to "e4", "d7" to "d5", "f1" to "b5")) g = Rules.play(g, Rules.legalMovesFrom(g, sq(f)).first { it.to == sq(t) })
        val random = kotlin.random.Random(5)
        val seen = (1..12).map { Engine.choose(g, Level.GENTLE, 400, random)!!.text }.toSet()
        assertTrue("$seen", seen.size > 1)
    }

    // ----------------------------------------------------------- the clock

    private fun timed(store: GameStore = MemoryStore()) = GameViewModel(store, uiContext = Dispatchers.Unconfined, clockRuns = false)
    private fun GameViewModel.go(from: String, to: String) = tap(from, to)

    @Test
    fun `the clock begins with the first move and pays for each`() {
        val vm = timed()
        vm.newGame(Mode.STANDARD, "Ada", "Grace", pace = Pace.BLITZ)
        vm.tick(60_000)
        assertEquals("setting up takes no time", 180_000L, vm.clock!!.white)
        vm.go("e2", "e4")
        assertEquals("a move brings two seconds", 182_000L, vm.clock!!.white)
        vm.tick(5_000)
        assertEquals(175_000L, vm.clock!!.black); assertEquals(182_000L, vm.clock!!.white)
        vm.pauseClock()
        vm.tick(5_000)
        assertEquals(175_000L, vm.clock!!.black)
        vm.go("e7", "e5")
        assertEquals("a move starts it again", false, vm.clockPaused)
        assertEquals(177_000L, vm.clock!!.black)
    }

    @Test
    fun `whoever has no time left loses, and undo gives a minute`() {
        val vm = timed()
        vm.newGame(Mode.STANDARD, "Ada", "Grace", pace = Pace.BLITZ)
        vm.go("e2", "e4")
        vm.tick(170_001)
        assertEquals("tight", FeedbackKind.CHECK, vm.feedback!!.kind)
        vm.tick(20_000)
        assertEquals(GameResult(Side.WHITE, "Black ran out of time"), vm.game!!.result)
        assertEquals(0L, vm.clock!!.black)
        vm.tick(1_000)
        assertEquals("nothing goes on after the end", 0L, vm.clock!!.black)
        vm.undo()
        assertNull(vm.game!!.result)
        assertEquals(60_000L, vm.clock!!.black)
    }

    @Test
    fun `a bare king does not win on time`() {
        val board = MutableList<Piece?>(64) { null }
        board[sq("e1")] = Piece(Side.WHITE, Kind.KING)
        board[sq("e8")] = Piece(Side.BLACK, Kind.KING)
        board[sq("a8")] = Piece(Side.BLACK, Kind.ROOK)
        val g = GameState(Mode.STANDARD, board = board)
        assertNull(Rules.outOfTime(g, Side.BLACK).result!!.winner)
        assertEquals(Side.BLACK, Rules.outOfTime(g, Side.WHITE).result!!.winner)
    }

    @Test
    fun `an app that comes back has the clock, stopped`() {
        val store = MemoryStore()
        timed(store).apply { newGame(Mode.STANDARD, "", "", pace = Pace.RAPID); go("e2", "e4"); tick(4_000); pauseClock() }
        val back = timed(store)
        assertEquals(596_000L, back.clock!!.black)
        assertTrue(back.clockPaused)
        back.closeGame()
        assertNull(back.clock)
    }

    @Test
    fun `clocks are read easily`() {
        assertEquals(listOf("10:00", "1:01", "0:20", "0:09.3", "0:00.1", "0:00.0"), listOf(600_000L, 60_001, 20_000, 9_300, 1, 0).map(::clockText))
    }
}
