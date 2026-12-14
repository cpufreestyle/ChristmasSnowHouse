package com.trae.pico.christmas.content
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class StarwayTest {
    @Test fun allTargetsAreForwardAndComfortableAtEveryWave() {
        assertTrue(atan2(Starway.OFFSET,Starway.DEPTH)<Math.toRadians(30.0))
        val g=Starway()
        for(t in listOf(0f,15f,30f)) {
            for((i,x) in listOf(-.12f,0f,.12f,-.062f,.062f).withIndex()) {
                val whenGrab=t+i*2f
                assertTrue(g.round.grab(1,whenGrab))
                assertTrue(g.release(1,whenGrab+.22f,.19f,.14f,.05f,x)!!.hit)
                g.advance(whenGrab+1.1f) { _,route,reward ->
                    assertEquals(g.routes.choose(x),route)
                    assertNotNull(reward)
                }
            }
        }
        assertEquals(15,g.round.feeds)
        assertTrue(g.routes.finale)
        assertTrue(g.round.crowned)
    }
    @Test fun actualPreviewAndFlightStayMatchedEvenAtDeadline() {
        val g=Starway()
        assertTrue(g.round.grab(0,0f))
        g.release(0,.4f,.14f,.13f,0f,0f)
        g.advance(1.2f) { _,route,_ -> assertEquals(StarTarget.WHALE,route) }
        assertTrue(g.round.grab(1,44f))
        assertTrue(g.round.grab(0,44f))
        g.release(1,44.86f,.16f,.1f,0f,-.12f)
        g.release(0,44.99f,.16f,.1f,0f,.12f)
        assertFalse(g.advance(45f){_,_,_->fail()})
        val result=mutableListOf<StarTarget>()
        assertTrue(g.advance(46f){_,which,_->result+=which})
        assertEquals(listOf(StarTarget.TRAIN,StarTarget.BELL),result)
        assertEquals(1,g.round.pairs)
        assertEquals(600,g.round.score) // three base hits and one synchronized pair
        assertEquals(550,g.routes.totalBonus) // 50 train, 200 bell pair, 300 bridge
        assertEquals(1150,g.score)
        assertFalse(g.advance(85f){_,_,_->fail()})
    }
    @Test fun invalidTrackingOrOvershootCannotForgeFinale() {
        val g=Starway()
        g.round.grab(0,0f)
        assertNull(g.release(0,.3f,.15f,.12f,.03f,Float.NaN))
        g.round.grab(1,31f)
        assertEquals(WhaleRound.Result.OFF_TARGET,g.release(1,31.5f,.35f,.18f,.04f,.28f)!!.result)
        g.advance(40f){_,_,reward->assertNull(reward)}
        assertEquals(0,g.score)
        assertEquals(0,g.routes.visited)
    }
}
