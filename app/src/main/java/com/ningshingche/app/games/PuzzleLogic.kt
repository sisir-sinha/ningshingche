package com.ningshingche.app.games

import kotlin.random.Random

/**
 * The sliding tile puzzle (8- and 15-puzzle), as pure board logic.
 *
 * A board is a row-major list of tile numbers: `1..n-1` are the tiles and
 * `0` is the empty space, solved when the list reads `1, 2, …, n-1, 0`.
 * Shuffling walks random legal slides from the solved board, which is
 * solvable by construction — no parity checks needed.
 */
object PuzzleLogic {

    fun solved(size: Int): List<Int> = (1 until size * size).toList() + 0

    fun isSolved(board: List<Int>): Boolean =
        board.indices.all { index -> board[index] == (index + 1) % board.size }

    fun blankIndex(board: List<Int>): Int = board.indexOf(0)

    fun shuffled(size: Int, random: Random = Random.Default): List<Int> {
        var board = solved(size)
        val steps = size * size * 24
        var previousBlank = -1
        repeat(steps) {
            val options = slideTargets(board, size).filter { it != previousBlank }
            if (options.isEmpty()) return@repeat
            val target = options[random.nextInt(options.size)]
            previousBlank = blankIndex(board)
            board = slide(board, size, target) ?: board
        }
        // A walk can in principle come home; never hand out a prize.
        return if (isSolved(board)) shuffled(size, random) else board
    }

    /** Positions whose tile can slide into the blank right now. */
    fun slideTargets(board: List<Int>, size: Int): List<Int> {
        val blank = blankIndex(board)
        if (blank < 0) return emptyList()
        val br = blank / size
        val bc = blank % size
        val targets = mutableListOf<Int>()
        if (br > 0) targets.add(blank - size)
        if (br < size - 1) targets.add(blank + size)
        if (bc > 0) targets.add(blank - 1)
        if (bc < size - 1) targets.add(blank + 1)
        return targets
    }

    /** The board after sliding the tile at [position], or null if it cannot slide. */
    fun slide(board: List<Int>, size: Int, position: Int): List<Int>? {
        if (position !in slideTargets(board, size)) return null
        val blank = blankIndex(board)
        val next = board.toMutableList()
        next[blank] = next[position]
        next[position] = 0
        return next
    }
}
