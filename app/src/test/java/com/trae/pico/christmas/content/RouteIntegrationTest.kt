package com.trae.pico.christmas.content

import com.trae.pico.christmas.content.StarTarget.*
import org.junit.Assert.*
import org.junit.Test

/** Cross-check using v1.1 WhaleRound directly, independent of the headset UI. */
class RouteIntegrationTest {
    private val game = WhaleRound()
    private val route = StarRoutes()
    private val targetAtRelease = arrayOfNulls<StarTarget>(2)
    private val awards = mutableListOf<StarRoutes.Reward>()

    private fun launch(hand: Int, now: Float, travel: Float, distance: Float = .14f, error: Float = 0f): Boolean {
        game.release(hand, now, distance, .12f, .1f, error, false) ?: return false
        targetAtRelease[hand] = route.choose(travel)
        return true
    }

    private fun tick(now: Float): Boolean = game.advance(now) {
        val target = checkNotNull(targetAtRelease[it.star.hand])
        if (it.star.hit) awards.add(route.hit(target, it.star.twin)) else route.miss()
        targetAtRelease[it.star.hand] = null
    }

    @Test fun preBellFlightAwardsFinaleOnceEvenOnLateFrame() {
        assertTrue(game.grab(0, 0f))
        assertTrue(launch(0, .3f, -.11f))
        tick(2f)
        assertTrue(game.grab(1, 12f))
        assertTrue(launch(1, 12.3f, 0f))
        tick(14f)
        assertTrue(game.grab(0, 44f))
        assertTrue(game.grab(1, 44f))
        assertTrue(launch(1, 44.99f, .09f))
        assertFalse(launch(0, 45f, -.1f))
        assertFalse(tick(45f))
        assertEquals(2, route.visited)
        assertEquals(150, route.totalBonus)
        assertTrue(tick(70f))
        assertEquals(StarRoutes.Reward(350, true, true), awards.last())
        assertEquals(500, route.totalBonus)
        assertEquals(300, game.score)
        assertEquals(3, game.feeds)
        assertFalse(tick(72f))
        assertEquals(1, awards.count { it.finale })
        assertEquals(500, route.totalBonus)
    }

    @Test fun rightThenLeftSimultaneousTwinStaysBoundToItsOwnRoute() {
        assertTrue(game.grab(0, 0f))
        assertTrue(game.grab(1, 0f))
        assertTrue(launch(1, .2f, -.1f))
        assertTrue(launch(0, .2f, .1f))
        assertFalse(launch(1, .21f, 0f))
        tick(5f)
        assertEquals(listOf(50, 200), awards.map { it.bonus })
        assertEquals(1, game.pairs)
        assertEquals(2, game.feeds)
        assertEquals(500, game.score)
        assertEquals(750, game.score + route.totalBonus)
        assertEquals(0, route.chain)
    }

    @Test fun offTargetOrShortCannotCompleteTourOrForgeTwins() {
        game.grab(0, 0f)
        launch(0, .1f, -.07f)
        tick(2f)
        game.grab(1, 3f)
        launch(1, 3.3f, 0f)
        tick(5f)
        game.grab(0, 31f)
        game.grab(1, 31f)
        launch(1, 31.2f, .08f, error = .6f)
        launch(0, 31.25f, .1f, distance = .05f)
        assertTrue(tick(47f))
        assertFalse(route.finale)
        assertEquals(2, route.hits)
        assertEquals(game.feeds, route.hits)
        assertEquals(150, route.totalBonus)
        assertEquals(0, game.pairs)
        assertEquals(300, game.score)
    }

    @Test fun anySingleRouteCanUnlockFiveGiftsAndOriginalCrown() {
        for (lateral in listOf(-.095f, 0f, .095f)) {
            val round = WhaleRound()
            val ledger = StarRoutes()
            for (i in 0..7) {
                val t = 2f * i
                assertTrue(round.grab(1, t))
                val star = round.release(1, t + .2f, .2f, .15f, 0f, 0f, false)!!
                assertTrue(star.hit)
                round.advance(t + 1f) { ledger.hit(ledger.choose(lateral), it.star.twin) }
                assertEquals(i + 1, round.feeds)
                assertEquals(round.feeds, ledger.hits)
            }
            assertEquals(1, ledger.visited)
            assertFalse(ledger.finale)
            assertTrue(round.crowned)
        }
    }
}
