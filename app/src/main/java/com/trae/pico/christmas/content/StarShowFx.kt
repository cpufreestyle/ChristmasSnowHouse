package com.trae.pico.christmas.content

import kotlin.math.*

/**
 * Local, seekable choreography. No scene graph or allocations in burst().
 * Pass the same four-float scratch buffer for each pooled 4 mm pin.
 * The caller moves the anchor, rotates to local yaw, and hides false slots.
 * Coordinates are metres; +y is up and +z faces the visitor.
 */
internal class StarShowFx {
    private val tau = 6.2831853f
    private val starX = FloatArray(11) { sin(tau * it / 10f) * if (it % 2 == 0) .358f else .166f }
    private val starY = FloatArray(11) { cos(tau * it / 10f) * if (it % 2 == 0) .358f else .166f }
    private fun smooth(x: Float): Float {
        val v = x.coerceIn(0f, 1f)
        return v * v * (3f - 2f * v)
    }
    private fun gate(t: Float, on: Float, off: Float, rise: Float, fall: Float) =
        smooth((t - on) / rise) * smooth((off - t) / fall)
    private fun put(out: FloatArray, x: Float, y: Float, z: Float, scale: Float): Boolean {
        if (scale < .085f) return false
        out[0] = x; out[1] = y; out[2] = z; out[3] = scale
        return true
    }

    fun burst(kind: Int, age: Float, i: Int, count: Int, out: FloatArray): Boolean {
        if (out.size < 4) return false
        out[0] = 0f; out[1] = 0f; out[2] = 0f; out[3] = 0f
        val cap = if (kind == 0 || kind == 4) 110 else 54
        if (age < 0f || !age.isFinite() || i < 0 || i >= min(count, cap)) return false
        return when (kind) {
            0 -> age < 1.60f && unwrap(age, i, out)
            4 -> age < 2.60f && constellation(age, i, out)
            6 -> glint(age, i, out)
            in 1..3, 5 -> {
                val light = gate(age, 0f, 1.16f, .105f, .37f)
                if (light <= 0f) return false
                val grow = .18f + .82f * smooth(age / .39f)
                when (kind) {
                    1 -> ripple(age, i, out, light)
                    2 -> wheels(age, i, out, light, grow)
                    3 -> bell(age, i, out, light, grow)
                    else -> twin(age, i, out, light, grow)
                }
            }
            else -> false
        }
    }

    // The loose ends first pull apart, curl in opposite directions, then lift away.
    private fun unwrap(t: Float, i: Int, out: FloatArray): Boolean {
        val side = if (i % 2 == 0) -1f else 1f
        val u = (i / 2) / 54f
        val a = t - .64f * u
        val light = gate(a, 0f, .96f, .13f, .31f)
        if (light <= 0f) return false
        val q = smooth(a / .96f)
        val turn = q * tau * 1.17f
        val radius = .064f * smooth(a / .24f)
        val x = side * (.028f + .146f * smooth(a / .34f) + radius * sin(turn))
        val y = -.066f + .322f * q + .029f * sin(tau * q)
        return put(out, x, y, -.028f - .09f * q + radius * cos(turn),
            light * (2.58f - 1.64f * u) * if (i % 5 == 0) 1.18f else 1f)
    }

    // Whale: one travelling water ring with a six-rayed, faster leading splash.
    private fun ripple(t: Float, i: Int, out: FloatArray, light: Float): Boolean {
        val a = if (i < 36) i * tau / 36f + .83f * t else (i - 36) / 3 * tau / 6f - .38f * t
        val rim = i < 36
        val r = if (rim) .038f + .164f * (1f - (1f - t / 1.16f).pow(3))
            else (.224f - .024f * (i % 3)) * smooth(t / .49f)
        val strength = if (rim) 1.99f + .62f * cos(6f * a - 5f * t)
            else (2.9f - .72f * (i % 3)) * smooth((.78f - t) / .36f)
        return put(out, r * cos(a), r * sin(a), .027f + .024f * sin(3f * a + 3f * t), light * strength)
    }

    // Train: two linked turning wheels and steam drifting to the left.
    private fun wheels(t: Float, i: Int, out: FloatArray, light: Float, grow: Float): Boolean {
        if (i < 40) {
            val side = if (i < 20) -1f else 1f
            val j = i % 20
            val a = j * tau / 16f - 4.5f * t
            val r = if (j < 16) .066f else .031f
            val angle = if (j < 16) a else (j - 16) * tau / 4f - 4.5f * t
            return put(out, (.084f * side + r * cos(angle)) * grow, (-.044f + r * sin(angle)) * grow,
                .024f, light * (if (j < 16) 1.72f else 2.65f))
        }
        val u = (i - 40) / 13f
        val v = smooth((t - .29f * u) / .75f)
        return put(out, -.084f - .079f * v + .016f * sin(8f * v), .029f + .117f * v,
            .035f, light * sin(v * 3.1415927f) * (2.8f - u))
    }

    // Bell: a swinging flared outline, separate clapper, then two answering arcs.
    private fun bell(t: Float, i: Int, out: FloatArray, light: Float, grow: Float): Boolean {
        val side = if (i % 2 == 0) -1f else 1f
        if (i >= 34) {
            val q = ((i - 34) / 2f).toInt() / 9f
            val a = (q - .5f) * 1.4f
            val radius = .132f + .092f * smooth((t - .18f) / .73f)
            return put(out, side * radius * cos(a), radius * sin(a), .018f,
                light * smooth((t - .18f) / .16f) * 1.78f)
        }
        val j = i / 2
        val u = j / 12f
        val x = side * when {
            j < 13 -> .077f * sin(min(1f, u * 2.9f) * tau / 4f) + .034f * u.pow(5)
            j < 16 -> .111f * (16 - j) / 4f
            else -> .010f
        }
        val y = if (j < 13) .111f - .178f * u else if (j < 16) -.067f else -.096f
        val a = .42f * sin(t * 12f) * (1f - t / 1.16f)
        return put(out, (x * cos(a) - y * sin(a)) * grow, (x * sin(a) + y * cos(a)) * grow,
            .034f, light * (if (j == 16) 3.1f else 2f))
    }

    // A two-lobed signature for a synchronized toss or a five-hit streak.
    private fun twin(t: Float, i: Int, out: FloatArray, light: Float, grow: Float): Boolean {
        val a = tau * (i / 54f + .84f * t)
        val r = grow * (.98f + .02f * sin(6f * t))
        return put(out, .206f * sin(a) * r, .088f * sin(a * 2f) * r, .048f * cos(a),
            light * (1.06f + 2.17f * (1f - (i % 27) / 27f).pow(3)))
    }

    // The three paths converge first. A star unfolds only once they have met.
    // The tilted orbital arcs then recede, leaving the gold star as the last beat.
    private fun constellation(t: Float, i: Int, out: FloatArray): Boolean {
        val lane = i % 3 - 1
        val u = (i / 3) / 36f
        val meet = smooth((t - .29f * u) / .74f)
        val bloom = smooth((t - .89f - .11f * u) / .77f)
        val x = lane * .552f * (1f - meet) + .041f * sin(meet * tau)
        val y = (if (lane == 0) .345f else -.20f) * (1f - meet) + .062f * sin(meet * 3.141593f)
        val z = .071f * sin(meet * tau + lane) * (1f - meet)
        val outline = i < 60
        val light = gate(t, u * .29f, if (outline) 2.60f else 2.31f, .105f, .49f)
        val endX: Float; val endY: Float; val endZ: Float
        if (outline) {
            val j = i / 6
            val w = (i % 6) / 6f
            endX = starX[j] + (starX[j + 1] - starX[j]) * w
            endY = starY[j] + (starY[j + 1] - starY[j]) * w
            endZ = .058f
        } else {
            val a = (i - 60) * tau / 50f + t * 1.09f
            endX = .674f * cos(a)
            endY = .206f * sin(a) + .093f * cos(a)
            endZ = .167f * sin(a)
        }
        // Break the meeting point into a small core rather than overdrawing all 110 pins.
        val arc = tau * i / 110f
        val w = (1f - meet) * (1f - u)
        val r = .045f * meet * (1f - bloom)
        val size = 1.05f + 1.48f * w + bloom * if (outline) (if (i % 6 == 0) 2.96f else 1.13f) else .51f
        return put(out, x + r * cos(arc) + bloom * endX, y + r * sin(arc) + bloom * endY,
            z + bloom * endZ, light * size)
    }

    // Sparse, continuous local orbit. Only these twelve slots can be active at rest.
    private fun glint(age: Float, i: Int, out: FloatArray): Boolean {
        if (i >= 12) return false
        val t = (age % 6.4f) / 6.4f
        val a = tau * (i / 12f + t)
        val v = (.5f + .5f * cos(2f * a + i * 1.31f)).pow(2)
        return put(out, .211f * cos(a), -.023f + .052f * sin(a * 2f), .113f * sin(a),
            .46f + 1.01f * v)
    }
}
