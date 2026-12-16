package com.trae.pico.christmas.content

internal enum class StarTarget { WHALE, TRAIN, BELL }

/**
 * One ledger per WhaleRound. Pin choose() at the accepted release (one target per
 * hand). Only settle in WhaleRound.advance's launch order: hit() once per HIT or
 * PERFECT with that star's own twin flag, miss() once per SHORT or OFF_TARGET.
 * Rejected releases and tracking drops are not throws. No separate clock: a star
 * released before the bell can still complete the tour when its flight lands.
 *
 * Add totalBonus to the base round score once. Gift feeds, combo and crown remain
 * WhaleRound's responsibility, regardless of which route earned the feed.
 */
internal class StarRoutes {
    /** finale is an event on this award; StarRoutes.finale is the persistent state. */
    data class Reward(val bonus: Int, val finale: Boolean, val first: Boolean)

    private val seen = mutableSetOf<StarTarget>()
    private var previous: StarTarget? = null
    val visited: Int get() = seen.size
    val finale: Boolean get() = visited == 3
    var hits: Int = 0
        private set
    var chain: Int = 0
        private set
    var totalBonus: Int = 0
        private set

    /** Signed horizontal travel in metres relative to the player, not world X. */
    fun choose(lateral: Float): StarTarget = when {
        !lateral.isFinite() -> StarTarget.WHALE
        lateral <= -.062f -> StarTarget.TRAIN
        lateral >= .062f -> StarTarget.BELL
        else -> StarTarget.WHALE
    }

    private fun completes(target: StarTarget) = visited == 2 && target !in seen

    private fun bonus(target: StarTarget, twin: Boolean): Int {
        val route = when (target) {
            StarTarget.WHALE -> if (previous != null && previous != StarTarget.WHALE) 100 else 0
            StarTarget.TRAIN -> 50 * minOf(3, chain + 1)
            StarTarget.BELL -> if (twin) 200 else 50
        }
        return route + if (completes(target)) 300 else 0
    }

    /** Next successful solo throw, including a possible one-off tour bonus. Pure preview. */
    fun nextBonus(target: StarTarget): Int = bonus(target, twin = false)

    fun hit(target: StarTarget, twin: Boolean = false): Reward {
        val reward = Reward(bonus(target, twin), completes(target), target !in seen)
        seen.add(target)
        chain = if (target == StarTarget.TRAIN) minOf(3, chain + 1) else 0
        previous = target
        hits++
        totalBonus += reward.bonus
        return reward
    }

    /** A miss only stops the train streak. Progress, return credit and earned points survive. */
    fun miss() { chain = 0 }

    fun reset() {
        seen.clear()
        previous = null
        hits = 0
        chain = 0
        totalBonus = 0
    }
}
