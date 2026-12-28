package com.ningshingche.app.games

import kotlin.random.Random

/**
 * স্মৃতি জোড়া — memory pairs. The deck is only ever a shuffled list of
 * symbol ids, each appearing exactly twice; matching, flipping and
 * scoring live in the screen's state. Kept here so the deck's shape
 * (right size, honest pairs) can be checked without a device.
 */
object MemoryLogic {

    /** Glyphs the cards can carry; a game deals the first [pairs] of them. */
    val SYMBOLS: List<String> = listOf("★", "♥", "●", "▲", "■", "◆", "✿", "☀")

    /** A shuffled deck of [pairs] symbol ids, each id exactly twice. */
    fun newDeck(pairs: Int = 6, random: Random = Random.Default): List<Int> {
        val usable = minOf(pairs, SYMBOLS.size)
        val ids = (0 until usable).toList()
        return (ids + ids).shuffled(random)
    }
}
