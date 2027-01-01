package com.emotionalchess.record

import com.emotionalchess.engine.GameState
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.Rival
import com.emotionalchess.engine.Side
import kotlinx.serialization.Serializable

/** What counts of a game that ended. It is small, so that many more of these are kept than whole games. */
@Serializable
data class Score(
    val mode: Mode,
    val white: String,
    val black: String,
    /** Null for a draw. */
    val winner: Side? = null,
    val moves: Int = 0,
    /** When it ended, in milliseconds since 1970, by which it is told apart from the others. */
    val ended: Long = 0,
    val rival: Rival? = null,
    /** Pieces that left the board, and those of them that died of despair or the plague. */
    val fallen: Int = 0,
    val despaired: Int = 0,
    val absolved: Int = 0,
    /** How often the die showed one, two, and so on up to six. Empty if it was never rolled. */
    val rolls: List<Int> = emptyList(),
) {
    fun player(side: Side): String =
        if (rival?.side == side) "Computer, ${rival.level.label.lowercase()}" else (if (side == Side.WHITE) white else black)

    companion object {
        fun of(record: Record, end: GameState) = Score(
            record.mode, record.white, record.black, end.result?.winner, record.moves, record.ended, record.rival,
            end.fallen.size, end.fallen.count { it.despair }, end.absolutions.size,
            if (end.rolls.isEmpty()) emptyList() else (1..6).map { n -> end.rolls.count { it.roll == n } },
        )
    }
}

/** Games won, drawn and lost by somebody. */
data class Tally(val name: String, val won: Int, val drawn: Int, val lost: Int) {
    val games: Int get() = won + drawn + lost
}

/** Everything the page of numbers shows, worked out from [scores]. */
class Numbers(private val scores: List<Score>) {
    val games: Int get() = scores.size

    /** Full moves, as chess counts them. */
    val averageMoves: Int get() = if (scores.isEmpty()) 0 else (scores.sumOf { (it.moves + 1) / 2 } + scores.size / 2) / scores.size

    val white: Tally get() = Tally("White", scores.count { it.winner == Side.WHITE }, scores.count { it.winner == null }, scores.count { it.winner == Side.BLACK })

    /** Everybody who played, whoever played most first. Who plays both sides of a game is counted for neither. */
    val players: List<Tally> get() = scores
        .filter { it.player(Side.WHITE) != it.player(Side.BLACK) }
        .flatMap { s -> Side.entries.map { s.player(it) to (s.winner?.let { w -> if (w == it) 1 else -1 } ?: 0) } }
        .groupBy({ it.first }, { it.second })
        .map { (name, all) -> Tally(name, all.count { it > 0 }, all.count { it == 0 }, all.count { it < 0 }) }
        .sortedByDescending { it.games }

    /** How often each mode was played, the favourite first. */
    val modes: List<Pair<Mode, Int>> get() = scores.groupingBy { it.mode }.eachCount().toList().sortedByDescending { it.second }

    val fallen: Int get() = scores.sumOf { it.fallen }
    val despaired: Int get() = scores.sumOf { it.despaired }
    val absolved: Int get() = scores.sumOf { it.absolved }

    /** How often the die showed each number, or nothing if it was never rolled. */
    val rolls: List<Int> get() = scores.map { it.rolls }.filter { it.size == 6 }.let { all -> if (all.isEmpty()) emptyList() else (0 until 6).map { n -> all.sumOf { it[n] } } }

    fun of(mode: Mode?) = if (mode == null) this else Numbers(scores.filter { it.mode == mode })
}
