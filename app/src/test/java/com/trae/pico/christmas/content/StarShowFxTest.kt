package com.trae.pico.christmas.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class StarShowFxTest {
    private val fx = StarShowFx()
    private val out = FloatArray(4)
    private val caps = intArrayOf(110,54,54,54,110,54,54)
    private val times = floatArrayOf(1.60f,1.16f,1.16f,1.16f,2.60f,1.16f,6.4f)
    private fun count(k: Int, t: Float, n: Int = caps[k]) =
        (0 until n).count { fx.burst(k,t,it,n,out) }

    @Test fun localEnvelopesIncludeParticleRadius() {
        for (k in 0..6) {
            var maxR = 0f; var maxY = 0f; var peak = 0
            val max = when (k) { 0 -> .38f; 4 -> .78f; else -> .26f }
            for (frame in 0..ceil(times[k]*120).toInt()) {
                var n = 0
                for (i in 0 until caps[k]) {
                    if (!fx.burst(k,frame/120f,i,caps[k],out)) {
                        assertTrue(out.all { it == 0f }); continue
                    }
                    n++
                    assertTrue(out.all { it.isFinite() })
                    val (x,y,z,s) = out
                    assertTrue(s in .08f..4.1f)
                    maxR = max(maxR, sqrt(x*x+y*y+z*z) + .004f*s)
                    maxY = max(maxY, abs(y) + .004f*s)
                }
                peak = max(n,peak)
            }
            println("kind=$k peak=$peak maxRadius=$maxR maxAbsY=$maxY")
            assertTrue("kind=$k radius=$maxR", maxR <= max)
            if (k == 4) assertTrue(maxY <= .48f)
            assertTrue(peak in 1..if (k==6) 12 else caps[k])
        }
    }

    @Test fun invalidAndExpiredSlotsNeverLeakIntoReplay() {
        for (k in 0..6) {
            for (age in listOf(-.1f,Float.NaN,Float.POSITIVE_INFINITY))
                assertFalse(fx.burst(k,age,0,caps[k],out))
            for (i in listOf(-1,2)) assertFalse(fx.burst(k,.45f,i,2,out))
            assertFalse(fx.burst(k,.4f,caps[k],512,out))
            if (k==6) continue
            assertEquals(0,count(k,0f)); assertEquals(0,count(k,times[k])); assertEquals(0,count(k,90f))
            assertTrue(count(k,.43f)>0)
        }
        assertFalse(fx.burst(-1,.35f,0,20,out))
        assertFalse(fx.burst(2,.35f,0,20,FloatArray(3)))
    }

    @Test fun choreographyHasOrderedBeatsAndDistinctSilhouettes() {
        assertTrue(count(0,.09f) < count(0,.72f))
        assertTrue(count(0,1.42f) < count(0,.72f))
        assertEquals(36,count(1,.91f))
        assertEquals(34,count(3,.13f)); assertEquals(54,count(3,.6f))
        val widths = mutableListOf<Float>()
        for (t in listOf(.31f,.99f,1.81f)) {
            var width = 0f
            for (i in 0 until 110) if (fx.burst(4,t,i,110,out)) width=max(width,abs(out[0]))
            widths += width
        }
        assertTrue(widths[0]>.40f && widths[1]<.10f && widths[2]>.62f)
        assertEquals(110,count(4,1.88f)); assertEquals(60,count(4,2.36f))
        val signatures = (1..5).map { k ->
            (0 until 8).map { i -> fx.burst(k,.54f,i,caps[k],out); out.contentHashCode() }
        }
        assertEquals(5,signatures.distinct().size)
    }

    @Test fun deterministicSeekingDoesNotDependOnFrameRate() {
        val prev = FloatArray(4)
        for (k in 0..6) for (i in 0 until caps[k]) {
            val a = fx.burst(k,.438f,i,caps[k],prev)
            fx.burst(4,2f,19,110,out)
            assertEquals(a,fx.burst(k,.438f,i,caps[k],out))
            assertArrayEquals(prev,out,0f)
        }
        for (i in 0 until 12) {
            fx.burst(6,0f,i,54,prev); fx.burst(6,6.4f,i,54,out)
            assertArrayEquals(prev,out,0f)
        }
        assertEquals(12,count(6,Float.MAX_VALUE))
    }
}
