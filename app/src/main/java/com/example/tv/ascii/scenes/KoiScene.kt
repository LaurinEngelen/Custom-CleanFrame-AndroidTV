package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Rich koi pond with 5 predominantly orange koi fish (dorsal fin ridge,
 * scale texture, flowing forked tails), lotus blossoms on lily pads,
 * swaying edge water plants, riverbed pebbles, and deep teal-blue water.
 */
class KoiScene : AsciiScene {
    override val id = "koi"
    override val displayName = "Koi-Teich"

    private data class KoiState(
        var x: Double = 0.0,
        var y: Double = 0.0,
        var heading: Double = 0.0,
        var phase: Double = 0.0,
        val length: Double,
        val width: Double,
        val r1: Int, val g1: Int, val b1: Int,
        val r2: Int, val g2: Int, val b2: Int
    )

    private val kois = listOf(
        KoiState(0.0, 0.0, 0.0, 0.0, 0.21, 0.025, 246, 110, 40, 250, 236, 224),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.18, 0.022, 242, 136, 46, 250, 198, 96),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.16, 0.020, 235, 90, 44, 246, 220, 190),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.13, 0.017, 240, 160, 50, 252, 218, 128),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.11, 0.015, 236, 98, 60, 246, 184, 140)
    )

    // (x, y, radius, hasLotusBlossom, blossomColorIsPink)
    private data class LilyPad(val x: Double, val y: Double, val r: Double, val hasLotus: Boolean, val pink: Boolean)

    private val lilyPads = listOf(
        LilyPad(0.13, 0.20, 0.060, true, true),
        LilyPad(0.86, 0.78, 0.066, true, false),
        LilyPad(0.16, 0.80, 0.048, false, false),
        LilyPad(0.84, 0.19, 0.045, false, false),
        LilyPad(0.08, 0.50, 0.040, false, false)
    )

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        val t = timeSec * 0.34

        updateKoi(kois[0], t,
            { s -> 0.50 + 0.30 * cos(s * 0.55) },
            { s -> 0.48 + 0.26 * sin(s * 0.85) })
        updateKoi(kois[1], t + 3.4,
            { s -> 0.48 + 0.28 * sin(s * 0.48 + 0.7) },
            { s -> 0.52 + 0.25 * cos(s * 0.72) })
        updateKoi(kois[2], t + 7.1,
            { s -> 0.52 + 0.32 * cos(s * 0.42 + 2.0) },
            { s -> 0.46 + 0.28 * sin(s * 0.64 + 1.2) })
        updateKoi(kois[3], t + 11.8,
            { s -> 0.50 + 0.24 * sin(s * 0.68 + 1.5) },
            { s -> 0.50 + 0.22 * cos(s * 0.96 + 0.4) })
        updateKoi(kois[4], t + 16.0,
            { s -> 0.50 + 0.34 * cos(s * 0.36 + 3.1) },
            { s -> 0.50 + 0.29 * sin(s * 0.58 + 2.2) })
    }

    private inline fun updateKoi(
        koi: KoiState,
        t: Double,
        fx: (Double) -> Double,
        fy: (Double) -> Double
    ) {
        val dt = 0.02
        val x0 = fx(t)
        val y0 = fy(t)
        val x1 = fx(t + dt)
        val y1 = fy(t + dt)
        koi.x = x0
        koi.y = y0
        koi.heading = atan2((y1 - y0), (x1 - x0) * 1.75)
        koi.phase = t * 4.5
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

        // 1. Lily pads with veined texture & delicate lotus blossoms
        for (i in lilyPads.indices) {
            val pad = lilyPads[i]
            val ldx = (nx - pad.x) * 1.75
            val ldy = ny - pad.y
            val ldist = sqrt(ldx * ldx + ldy * ldy)
            if (ldist < pad.r) {
                val angle = atan2(ldy, ldx)
                // Lotus blossom in the center of selected pads
                if (pad.hasLotus && ldist < pad.r * 0.40) {
                    val petalAngle = abs(sin(angle * 4.0))
                    val lotusRim = ldist / (pad.r * 0.40)
                    if (lotusRim < 0.30) {
                        out.set(0.95f, 250, 224, 118, '@')
                    } else if (lotusRim < 0.68 + 0.32 * petalAngle) {
                        val pr = if (pad.pink) 248 else 244
                        val pg = if (pad.pink) 168 else 238
                        val pb = if (pad.pink) 204 else 236
                        out.set((0.88 - lotusRim * 0.18).toFloat(), pr, pg, pb, if (lotusRim > 0.72) '*' else 'o')
                    } else {
                        out.set(0.46f, 48, 124, 80, ':')
                    }
                    return
                }
                if (angle !in -0.24..0.24) {
                    val rim = ldist / pad.r
                    val vein = if (abs(sin(angle * 6.0)) > 0.92 && rim > 0.25) 0.14 else 0.0
                    val intensity = (0.38 + 0.22 * (1.0 - rim) + vein).toFloat()
                    val ch = when {
                        rim > 0.88 -> '.'
                        vein > 0.0 -> '-'
                        rim > 0.55 -> ':'
                        else -> ','
                    }
                    out.set(intensity, 48 + (18 * (1.0 - rim)).toInt(), 124 + (28 * (1.0 - rim)).toInt(), 82, ch)
                    return
                }
            }
        }

        // 2. Swimming orange koi fish with dorsal fin ridge & flowing forked tail
        for (i in kois.indices) {
            val koi = kois[i]
            val dx = (nx - koi.x) * 1.75
            val dy = ny - koi.y

            val cosH = cos(-koi.heading)
            val sinH = sin(-koi.heading)
            val along = dx * cosH - dy * sinH
            val across = dx * sinH + dy * cosH

            val u = (0.048 - along) / koi.length
            if (u in -0.09..1.24) {
                val spineOffset = sin(koi.phase - u * 4.8) * (0.002 + u * u * 0.023)
                val distAcross = abs(across - spineOffset)

                val pectFin = if (u in 0.16..0.38) {
                    0.020 * sin(((u - 0.16) / 0.22) * PI) * (0.85 + 0.15 * sin(koi.phase * 0.7))
                } else 0.0
                val pelvFin = if (u in 0.46..0.60) {
                    0.010 * sin(((u - 0.46) / 0.14) * PI)
                } else 0.0
                val finBoost = pectFin + pelvFin

                val halfW = when {
                    u < 0.0 -> koi.width * 0.68 * sqrt((1.0 - (u / -0.09) * (u / -0.09)).coerceAtLeast(0.0))
                    u < 0.24 -> koi.width * (0.68 + 0.34 * sin((u / 0.24) * (PI / 2.0)))
                    u < 0.84 -> koi.width * (1.0 - (u - 0.24) / 0.68).coerceAtLeast(0.10)
                    else -> koi.width * (0.14 + (u - 0.84) * 1.38)
                } + finBoost

                if (distAcross <= halfW) {
                    // Graceful fork cutout at the tail tip
                    if (u > 0.99 && distAcross < halfW * 0.38) continue

                    val edgeSoft = 1.0 - (distAcross / halfW) * 0.46
                    val intensity = AsciiMath.clamp01(edgeSoft * (0.98 - u * 0.16))

                    val patch = AsciiMath.fbm2(u * 5.8 + i * 7.0, (across - spineOffset) * 44.0, seed = 13 + i)
                    val mix = AsciiMath.smoothstep(0.50, 0.78, patch)
                    val r = AsciiMath.lerp(koi.r1.toDouble(), koi.r2.toDouble(), mix).toInt()
                    val g = AsciiMath.lerp(koi.g1.toDouble(), koi.g2.toDouble(), mix).toInt()
                    val b = AsciiMath.lerp(koi.b1.toDouble(), koi.b2.toDouble(), mix).toInt()

                    val isEye = u in 0.01..0.09 && distAcross in (koi.width * 0.32)..(koi.width * 0.56)
                    val isDorsal = u in 0.28..0.72 && distAcross < koi.width * 0.16
                    val isFin = finBoost > 0.005 && distAcross > halfW - finBoost
                    val scalePattern = ((col + row) and 1) == 0

                    if (isEye) {
                        out.set(0.96f, 32, 22, 18, '@')
                    } else if (isDorsal) {
                        out.set(
                            (intensity * 0.95).toFloat(),
                            (r + 18).coerceAtMost(255),
                            (g + 24).coerceAtMost(255),
                            (b + 30).coerceAtMost(255),
                            if (scalePattern) '|' else '~'
                        )
                    } else if (isFin) {
                        out.set((intensity * 0.78).toFloat(), (r + 22).coerceAtMost(255), (g + 40).coerceAtMost(255), (b + 48).coerceAtMost(255), '~')
                    } else {
                        val ch = when {
                            u < 0.06 -> '@'
                            u > 0.84 -> if (distAcross > halfW * 0.48) '/' else '~'
                            edgeSoft > 0.78 -> if (scalePattern) '#' else '0'
                            edgeSoft > 0.54 -> if (scalePattern) '0' else 'o'
                            else -> '+'
                        }
                        out.set(intensity.toFloat(), r, g, b, ch)
                    }
                    return
                }
            }

            // Gentle, subtle wake ripples
            val wakeDist = sqrt(dx * dx + dy * dy)
            val rippleWave = sin(wakeDist * 38.0 - timeSec * 0.8 + i * 2.0)
            val rippleEnv = exp(-wakeDist * 8.5) * 0.16
            if (rippleWave > 0.52 && rippleEnv > 0.04) {
                val rInt = (0.22 + rippleEnv * rippleWave).toFloat()
                out.set(rInt, 72, 162, 192, if (rInt > 0.28f) ':' else '.')
                return
            }
        }

        // 3. Gently swaying underwater aquatic plants along left/right edges
        if (nx < 0.14 || nx > 0.86) {
            val edgeDist = if (nx < 0.14) nx / 0.14 else (1.0 - nx) / 0.14
            val plantWave = sin(timeSec * 0.7 + ny * 9.0 + col * 0.3) * 0.015
            val plantTex = AsciiMath.fbm2((nx + plantWave) * 20.0, ny * 12.0, seed = 223)
            if (plantTex > 0.48 + edgeDist * 0.28) {
                val pInt = (0.28 + (1.0 - edgeDist) * 0.22).toFloat()
                out.set(pInt, 28, 102, 82, if (plantTex > 0.65) ')' else '(')
                return
            }
        }

        // 4. Serene deep teal-blue pond background + very calm caustics + riverbed pebbles
        val depthGrad = 1.0 - abs(ny - 0.5) * 0.52
        val caustic = AsciiMath.fbm2(nx * 8.0 + timeSec * 0.025, ny * 7.0 - timeSec * 0.020, seed = 88)
        val stoneNoise = AsciiMath.fbm2(nx * 16.0, ny * 13.0, seed = 144)

        val baseWater = 0.24 + 0.13 * depthGrad + (caustic - 0.36).coerceAtLeast(0.0) * 0.34
        val isStone = stoneNoise > 0.65 && caustic < 0.54

        if (isStone) {
            val sShade = (0.26 + (stoneNoise - 0.65) * 0.48).toFloat()
            val warmStone = AsciiMath.hash2D(col / 3, row / 2, 77) > 0.55f
            out.set(
                sShade,
                if (warmStone) 58 else 42,
                if (warmStone) 76 else 74,
                if (warmStone) 82 else 92,
                if (stoneNoise > 0.74) 'O' else if (stoneNoise > 0.69) 'o' else '.'
            )
        } else {
            val ch = when {
                baseWater > 0.48 -> '-'
                baseWater > 0.34 -> ':'
                else -> '.'
            }
            val r = (18 + baseWater * 38).toInt()
            val g = (68 + baseWater * 94).toInt()
            val b = (94 + baseWater * 118).toInt()
            out.set(baseWater.toFloat(), r, g, b, ch)
        }
    }
}
