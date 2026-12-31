package com.emotionalchess.record

import com.emotionalchess.engine.GameResult
import com.emotionalchess.engine.GameState
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.Rival
import com.emotionalchess.engine.Rules
import com.emotionalchess.net.NetAction
import com.emotionalchess.net.Protocol
import kotlinx.serialization.Serializable

/**
 * A game as it began and everything that was done in it. The rules always come to the same end from
 * that, so the positions in between need not be kept.
 */
@Serializable
data class Record(
    val mode: Mode,
    val white: String,
    val black: String,
    val seed: Long,
    val hints: Int,
    val rival: Rival? = null,
    /** Where it begins, if that is not the start of the game: one from an older version, or joined half way. */
    val from: GameState? = null,
    val actions: List<NetAction> = emptyList(),
    /** The clock ended it, which is nothing that anybody did. */
    val outOfTime: Boolean = false,
    val result: GameResult? = null,
    /** When it ended, in milliseconds since 1970. */
    val ended: Long = 0,
) {
    val start: GameState get() = from ?: Rules.newGame(mode, white, black, seed, hints).copy(rival = rival)

    val moves: Int get() = actions.count { it is NetAction.Play }

    operator fun plus(action: NetAction) = copy(actions = actions + action)

    /** Without the last thing done. Hints asked for since then go as well, and those from before stay. */
    fun undone(): Record {
        val open = copy(result = null, ended = 0, outOfTime = false)
        return if (outOfTime) open else open.copy(actions = actions.dropLastWhile { it is NetAction.HintUsed }.dropLast(1))
    }

    /** Every position from the first to the last. Stops before anything the rules no longer allow. */
    fun positions(): List<GameState> {
        val all = mutableListOf(start)
        for (a in actions) {
            val next = runCatching { Protocol.apply(all.last(), a) }.getOrNull() ?: break
            if (a is NetAction.HintUsed) all[all.lastIndex] = next else all += next
        }
        if (outOfTime) all[all.lastIndex] = Rules.outOfTime(all.last(), all.last().toMove)
        return all
    }

    /** Whether this leads to [game], and not to another one, as when a file was lost. */
    fun leadsTo(game: GameState): Boolean = runCatching { positions().last().let { it.board == game.board && it.log == game.log } }.getOrDefault(false)

    companion object {
        fun of(game: GameState): Record {
            val plain = Record(game.mode, game.whiteName, game.blackName, game.seed, game.hintsAllowed, game.rival)
            return if (plain.start == game) plain else plain.copy(from = game)
        }
    }
}
