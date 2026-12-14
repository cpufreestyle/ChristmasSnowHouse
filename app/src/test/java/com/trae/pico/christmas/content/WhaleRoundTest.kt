package com.trae.pico.christmas.content

import org.junit.Assert.*
import org.junit.Test

class WhaleRoundTest {
    private val game=WhaleRound()
    private val awards=mutableListOf<WhaleRound.Award>()
    private fun tick(t:Float)=game.advance(t){ awards += it }
    private fun fire(hand:Int,t:Float,len:Float=.14f,error:Float=0f,orbit:Boolean=false)=
        game.release(hand,t,len,len,0f,error,orbit)
    private fun both() {
        assertTrue(game.grab(0,0f))
        assertTrue(game.grab(1,.02f))
    }
    @Test fun onlyFirstRealGrabStartsClock() {
        assertFalse(tick(120f))
        assertFalse(game.started)
        assertNull(fire(0,120f))
        assertTrue(game.grab(1,130f))
        assertEquals(1,game.wave(144.99f))
        assertEquals(2,game.wave(145f))
        assertEquals(3,game.wave(160f))
        assertFalse(game.closed(174.9f))
        assertTrue(game.closed(175f))
    }
    @Test fun simultaneousReleaseScoresOneBonusEvenWhenRightFirst() {
        both()
        assertFalse(fire(1,.5f)!!.twin)
        assertTrue(fire(0,.5f)!!.twin)
        tick(1.5f)
        assertEquals(listOf(1,0),awards.map { it.star.hand })
        assertEquals(listOf(100,400),awards.map { it.points })
        assertEquals(500,game.score)
        assertEquals(1,game.pairs)
        assertEquals(2,game.feeds)
    }
    @Test fun exactWindowIncluded() {
        both()
        fire(0,.5f)
        assertTrue(fire(1,.5f+WhaleRound.SYNC)!!.twin)
    }
    @Test fun lateReleaseIsTwoSoloHits() {
        both()
        fire(0,.5f)
        assertFalse(fire(1,.681f)!!.twin)
        tick(2f)
        assertEquals(300,game.score)
        assertEquals(0,game.pairs)
    }
    @Test fun overlappingHoldsRequired() {
        game.grab(1,0f)
        fire(1,.5f)
        game.grab(0,.51f)
        assertFalse(fire(0,.56f)!!.twin)
    }
    @Test fun noForgedSecondReleaseOrMidflightRegrab() {
        game.grab(0,0f)
        fire(0,.2f)
        assertNull(fire(0,.21f))
        assertFalse(game.grab(0,.22f))
        tick(1f)
        assertEquals(1,game.feeds)
        assertTrue(game.grab(0,1.5f))
    }
    @Test fun lateWavesRequireAimEvenForPair() {
        both()
        assertEquals(WhaleRound.Result.OFF_TARGET,fire(0,16f,error=.72f)!!.result)
        assertFalse(fire(1,16.05f,error=.25f)!!.twin)
        tick(17f)
        assertEquals(100,game.score)
        assertEquals(1,game.feeds)
        game.grab(0,30f)
        assertEquals(WhaleRound.Result.OFF_TARGET,fire(0,31f,error=.50f)!!.result)
    }
    @Test fun shortFailsButOrbitKeepsSoloForgiveness() {
        both()
        assertEquals(WhaleRound.Result.SHORT,fire(0,26f,len=.07f)!!.result)
        val second=fire(1,26.07f,error=2f,orbit=true)!!
        assertEquals(WhaleRound.Result.HIT,second.result)
        assertFalse(second.twin)
        tick(27f)
        assertEquals(100,game.score)
    }
    @Test fun trackingDropIsNotAThrow() {
        both()
        game.drop(0)
        assertNull(fire(0,.5f))
        assertFalse(fire(1,.5f)!!.twin)
        tick(2f)
        assertEquals(1,game.feeds)
    }
    @Test fun lastValidStarCanLandAfterDeadlineButResultsNeverDrift() {
        both()
        fire(1,44.99f,len=.19f)
        assertNull(fire(0,45f))
        assertFalse(game.grab(0,45.01f))
        assertFalse(tick(45f))
        assertFalse(game.finished)
        assertTrue(tick(45.8f))
        assertTrue(game.finished)
        assertEquals(250,game.score)
        assertFalse(tick(58f))
        assertEquals(1,awards.size)
        assertEquals(250,game.score)
    }
    @Test fun comboCapsAndDecaysInReleaseTimeNotFrameTime() {
        for(i in 0..5) {
            val t=i*1.3f
            game.grab(0,t)
            fire(0,t+.1f)
            tick(t+1f)
        }
        assertEquals(5,game.combo)
        assertEquals(2000,game.score)
        game.grab(1,12f)
        fire(1,12.1f)
        tick(13f)
        assertEquals(1,game.combo)
        assertEquals(2100,game.score)
    }
    @Test fun replayNeedsFreshOpenAndUninterruptedPinch() {
        val latch=ReplayLatch()
        assertEquals(0f,latch.progress(2f,1f),0f)
        latch.progress(3f,.0f)
        latch.progress(3.1f,.8f)
        assertTrue(latch.progress(3.5f,.8f) in .4f.. .5f)
        latch.progress(3.6f,null)
        assertEquals(0f,latch.progress(4.5f,.9f),0f)
        latch.progress(5f,.0f)
        latch.progress(5.1f,1f)
        assertEquals(1f,latch.progress(6.1f,1f),0f)
    }
    @Test fun masteryRequiresThreePostGiftPrecisionHitsNotJustFarming() {
        for(i in 0..9) {
            val t=i*1.3f
            game.grab(0,t)
            fire(0,t+.1f,len=if(i==5).12f else .2f)
            tick(t+1f)
            if(i<=5)assertEquals(0,game.fragments)
            if(i==7)assertFalse(game.crowned)
        }
        assertTrue(game.crowned)
        assertEquals(3,game.fragments)
    }
    @Test fun synchronizedPerfectOnSameStarDoesNotCountTwice() {
        for(i in 0..4) {
            val t=i*1.3f
            game.grab(0,t)
            fire(0,t+.1f)
            tick(t+1f)
        }
        game.grab(0,7f)
        game.grab(1,7f)
        fire(0,7.2f)
        assertTrue(fire(1,7.22f,len=.2f)!!.twin)
        tick(8.1f)
        assertEquals(1,game.fragments)
    }
}
