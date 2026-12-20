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
 * Photo-grade koi pond with 5 predominantly orange koi fish (soft underwater shadows,
 * dorsal fin ridge, scale texture, flowing forked tails), veined lotus pads with
 * blossoms and under-shadows, overhanging corner maple/bamboo leaf silhouettes,
 * 3D shaded riverbed pebbles, and dappled sunlit water caustics.
 *
 * All water & ripple glyphs are STRICTLY horizontal ('.', ',', '-', '~', '=') — never ':' or '|'.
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
        KoiState(0.0, 0.0, 0.0, 0.0, 0.21, 0.025, 250, 114, 42, 254, 240, 226),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.18, 0.022, 246, 140, 48, 252, 204, 102),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.16, 0.020, 238, 92, 46, 248, 224, 194),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.13, 0.017, 244, 166, 52, 254, 222, 134),
        KoiState(0.0, 0.0, 0.0, 0.0, 0.11, 0.015, 240, 102, 62, 248, 190, 144)
    )

    private data class LilyPad(val x: Double, val y: Double, val r: Double, val hasLotus: Boolean, val pink: Boolean)

    private val lilyPads = listOf(
        LilyPad(0.13, 0.20, 0.064, true, true),
        LilyPad(0.86, 0.78, 0.068, true, false),
        LilyPad(0.16, 0.80, 0.050, false, false),
        LilyPad(0.84, 0.19, 0.048, false, false),
        LilyPad(0.08, 0.50, 0.042, false, false)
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

        // 0. Delicate overhanging maple/bamboo leaves framing the upper corners
        if (ny < 0.20 && (nx < 0.16 || nx > 0.84)) {
            val sway = sin(timeSec * 0.55 + ny * 8.0) * 0.008
            val distCorner = if (nx < 0.16) sqrt(nx * nx * 2.4 + ny * ny) else sqrt((1.0 - nx) * (1.0 - nx) * 2.4 + ny * ny)
            val leafTex = AsciiMath.fastFbm((nx + sway) * 10.0, ny * 10.0)
            if (distCorner < 0.22 && leafTex > 0.52 + distCorner * 0.85) {
                val isMaple = nx > 0.84
                val r = if (isMaple) (194 + (leafTex * 42).toInt()).coerceAtMost(255) else 62 + (leafTex * 32).toInt()
                val g = if (isMaple) (82 + (leafTex * 44).toInt()).coerceAtMost(255) else 138 + (leafTex * 52).toInt()
                val b = if (isMaple) 64 else 88
                out.set((0.46 + leafTex * 0.34).toFloat(), r, g, b, if (leafTex > 0.68) '*' else if (leafTex > 0.58) '/' else ',')
                return
            }
        }

        // 1. Lily pads with veined texture, dew highlights & delicate lotus blossoms
        for (i in lilyPads.indices) {
            val pad = lilyPads[i]
            val ldx = (nx - pad.x) * 1.75
            val ldy = ny - pad.y
            val ldist = sqrt(ldx * ldx + ldy * ldy)
            if (ldist < pad.r) {
                val angle = atan2(ldy, ldx)
                if (pad.hasLotus && ldist < pad.r * 0.42) {
                    val petalAngle = abs(sin(angle * 4.0))
                    val lotusRim = ldist / (pad.r * 0.42)
                    if (lotusRim < 0.30) {
                        out.set(0.96f, 252, 228, 122, '@')
                    } else if (lotusRim < 0.68 + 0.32 * petalAngle) {
                        val pr = if (pad.pink) 252 else 248
                        val pg = if (pad.pink) 172 else 244
                        val pb = if (pad.pink) 208 else 242
                        out.set((0.90 - lotusRim * 0.16).toFloat(), pr, pg, pb, if (lotusRim > 0.72) '*' else 'o')
                    } else {
                        out.set(0.54f, 62, 148, 92, '~')
                    }
                    return
                }
                if (angle !in -0.24..0.24) {
                    val rim = ldist / pad.r
                    val vein = if (abs(sin(angle * 6.0)) > 0.91 && rim > 0.22) 0.16 else 0.0
                    val dew = if (AsciiMath.hash2D(col, row, 401 + i) > 0.975f && rim < 0.72) 0.28 else 0.0
                    if (dew > 0.0) {
                        out.set(0.84f, 210, 246, 232, '*')
                        return
                    }
                    val intensity = (0.44 + 0.26 * (1.0 - rim) + vein).toFloat()
                    val ch = when {
                        rim > 0.88 -> ','
                        vein > 0.0 -> '-'
                        rim > 0.55 -> '+'
                        else -> 'o'
                    }
                    out.set(intensity, 56 + (26 * (1.0 - rim)).toInt(), 138 + (38 * (1.0 - rim)).toInt(), 92, ch)
                    return
                }
            }
        }

        // 2. Swimming orange koi fish with dorsal fin ridge, scale texture & flowing forked tail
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
                    if (u > 0.99 && distAcross < halfW * 0.38) continue

                    val edgeSoft = 1.0 - (distAcross / halfW) * 0.44
                    val intensity = AsciiMath.clamp01(edgeSoft * (0.98 - u * 0.14))

                    val patch = AsciiMath.fastFbm(u * 2.1 + i * 1.7, (across - spineOffset) * 16.0 + i * 0.7)
                    val mix = AsciiMath.smoothstep(0.46, 0.74, patch)
                    val r = AsciiMath.lerp(koi.r1.toDouble(), koi.r2.toDouble(), mix).toInt()
                    val g = AsciiMath.lerp(koi.g1.toDouble(), koi.g2.toDouble(), mix).toInt()
                    val b = AsciiMath.lerp(koi.b1.toDouble(), koi.b2.toDouble(), mix).toInt()

                    val isEye = u in 0.01..0.09 && distAcross in (koi.width * 0.32)..(koi.width * 0.56)
                    val isDorsal = u in 0.28..0.72 && distAcross < koi.width * 0.16
                    val isFin = finBoost > 0.005 && distAcross > halfW - finBoost
                    val scalePattern = ((col + row) and 1) == 0

                    if (isEye) {
                        out.set(0.96f, 36, 26, 22, '@')
                    } else if (isDorsal) {
                        out.set(
                            (intensity * 0.95).toFloat(),
                            (r + 20).coerceAtMost(255),
                            (g + 26).coerceAtMost(255),
                            (b + 32).coerceAtMost(255),
                            if (scalePattern) '~' else '='
                        )
                    } else if (isFin) {
                        out.set((intensity * 0.80).toFloat(), (r + 24).coerceAtMost(255), (g + 42).coerceAtMost(255), (b + 50).coerceAtMost(255), '~')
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

            // Gentle horizontal wake ripples (strictly '~' or '.')
            val wakeDist = sqrt(dx * dx + dy * dy)
            val rippleWave = sin(wakeDist * 38.0 - timeSec * 0.8 + i * 2.0)
            val rippleEnv = exp(-wakeDist * 8.5) * 0.18
            if (rippleWave > 0.52 && rippleEnv > 0.04) {
                val rInt = (0.28 + rippleEnv * rippleWave).toFloat()
                out.set(rInt, 88, 178, 206, if (rInt > 0.34f) '~' else '.')
                return
            }
        }

        // 3. Soft dark underwater shadows beneath lily pads and koi for 3D pond depth
        var shadowAmt = 0.0
        for (i in lilyPads.indices) {
            val pad = lilyPads[i]
            val sdx = (nx - (pad.x + 0.016)) * 1.75
            val sdy = ny - (pad.y + 0.022)
            val sdist = sqrt(sdx * sdx + sdy * sdy)
            if (sdist < pad.r * 1.08) {
                shadowAmt = maxOf(shadowAmt, AsciiMath.smoothstep(pad.r * 1.08, pad.r * 0.35, sdist) * 0.52)
            }
        }
        for (i in kois.indices) {
            val koi = kois[i]
            val sdx = (nx - (koi.x + 0.018)) * 1.75
            val sdy = ny - (koi.y + 0.024)
            val cosH = cos(-koi.heading)
            val sinH = sin(-koi.heading)
            val along = sdx * cosH - sdy * sinH
            val across = sdx * sinH + sdy * cosH
            val u = (0.048 - along) / koi.length
            if (u in 0.0..1.0 && abs(across) < koi.width * 0.95) {
                shadowAmt = maxOf(shadowAmt, 0.38 * (1.0 - abs(across) / (koi.width * 0.95)))
            }
        }

        // 4. Gently swaying underwater aquatic plants along left/right edges
        if (nx < 0.14 || nx > 0.86) {
            val edgeDist = if (nx < 0.14) nx / 0.14 else (1.0 - nx) / 0.14
            val plantWave = sin(timeSec * 0.7 + ny * 9.0 + col * 0.3) * 0.015
            val plantTex = AsciiMath.fastFbm((nx + plantWave) * 5.2, ny * 3.5)
            if (plantTex > 0.46 + edgeDist * 0.28) {
                val pInt = (0.34 + (1.0 - edgeDist) * 0.26).toFloat()
                out.set(pInt, 42, 128, 98, if (plantTex > 0.65) ')' else '(')
                return
            }
        }

        // 5. Serene deep teal-blue pond background + dappled sunlight caustics + 3D riverbed pebbles
        // STRICTLY horizontal water glyphs: '.', ',', '-', '~', '='
        val depthGrad = 1.0 - abs(ny - 0.5) * 0.48
        val caustic1 = AsciiMath.fastFbm(nx * 2.4 + timeSec * 0.018, ny * 2.1 - timeSec * 0.015)
        val caustic2 = AsciiMath.fastFbm(nx * 4.6 - timeSec * 0.022 + 2.3, ny * 3.9 + timeSec * 0.016)
        val caustic = caustic1 * 0.62 + caustic2 * 0.38
        val sunWeb = AsciiMath.smoothstep(0.54, 0.82, caustic) * (1.0 - shadowAmt * 0.7)

        val stoneNoise = AsciiMath.fastFbm(nx * 4.8 + 1.1, ny * 4.0 + 0.7)
        val stoneLit = AsciiMath.fastFbm((nx - 0.012) * 4.8 + 1.1, (ny - 0.012) * 4.0 + 0.7)
        val isStone = stoneNoise > 0.62 && sunWeb < 0.38

        if (isStone) {
            val topLight = ((stoneLit - stoneNoise) * 6.0 + 0.5).coerceIn(0.0, 1.0)
            val sShade = ((0.30 + (stoneNoise - 0.62) * 0.55 + topLight * 0.14) * (1.0 - shadowAmt * 0.55)).toFloat()
            val warmStone = AsciiMath.hash2D(col / 3, row / 2, 77) > 0.52f
            val r = (if (warmStone) 76 else 56) + (topLight * 42).toInt()
            val g = (if (warmStone) 96 else 92) + (topLight * 44).toInt()
            val b = (if (warmStone) 98 else 114) + (topLight * 40).toInt()
            val ch = when {
                stoneNoise > 0.73 -> 'O'
                stoneNoise > 0.67 -> 'o'
                topLight > 0.72 -> '*'
                else -> '.'
            }
            out.set(sShade.coerceIn(0.22f, 0.72f), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), ch)
        } else {
            val baseWater = ((0.28 + 0.14 * depthGrad + (caustic - 0.34).coerceAtLeast(0.0) * 0.42 + sunWeb * 0.24) * (1.0 - shadowAmt * 0.55)).coerceIn(0.18, 0.84)
            // STRICTLY horizontal orientation across the entire pond
            val ch = when {
                sunWeb > 0.64 -> '='
                baseWater > 0.48 -> '~'
                baseWater > 0.35 -> '-'
                baseWater > 0.26 -> ','
                else -> '.'
            }
            val r = (24 + baseWater * 48 + sunWeb * 42).toInt().coerceIn(0, 255)
            val g = (82 + baseWater * 106 + sunWeb * 46).toInt().coerceIn(0, 255)
            val b = (112 + baseWater * 124 + sunWeb * 30).toInt().coerceIn(0, 255)
            out.set(baseWater.toFloat(), r, g, b, ch)
        }
    }
}
