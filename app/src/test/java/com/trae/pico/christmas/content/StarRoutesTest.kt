package com.trae.pico.christmas.content

import com.trae.pico.christmas.content.StarTarget.BELL
import com.trae.pico.christmas.content.StarTarget.TRAIN
import com.trae.pico.christmas.content.StarTarget.WHALE
import org.junit.Assert.*
import org.junit.Test

class StarRoutesTest {
    private val routes = StarRoutes()

    @Test fun aimSwitchesAtInclusiveThresholdsInMetres() {
        assertEquals(TRAIN, routes.choose(-.062f))
        assertEquals(TRAIN, routes.choose(-.5f))
        assertEquals(WHALE, routes.choose(-.061999f))
        assertEquals(WHALE, routes.choose(0f))
        assertEquals(WHALE, routes.choose(.061999f))
        assertEquals(BELL, routes.choose(.062f))
        assertEquals(BELL, routes.choose(.5f))
        for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY))
            assertEquals(WHALE, routes.choose(bad))
        assertEquals(0, routes.visited)
    }

    @Test fun whaleAloneKeepsBaseScoringEvenForTwins() {
        repeat(10) {
            assertEquals(0, routes.nextBonus(WHALE))
            assertEquals(StarRoutes.Reward(0, false, it == 0), routes.hit(WHALE, twin = it % 2 == 1))
        }
        assertEquals(10, routes.hits)
        assertEquals(1, routes.visited)
        assertFalse(routes.finale)
        assertEquals(0, routes.totalBonus)
    }

    @Test fun trainRampCapsAndRestartsOnSwitch() {
        for (expected in listOf(50, 100, 150, 150, 150)) {
            assertEquals(expected, routes.nextBonus(TRAIN))
            assertEquals(expected, routes.hit(TRAIN).bonus)
        }
        assertEquals(3, routes.chain)
        assertEquals(100, routes.hit(WHALE).bonus)
        assertEquals(0, routes.chain)
        assertEquals(0, routes.hit(WHALE).bonus)
        assertEquals(50, routes.hit(TRAIN).bonus)
        assertEquals(750, routes.totalBonus)
    }

    @Test fun bellEnhancesOnlyTheStarMarkedTwin() {
        assertEquals(50, routes.hit(BELL).bonus)
        assertEquals(200, routes.hit(BELL, twin = true).bonus)
        assertEquals(50, routes.hit(BELL).bonus)
        assertEquals(300, routes.totalBonus)
        assertEquals(1, routes.visited)
        assertEquals(3, routes.hits)
        assertEquals(0, routes.chain)
    }

    @Test fun missesCannotGrantOrEraseEarnedRewards() {
        routes.miss()
        assertEquals(0, routes.totalBonus)
        assertEquals(0, routes.hits)
        routes.hit(TRAIN)
        routes.hit(TRAIN)
        routes.miss()
        assertEquals(0, routes.chain)
        assertEquals(50, routes.nextBonus(TRAIN))
        assertEquals(100, routes.nextBonus(WHALE))
        assertEquals(2, routes.hits)
        assertEquals(1, routes.visited)
        assertEquals(150, routes.totalBonus)
        routes.hit(BELL)
        routes.miss()
        assertFalse(routes.finale)
        assertEquals(StarRoutes.Reward(400, true, true), routes.hit(WHALE))
        routes.miss()
        assertTrue(routes.finale)
        assertEquals(600, routes.totalBonus)
    }

    @Test fun allSixToursAllowRepeatsAndCelebrateExactlyOnce() {
        val all = listOf(WHALE, TRAIN, BELL)
        for (a in all) for (b in all.filter { it != a }) {
            routes.reset()
            val c = all.single { it != a && it != b }
            val sequence = listOf(a, a, b, a, b, c, c, b, a, c)
            val awards = sequence.map { target ->
                val preview = routes.nextBonus(target)
                val award = routes.hit(target)
                assertEquals(preview, award.bonus)
                award
            }
            assertEquals(3, awards.count { it.first })
            assertEquals(1, awards.count { it.finale })
            assertTrue(awards[5].finale)
            assertEquals(if (c == WHALE) 400 else 350, awards[5].bonus)
            assertEquals(awards.sumOf { it.bonus }, routes.totalBonus)
            assertEquals(3, routes.visited)
            assertEquals(10, routes.hits)
            assertTrue(routes.finale)
        }
    }

    @Test fun repeatedPreviewsCannotConsumeTheFinaleOrTwin() {
        routes.hit(TRAIN)
        routes.hit(WHALE)
        repeat(50) { assertEquals(350, routes.nextBonus(BELL)) }
        assertEquals(2, routes.visited)
        assertFalse(routes.finale)
        assertEquals(StarRoutes.Reward(500, true, true), routes.hit(BELL, twin = true))
        assertEquals(StarRoutes.Reward(200, false, false), routes.hit(BELL, twin = true))
        assertEquals(50, routes.nextBonus(BELL))
        assertEquals(850, routes.totalBonus)
    }

    @Test fun replayRearmsTourAndClearsChainAndReturnCredit() {
        repeat(2) {
            routes.hit(BELL)
            routes.hit(WHALE)
            assertTrue(routes.hit(TRAIN).finale)
            routes.hit(TRAIN)
            routes.reset()
            assertEquals(0, routes.hits)
            assertEquals(0, routes.visited)
            assertEquals(0, routes.chain)
            assertEquals(0, routes.totalBonus)
            assertFalse(routes.finale)
            assertEquals(0, routes.nextBonus(WHALE))
            assertEquals(50, routes.nextBonus(TRAIN))
            assertEquals(50, routes.nextBonus(BELL))
        }
    }
}
