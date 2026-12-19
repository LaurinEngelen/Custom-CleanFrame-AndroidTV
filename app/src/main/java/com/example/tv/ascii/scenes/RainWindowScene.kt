package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Calm evening rain with distant glowing city windows, vertical streetlight
 * reflections streaking across wet pavement, and overlapping puddle ripples.
 */
class RainWindowScene : AsciiScene {
    override val id = "rain"
    override val displayName = "Abendregen"

    private data class PuddleRipple(
        var x: Double = 0.5,
        var y: Double = 0.85,
        var phase: Double = 0.0
    )

    private val ripples = Array(7) { PuddleRipple() }

    // Streetlight reflection columns along the horizon (x, isWarmAmber)
    private val lights = listOf(
        Pair(0.16, true),
        Pair(0.32, false),
        Pair(0.50, true),
        Pair(0.68, false),
        Pair(0.84, true)
    )

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        val cycle = 2.8
        for (i in ripples.indices) {
            val t = timeSec + i * (cycle / ripples.size)
            val idx = floor(t / cycle).toInt()
            ripples[i].phase = (t % cycle) / cycle
            ripples[i].x = 0.08 + 0.84 * AsciiMath.hash2D(idx, i + 1, 901).toDouble()
            ripples[i].y = 0.74 + 0.22 * AsciiMath.hash2D(idx, i + 13, 901).toDouble()
        }
    }

    override fun sampleCell(
        col: Int,
        row: Int,
        cols: Int,
        rows: Int,
        timeSec: Double,
        out: CellSample
    ) {
        val nx = col.toDouble() / cols.coerceAtLeast(1)
        val ny = row.toDouble() / rows.coerceAtLeast(1)

        // 1. Calm slanted rain streaks (evaluated first so foreground drops read sharply)
        var rain = 0.0
        for (layer in 0 until 3) {
            val speed = 0.19 + layer * 0.08
            val slant = 0.042
            val rc = ((nx - ny * slant) * cols * (1.0 + layer * 0.22)).toInt()
            val rr = ((ny - timeSec * speed) * rows * 0.52).toInt()
            val h = AsciiMath.hash2D(rc, rr, 331 + layer * 17)
            if (h > 0.962) {
                rain = maxOf(rain, 0.44 + 0.42 * (1.0 - layer * 0.20))
            }
        }
        if (rain > 0.18) {
            val nearWarm = ny in 0.42..0.95 && lights.any { abs(nx - it.first) < 0.06 && it.second }
            out.set(
                rain.toFloat(),
                if (nearWarm) 216 else 132,
                if (nearWarm) 196 else 178,
                if (nearWarm) 168 else 224,
                if (rain > 0.72) '|' else '/'
            )
            return
        }

        // 2. Wet pavement with overlapping puddle ripples & vertical light reflections (ny >= 0.72)
        if (ny >= 0.72) {
            var bestRing = 0.0
            for (r in ripples) {
                val dx = (nx - r.x) * 1.75
                val dy = (ny - r.y) * 2.4
                val dist = sqrt(dx * dx + dy * dy)
                val targetR = r.phase * 0.15
                val outer = exp(-((dist - targetR) * (dist - targetR)) / (2.0 * 0.0075 * 0.0075))
                val inner = exp(-((dist - targetR * 0.58) * (dist - targetR * 0.58)) / (2.0 * 0.006 * 0.006)) * 0.55
                val ring = (outer + inner) * (1.0 - r.phase)
                if (ring > bestRing) bestRing = ring
            }
            if (bestRing > 0.09) {
                val inten = (0.36 + bestRing * 0.54).coerceIn(0.0, 0.95).toFloat()
                out.set(inten, 138, 196, 232, if (bestRing > 0.46) 'o' else '~')
                return
            }

            // Vertical streetlight reflection streaks across the wet asphalt
            for ((lx, isWarm) in lights) {
                val dx = abs(nx - lx)
                val streakW = 0.024 + (ny - 0.72) * 0.06
                if (dx < streakW) {
                    val shimmer = AsciiMath.waveSin(timeSec * 1.5 + row * 1.8 + sin(col * 0.5))
                    val strength = (1.0 - dx / streakW) * (0.45 + 0.55 * shimmer) * (1.0 - (ny - 0.72) * 1.2)
                    if (strength > 0.12) {
                        out.set(
                            (0.24 + strength * 0.48).toFloat(),
                            if (isWarm) 224 else 118,
                            if (isWarm) 172 else 178,
                            if (isWarm) 104 else 224,
                            if (strength > 0.36) '=' else ':'
                        )
                        return
                    }
                }
            }

            out.set(0.16f, 28, 42, 62, '.')
            return
        }

        // 3. Distant glowing night-city skyline & warm window lights behind the rain
        val bIdx = (nx * 26.0).toInt()
        val bHash = AsciiMath.hash2D(bIdx, 5, 607)
        val bTop = 0.38 + bHash * 0.24
        if (ny >= bTop) {
            val winSeed = AsciiMath.hash2D(col, row, 821)
            if (winSeed > 0.74 && col % 2 == 0 && row % 2 == 0) {
                val warm = winSeed > 0.84
                out.set(
                    0.48f,
                    if (warm) 222 else 138,
                    if (warm) 182 else 176,
                    if (warm) 118 else 218,
                    '.'
                )
                return
            }
            out.set(0.15f, 26, 36, 56, ':')
            return
        }

        // 4. Soft streetlamp glow orbs right along the horizon line (ny ~ 0.69)
        for ((lx, isWarm) in lights) {
            val dx = (nx - lx) * 1.75
            val dy = ny - 0.69
            val d = sqrt(dx * dx + dy * dy)
            if (d < 0.048) {
                val g = exp(-(d * d) / (2.0 * 0.018 * 0.018))
                out.set(
                    (0.28 + g * 0.68).toFloat(),
                    if (isWarm) 248 else 142,
                    if (isWarm) 202 else 206,
                    if (isWarm) 128 else 242,
                    if (d < 0.012) '@' else ':'
                )
                return
            }
        }

        out.clear()
    }
}
