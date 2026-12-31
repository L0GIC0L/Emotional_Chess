package com.emotionalchess.record

import com.emotionalchess.engine.GameState
import com.emotionalchess.engine.Kind
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.ModeGroup
import com.emotionalchess.engine.Move
import com.emotionalchess.engine.Rules
import com.emotionalchess.engine.Side
import com.emotionalchess.net.NetAction
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** A game as text: PGN, which other chess programs read, or for the modes with feelings the story in words. */
object Pgn {
    fun share(record: Record): String = if (record.mode.group == ModeGroup.CHESS) of(record) else story(record)

    fun story(record: Record): String {
        val last = record.positions().last()
        return buildString {
            appendLine("${record.mode.title}: ${record.white} (White) and ${record.black} (Black)")
            appendLine()
            last.log.forEach { appendLine(it) }
            record.result?.let { r ->
                appendLine()
                append(r.winner?.let { "${last.playerName(it)} wins. " } ?: "Draw. ").append(r.reason)
            }
        }.trim()
    }

    @OptIn(ExperimentalTime::class)
    fun of(record: Record): String {
        val end = when (record.result?.winner) {
            Side.WHITE -> "1-0"
            Side.BLACK -> "0-1"
            null -> if (record.result == null) "*" else "1/2-1/2"
        }
        val start = record.start
        return buildString {
            fun tag(name: String, value: String) = appendLine("[$name \"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\"]")
            tag("Event", "Emotional Chess")
            tag("Site", "?")
            tag("Date", "????.??.??")
            tag("Round", "-")
            tag("White", record.white)
            tag("Black", record.black)
            tag("Result", end)
            if (record.ended > 0) tag("UTCDate", Instant.fromEpochMilliseconds(record.ended).toString().take(10).replace('-', '.'))
            variant(record.mode)?.let { tag("Variant", it) }
            if (record.from != null || record.mode == Mode.CHESS960 || record.mode == Mode.RACING_KINGS) {
                tag("SetUp", "1")
                tag("FEN", fen(start))
            }
            if (record.outOfTime) tag("Termination", "time forfeit")
            appendLine()
            append(wrapped(movetext(record) + end))
        }
    }

    private fun variant(mode: Mode) = when (mode) {
        Mode.CHESS960 -> "Chess960"
        Mode.KING_OF_THE_HILL -> "King of the Hill"
        Mode.THREE_CHECK -> "Three-check"
        Mode.ATOMIC -> "Atomic"
        Mode.ANTICHESS -> "Antichess"
        Mode.RACING_KINGS -> "Racing Kings"
        else -> null
    }

    private fun movetext(record: Record): List<String> {
        val words = mutableListOf<String>()
        val at = record.positions()
        val done = record.actions.filter { it !is NetAction.HintUsed }
        for (i in 0 until at.lastIndex) {
            val play = done[i] as? NetAction.Play ?: continue
            if (at[i].toMove == Side.WHITE) words += "${at[i].fullmove}." else if (words.isEmpty()) words += "${at[i].fullmove}..."
            words += san(at[i], play.move, at[i + 1])
        }
        return words
    }

    /** A move as players write it, such as Nbd7 or exd8=Q+. */
    fun san(before: GameState, m: Move, after: GameState): String {
        val p = before.board[m.from] ?: return ""
        val capture = Rules.isCapture(before, m) && !m.castle
        val move = when {
            m.castle -> if (Rules.file(m.to) == 6) "O-O" else "O-O-O"
            p.kind == Kind.PAWN -> (if (capture) "${'a' + Rules.file(m.from)}x" else "") + Rules.squareName(m.to) + (m.promotion?.let { "=${it.letter}" } ?: "")
            else -> {
                // Others of its kind that could go there too.
                val twins = Rules.allLegalMoves(before).filter { it.to == m.to && it.from != m.from && !it.castle && before.board[it.from]?.kind == p.kind }.map { it.from }
                val name = Rules.squareName(m.from)
                val which = when {
                    twins.isEmpty() -> ""
                    twins.none { Rules.file(it) == Rules.file(m.from) } -> name.take(1)
                    twins.none { Rules.rank(it) == Rules.rank(m.from) } -> name.drop(1)
                    else -> name
                }
                p.kind.letter + which + (if (capture) "x" else "") + Rules.squareName(m.to)
            }
        }
        return move + when {
            after.result?.reason == "Checkmate" -> "#"
            after.mode.hasCheck && Rules.inCheck(after) -> "+"
            else -> ""
        }
    }

    fun fen(s: GameState): String {
        val rows = (7 downTo 0).joinToString("/") { r ->
            buildString {
                var empty = 0
                for (f in 0..7) {
                    val p = s.board[Rules.sq(f, r)]
                    if (p == null) { empty++; continue }
                    if (empty > 0) append(empty)
                    empty = 0
                    val letter = p.kind.letter.ifEmpty { "P" }
                    append(if (p.side == Side.WHITE) letter else letter.lowercase())
                }
                if (empty > 0) append(empty)
            }
        }
        val castles = buildString {
            if (s.mode.canCastle) for (side in Side.entries) {
                val king = Rules.kingSquare(s.board, side) ?: continue
                if (s.board[king]?.moved != false) continue
                val rooks = (0..7).map { Rules.sq(it, Rules.rank(king)) }.filter { sq -> s.board[sq]?.let { it.side == side && it.kind == Kind.ROOK && !it.moved } == true }
                if (rooks.any { it > king }) append(if (side == Side.WHITE) "K" else "k")
                if (rooks.any { it < king }) append(if (side == Side.WHITE) "Q" else "q")
            }
        }
        return "$rows ${if (s.toMove == Side.WHITE) "w" else "b"} ${castles.ifEmpty { "-" }} ${s.epSquare?.let(Rules::squareName) ?: "-"} ${s.halfmoveClock} ${s.fullmove}"
    }

    /** Lines of at most 80 letters, as the standard has it. */
    private fun wrapped(words: List<String>): String = buildString {
        var line = 0
        for (w in words) {
            if (line > 0 && line + 1 + w.length > 80) { append('\n'); line = 0 } else if (line > 0) { append(' '); line++ }
            append(w)
            line += w.length
        }
    }
}
