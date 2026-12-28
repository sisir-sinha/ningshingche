package com.ningshingche.app.games

import kotlin.random.Random

/**
 * সংখ্যা খোঁজ — number hunt. The grid is a shuffled run of 1..count; the
 * player taps the numbers in ascending order against the clock. The
 * screen owns the order tracking; this is the honest permutation.
 */
object NumberLogic {

    /** 1..count shuffled — every number once, in no order. */
    fun newGrid(count: Int = 25, random: Random = Random.Default): List<Int> =
        (1..count).shuffled(random)
}
