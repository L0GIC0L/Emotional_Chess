package com.emotionalchess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EngineTest {
    private fun sq(name: String) = Rules.sq(name[0] - 'a', name[1] - '1')

    private fun position(mode: Mode, toMove: Side, vararg pieces: Pair<String, Piece>): GameState {
        val board = MutableList<Piece?>(64) { null }
        for ((s, p) in pieces) board[sq(s)] = p
        return GameState(mode = mode, board = board, toMove = toMove)
    }

    private fun w(k: Kind) = Piece(Side.WHITE, k, moved = true)
    private fun b(k: Kind) = Piece(Side.BLACK, k, moved = true)

    private fun move(hint: Hint?) = (hint?.action as? Action.Play)?.move

    @Test
    fun findsBackRankMate() {
        val g = position(
            Mode.STANDARD, Side.WHITE,
            "g1" to w(Kind.KING), "a1" to w(Kind.ROOK),
            "g8" to b(Kind.KING), "f7" to b(Kind.PAWN), "g7" to b(Kind.PAWN), "h7" to b(Kind.PAWN),
        )
        val m = move(Engine.bestAction(g, budgetMs = 3000))
        assertEquals(sq("a1"), m?.from)
        assertEquals(sq("a8"), m?.to)
    }

    @Test
    fun takesAFreeQueen() {
        val g = position(
            Mode.STANDARD, Side.WHITE,
            "a1" to w(Kind.KING), "c3" to w(Kind.KNIGHT), "h8" to b(Kind.KING), "d5" to b(Kind.QUEEN),
        )
        val m = move(Engine.bestAction(g, budgetMs = 3000))
        assertEquals(sq("d5"), m?.to)
    }

    @Test
    fun doesNotHangTheQueen() {
        val g = position(
            Mode.STANDARD, Side.WHITE,
            "a1" to w(Kind.KING), "d1" to w(Kind.QUEEN), "h8" to b(Kind.KING),
            "d5" to b(Kind.PAWN), "e6" to b(Kind.PAWN),
        )
        val m = move(Engine.bestAction(g, budgetMs = 3000))
        assertNotNull(m)
        assertNotEquals("Qxd5 loses the queen to exd5", sq("d5"), m!!.to)
    }

    @Test
    fun walksOntoTheHill() {
        val g = position(Mode.KING_OF_THE_HILL, Side.WHITE, "e3" to w(Kind.KING), "a8" to b(Kind.KING), "h1" to w(Kind.ROOK))
        val m = move(Engine.bestAction(g, budgetMs = 3000))
        assertTrue(m!!.to in Rules.HILL)
    }

    @Test
    fun picksAPerkWhenOneIsPending() {
        var g = Rules.newGame(Mode.ROGUELIKE, seed = 3)
        for ((f, t) in listOf("e2" to "e4", "d7" to "d5", "e4" to "d5")) {
            g = Rules.play(g, Rules.legalMovesFrom(g, sq(f)).first { it.to == sq(t) })
        }
        val hint = Engine.bestAction(g, budgetMs = 1000)
        assertTrue(hint?.action is Action.Pick)
    }

    @Test
    fun givesALegalHintInEveryMode() {
        for (mode in Mode.entries) {
            val g = Rules.newGame(mode, seed = 11)
            val started = System.nanoTime()
            val hint = Engine.bestAction(g, budgetMs = 400)
            val ms = (System.nanoTime() - started) / 1_000_000
            assertNotNull(mode.name, hint)
            assertTrue("$mode took $ms ms", ms < 2000)
            val m = move(hint)!!
            assertTrue("$mode hint ${hint!!.text} is legal", m in Rules.legalMovesFrom(g, m.from))
            println("$mode: ${hint.text} (depth ${hint.depth}, $ms ms)")
        }
    }

    @Test
    fun seesAMateInTwo() {
        val g = position(
            Mode.STANDARD, Side.WHITE,
            "g1" to w(Kind.KING), "a7" to w(Kind.ROOK), "b1" to w(Kind.ROOK), "h8" to b(Kind.KING), "e2" to b(Kind.QUEEN),
        )
        val hint = Engine.bestAction(g, budgetMs = 5000)!!
        assertEquals(hint.text, sq("b8"), move(hint)!!.to)
        assertTrue(hint.score > 900_000)
    }

    /** What the search plays in its head must be what happens on the board. */
    @Test
    fun aTurnInTheHeadIsTheSameAsOnTheBoard() {
        for (mode in Mode.entries) for (seed in 1L..6L) {
            val random = Random(seed)
            var g = Rules.newGame(mode, seed = seed)
            repeat(90) {
                if (g.result != null) return@repeat
                if (g.pendingRoll != null) { g = Rules.applyRoll(g, random.nextInt(1, 7)); return@repeat }
                val acts = Engine.actions(g)
                assertEquals("$mode", acts.filterIsInstance<Action.Play>().map { it.move }, (0 until 64).flatMap { Rules.legalMovesFrom(g, it) })
                val sharp = acts.filterIsInstance<Action.Play>().map { it.move }.filter { Rules.isCapture(g, it) || it.promotion == Kind.QUEEN }
                assertEquals("$mode", sharp, Rules.allLegalMoves(g, sharp = true))
                val a = acts.random(random)
                val real = Engine.apply(g, a, fast = false)
                val thought = Engine.apply(g.copy(log = emptyList(), positions = emptyList()), a)
                assertEquals("$mode", listOf(real.board, real.toMove, real.epSquare, real.bonusSquare, real.pendingRoll, real.pendingPerk), listOf(thought.board, thought.toMove, thought.epSquare, thought.bonusSquare, thought.pendingRoll, thought.pendingPerk))
                assertTrue("nothing is written down", thought.positions.isEmpty())
                g = real
            }
        }
    }

    /** With the colors changed over, a position is worth the same to whoever is to move. */
    @Test
    fun bothSidesAreJudgedAlike() {
        for (mode in Mode.entries.filter { it != Mode.RACING_KINGS }) for (seed in 1L..8L) {
            val random = Random(seed)
            var g = Rules.newGame(mode, seed = seed)
            repeat(40) {
                if (g.result != null) return@repeat
                if (g.pendingRoll != null) { g = Rules.applyRoll(g, random.nextInt(1, 7)); return@repeat }
                g = Engine.apply(g, Engine.actions(g).random(random), fast = false)
                val turned = g.copy(
                    board = List(64) { i -> g.board[i xor 56]?.let { it.copy(side = it.side.other) } }, toMove = g.toMove.other,
                    whiteChecks = g.blackChecks, blackChecks = g.whiteChecks,
                )
                assertEquals("$mode", Engine.evaluate(g), Engine.evaluate(turned))
            }
        }
    }

    @Test
    fun doesNotGoRoundInCirclesWhenAhead() {
        var g = position(
            Mode.STANDARD, Side.WHITE,
            "e1" to w(Kind.KING), "d1" to w(Kind.QUEEN), "a1" to w(Kind.ROOK), "a2" to w(Kind.PAWN), "h7" to b(Kind.KING), "g7" to b(Kind.PAWN),
        )
        var turns = 0
        val random = Random(1)
        while (g.result == null && turns++ < 80) g = Engine.apply(g, if (g.toMove == Side.WHITE) Engine.bestAction(g, budgetMs = 5000, maxDepth = 3)!!.action else Engine.actions(g).random(random), fast = false)
        assertEquals(g.result.toString(), Side.WHITE, g.result?.winner)
    }

    @Test
    fun theBookIsForPlainChessOnly() {
        val first = List(40) { Book.move(Rules.newGame(Mode.STANDARD), Random(it)) }
        assertTrue("not every game begins alike", first.toSet().size >= 3)
        assertTrue(Mode.entries.filter { it != Mode.STANDARD }.all { Book.move(Rules.newGame(it, seed = 1), Random(1)) == null })
        // The computer follows it on both sides, and goes on by itself where it ends.
        var g = Rules.newGame(Mode.STANDARD)
        var known = 0
        while (true) { val m = Book.move(g, Random(known)) ?: break; assertTrue(m in Rules.legalMovesFrom(g, m.from)); g = Rules.play(g, m); known++ }
        assertTrue("$known", known in 7..16)
        assertNotNull(Engine.choose(g, Level.SHARP, budgetMs = 100))
    }
}
