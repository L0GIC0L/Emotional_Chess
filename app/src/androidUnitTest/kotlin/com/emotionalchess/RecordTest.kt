package com.emotionalchess

import com.emotionalchess.engine.Rival
import com.emotionalchess.engine.Level
import com.emotionalchess.record.Tally
import com.emotionalchess.record.Score
import com.emotionalchess.record.Numbers
import com.emotionalchess.record.Book
import com.emotionalchess.engine.Kind
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.Move
import com.emotionalchess.engine.Rules
import com.emotionalchess.engine.Side
import com.emotionalchess.net.NetAction
import com.emotionalchess.net.Protocol
import com.emotionalchess.record.GameBook
import com.emotionalchess.record.Pgn
import com.emotionalchess.record.Record
import com.emotionalchess.ui.GameViewModel
import com.emotionalchess.ui.JsonGameStore
import com.emotionalchess.ui.Pace
import com.emotionalchess.ui.TextStorage
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordTest {
    private class Memory(@Volatile var text: String? = null) : TextStorage {
        override fun read() = text
        override fun write(text: String) { this.text = text }
    }

    private fun sq(name: String) = Rules.sq(name[0] - 'a', name[1] - '1')

    /** Plays the moves, such as "e2e4 e7e8q", in a view model. */
    private fun GameViewModel.play(moves: String) = moves.split(" ").forEach { m ->
        onSquareTapped(sq(m.take(2))); onSquareTapped(sq(m.substring(2, 4)))
        promotionChoices?.let { all -> choosePromotion(all.first { it.promotion?.letter == m.drop(4).uppercase() }) }
    }

    private fun vm(game: Memory = Memory(), book: Memory = Memory()) =
        GameViewModel(JsonGameStore(game), uiContext = Dispatchers.Unconfined, clockRuns = false, book = GameBook(book))

    private val scholar = "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7"

    private fun until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 5000
        while (!what()) { assertTrue("in time", System.currentTimeMillis() < end); Thread.sleep(10) }
    }

    /** In every mode, whatever is done, the record leads to the same position. */
    @Test
    fun aRecordLeadsToTheSameEnd() {
        for (mode in Mode.entries) for (seed in 1..4) {
            val random = Random(seed)
            var g = Rules.newGame(mode, "Ann", "Ben", seed = seed.toLong())
            var record = Record.of(g)
            assertNull(record.from)
            var steps = 0
            while (g.result == null && steps++ < 120) {
                val action = when {
                    g.pendingRoll != null -> NetAction.Roll(random.nextInt(1, 7), false)
                    g.pendingPerk != null -> NetAction.Pick(g.perkOffer.random(random))
                    random.nextInt(15) == 0 -> NetAction.HintUsed(g.toMove)
                    else -> NetAction.Play(Rules.allLegalMoves(g).randomOrNull(random) ?: break)
                }
                g = Protocol.apply(g, action)
                record += action
            }
            assertTrue("$mode $seed", record.leadsTo(g))
            assertEquals(g, record.positions().last())
            assertTrue(Pgn.share(record).isNotBlank())
        }
    }

    @Test
    fun aFinishedGameIsKeptAndComesBackAfterAStart() {
        val game = Memory(); val book = Memory()
        val vm = vm(game, book)
        vm.newGame(Mode.STANDARD, "Ann", "Ben")
        vm.play(scholar)
        assertEquals("Checkmate", vm.game?.result?.reason)
        assertEquals(1, vm.games.size)
        assertTrue(vm.canLookBack)
        until { book.text?.contains("Checkmate") == true && game.text?.contains("Checkmate") == true }

        val again = vm(game, book)
        assertTrue(again.canLookBack)
        again.lookBack()
        assertEquals(7, again.review!!.at)
        again.lookAt(1)
        assertEquals(Kind.PAWN, again.review!!.now.board[sq("e4")]?.kind)
        again.lookAt(-5); assertEquals(0, again.review!!.at)
        again.lookAt(99); assertEquals(7, again.review!!.at)
        again.stopLookingBack()
        again.closeGame()
        assertEquals("closing the game does not lose it", 1, again.games.size)
        again.lookBack(again.games.single())
        assertEquals("from the beginning", 0, again.review!!.at)
        again.forget(again.games.single())
        assertTrue(again.games.isEmpty()); assertNull(again.review)
        assertEquals("a deleted game stays counted", 1, again.scores.size)
    }

    /** Taken back and ended another way: one game, and not two. */
    @Test
    fun undoingTheLastMoveTakesTheGameBack() {
        val vm = vm()
        vm.newGame(Mode.STANDARD, "Ann", "Ben")
        vm.play(scholar)
        vm.undo()
        assertTrue(vm.games.isEmpty()); assertFalse(vm.canLookBack); assertTrue(vm.scores.isEmpty())
        vm.play("c4f7")
        vm.resign(Side.BLACK)
        assertEquals("Black resigned", vm.games.single().result?.reason); assertEquals(Side.WHITE, vm.scores.single().winner)
        assertEquals("c4", vm.games.single().actions.filterIsInstance<NetAction.Play>().last().move.from.let(Rules::squareName))
        assertTrue(vm.games.single().leadsTo(vm.game!!))
    }

    @Test
    fun aGameLostOnTimeSaysSoAndCanGoOn() {
        val vm = vm()
        vm.newGame(Mode.STANDARD, "Ann", "Ben", pace = Pace.QUICK)
        vm.play("e2e4 e7e5")
        vm.tick(10_000_000)
        val lost = vm.games.single()
        assertTrue(lost.outOfTime); assertTrue(lost.leadsTo(vm.game!!))
        assertTrue(Pgn.of(lost).contains("[Termination \"time forfeit\"]"))
        vm.undo()
        assertTrue(vm.games.isEmpty())
        vm.play("g1f3"); vm.resign(Side.BLACK)
        assertEquals(3, vm.games.single().moves); assertTrue(vm.games.single().leadsTo(vm.game!!))
    }

    @Test
    fun aGameGivenUpAtOnceIsNotKept() {
        val vm = vm()
        vm.newGame(Mode.STANDARD, "Ann", "Ben")
        vm.play("e2e4"); vm.resign(Side.BLACK)
        assertTrue(vm.games.isEmpty()); assertFalse(vm.canLookBack); assertTrue(vm.scores.isEmpty())
    }

    /** A game that an older version began has no record of its first moves. */
    @Test
    fun aGameFromBeforeIsRecordedFromHere() {
        val game = Memory()
        val old = vm(game)
        old.newGame(Mode.STANDARD, "Ann", "Ben"); old.play("e2e4 e7e5")
        until { game.text?.contains("Pe7–e5") == true || game.text?.contains("e7–e5") == true }
        val vm = vm(game)
        vm.play("d1h5 b8c6 f1c4 g8f6 h5f7")
        val pgn = Pgn.of(vm.games.single())
        assertTrue(pgn, pgn.contains("[FEN \"rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq"))
        assertTrue(pgn, pgn.endsWith("2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0"))
        vm.undo(); vm.undo()
        assertTrue(vm.game!!.result == null)
    }

    private fun pgn(moves: String, mode: Mode = Mode.STANDARD): String {
        val vm = vm()
        vm.newGame(mode, "Ann \"Ace\"", "Ben"); vm.play(moves)
        if (vm.game!!.result == null) vm.agreeDraw()
        return Pgn.of(vm.games.single())
    }

    @Test
    fun movesAreWrittenAsPlayersDo() {
        val mate = pgn(scholar)
        assertTrue(mate, mate.endsWith("\n\n1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0"))
        assertTrue(mate, mate.contains("[White \"Ann \\\"Ace\\\"\"]") && mate.contains("[Result \"1-0\"]"))
        // Two knights for one square, castling, en passant, a promotion with check.
        val twins = pgn("g1f3 a7a6 d2d3 a6a5 b1d2 a5a4 b2b4 a4b3 g2g3 b7b6 f1g2 b6b5 e1g1 b5b4 f1e1 h7h6 d2b3 h6h5 b3d2 h5h4 d2e4 h4g3 e4g5 g3h2 g1h1 e7e6 g5e4 e6e5 e4d2 e5e4 d2e4")
        assertTrue(twins, twins.contains("axb3")); assertTrue(twins, twins.contains("O-O")); assertTrue(twins, twins.contains("Nbd2"))
        assertTrue(twins, twins.endsWith("1/2-1/2"))
        assertTrue(twins.lines().all { it.length <= 80 })
        val promotion = pgn("a2a4 b7b5 a4b5 a7a6 b5a6 h7h6 a6a7 h6h5 a7b8q h5h4")
        assertTrue(promotion, promotion.contains("axb8=Q"))
        assertTrue(pgn("e2e4 e7e5", Mode.ATOMIC).contains("[Variant \"Atomic\"]"))
    }

    @Test
    fun theStartOfChess960IsWrittenDown() {
        var g = Rules.newGame(Mode.CHESS960, seed = 5)
        var record = Record.of(g)
        repeat(4) { val a = NetAction.Play(Rules.allLegalMoves(g).first { it.to in 16..47 }); g = Protocol.apply(g, a); record += a }
        val text = Pgn.of(record)
        val row = (0..7).joinToString("") { record.start.board[it]!!.kind.letter }
        assertTrue(text, text.contains("[FEN \"${row.lowercase()}/pppppppp/8/8/8/8/PPPPPPPP/$row w KQkq - 0 1\"]"))
        assertTrue(text, text.endsWith("*"))
    }

    @Test
    fun feelingsAreToldInWords() {
        val vm = vm()
        vm.newGame(Mode.EMOTIONAL, "Ann", "Ben")
        vm.play("e2e4 d7d5 e4d5"); vm.roll(1); vm.dismissRoll(); vm.resign(Side.WHITE)
        val text = Pgn.share(vm.games.single())
        assertTrue(text, text.contains("Rolled 1") && text.endsWith("Ben wins. White resigned"))
    }

    /** What 2.6 wrote has games and no numbers. */
    @Test
    fun gamesFromBeforeAreCounted() {
        val first = vm()
        first.newGame(Mode.STANDARD, "Ann", "Ben")
        first.play(scholar)
        val old = Memory()
        old.text = kotlinx.serialization.json.Json.encodeToString(Book.serializer(), Book(games = first.games))
        val vm = vm(Memory(), old)
        assertEquals(first.scores, vm.scores)
        assertEquals(1, vm.scores.single().fallen)
        vm.clearScores()
        until { old.text?.contains("\"scores\":[]") == true }
        assertTrue("cleared is not the same as never counted", vm(Memory(), old).scores.isEmpty())
    }

    @Test
    fun numbersAddUp() {
        val sharp = Rival(Side.BLACK, Level.SHARP)
        val n = Numbers(listOf(
            Score(Mode.EMOTIONAL, "Ann", "Ben", Side.WHITE, 7, 1, fallen = 5, despaired = 2, absolved = 1, rolls = listOf(2, 0, 0, 0, 0, 1)),
            Score(Mode.STANDARD, "Ben", "Ann", Side.WHITE, 40, 2),
            Score(Mode.STANDARD, "Ann", "Computer", null, 20, 3, rival = sharp),
            Score(Mode.STANDARD, "Ann", "Ann", Side.BLACK, 30, 4),
        ))
        assertEquals(listOf(Tally("Ann", 1, 1, 1), Tally("Ben", 1, 0, 1), Tally("Computer, sharp", 0, 1, 0)), n.players)
        assertEquals(Tally("White", 2, 1, 1), n.white)
        assertEquals(listOf(Mode.STANDARD to 3, Mode.EMOTIONAL to 1), n.modes)
        assertEquals(12, n.averageMoves)
        assertEquals(listOf(2, 0, 0, 0, 0, 1), n.rolls); assertEquals(listOf(5, 2, 1), listOf(n.fallen, n.despaired, n.absolved))
        assertEquals(1, n.of(Mode.EMOTIONAL).games); assertTrue(n.of(Mode.STANDARD).rolls.isEmpty())
    }
}
