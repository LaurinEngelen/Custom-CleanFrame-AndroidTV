package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Detailed night harbor with double-cable truss suspension bridge, red/amber tower beacons,
 * varied city skyline with spires & antennas, colored firework water reflections,
 * and staggered multi-color ASCII fireworks.
 */
class NightHarborScene : AsciiScene {
    override val id = "harbor"
    override val displayName = "Feuerwerk"

    private val burstRamp = " .,:;+*o0#@"

    private data class BurstState(
        var x: Double = 0.5,
        var y: Double = 0.3,
        var phase: Double = 0.0,
        var hue: Int = 0
    )

    private val bursts = Array(3) { BurstState() }

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        val cycleSec = 8.0
        for (i in bursts.indices) {
            val offsetTime = timeSec + i * (cycleSec / bursts.size)
            val cycleIdx = floor(offsetTime / cycleSec).toInt()
            bursts[i].phase = (offsetTime % cycleSec) / cycleSec
            bursts[i].x = 0.16 + 0.68 * AsciiMath.hash2D(cycleIdx, i + 1, 77).toDouble()
            bursts[i].y = 0.13 + 0.28 * AsciiMath.hash2D(cycleIdx, i + 11, 77).toDouble()
            bursts[i].hue = (cycleIdx + i) % 4
        }
    }

    private fun burstRgb(hue: Int): Triple<Int, Int, Int> = when (hue) {
        0 -> Triple(252, 206, 128) // warm gold
        1 -> Triple(138, 214, 248) // ice cyan
        2 -> Triple(242, 162, 210) // sakura pink
        else -> Triple(156, 236, 188) // emerald mint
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

        // 1. Staggered fireworks bursts in the sky
        var bestBurst = 0.0
        var bestHue = 0
        for (b in bursts) {
            val sample = sampleBurst(nx, ny, b)
            if (sample > bestBurst) {
                bestBurst = sample
                bestHue = b.hue
            }
        }
        if (bestBurst > 0.04) {
            val (br, bg, bb) = burstRgb(bestHue)
            val ch = AsciiMath.charFromRamp(bestBurst.toFloat(), burstRamp)
            out.set(bestBurst.toFloat(), br, bg, bb, ch)
            return
        }

        // 2. Detailed suspension bridge (double cables, vertical suspenders, beacons)
        val bridgeChar = sampleDetailedBridge(nx, ny, col, timeSec)
        if (bridgeChar != '\u0000') {
            when (bridgeChar) {
                'R' -> out.set(0.95f, 255, 92, 72, '@') // blinking red/amber beacon
                '*', 'o' -> out.set(0.90f, 252, 218, 152, bridgeChar)
                else -> out.set(0.64f, 154, 182, 218, bridgeChar)
            }
            return
        }

        // 3. Detailed city skyline with varied heights, spires, antennas & structured windows
        if (ny in 0.56..0.82) {
            val bIdx = (nx * 32.0).toInt()
            val bHash = AsciiMath.hash2D(bIdx, 7, 19)
            val isTallTower = bHash < 0.22f
            val bTop = if (isTallTower) 0.60 + bHash * 0.25 else 0.68 + bHash * 0.10
            val edge = (nx * 32.0) - bIdx

            // Antenna spire on tall buildings
            if (isTallTower && ny in (bTop - 0.045)..bTop && abs(edge - 0.5) < 0.09) {
                val tipBlink = ny < bTop - 0.036 && sin(timeSec * 2.2 + bIdx) > 0.2
                out.set(if (tipBlink) 0.90f else 0.42f, if (tipBlink) 255 else 110, if (tipBlink) 95 else 126, if (tipBlink) 80 else 156, if (tipBlink) '*' else '|')
                return
            }

            if (ny >= bTop) {
                if (edge < 0.10 || edge > 0.90 || abs(ny - bTop) < 0.007) {
                    out.set(0.32f, 84, 102, 134, if (abs(ny - bTop) < 0.007) '_' else '|')
                    return
                }
                val winSeed = AsciiMath.hash2D(col, row, 44)
                if (winSeed > 0.60 && col % 2 == 0 && row % 2 == 0) {
                    val twinkle = 0.74 + 0.26 * sin(timeSec * 0.8 + winSeed * 25.0)
                    val warm = winSeed > 0.74
                    out.set(
                        (0.68 * twinkle).toFloat(),
                        if (warm) 242 else 170,
                        if (warm) 204 else 204,
                        if (warm) 142 else 242,
                        if (winSeed > 0.88) ':' else '.'
                    )
                    return
                }
            }
        }

        // 4. Harbor water with colored firework reflections (ny > 0.82)
        if (ny > 0.82) {
            val depth = (ny - 0.82) / 0.18
            val shimmer = AsciiMath.waveSin(timeSec * 1.15 + col * 0.44 + row * 1.6)
            var refR = 112.0
            var refG = 142.0
            var refB = 182.0
            var refStrength = 0.0

            for (b in bursts) {
                if (b.phase in 0.24..0.94) {
                    val dx = abs(nx - b.x)
                    if (dx < 0.14) {
                        val fade = (1.0 - (b.phase - 0.24) / 0.70) * (1.0 - dx / 0.14)
                        val streak = fade * shimmer * (0.85 - depth * 0.35)
                        if (streak > refStrength) {
                            refStrength = streak
                            val (br, bg, bb) = burstRgb(b.hue)
                            refR = br.toDouble()
                            refG = bg.toDouble()
                            refB = bb.toDouble()
                        }
                    }
                }
            }

            if (refStrength > 0.14) {
                out.set(
                    AsciiMath.clamp01(0.24 + refStrength * 0.70).toFloat(),
                    refR.toInt(),
                    refG.toInt(),
                    refB.toInt(),
                    if (refStrength > 0.45) '=' else '~'
                )
                return
            }

            val baseWater = (0.16 + 0.20 * shimmer * (1.0 - depth * 0.5)) *
                (0.55 + 0.45 * AsciiMath.hash2D(col, row, 12))
            if (baseWater > 0.08) {
                out.set(baseWater.toFloat(), 62, 92, 134, if (baseWater > 0.18) '~' else '-')
            } else {
                out.clear()
            }
            return
        }

        // 5. Sparkling stars
        val starHash = AsciiMath.hash2D(col, row, 811)
        if (starHash > 0.980 && ny < 0.70) {
            val twinkle = 0.40 + 0.60 * AsciiMath.waveSin(timeSec * 1.1 + starHash * 25.0)
            out.set((0.24 + 0.34 * twinkle).toFloat(), 184, 200, 232, if (starHash > 0.994) '+' else '.')
            return
        }

        out.clear()
    }

    private fun sampleDetailedBridge(nx: Double, ny: Double, col: Int, timeSec: Double): Char {
        val tower1X = 0.26
        val tower2X = 0.74
        val towerTop = 0.53
        val deckY = 0.77

        for (tx in listOf(tower1X, tower2X)) {
            val dx = abs(nx - tx)
            if (ny in (towerTop - 0.018)..towerTop && dx < 0.0055) {
                return if (sin(timeSec * 2.0 + tx * 10.0) > 0.0) 'R' else 'o'
            }
            if (ny in towerTop..0.82) {
                if (dx in 0.008..0.014) return '|'
                if (dx < 0.009) {
                    if (abs(ny - 0.60) < 0.008 || abs(ny - 0.68) < 0.008 || abs(ny - 0.74) < 0.006) return '='
                    return if (((ny * 44).toInt() % 2) == 0) 'X' else ' '
                }
            }
        }

        if (nx in 0.05..0.95) {
            val cableY = when {
                nx < tower1X -> towerTop + ((tower1X - nx) / (tower1X - 0.05)).let { it * it } * (deckY - towerTop)
                nx > tower2X -> towerTop + ((nx - tower2X) / (0.95 - tower2X)).let { it * it } * (deckY - towerTop)
                else -> {
                    val mid = (tower1X + tower2X) * 0.5
                    val halfSpan = (tower2X - tower1X) * 0.5
                    val u = (nx - mid) / halfSpan
                    (deckY - 0.02) - (deckY - 0.02 - towerTop) * u * u
                }
            }
            // Double main suspension cables
            if (abs(ny - cableY) < 0.007 || abs(ny - (cableY + 0.013)) < 0.005) return '~'

            // Vertical suspender ropes
            if (col % 4 == 0 && ny > cableY + 0.014 && ny < deckY - 0.006) {
                return '|'
            }
        }

        if (abs(ny - (deckY - 0.013)) < 0.005) return '-'
        if (abs(ny - deckY) < 0.007) {
            return if (col % 3 == 0) '*' else '='
        }

        return '\u0000'
    }

    private fun sampleBurst(nx: Double, ny: Double, b: BurstState): Double {
        if (b.phase < 0.24) {
            val p = b.phase / 0.24
            val curY = AsciiMath.lerp(0.76, b.y, 1.0 - (1.0 - p) * (1.0 - p))
            val dx = abs(nx - b.x)
            val dy = ny - curY
            if (dx < 0.0065 && dy in 0.0..0.068) {
                return (1.0 - dy / 0.068) * 0.90
            }
            return 0.0
        }

        if (b.phase < 0.94) {
            val p = (b.phase - 0.24) / 0.70
            val radius = 0.02 + p * 0.19
            val fade = (1.0 - p) * AsciiMath.smoothstep(0.0, 0.12, p)
            val dx = (nx - b.x) * 1.65
            val dy = (ny - b.y) - p * p * 0.068
            val dist = sqrt(dx * dx + dy * dy)

            val outerRing = exp(-((dist - radius) * (dist - radius)) / (2.0 * 0.014 * 0.014))
            val innerRing = exp(-((dist - radius * 0.56) * (dist - radius * 0.56)) / (2.0 * 0.011 * 0.011)) * 0.68
            val angleRays = AsciiMath.waveSin(atan2(dy, dx) * 18.0)
            return (outerRing + innerRing) * (0.38 + 0.62 * angleRays) * fade * 0.96
        }
        return 0.0
    }
}
