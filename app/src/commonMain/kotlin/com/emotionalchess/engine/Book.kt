package com.emotionalchess.engine

import kotlin.random.Random

/** The first moves of plain chess, as they have been played for centuries, so that not every game begins alike. */
internal object Book {
    /** From the start position, each move as from and to. */
    private val LINES = """
        e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6
        e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 e1g1 f6e4 d2d4 e4d6 b5c6 d7c6 d4e5 d6f5
        e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 d7d6 e1g1 e8g8
        e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5 c2c3 d7d6
        e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 b1c3 f8b4 d4c6 b7c6 f1d3
        e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 d6d5 f1d3
        e2e4 e7e5 b1c3 g8f6 f2f4 d7d5 f4e5 f6e4 g1f3
        e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3
        e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3 d7d6 c1g5 e7e6 d1d2
        e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 a7a6 f1d3 g8f6 e1g1
        e2e4 c7c5 c2c3 g8f6 e4e5 f6d5 d2d4 c5d4 g1f3
        e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 c1g5 f8e7 e4e5 f6d7
        e2e4 e7e6 d2d4 d7d5 b1d2 g8f6 e4e5 f6d7 f1d3 c7c5 c2c3
        e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6 h2h4 h7h6
        e2e4 c7c6 d2d4 d7d5 e4e5 c8f5 g1f3 e7e6 f1e2
        e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3
        d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3
        d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5 e2e3 e7e6
        d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 e7e6 e2e3 b8d7 f1d3
        d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5 e1g1
        d2d4 d7d5 c1f4 g8f6 e2e3 c7c5 c2c3 b8c6 b1d2
        d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5 g1f3
        d2d4 g8f6 c2c4 e7e6 g1f3 b7b6 g2g3 c8b7 f1g2 f8e7 e1g1 e8g8
        d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5 e1g1
        d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 c4d5 f6d5 e2e4 d5c3 b2c3 f8g7
        c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 d7d5 c4d5 f6d5 f1g2
        c2c4 g8f6 b1c3 e7e6 g1f3 d7d5 d2d4 f8e7
        g1f3 d7d5 d2d4 g8f6 c2c4 e7e6 b1c3 f8e7
        g1f3 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 d2d4 e8g8
    """

    /** What was played from each position, more than once where more lines go that way. */
    private val moves: Map<Long, List<Move>> by lazy {
        val all = mutableMapOf<Long, MutableList<Move>>()
        for (line in LINES.trim().lines()) {
            var s = Rules.newGame(Mode.STANDARD)
            for (word in line.trim().split(" ")) {
                fun square(at: Int) = Rules.sq(word[at] - 'a', word[at + 1] - '1')
                val move = Rules.legalMovesFrom(s, square(0)).first { it.to == square(2) }
                all.getOrPut(Search.keyOf(s)) { mutableListOf() } += move
                s = Rules.play(s, move, fast = true)
            }
        }
        all
    }

    /** A move for [s] that is in the book. Null everywhere else, and so in every other mode. */
    fun move(s: GameState, random: Random): Move? =
        if (s.mode != Mode.STANDARD || s.fullmove > 8 || s.result != null) null else moves[Search.keyOf(s)]?.random(random)
}
