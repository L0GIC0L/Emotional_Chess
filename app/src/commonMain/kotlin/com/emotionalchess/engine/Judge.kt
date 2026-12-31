package com.emotionalchess.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What a position is worth as it stands, in centipawns: pieces and their moods, where they stand, pawns, and how safe the kings are. */
internal object Judge {
    fun worth(kind: Kind) = when (kind) {
        Kind.PAWN -> 100
        Kind.KNIGHT -> 320
        Kind.BISHOP -> 330
        Kind.ROOK -> 500
        Kind.QUEEN -> 900
        Kind.KING -> 0
    }

    private fun pieceValue(p: Piece, mode: Mode): Int {
        if (mode == Mode.ANTICHESS) return -100 // fewer pieces is better
        if (p.mood == Mood.CALM && p.perks.isEmpty()) return worth(p.kind)
        var v = worth(p.kind).toDouble()
        v *= when (p.mood) {
            Mood.GUILTY -> 0.7
            Mood.DEVASTATED -> 0.15 * p.countdown
            Mood.PSYCHOPATH -> 1.2
            Mood.INFECTED -> 0.15 + 0.12 * p.countdown
            Mood.IMMUNE -> 1.05
            else -> 1.0
        }
        if (p.kind == Kind.KING && p.mood == Mood.INFECTED) v -= 200.0 * (Rules.INCUBATION_TURNS - p.countdown)
        if (p.kind == Kind.KING && p.mood == Mood.DEVASTATED) v -= 300.0 * (Rules.DEVASTATION_TURNS - p.countdown + 1)
        for (perk in p.perks) v += if (perk == Perk.SHIELD) worth(p.kind) / 3.0 else 45.0
        return v.toInt()
    }

    private val CENTRE = IntArray(64) { sq ->
        val f = Rules.file(sq)
        val r = Rules.rank(sq)
        3 - max(min(abs(f - 3), abs(f - 4)), min(abs(r - 3), abs(r - 4)))
    }

    /** What a pawn that nothing can stop any more but a piece is worth on top, by how far it has come. */
    private val PASSED = intArrayOf(0, 5, 10, 20, 40, 75, 120, 0)

    private fun positional(p: Piece, sq: Int, mode: Mode): Int {
        val advance = if (p.side == Side.WHITE) Rules.rank(sq) else 7 - Rules.rank(sq)
        return when (p.kind) {
            Kind.PAWN -> advance * 8 + (if (Rules.file(sq) in 2..5) advance * 3 else 0)
            Kind.KNIGHT, Kind.BISHOP -> CENTRE[sq] * 10
            Kind.QUEEN, Kind.ROOK -> CENTRE[sq] * 3
            Kind.KING -> when (mode) {
                Mode.KING_OF_THE_HILL -> CENTRE[sq] * 30
                Mode.RACING_KINGS -> Rules.rank(sq) * Rules.rank(sq) * 25
                else -> 0
            }
        }
    }

    /** For the side to move. */
    fun evaluate(s: GameState): Int {
        val board = s.board
        var score = 0
        if (s.mode == Mode.ANTICHESS) {
            for (p in board) if (p != null) score += if (p.side == Side.WHITE) -100 else 100
            return if (s.toMove == Side.WHITE) score else -score
        }
        // Per side: pawns on each file with a margin on both ends, the least and the most advanced of them, and the big pieces.
        val pawns = Array(2) { IntArray(10) }
        val lowest = Array(2) { IntArray(10) { 8 } }
        val highest = Array(2) { IntArray(10) { -1 } }
        val big = IntArray(2)
        val bishops = IntArray(2)
        val kings = intArrayOf(-1, -1)
        for (i in 0 until 64) {
            val p = board[i] ?: continue
            val v = pieceValue(p, s.mode) + positional(p, i, s.mode)
            val side = p.side.ordinal
            score += if (side == 0) v else -v
            when (p.kind) {
                Kind.PAWN -> {
                    val f = Rules.file(i) + 1
                    val r = Rules.rank(i)
                    pawns[side][f]++
                    if (r < lowest[side][f]) lowest[side][f] = r
                    if (r > highest[side][f]) highest[side][f] = r
                }
                Kind.KING -> kings[side] = i
                Kind.BISHOP -> { bishops[side]++; big[side] += 330 }
                else -> big[side] += worth(p.kind)
            }
        }
        if (s.mode == Mode.THREE_CHECK) score += 300 * (s.whiteChecks - s.blackChecks)
        if (s.mode != Mode.RACING_KINGS) {
            // 256 with everything on the board, and 0 with next to nothing.
            val middle = ((big[0] + big[1] - 1000) * 256 / 5400).coerceIn(0, 256)
            for (side in 0..1) {
                val sign = if (side == 0) 1 else -1
                var v = if (bishops[side] >= 2) 30 else 0
                for (f in 1..8) {
                    val n = pawns[side][f]
                    if (n > 1) v -= 12 * (n - 1)
                    if (n > 0 && pawns[side][f - 1] == 0 && pawns[side][f + 1] == 0) v -= 12
                    if (n > 0) {
                        val front = if (side == 0) highest[0][f] else lowest[1][f]
                        val free = (f - 1..f + 1).none { g -> pawns[1 - side][g] > 0 && if (side == 0) highest[1][g] > front else lowest[0][g] < front }
                        // Worth more the fewer pieces are left to stop it.
                        if (free) v += PASSED[if (side == 0) front else 7 - front] * (384 - middle) / 256
                    }
                }
                val king = kings[side]
                if (king >= 0 && s.mode != Mode.KING_OF_THE_HILL) v += (shelter(king, side, pawns, lowest, highest) * middle + CENTRE[king] * 12 * (256 - middle)) / 256
                score += sign * v
            }
            for (i in 0 until 64) {
                val p = board[i] ?: continue
                if (p.kind == Kind.PAWN || p.kind == Kind.KING) continue
                val side = p.side.ordinal
                var v = 0
                if (p.kind == Kind.ROOK) {
                    val f = Rules.file(i) + 1
                    if (pawns[side][f] == 0) v += if (pawns[1 - side][f] == 0) 18 else 9
                }
                // Pieces close to the other king are a danger to it.
                val king = kings[1 - side]
                if (king >= 0 && p.canCapture && Rules.distance(i, king) <= 2) v += (if (p.kind == Kind.QUEEN) 22 else 10) * middle / 256
                score += if (side == 0) v else -v
            }
        }
        // Whoever is to move has a little the better of it.
        return (if (s.toMove == Side.WHITE) score else -score) + 8
    }

    /** How well a king is hidden behind its pawns while there are pieces around to attack it. */
    private fun shelter(king: Int, side: Int, pawns: Array<IntArray>, lowest: Array<IntArray>, highest: Array<IntArray>): Int {
        val f0 = Rules.file(king) + 1
        val home = if (side == 0) Rules.rank(king) else 7 - Rules.rank(king)
        var v = -18 * home
        if (f0 in 4..5) v -= 14
        for (f in max(1, f0 - 1)..min(8, f0 + 1)) {
            if (pawns[side][f] == 0) { v -= if (pawns[1 - side][f] == 0) 24 else 14; continue }
            val ahead = (if (side == 0) lowest[0][f] else 7 - highest[1][f]) - home
            v += when (ahead) { 1 -> 12; 2 -> 6; else -> -4 }
        }
        return v
    }
}
