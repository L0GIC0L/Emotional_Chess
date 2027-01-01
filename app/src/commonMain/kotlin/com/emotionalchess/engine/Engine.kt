package com.emotionalchess.engine

import kotlin.random.Random

/** Anything a player can do on their turn. */
sealed interface Action {
    data class Play(val move: Move) : Action
    /** Absolve, forgive or cure the piece on [square]. */
    data class Heal(val square: Int) : Action
    data class Pick(val perk: Perk) : Action
}

data class Hint(val action: Action, val text: String, val score: Int, val depth: Int)

/**
 * The computer as an adviser and as a player. It drives [Rules] directly, so it understands every mode:
 * moods, explosions, perks, plague and all. [Search] looks ahead and [Judge] says what a position is worth.
 *
 * Scores are in centipawns from the point of view of the side to move.
 */
object Engine {
    internal const val MATE = 1_000_000
    internal const val INF = Int.MAX_VALUE / 2

    fun actions(s: GameState): List<Action> = when {
        s.result != null || s.pendingRoll != null -> emptyList()
        s.pendingPerk != null -> s.perkOffer.map { Action.Pick(it) }
        else -> Rules.allLegalMoves(s).map { Action.Play(it) } + Rules.legalAbsolutions(s).map { Action.Heal(it) }
    }

    fun apply(s: GameState, a: Action, fast: Boolean = true): GameState = when (a) {
        is Action.Play -> Rules.play(s, a.move, fast)
        is Action.Heal -> Rules.absolve(s, a.square, fast)
        is Action.Pick -> Rules.choosePerk(s, a.perk, fast)
    }

    /** The best action for the side to move, searching for at most [budgetMs]; null if there is no choice to make. */
    fun bestAction(s: GameState, budgetMs: Long = 1500, maxDepth: Int = DEEPEST): Hint? {
        val root = actions(s)
        if (root.isEmpty()) return null
        val (action, score, depth) = if (root.size == 1) Triple(root[0], 0, 0) else Search(s, budgetMs).best(root, maxDepth)
        return Hint(action, describe(s, action), score, depth)
    }

    /**
     * What the computer does as a player of [level]: its best action or, at the easier levels, any that is not much worse.
     * It never passes over a win that it sees. The first moves of plain chess come out of a book, but for the beginner.
     */
    fun choose(s: GameState, level: Level, budgetMs: Long = 1500, random: Random = Random.Default): Hint? {
        if (level != Level.GENTLE) Book.move(s, random)?.let { return Hint(Action.Play(it), describe(s, Action.Play(it)), 0, 0) }
        if (level.slack == 0) return bestAction(s, budgetMs, level.depth)
        val all = actions(s)
        if (all.isEmpty()) return null
        val (scored, reached) = Search(s, budgetMs).all(all, level.depth)
        val best = scored.maxOf { it.second }
        val (action, score) = scored.filter { it.second >= if (best > MATE - 1000) best else best - level.slack }.random(random)
        return Hint(action, describe(s, action), score, reached)
    }

    fun evaluate(s: GameState): Int = Judge.evaluate(s)

    /** Further than there is ever time for, so that only the time ends a search. */
    internal const val DEEPEST = 40

    // ------------------------------------------------------------------ text

    fun describe(s: GameState, a: Action): String = when (a) {
        is Action.Play -> {
            val m = a.move
            val p = s.board[m.from]
            when {
                m.castle -> if (Rules.file(m.to) == 6) "Castle kingside" else "Castle queenside"
                p == null -> "${Rules.squareName(m.from)} → ${Rules.squareName(m.to)}"
                else -> buildString {
                    append(p.kind.label).append(' ').append(Rules.squareName(m.from))
                    append(if (Rules.isCapture(s, m)) " takes " else " → ")
                    append(Rules.squareName(m.to))
                    if (m.promotion != null) append(" (promote to ${m.promotion.label.lowercase()})")
                }
            }
        }
        is Action.Heal -> {
            val p = s.board[a.square]
            val verb = when (s.mode) {
                Mode.PLAGUE -> "Cure"
                Mode.CLASSIC -> "Forgive"
                else -> "Absolve"
            }
            "$verb the ${p?.kind?.label?.lowercase() ?: "piece"} on ${Rules.squareName(a.square)}"
        }
        is Action.Pick -> "Pick ${a.perk.emoji} ${a.perk.label}"
    }
}
