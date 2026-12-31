package com.emotionalchess.ui

import com.emotionalchess.engine.Side
import kotlinx.serialization.Serializable

/** How long both players have for the whole game, in minutes, and what each move adds, in seconds. */
enum class Pace(val label: String, val about: String, val minutes: Int, val bonus: Int) {
    NONE("Off", "No clock. Take your time.", 0, 0),
    BLITZ("3+2", "3 minutes each, and 2 seconds for every move.", 3, 2),
    QUICK("5+5", "5 minutes each, and 5 seconds for every move.", 5, 5),
    RAPID("10+5", "10 minutes each, and 5 seconds for every move.", 10, 5),
    CALM("15+10", "15 minutes each, and 10 seconds for every move.", 15, 10),
    LONG("30", "30 minutes each.", 30, 0),
}

/** The time that both players have left, in ms. */
@Serializable
data class Clock(val white: Long, val black: Long, val bonus: Long = 0) {
    fun left(side: Side) = if (side == Side.WHITE) white else black
    fun with(side: Side, left: Long) = left.coerceAtLeast(0).let { if (side == Side.WHITE) copy(white = it) else copy(black = it) }

    companion object {
        fun of(pace: Pace): Clock? = if (pace.minutes == 0) null else Clock(pace.minutes * 60_000L, pace.minutes * 60_000L, pace.bonus * 1000L)
    }
}

/** "4:05", and "0:09.3" once it gets tight. */
fun clockText(ms: Long): String {
    // Rounded up, so that 0:00 is only shown when it is over.
    if (ms < TIGHT) return ((ms + 99) / 100).let { "0:${(it / 10).toString().padStart(2, '0')}.${it % 10}" }
    val s = (ms + 999) / 1000
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** Under this much time a clock is shown in red, with tenths. */
const val TIGHT = 20_000L
