package com.emotionalchess.engine

import com.emotionalchess.engine.Engine.INF
import com.emotionalchess.engine.Engine.MATE
import kotlin.math.abs
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * One look ahead from [start], for at most [budgetMs]. It goes one turn deeper each time round, and remembers what it found
 * out about each position, since most are reached in more than one way. Beyond its depth it only follows captures, so that
 * it does not stop in the middle of an exchange. Die rolls are averaged over their odds.
 */
internal class Search(private val start: GameState, budgetMs: Long) {
    /** Thrown (always the same instance, so it is cheap) when the time is up. */
    private object Timeout : RuntimeException() { private fun readResolve(): Any = Timeout }

    private val deadline = TimeSource.Monotonic.markNow() + budgetMs.milliseconds
    private var nodes = 0

    // What is known of a position: how deep it was looked at, its score, and whether that is exact or only a bound.
    private val keys = LongArray(SLOTS)
    private val scores = IntArray(SLOTS)
    private val depths = ByteArray(SLOTS)
    private val bounds = ByteArray(SLOTS)
    private val answers = arrayOfNulls<Action>(SLOTS)

    /** Quiet moves that refuted something at the same distance from the start, and how often each refuted anything. */
    private val killers = arrayOfNulls<Move>(2 * (MOST_PLIES + 1))
    private val merit = IntArray(64 * 64)
    /** The positions on the way to where the search is. */
    private val path = LongArray(MOST_PLIES + 1)

    /** Passing the turn only makes sense where nothing happens by itself with each turn. */
    private val mayPass = start.mode == Mode.STANDARD || start.mode == Mode.CHESS960 || start.mode == Mode.KING_OF_THE_HILL || start.mode == Mode.THREE_CHECK

    // Nobody reads the story of the turns that are only thought of.
    private val bare = start.copy(log = emptyList(), positions = emptyList(), fallen = emptyList(), rolls = emptyList(), absolutions = emptyList())
    private val seen = start.positions.toSet()

    /** Whether [child] was on the board before. Going round in circles is worth no more than a draw. */
    private fun again(child: GameState) = seen.isNotEmpty() && child.pendingRoll == null && Rules.positionKey(child) in seen

    /** The best of [root], what it is worth, and how deep that was looked at. */
    fun best(root: List<Action>, maxDepth: Int): Triple<Action, Int, Int> {
        path[0] = keyOf(bare)
        val children = root.associateWith { Engine.apply(bare, it) }
        val circles = root.filter { again(children.getValue(it)) }.toSet()
        var ordered = order(bare, root, null, 0)
        var best = ordered.first()
        var bestScore = 0
        var reached = 0
        for (depth in 1..maxDepth) {
            var alpha = -INF
            var leader: Action? = null
            val scored = ArrayList<Pair<Action, Int>>(ordered.size)
            try {
                for (a in ordered) {
                    val child = children.getValue(a)
                    val v = when {
                        a in circles && child.result == null -> 0
                        leader == null -> valueOf(bare, child, depth - 1, -INF, INF, 1)
                        // The others only have to show that they are no better, which is quicker.
                        else -> valueOf(bare, child, depth - 1, alpha, alpha + 1, 1).let { if (it > alpha) valueOf(bare, child, depth - 1, alpha, INF, 1) else it }
                    }
                    scored += a to v
                    if (v > alpha) { alpha = v; leader = a }
                }
            } catch (_: Timeout) {
                // The best of the last time round is always looked at first, so whatever beat it is better.
                if (leader != null) { best = leader; bestScore = alpha }
                break
            }
            best = leader!!
            bestScore = alpha
            reached = depth
            // The best goes first next time round, and the others as they stood.
            ordered = listOf(best) + scored.filter { it.first != best }.sortedByDescending { it.second }.map { it.first }
            if (abs(alpha) > MATE - 1000) break
        }
        return Triple(best, bestScore, reached)
    }

    /** What each of [root] is worth, and how deep they were looked at. */
    fun all(root: List<Action>, maxDepth: Int): Pair<List<Pair<Action, Int>>, Int> {
        path[0] = keyOf(bare)
        var scored = root.map { it to 0 }
        var reached = 0
        for (depth in 1..maxDepth) {
            // Each with the whole window, as the scores of all of them count and not only the best.
            try {
                scored = order(bare, root, null, 0).map { a ->
                    val child = Engine.apply(bare, a)
                    a to if (child.result == null && again(child)) 0 else valueOf(bare, child, depth - 1, -INF, INF, 1)
                }
                reached = depth
            } catch (_: Timeout) { break }
        }
        return scored to reached
    }

    /** Value of [child] for the side to move in [parent]: the same side may move again (bonus move, perk pick). */
    private fun valueOf(parent: GameState, child: GameState, depth: Int, alpha: Int, beta: Int, ply: Int): Int =
        if (child.toMove == parent.toMove) search(child, depth, alpha, beta, ply) else -search(child, depth, -beta, -alpha, ply)

    private fun tick() { if (nodes++ and 31 == 0 && deadline.hasPassedNow()) throw Timeout }

    private fun search(s: GameState, depthIn: Int, alphaIn: Int, betaIn: Int, ply: Int, passed: Boolean = false): Int {
        tick()
        s.result?.let { return terminal(s, it, ply) }
        if (ply >= MOST_PLIES) return Judge.evaluate(s)
        // Four outcomes, each with a search of its own, are dear, so they get a turn less.
        if (s.pendingRoll != null) return chance(s, ply) { c -> if (depthIn >= 1) search(c, depthIn - 1, -INF, INF, ply + 1) else quiesce(c, -INF, INF, ply + 1, 2) }
        val check = Rules.inCheck(s)
        // A check is answered before anything is judged.
        val depth = if (check) max(depthIn, 0) + 1 else depthIn
        if (depth <= 0) return quiesce(s, alphaIn, betaIn, ply, QUIESCENCE_PLIES)

        val key = keyOf(s)
        for (i in ply - 1 downTo 0) if (path[i] == key) return 0
        path[ply] = key
        val slot = (key and (SLOTS - 1).toLong()).toInt()
        var known: Action? = null
        if (keys[slot] == key) {
            known = answers[slot]
            if (depths[slot] >= depth) {
                val v = scores[slot].let { if (it > MATE - 1000) it - ply else if (it < 1000 - MATE) it + ply else it }
                when (bounds[slot]) {
                    EXACT -> return v
                    LEAST -> if (v >= betaIn) return v
                    MOST -> if (v <= alphaIn) return v
                }
            }
        }

        // If even passing the turn is good enough, no move needs a close look. Not with pawns alone, where having to move can be what loses.
        if (mayPass && !passed && !check && depth >= 3 && abs(betaIn) < MATE - 1000 && s.board.any { it != null && it.side == s.toMove && it.kind != Kind.PAWN && it.kind != Kind.KING } && Judge.evaluate(s) >= betaIn) {
            val v = -search(s.copy(toMove = s.toMove.other, epSquare = null), depth - 3, -betaIn, -betaIn + 1, ply + 1, passed = true)
            if (v >= betaIn) return if (v > MATE - 1000) betaIn else v
        }

        val acts = Engine.actions(s)
        if (acts.isEmpty()) return noMoves(s, ply)
        var alpha = alphaIn
        var best = -INF
        var answer: Action? = null
        val ordered = order(s, acts, known, ply)
        for ((n, a) in ordered.withIndex()) {
            val child = Engine.apply(s, a)
            val quiet = a is Action.Play && a.move.promotion == null && !Rules.isCapture(s, a.move)
            var v: Int
            if (n == 0) v = valueOf(s, child, depth - 1, alpha, betaIn, ply + 1)
            else {
                // Quiet moves far down the list are rarely any good, so they get a shorter look first.
                val less = if (quiet && !check && depth >= 3 && n >= 4 && child.toMove != s.toMove) (if (n >= 12 && depth >= 5) 2 else 1) else 0
                v = valueOf(s, child, depth - 1 - less, alpha, alpha + 1, ply + 1)
                if (v > alpha && less > 0) v = valueOf(s, child, depth - 1, alpha, alpha + 1, ply + 1)
                if (v > alpha && v < betaIn) v = valueOf(s, child, depth - 1, alpha, betaIn, ply + 1)
            }
            if (v > best) { best = v; answer = a }
            if (v > alpha) alpha = v
            if (alpha >= betaIn) {
                if (quiet) {
                    val m = (a as Action.Play).move
                    if (killers[2 * ply] != m) { killers[2 * ply + 1] = killers[2 * ply]; killers[2 * ply] = m }
                    val i = m.from * 64 + m.to
                    merit[i] = (merit[i] + depth * depth).coerceAtMost(8_000)
                }
                break
            }
        }
        keys[slot] = key
        scores[slot] = if (best > MATE - 1000) best + ply else if (best < 1000 - MATE) best - ply else best
        depths[slot] = depth.toByte()
        bounds[slot] = if (best >= betaIn) LEAST else if (best <= alphaIn) MOST else EXACT
        answers[slot] = answer
        return best
    }

    /** Only captures (and forced choices), so the search does not stop in the middle of an exchange. */
    private fun quiesce(s: GameState, alphaIn: Int, beta: Int, ply: Int, left: Int): Int {
        tick()
        s.result?.let { return terminal(s, it, ply) }
        if (s.pendingRoll != null) return chance(s, ply) { c -> if (left >= 3) quiesce(c, -INF, INF, ply + 1, left - 3) else Judge.evaluate(c) }
        if (s.pendingPerk != null || s.bonusSquare != null) {
            // The same player must still act. What looks best at once is done, and then it goes on from there.
            fun after(c: GameState) = (c.result?.let { terminal(c, it, ply) } ?: Judge.evaluate(c)).let { if (c.toMove == s.toMove) it else -it }
            val next = Engine.actions(s).map { Engine.apply(s, it) }.maxByOrNull(::after) ?: return Judge.evaluate(s)
            return if (left == 0 || next.result != null) after(next)
                else if (next.toMove == s.toMove) quiesce(next, alphaIn, beta, ply + 1, left - 1) else -quiesce(next, -beta, -alphaIn, ply + 1, left - 1)
        }
        val standPat = Judge.evaluate(s)
        if (left == 0 || standPat >= beta) return standPat
        var alpha = max(alphaIn, standPat)
        for (m in Rules.allLegalMoves(s, sharp = true).sortedByDescending { weigh(s, it) }) {
            // Not even winning this piece would make up for what is missing.
            if (mayPass && m.promotion == null && standPat + Judge.worth(s.board[m.to]?.kind ?: Kind.PAWN) + 200 < alpha) continue
            val c = Rules.play(s, m, fast = true)
            val v = if (c.toMove == s.toMove) quiesce(c, alpha, beta, ply + 1, left - 1) else -quiesce(c, -beta, -alpha, ply + 1, left - 1)
            if (v >= beta) return v
            if (v > alpha) alpha = v
        }
        return alpha
    }

    /** A capture that rolls the die: average what follows each outcome by its odds (1, 2–3, 4–5, 6). [after] judges it for whoever is to move then. */
    private inline fun chance(s: GameState, ply: Int, after: (GameState) -> Int): Int {
        var total = 0
        for ((roll, weight) in ROLLS) {
            val c = Rules.applyRoll(s, roll, fast = true)
            val v = c.result?.let { terminal(c, it, ply) } ?: after(c)
            total += weight * (if (c.toMove == s.toMove) v else -v)
        }
        return total / 6
    }

    private fun terminal(s: GameState, r: GameResult, ply: Int): Int = when (r.winner) {
        null -> 0
        s.toMove -> MATE - ply
        else -> -(MATE - ply)
    }

    private fun noMoves(s: GameState, ply: Int): Int = when {
        s.mode == Mode.ANTICHESS -> MATE - ply
        Rules.inCheck(s) -> -(MATE - ply)
        else -> 0
    }

    // ------------------------------------------------------------------ ordering

    /** The most promising first: what was best here before, captures, and quiet moves that were good elsewhere. */
    private fun order(s: GameState, acts: List<Action>, known: Action?, ply: Int): List<Action> {
        if (acts.size < 2) return acts
        val marks = IntArray(acts.size) { i ->
            val a = acts[i]
            when {
                a == known -> 1_000_000
                a is Action.Play -> {
                    val w = weigh(s, a.move)
                    if (w >= 5_000) w + 10_000 else w + when (a.move) { killers[2 * ply] -> 9_000; killers[2 * ply + 1] -> 8_500; else -> merit[a.move.from * 64 + a.move.to] }
                }
                a is Action.Heal -> 8_200
                else -> when ((a as Action.Pick).perk) { Perk.SHIELD -> 30; Perk.LEAP -> 25; Perk.CHARGE -> 20; Perk.SLANT -> 15; Perk.STEP -> 10 }
            }
        }
        return acts.indices.sortedByDescending { marks[it] }.map { acts[it] }
    }

    private fun weigh(s: GameState, m: Move): Int {
        val mover = s.board[m.from] ?: return 0
        val victim = if (m.enPassant) Kind.PAWN else s.board[m.to]?.takeIf { it.side != mover.side }?.kind
        var score = 0
        if (victim != null) score += 10_000 + 10 * Judge.worth(victim) - Judge.worth(mover.kind) / 10
        if (m.promotion == Kind.QUEEN) score += 9_000
        if (m.castle) score += 50
        return score
    }

    companion object {
        private const val QUIESCENCE_PLIES = 6
        private const val MOST_PLIES = 60
        /** A power of two. More would take the web page long to set aside. */
        private const val SLOTS = 1 shl 17
        private const val EXACT: Byte = 1
        /** The score is at least this, as nothing better was looked for. */
        private const val LEAST: Byte = 2
        private const val MOST: Byte = 3
        private val ROLLS = listOf(1 to 1, 2 to 2, 4 to 2, 6 to 1)

        /** Tells positions apart by everything that matters for how they go on. */
        internal fun keyOf(s: GameState): Long {
            var h = mix(
                s.toMove.ordinal + 2L * ((s.epSquare ?: -1) + 1) + 200L * ((s.bonusSquare ?: -1) + 1) + 20_000L * ((s.pendingPerk ?: -1) + 1) +
                    2_000_000L * (s.whiteChecks * 8 + s.blackChecks) + 200_000_000L * max(0, s.halfmoveClock - 70),
            )
            for (perk in s.perkOffer) h = mix(h + perk.ordinal + 1)
            for (i in 0 until 64) {
                val p = s.board[i] ?: continue
                var code = p.side.ordinal + 2 * p.kind.ordinal + 16 * p.mood.ordinal + 128 * p.countdown + (if (p.fresh) 1024 else 0)
                if (p.moved && (p.kind == Kind.KING || p.kind == Kind.ROOK)) code += 2048
                for (perk in p.perks) code = code or (4096 shl perk.ordinal)
                h = h xor mix(code * 64L + i + 1_000_003L)
            }
            return h
        }

        private fun mix(x: Long): Long {
            var z = x + -7046029254386353131L
            z = (z xor (z ushr 30)) * -4658895280553007687L
            z = (z xor (z ushr 27)) * -7723592293110705685L
            return z xor (z ushr 31)
        }
    }
}
