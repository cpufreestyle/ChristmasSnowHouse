package com.trae.pico.christmas.content

import kotlin.math.abs
import kotlin.math.min

/** Seconds are monotonic scene time. An in-flight star belongs to the round it left in. */
internal class WhaleRound {
    companion object {
        const val DURATION = 45f
        const val FLIGHT = .76f
        const val SYNC = .18f
    }

    enum class Result { SHORT, OFF_TARGET, HIT, PERFECT }
    data class Throw(val hand: Int, val released: Float, val result: Result, val twin: Boolean) {
        val hit get() = result == Result.HIT || result == Result.PERFECT
    }
    data class Award(val star: Throw, val points: Int, val combo: Int, val feeds: Int)

    private val holds = FloatArray(2) { -1f }
    private val flights = mutableListOf<Throw>()
    private var start = -1f
    private var lastHit = -10f
    var finished = false
        private set
    var score = 0
        private set
    var combo = 0
        private set
    var feeds = 0
        private set
    var pairs = 0
        private set
    var fragments = 0
        private set
    val crowned get() = fragments == 3
    val started get() = start >= 0f
    fun elapsed(now: Float) = if (started) now - start else 0f
    fun closed(now: Float) = started && now >= start + DURATION
    fun wave(now: Float) = 1 + (elapsed(now) / 15f).toInt().coerceIn(0, 2)
    fun grab(hand: Int, now: Float): Boolean {
        if (closed(now) || holds[hand] >= 0f || flights.any { it.hand == hand }) return false
        if (!started) start = now
        holds[hand] = now
        return true
    }
    fun drop(hand: Int) { holds[hand] = -1f }

    // launchError is the horizontal offset from the projected arc to the whale at release.
    fun release(hand: Int, now: Float, distance: Float, lift: Float, forward: Float,
                launchError: Float, orbiting: Boolean): Throw? {
        val grabbed = holds[hand]
        drop(hand)
        if (grabbed < 0f || now < grabbed || closed(now)) return null
        val wave = wave(now)
        val tolerance = if (wave == 2) .69f else .47f
        val result = when {
            !(distance > .105f && (lift > .069f || forward > .085f)) -> Result.SHORT
            wave > 1 && !orbiting && abs(launchError) > tolerance -> Result.OFF_TARGET
            abs(launchError) < .32f && distance > .165f -> Result.PERFECT
            else -> Result.HIT
        }
        // Only the later star gets the pair bonus. Never turn a miss into a hit.
        val twin = (result == Result.HIT || result == Result.PERFECT) && flights.any {
            it.hand != hand && it.hit && grabbed < it.released &&
                now >= it.released && now <= it.released + SYNC
        }
        return Throw(hand, now, result, twin).also { flights.add(it) }
    }

    /** Settle in launch order, not left-hand order. Returns true once, when the result is final. */
    fun advance(now: Float, onAward: (Award) -> Unit): Boolean {
        if (finished) return false
        while (flights.isNotEmpty() && now >= flights.first().released + FLIGHT) {
            val star = flights.removeAt(0)
            var points = 0
            if (star.hit) {
                combo = if (star.released - lastHit < 4f) min(5, combo + 1) else 1
                lastHit = star.released
                points = 100 * combo
                if (star.result == Result.PERFECT) points += 150
                if (star.twin) { points += 200; pairs++ }
                score += points
                feeds++
                if (feeds > 5 && !crowned && (star.twin || star.result == Result.PERFECT)) fragments++
            } else combo = 0
            onAward(Award(star, points, combo, feeds))
        }
        if (!closed(now) || flights.isNotEmpty()) return false
        holds.fill(-1f)
        finished = true
        return true
    }
}

/** A fresh, uninterrupted pinch after an open palm, never a hold left over from the round. */
internal class ReplayLatch {
    private var armed = false
    private var since = -1f
    fun progress(now: Float, strength: Float?): Float {
        if (strength == null) {
            armed = false
            since = -1f
        } else if (strength < .32f) {
            armed = true
            since = -1f
        } else if (armed && strength > .68f && since < 0f) since = now
        return if (since < 0f) 0f else ((now - since) / .9f).coerceIn(0f, 1f)
    }
}
