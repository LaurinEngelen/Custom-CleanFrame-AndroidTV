package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Clean, architectural night harbor fireworks (inspired by leo.code.art fireworks.py):
 * - Pure dark night sky with pinpoint twinkling stars & delicate crescent moon (no noisy clouds)
 * - Crisp flanking twin suspension bridge towers (x=0.18 & 0.82) with smooth cables & suspenders
 * - 18 clean, non-overlapping skyscrapers with strictly aligned '.' / ':' window grids
 * - 4 staggered multi-ray chrysanthemum/willow firework bursts & clean horizontal water reflections
 */
class NightHarborScene : AsciiScene {
    override val id = "harbor"
    override val displayName = "Feuerwerk"

    private val burstRamp = " .,:;+*o0#@"

    private data class BurstState(
        var x: Double = 0.5,
        var y: Double = 0.26,
        var phase: Double = 0.0,
        var hue: Int = 0,
        var rays: Int = 24,
        var tilt: Double = 0.0,
        var seed: Int = 0
    )

    private val bursts = Array(4) { BurstState() }

    private val tower1X = 0.18
    private val tower2X = 0.82
    private val towerTop = 0.46
    private val deckY = 0.74
    private val waterY = 0.76

    // 18 clean, non-overlapping rectangular skyline towers with crisp gaps
    private data class Building(
        val x0: Double,
        val x1: Double,
        val topY: Double,
        val hasSpire: Boolean,
        val seed: Int
    )

    private val buildings = arrayOf(
        Building(0.02, 0.062, 0.67, false, 11),
        Building(0.07, 0.115, 0.63, false, 17),
        Building(0.122, 0.156, 0.68, false, 23),
        // gap for left bridge tower at 0.18
        Building(0.215, 0.258, 0.64, false, 31),
        Building(0.265, 0.308, 0.58, false, 37),
        Building(0.315, 0.362, 0.54, true, 41),
        Building(0.370, 0.415, 0.60, false, 47),
        Building(0.422, 0.468, 0.52, false, 53),
        Building(0.476, 0.524, 0.48, true, 59),
        Building(0.532, 0.578, 0.55, false, 67),
        Building(0.585, 0.632, 0.59, false, 71),
        Building(0.640, 0.686, 0.53, true, 73),
        Building(0.694, 0.738, 0.61, false, 79),
        Building(0.745, 0.785, 0.66, false, 83),
        // gap for right bridge tower at 0.82
        Building(0.844, 0.884, 0.65, false, 89),
        Building(0.892, 0.935, 0.60, false, 97),
        Building(0.943, 0.980, 0.68, false, 101)
    )

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        val cycleSec = 9.0
        for (i in bursts.indices) {
            val offsetTime = timeSec + i * (cycleSec / bursts.size)
            val cycleIdx = floor(offsetTime / cycleSec).toInt()
            bursts[i].phase = ((offsetTime % cycleSec) + cycleSec) % cycleSec / cycleSec
            bursts[i].x = 0.22 + 0.56 * AsciiMath.hash2D(cycleIdx, i + 1, 77).toDouble()
            bursts[i].y = 0.12 + 0.24 * AsciiMath.hash2D(cycleIdx, i + 11, 77).toDouble()
            bursts[i].hue = (abs(cycleIdx) + i) % 4
            bursts[i].rays = 24 + ((abs(cycleIdx) + i) % 3) * 4
            bursts[i].tilt = (AsciiMath.hash2D(cycleIdx, i + 23, 77).toDouble() - 0.5) * 0.035
            bursts[i].seed = cycleIdx * 17 + i * 31
        }
    }

    private fun burstColor(hue: Int, outRgb: DoubleArray) {
        when (hue) {
            0 -> { outRgb[0] = 255.0; outRgb[1] = 204.0; outRgb[2] = 112.0 } // warm gold
            1 -> { outRgb[0] = 128.0; outRgb[1] = 220.0; outRgb[2] = 255.0 } // ice cyan
            2 -> { outRgb[0] = 252.0; outRgb[1] = 152.0; outRgb[2] = 214.0 } // sakura pink
            else -> { outRgb[0] = 142.0; outRgb[1] = 246.0; outRgb[2] = 188.0 } // emerald mint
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

        // 1. Multi-ray chrysanthemum / willow fireworks in sky
        var bestBurst = 0.0
        var bestCoreMix = 0.0
        var bestHue = 0
        for (i in bursts.indices) {
            val b = bursts[i]
            val s = sampleBurst(nx, ny, b, timeSec)
            if (s > bestBurst) {
                bestBurst = s
                bestHue = b.hue
                val dx = (nx - b.x) * 1.65
                val dy = ny - b.y
                val d = sqrt(dx * dx + dy * dy)
                bestCoreMix = exp(-d * d / (2.0 * 0.055 * 0.055))
            }
        }
        if (bestBurst > 0.05) {
            val rgb = colorScratch
            burstColor(bestHue, rgb)
            val r = AsciiMath.lerp(rgb[0], 255.0, bestCoreMix * 0.72).toInt()
            val g = AsciiMath.lerp(rgb[1], 246.0, bestCoreMix * 0.72).toInt()
            val b = AsciiMath.lerp(rgb[2], 228.0, bestCoreMix * 0.72).toInt()
            val ch = AsciiMath.charFromRamp(bestBurst.toFloat(), burstRamp)
            out.set(bestBurst.coerceIn(0.0, 1.0).toFloat(), r, g, b, ch)
            return
        }

        // 2. Clean flanking twin bridge towers & illuminated deck
        if (sampleBridge(nx, ny, col, timeSec, out)) return

        // 3. Clean harbor-front lights along seawall (0.74..0.76)
        if (ny in (deckY + 0.006)..waterY) {
            val hSeed = AsciiMath.hash2D(col, row, 313)
            if (hSeed > 0.55f && col % 2 == 0) {
                val warm = hSeed > 0.70f
                out.set(0.84f, if (warm) 255 else 184, if (warm) 222 else 218, if (warm) 148 else 255, if (hSeed > 0.85f) ':' else '.')
            } else {
                out.set(0.32f, 92, 108, 138, '_')
            }
            return
        }

        // 4. Clean horizontal harbor water reflections (ny > waterY)
        if (ny > waterY) {
            sampleWater(nx, ny, col, row, timeSec, out)
            return
        }

        // 5. Crisp non-overlapping city skyline with aligned '.' / ':' window grids
        if (ny >= 0.43 && ny < deckY) {
            if (sampleSkyline(nx, ny, col, row, timeSec, out)) return
        }

        // 6. Delicate crescent moon (upper right)
        val mx = 0.88
        val my = 0.14
        val mdx = (nx - mx) * 1.75
        val mdy = ny - my
        val mDist = sqrt(mdx * mdx + mdy * mdy)
        if (mDist < 0.048) {
            val sdx = mdx - 0.016
            val sdy = mdy + 0.007
            val sDist = sqrt(sdx * sdx + sdy * sdy)
            if (sDist > 0.040) {
                val rim = AsciiMath.smoothstep(0.048, 0.026, mDist)
                out.set((0.80 + 0.16 * rim).toFloat(), 240, 244, 255, if (rim > 0.5) '@' else 'o')
                return
            }
        }

        // 7. Pure dark night sky with sparse twinkling stars & faint firework glow only near bursts
        val starHash = AsciiMath.hash2D(col, row, 811)
        if (starHash > 0.985 && ny < 0.60) {
            val tw = 0.42 + 0.58 * AsciiMath.waveSin(timeSec * 1.3 + starHash * 28.0)
            val sInt = (0.36 + 0.52 * tw).toFloat()
            val warm = starHash > 0.992
            out.set(sInt, if (warm) 252 else 206, if (warm) 232 else 222, if (warm) 202 else 255, if (starHash > 0.996) '+' else '.')
            return
        }

        // Subtle radial glow in empty sky only directly around an active burst
        var fwGlowR = 0.0
        var fwGlowG = 0.0
        var fwGlowB = 0.0
        var fwGlowAmt = 0.0
        val rgb = colorScratch
        for (i in bursts.indices) {
            val b = bursts[i]
            if (b.phase in 0.22..0.78) {
                val p = (b.phase - 0.22) / 0.56
                val fade = (1.0 - p) * AsciiMath.smoothstep(0.0, 0.12, p)
                val bdx = (nx - b.x) * 1.5
                val bdy = ny - b.y
                val gEnv = exp(-(bdx * bdx + bdy * bdy) / (2.0 * 0.14 * 0.14)) * fade * 0.36
                if (gEnv > 0.04) {
                    burstColor(b.hue, rgb)
                    fwGlowR += rgb[0] * gEnv
                    fwGlowG += rgb[1] * gEnv
                    fwGlowB += rgb[2] * gEnv
                    fwGlowAmt += gEnv
                }
            }
        }
        if (fwGlowAmt > 0.08) {
            out.set(
                (fwGlowAmt * 0.65).coerceIn(0.0, 0.36).toFloat(),
                (fwGlowR / fwGlowAmt).toInt().coerceIn(0, 255),
                (fwGlowG / fwGlowAmt).toInt().coerceIn(0, 255),
                (fwGlowB / fwGlowAmt).toInt().coerceIn(0, 255),
                '.'
            )
            return
        }

        out.clear()
    }

    private fun sampleSkyline(nx: Double, ny: Double, col: Int, row: Int, timeSec: Double, out: CellSample): Boolean {
        for (i in buildings.indices) {
            val b = buildings[i]
            if (nx < b.x0 || nx > b.x1) continue
            val w = b.x1 - b.x0
            val midX = (b.x0 + b.x1) * 0.5
            val edgeU = (nx - b.x0) / w.coerceAtLeast(0.001)

            // Clean slender spire antenna with blinking red beacon
            if (ny < b.topY) {
                if (b.hasSpire && ny >= b.topY - 0.045 && abs(nx - midX) < 0.0030) {
                    val isTip = ny < b.topY - 0.036
                    if (isTip) {
                        val blink = sin(timeSec * 2.2 + b.seed) > 0.1
                        out.set(if (blink) 0.96f else 0.45f, 255, if (blink) 86 else 110, if (blink) 72 else 110, if (blink) '*' else '.')
                    } else {
                        out.set(0.46f, 126, 148, 184, '|')
                    }
                    return true
                }
                return false
            }

            // Crisp roof line
            if (ny - b.topY < 0.009) {
                out.set(0.56f, 132, 154, 192, '_')
                return true
            }
            // Crisp vertical side borders
            if (edgeU < 0.10 || edgeU > 0.90) {
                out.set(0.42f, 96, 118, 156, '|')
                return true
            }
            // Strictly aligned interior window grid (ONLY '.' and ':', plus '=' penthouse strip)
            if (col % 2 == 0 && row % 2 == 0) {
                val isPenthouse = ny - b.topY < 0.028
                val winSeed = AsciiMath.hash2D(col, row, b.seed)
                if (isPenthouse && winSeed > 0.35f) {
                    out.set(0.76f, 250, 220, 156, '=')
                    return true
                }
                if (winSeed > 0.46f) {
                    val tw = 0.80 + 0.20 * sin(timeSec * 0.7 + winSeed * 25.0)
                    val warm = winSeed > 0.62f
                    out.set(
                        (0.72 * tw).toFloat(),
                        if (warm) 252 else 174,
                        if (warm) 216 else 214,
                        if (warm) 144 else 252,
                        if (winSeed > 0.78f) ':' else '.'
                    )
                    return true
                }
            }
            // Clean dark building body so windows stand out clearly
            out.clear()
            return true
        }
        return false
    }

    private fun sampleBridge(nx: Double, ny: Double, col: Int, timeSec: Double, out: CellSample): Boolean {
        // Flanking twin suspension bridge towers
        for (ti in 0..1) {
            val tx = if (ti == 0) tower1X else tower2X
            val dx = abs(nx - tx)
            if (ny in (towerTop - 0.022)..towerTop && dx < 0.005) {
                val blink = sin(timeSec * 2.0 + ti * 2.5) > 0.0
                out.set(if (blink) 0.96f else 0.52f, 255, if (blink) 88 else 148, if (blink) 72 else 112, if (blink) '*' else '.')
                return true
            }
            if (ny in towerTop..waterY) {
                val u = (ny - towerTop) / (waterY - towerTop)
                val spread = 0.011 + u * 0.006
                if (abs(dx - spread) < 0.0046) {
                    out.set(AsciiMath.lerp(0.68, 0.92, u).toFloat(), 178, 202, 234, '|')
                    return true
                }
                if (dx < spread && (abs(ny - 0.52) < 0.008 || abs(ny - 0.60) < 0.008 || abs(ny - 0.68) < 0.008)) {
                    out.set(0.82f, 238, 214, 168, '=')
                    return true
                }
            }
        }

        // Smooth catenary main suspension cables with subtle warm lights
        if (nx in 0.01..0.99) {
            val cableY = when {
                nx < tower1X -> {
                    val u = (tower1X - nx) / (tower1X - 0.01)
                    towerTop + u * u * (deckY - towerTop)
                }
                nx > tower2X -> {
                    val u = (nx - tower2X) / (0.99 - tower2X)
                    towerTop + u * u * (deckY - towerTop)
                }
                else -> {
                    val mid = (tower1X + tower2X) * 0.5
                    val halfSpan = (tower2X - tower1X) * 0.5
                    val u = (nx - mid) / halfSpan
                    (deckY - 0.028) - (deckY - 0.028 - towerTop) * u * u
                }
            }
            if (abs(ny - cableY) < 0.006) {
                val isBulb = col % 5 == 0
                out.set(if (isBulb) 0.88f else 0.58f, if (isBulb) 255 else 154, if (isBulb) 222 else 184, if (isBulb) 148 else 220, if (isBulb) '*' else '.')
                return true
            }
            // Clean vertical suspender cables ONLY above building rooftops
            if (col % 5 == 0 && ny > cableY + 0.008 && ny < deckY - 0.008 && !isInsideBuilding(nx, ny)) {
                out.set(0.36f, 118, 146, 184, '|')
                return true
            }
        }

        // Clean illuminated bridge deck with moving traffic dots
        if (abs(ny - deckY) < 0.007) {
            val p1 = ((nx * 4.2 - timeSec * 0.24) % 1.0 + 1.0) % 1.0
            val p2 = ((nx * 3.6 + timeSec * 0.20) % 1.0 + 1.0) % 1.0
            if (p1 < 0.04) {
                out.set(0.95f, 255, 240, 196, '=')
            } else if (p2 < 0.035) {
                out.set(0.86f, 255, 108, 92, '-')
            } else {
                out.set(0.72f, 168, 192, 224, '=')
            }
            return true
        }
        return false
    }

    private fun isInsideBuilding(nx: Double, ny: Double): Boolean {
        for (i in buildings.indices) {
            val b = buildings[i]
            if (nx >= b.x0 && nx <= b.x1 && ny >= b.topY) return true
        }
        return false
    }

    private fun sampleWater(nx: Double, ny: Double, col: Int, row: Int, timeSec: Double, out: CellSample) {
        val depth = ((ny - waterY) / (1.0 - waterY)).coerceIn(0.0, 1.0)
        val ripple = AsciiMath.fastFbm(nx * 2.4 + timeSec * 0.03, ny * 6.0 - timeSec * 0.08)
        val shimmer = AsciiMath.waveSin(timeSec * 1.4 + row * 2.0 + ripple * 4.0)

        var r = 42.0
        var g = 68.0
        var b = 112.0
        var inten = 0.20 + 0.16 * ripple * (1.0 - depth * 0.35)

        // Bridge tower golden reflection columns
        for (ti in 0..1) {
            val tx = if (ti == 0) tower1X else tower2X
            val dx = abs(nx - tx)
            val width = 0.018 + depth * 0.022
            if (dx < width) {
                val glow = (1.0 - dx / width) * (0.45 + 0.55 * shimmer) * (0.88 - depth * 0.35)
                r = AsciiMath.lerp(r, 250.0, glow * 0.78)
                g = AsciiMath.lerp(g, 212.0, glow * 0.78)
                b = AsciiMath.lerp(b, 138.0, glow * 0.78)
                inten = (inten + glow * 0.48).coerceAtMost(0.90)
            }
        }

        // Moon reflection path
        val mdx = abs(nx - 0.88)
        if (mdx < 0.045 + depth * 0.04) {
            val mg = (1.0 - mdx / (0.045 + depth * 0.04)) * shimmer * 0.48
            r = AsciiMath.lerp(r, 224.0, mg)
            g = AsciiMath.lerp(g, 236.0, mg)
            b = AsciiMath.lerp(b, 255.0, mg)
            inten = (inten + mg * 0.36).coerceAtMost(0.86)
        }

        // Firework colored reflections
        val rgb = colorScratch
        for (i in bursts.indices) {
            val bState = bursts[i]
            if (bState.phase in 0.22..0.94) {
                val dx = abs(nx - bState.x)
                val spread = 0.08 + depth * 0.08
                if (dx < spread) {
                    val fade = (1.0 - (bState.phase - 0.22) / 0.72) * (1.0 - dx / spread)
                    val streak = fade * (0.38 + 0.62 * shimmer) * (0.95 - depth * 0.28)
                    if (streak > 0.08) {
                        burstColor(bState.hue, rgb)
                        val m = (streak * 0.85).coerceIn(0.0, 0.90)
                        r = AsciiMath.lerp(r, rgb[0], m)
                        g = AsciiMath.lerp(g, rgb[1], m)
                        b = AsciiMath.lerp(b, rgb[2], m)
                        inten = (inten + m * 0.60).coerceAtMost(0.94)
                    }
                }
            }
        }

        // Strictly calm horizontal water reflection streaks
        val ch = when {
            inten > 0.64 -> '='
            inten > 0.40 -> '~'
            inten > 0.26 -> '-'
            else -> '.'
        }
        out.set(inten.coerceIn(0.16, 0.94).toFloat(), r.toInt().coerceIn(0, 255), g.toInt().coerceIn(0, 255), b.toInt().coerceIn(0, 255), ch)
    }

    private fun sampleBurst(nx: Double, ny: Double, b: BurstState, timeSec: Double): Double {
        if (b.phase < 0.22) {
            val p = b.phase / 0.22
            val ease = 1.0 - (1.0 - p) * (1.0 - p)
            val curX = b.x + b.tilt * (1.0 - ease)
            val curY = AsciiMath.lerp(0.71, b.y, ease)
            val dx = abs(nx - curX)
            val dy = ny - curY
            if (dx < 0.008 && dy in -0.004..0.085) {
                return ((1.0 - (dy.coerceAtLeast(0.0) / 0.085)) * 0.96).coerceIn(0.0, 1.0)
            }
            return 0.0
        }

        if (b.phase < 0.94) {
            val p = (b.phase - 0.22) / 0.72
            val radius = 0.015 + p * 0.20
            val fade = (1.0 - p * p) * AsciiMath.smoothstep(0.0, 0.08, p)
            val dx = (nx - b.x) * 1.65
            val dy = (ny - b.y) - p * p * 0.080
            val dist = sqrt(dx * dx + dy * dy)

            val coreFlash = if (p < 0.25) exp(-dist * dist / (2.0 * 0.022 * 0.022)) * (1.0 - p / 0.25) else 0.0
            val ang = atan2(dy, dx)
            val rayVal = AsciiMath.waveSin(ang * b.rays * 0.5)
            val rayTight = rayVal * rayVal * rayVal * rayVal

            val tailSpan = 0.045 + p * 0.070
            val behind = radius - dist
            var streamer = 0.0
            if (behind >= -0.012 && behind <= tailSpan) {
                val tipGlow = exp(-((dist - radius) * (dist - radius)) / (2.0 * 0.010 * 0.010))
                val tailFade = if (behind > 0.0) (1.0 - behind / tailSpan) * 0.70 else 0.0
                val crackle = if (p > 0.55) 0.55 + 0.45 * AsciiMath.waveSin(timeSec * 9.0 + ang * 19.0 + b.seed) else 1.0
                streamer = (tipGlow * 1.15 + tailFade) * (0.20 + 0.80 * rayTight) * crackle
            }

            val innerR = radius * 0.52
            val innerRing = exp(-((dist - innerR) * (dist - innerR)) / (2.0 * 0.009 * 0.009)) *
                (0.28 + 0.72 * AsciiMath.waveSin((ang + PI / b.rays) * b.rays * 0.5)) * 0.72

            return (coreFlash + (streamer + innerRing) * fade).coerceIn(0.0, 1.0)
        }
        return 0.0
    }

    private val colorScratch = DoubleArray(3)
}
