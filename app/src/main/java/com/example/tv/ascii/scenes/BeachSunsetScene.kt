package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photo-grade natural coastal sunset:
 * - Multi-stop golden-hour sky with 3D-shaded billow cloudscape & subtle sunbeams
 * - Layered rocky coastal headland and offshore sea stacks on the right horizon
 * - Perspective rolling ocean waves with lacy breaking whitecaps & shimmering golden sun path
 * - Mirror-like wet tidal sand reflecting sky/sun/palms & wind-rippled dry sand dunes with dune grass
 * - Gracefully curved, ringed & rim-lit framing palms with overlapping drooping fronds
 */
class BeachSunsetScene : AsciiScene {
    override val id = "beach_sunset"
    override val displayName = "Strand & Sonnenuntergang"

    private val detailRamp = " .,:;~=+*ox08#%@"

    private data class PalmSpec(
        val baseX: Double,
        val baseY: Double,
        val crownX: Double,
        val crownY: Double,
        val trunkWidth: Double,
        val frondLen: Double,
        val swayOffset: Double
    )

    private val palms = listOf(
        PalmSpec(0.04, 0.99, 0.13, 0.31, 0.012, 0.21, 0.0),
        PalmSpec(0.11, 0.99, 0.17, 0.44, 0.009, 0.15, 1.8)
    )

    private val frondAngles = doubleArrayOf(-2.72, -2.25, -1.78, -1.28, -0.78, -0.30, 0.16, 0.56)

    private val horizonY = 0.54
    private val sunX = 0.58
    private val sunY = 0.46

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
        val t = timeSec * 0.34
        val curSunY = sunY + 0.008 * sin(t * 0.12)

        // 1. Richly textured framing palms on the left edge
        for (i in palms.indices) {
            if (samplePalm(nx, ny, t, palms[i], out)) return
        }

        // 2. Gentle swaying dune grass tufts in lower corners
        if (ny > 0.80 && (nx < 0.22 || nx > 0.82)) {
            val gNoise = AsciiMath.fastFbm(nx * 14.0 + sin(t * 0.9 + ny * 6.0) * 0.08, ny * 6.0)
            val edgeBoost = if (nx < 0.22) (0.22 - nx) / 0.22 else (nx - 0.82) / 0.18
            val heightMask = (ny - 0.80) / 0.20
            if (gNoise * edgeBoost * heightMask > 0.22) {
                val tipLit = AsciiMath.smoothstep(0.80, 0.98, ny)
                out.set(
                    (0.42 + 0.28 * gNoise).toFloat(),
                    AsciiMath.lerp(136.0, 74.0, tipLit).toInt(),
                    AsciiMath.lerp(116.0, 82.0, tipLit).toInt(),
                    AsciiMath.lerp(82.0, 62.0, tipLit).toInt(),
                    if (gNoise > 0.62) '/' else if (gNoise > 0.45) '\\' else '\''
                )
                return
            }
        }

        // 3. Distant coastal headland & offshore sea stacks (right horizon)
        if (nx > 0.66 && ny in 0.41..(horizonY + 0.015)) {
            if (sampleHeadlandAndStacks(nx, ny, out)) return
        }

        // 4. 3D shaded golden-hour sky, sunbeams, billow cloudscape & seabirds
        if (ny < horizonY) {
            // Distant gliding seabirds
            for (b in 0 until 3) {
                val bx = (0.24 + b * 0.22 + t * (0.015 + b * 0.002)) % 1.04 - 0.02
                val by = 0.17 + 0.055 * b + 0.010 * sin(t * 0.75 + b * 1.9)
                val bdx = abs(nx - bx)
                val bdy = ny - by
                val wingFlap = sin(t * 1.9 + b * 2.4) * 0.0055
                if (bdx < 0.013 && abs(bdy - (bdx * 0.45 - wingFlap * (bdx / 0.013))) < 0.0045) {
                    out.set(0.68f, 82, 78, 96, if (bdx < 0.004) 'v' else if (nx < bx) '\\' else '/')
                    return
                }
            }

            val dx = (nx - sunX) * 1.75
            val dy = ny - curSunY
            val dist = sqrt(dx * dx + dy * dy)
            val skyT = (ny / horizonY).coerceIn(0.0, 1.0)
            val sunGlow = exp(-dist * dist / (2.0 * 0.30 * 0.30))

            // Multi-octave billowing clouds with warm sunlit undersides
            val cBase = AsciiMath.fastFbm(nx * 1.35 - t * 0.012, ny * 3.6 + 0.4)
            val cBillow = AsciiMath.fastFbm(nx * 2.9 - t * 0.019 + 1.9, ny * 6.4)
            val cShadeSample = AsciiMath.fastFbm(nx * 1.35 - t * 0.012, (ny + 0.04) * 3.6 + 0.4)
            val cloud = ((cBase * 0.62 + cBillow * 0.38) - 0.42).coerceAtLeast(0.0) * 2.1 *
                AsciiMath.smoothstep(0.0, 0.25, skyT) * AsciiMath.smoothstep(0.98, 0.68, skyT)
            val underLit = ((cBase - cShadeSample) * 3.2 + 0.45).coerceIn(0.0, 1.0)

            // Sunbeams fanning softly upward
            val rayAng = sin((nx - sunX) * 18.0 + (ny - curSunY) * 6.0)
            val sunbeam = if (ny < curSunY) {
                (rayAng * 0.5 + 0.5) * exp(-dist * dist / (2.0 * 0.34 * 0.34)) * 0.16
            } else 0.0

            // Warm sun disc partially veiled by horizon cloud wisps
            if (dist < 0.092) {
                val rim = AsciiMath.smoothstep(0.092, 0.016, dist)
                val veil = (cBase - 0.54).coerceAtLeast(0.0) * 2.4
                if (veil > 0.35 && ny > curSunY - 0.02) {
                    out.set(0.76f, 224, 168, 126, if (veil > 0.6) '=' else '~')
                } else {
                    val r = AsciiMath.lerp(244.0, 255.0, rim).toInt()
                    val g = AsciiMath.lerp(182.0, 232.0, rim).toInt()
                    val b = AsciiMath.lerp(122.0, 178.0, rim).toInt()
                    val ch = if (rim > 0.72) '@' else if (rim > 0.42) '0' else 'o'
                    out.set((0.82 + 0.16 * rim).toFloat(), r, g, b, ch)
                }
                return
            }

            // Natural golden-hour gradient: slate-indigo -> dusty rose-violet -> warm apricot-amber
            var r: Double
            var g: Double
            var b: Double
            if (skyT < 0.48) {
                val u = skyT / 0.48
                r = AsciiMath.lerp(48.0, 146.0, u)
                g = AsciiMath.lerp(66.0, 114.0, u)
                b = AsciiMath.lerp(112.0, 134.0, u)
            } else {
                val u = (skyT - 0.48) / 0.52
                r = AsciiMath.lerp(146.0, 236.0, u)
                g = AsciiMath.lerp(114.0, 162.0, u)
                b = AsciiMath.lerp(134.0, 118.0, u)
            }
            val gm = (sunGlow * 0.56 + sunbeam).coerceIn(0.0, 0.85)
            r = AsciiMath.lerp(r, 252.0, gm)
            g = AsciiMath.lerp(g, 204.0, gm)
            b = AsciiMath.lerp(b, 148.0, gm)
            var inten = 0.28 + 0.28 * skyT + sunGlow * 0.28 + sunbeam

            if (cloud > 0.10) {
                val cm = cloud.coerceIn(0.0, 0.90)
                val lit = (underLit * 0.55 + sunGlow * 0.65).coerceIn(0.0, 1.0)
                val clR = AsciiMath.lerp(116.0, 252.0, lit)
                val clG = AsciiMath.lerp(98.0, 194.0, lit)
                val clB = AsciiMath.lerp(128.0, 144.0, lit)
                r = AsciiMath.lerp(r, clR, cm * 0.82)
                g = AsciiMath.lerp(g, clG, cm * 0.82)
                b = AsciiMath.lerp(b, clB, cm * 0.82)
                inten = (0.32 + cm * 0.36 + lit * 0.22).coerceIn(0.28, 0.88)
                out.set(inten.toFloat(), r.toInt(), g.toInt(), b.toInt(), AsciiMath.charFromRamp(inten.toFloat(), ".,:;~=+*o"))
                return
            }

            out.set(inten.coerceIn(0.26, 0.88).toFloat(), r.toInt(), g.toInt(), b.toInt(), if (inten > 0.54) ':' else if (inten > 0.36) ',' else '.')
            return
        }

        // 5. Perspective rolling ocean waves with backlit faces, lacy whitecaps & golden sun path
        val shoreCycle = 0.5 + 0.5 * sin(t * 0.58 + sin(nx * 3.6) * 0.35)
        val shoreY = 0.745 + shoreCycle * 0.044 + 0.009 * sin(nx * 14.0 + t * 0.28)
        val recedeY = shoreY - 0.028 - 0.015 * (1.0 - shoreCycle)

        if (ny < shoreY) {
            val depth = ((ny - horizonY) / (shoreY - horizonY).coerceAtLeast(0.01)).coerceIn(0.0, 1.0)
            val z = 1.0 / ((ny - horizonY) + 0.045)
            val waveFbm = AsciiMath.fastFbm(nx * 2.4 + 0.5, z * 0.16 - t * 0.14)
            val swell = sin(z * 1.45 - t * 1.65 + waveFbm * 2.4)
            val breaker = AsciiMath.smoothstep(0.32, 0.92, swell + (waveFbm - 0.5) * 0.55)

            // Lacy shore surf foam edge
            if (shoreY - ny < 0.018) {
                val tight = shoreY - ny < 0.008
                val lace = AsciiMath.fastFbm(nx * 6.5, ny * 18.0 - t * 0.3)
                if (tight || lace > 0.42) {
                    out.set(if (tight) 0.88f else 0.72f, 240, 234, 224, if (tight) '#' else if (lace > 0.62) '*' else '~')
                    return
                }
            }
            if (abs(ny - recedeY) < 0.010 && waveFbm > 0.34) {
                out.set(0.56f, 206, 208, 212, if (col % 2 == 0) '~' else '-')
                return
            }

            val sunPathW = 0.024 + depth * 0.095
            val dxSun = abs(nx - sunX + (waveFbm - 0.5) * 0.025)
            val shimmer = AsciiMath.waveSin(t * 1.7 + z * 2.6 + waveFbm * 4.0)
            val sunSpec = if (dxSun < sunPathW) {
                (1.0 - dxSun / sunPathW) * (0.35 + 0.65 * shimmer)
            } else 0.0

            // Base ocean: dark slate-teal troughs -> backlit turquoise-green wave faces
            var r = AsciiMath.lerp(42.0, 56.0, breaker)
            var g = AsciiMath.lerp(72.0, 118.0, breaker)
            var b = AsciiMath.lerp(116.0, 152.0, breaker)
            var inten = 0.30 + 0.30 * breaker

            if (sunSpec > 0.08) {
                val m = (sunSpec * 0.88).coerceIn(0.0, 0.94)
                r = AsciiMath.lerp(r, 255.0, m)
                g = AsciiMath.lerp(g, 212.0, m)
                b = AsciiMath.lerp(b, 140.0, m)
                inten = (inten + m * 0.56).coerceAtMost(0.96)
            } else if (breaker > 0.72) {
                // Lacy breaking whitecap
                val cap = (breaker - 0.72) / 0.28
                r = AsciiMath.lerp(r, 224.0, cap * 0.65)
                g = AsciiMath.lerp(g, 228.0, cap * 0.65)
                b = AsciiMath.lerp(b, 232.0, cap * 0.65)
                inten = (inten + cap * 0.28).coerceAtMost(0.90)
            }

            val ch = when {
                sunSpec > 0.58 -> '='
                breaker > 0.78 -> '*'
                breaker > 0.42 -> '~'
                else -> '-'
            }
            out.set(inten.coerceIn(0.26, 0.96).toFloat(), r.toInt(), g.toInt(), b.toInt(), ch)
            return
        }

        // 6. Mirror-like wet tidal sand & wind-rippled sculpted dry dunes
        val sandDist = ny - shoreY
        val wetSand = sandDist < 0.056
        val duneNoise = AsciiMath.fastFbm(nx * 2.2, ny * 6.0)
        val ripple = sin(ny * 68.0 + duneNoise * 4.5 + nx * 8.0) * 0.5 + 0.5
        val grain = AsciiMath.hash2D(col, row, 55)

        if (wetSand) {
            val wetness = 1.0 - (sandDist / 0.056)
            val sunReflect = exp(-((nx - sunX) * (nx - sunX)) / (2.0 * 0.14 * 0.14)) * wetness
            val r = AsciiMath.lerp(148.0, 246.0, (sunReflect * 0.85).coerceIn(0.0, 1.0)).toInt()
            val g = AsciiMath.lerp(126.0, 198.0, (sunReflect * 0.85).coerceIn(0.0, 1.0)).toInt()
            val b = AsciiMath.lerp(116.0, 148.0, (sunReflect * 0.85).coerceIn(0.0, 1.0)).toInt()
            val inten = (0.38 + sunReflect * 0.42 + grain * 0.08).coerceIn(0.32, 0.92)
            out.set(inten.toFloat(), r, g, b, if (sunReflect > 0.40) '=' else if (ripple > 0.65) '~' else ':')
        } else {
            val sunSlope = (duneNoise * 0.65 + ripple * 0.35).coerceIn(0.0, 1.0)
            val r = AsciiMath.lerp(156.0, 224.0, sunSlope).toInt()
            val g = AsciiMath.lerp(134.0, 186.0, sunSlope).toInt()
            val b = AsciiMath.lerp(112.0, 146.0, sunSlope).toInt()
            val inten = (0.36 + sunSlope * 0.28 + grain * 0.08).coerceIn(0.30, 0.78)
            val ch = when {
                ripple > 0.78 && duneNoise > 0.45 -> '~'
                sunSlope > 0.65 -> ';'
                grain > 0.72 -> ','
                else -> '.'
            }
            out.set(inten.toFloat(), r, g, b, ch)
        }
    }

    private fun sampleHeadlandAndStacks(nx: Double, ny: Double, out: CellSample): Boolean {
        // Two rocky offshore sea stacks around nx=0.71 and nx=0.77
        val stack1Top = 0.485 + abs(nx - 0.712) * 3.8
        val stack2Top = 0.502 + abs(nx - 0.768) * 4.5
        val promTop = 0.43 + ((1.0 - nx) * 0.48) + (AsciiMath.fastFbm(nx * 5.2, 0.8) - 0.5) * 0.048

        val hitStack1 = abs(nx - 0.712) < 0.020 && ny >= stack1Top
        val hitStack2 = abs(nx - 0.768) < 0.014 && ny >= stack2Top
        val hitProm = nx > 0.785 && ny >= promTop

        if (!hitStack1 && !hitStack2 && !hitProm) return false

        val topY = when {
            hitProm -> promTop
            hitStack1 -> stack1Top
            else -> stack2Top
        }
        val rockTex = AsciiMath.fastFbm(nx * 9.0, ny * 11.0)
        val rimLight = (ny - topY < 0.014) || (nx < 0.805 && hitProm) || (nx < 0.712 && hitStack1)
        val r = AsciiMath.lerp(72.0, if (rimLight) 196.0 else 112.0, rockTex * 0.7 + if (rimLight) 0.35 else 0.0).toInt()
        val g = AsciiMath.lerp(66.0, if (rimLight) 144.0 else 96.0, rockTex * 0.7 + if (rimLight) 0.28 else 0.0).toInt()
        val b = AsciiMath.lerp(88.0, if (rimLight) 128.0 else 116.0, rockTex * 0.7 + if (rimLight) 0.20 else 0.0).toInt()
        val inten = if (rimLight) 0.56f + rockTex.toFloat() * 0.22f else 0.36f + rockTex.toFloat() * 0.16f
        val ch = if (ny - topY < 0.010) '/' else AsciiMath.charFromRamp(inten, detailRamp)
        out.set(inten.coerceIn(0.30f, 0.86f), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), ch)
        return true
    }

    private fun samplePalm(
        nx: Double,
        ny: Double,
        t: Double,
        palm: PalmSpec,
        out: CellSample
    ): Boolean {
        val crownX = palm.crownX + 0.008 * sin(t * 0.52 + palm.swayOffset)
        val crownY = palm.crownY

        // Curved ringed trunk with warm golden rim highlight on sun-facing right edge
        if (ny in crownY..palm.baseY) {
            val u = (palm.baseY - ny) / (palm.baseY - crownY)
            val trunkX = palm.baseX + (crownX - palm.baseX) * (u * u * 0.58 + u * 0.42)
            val halfW = palm.trunkWidth * (1.0 - u * 0.42) + 0.003
            val dx = nx - trunkX
            if (abs(dx) < halfW) {
                val ring = ((ny * 46.0).toInt() % 2 == 0)
                val xNorm = dx / halfW
                if (xNorm > 0.42) {
                    out.set(0.62f, 194, 146, 108, ')')
                } else if (xNorm < -0.45) {
                    out.set(0.38f, 46, 48, 60, '(')
                } else {
                    out.set(if (ring) 0.48f else 0.40f, 76, 68, 64, if (ring) '=' else '#')
                }
                return true
            }
        }

        // 8 fuller overlapping arching fronds with leaflet texture & warm backlit tips
        val dxCrown = (nx - crownX) * 1.65
        val dyCrown = ny - crownY
        val dist = sqrt(dxCrown * dxCrown + dyCrown * dyCrown)
        if (dist > palm.frondLen + 0.025) return false

        for (i in frondAngles.indices) {
            val sway = sin(t * 0.65 + i * 0.8 + palm.swayOffset) * 0.032
            val ang = frondAngles[i] + sway
            val ca = cos(-ang)
            val sa = sin(-ang)
            val along = dxCrown * ca - dyCrown * sa
            val across = dxCrown * sa + dyCrown * ca
            if (along in 0.0..palm.frondLen) {
                val u = along / palm.frondLen
                val droop = u * u * 0.078
                val distSpine = abs(across - droop)
                val leafW = 0.017 * sin(u * 2.85).coerceAtLeast(0.0) + 0.003
                val belowSpine = across - droop
                if (distSpine < leafW) {
                    val isEdge = abs(belowSpine) > leafW * 0.54
                    if (isEdge) {
                        out.set(0.56f, 178, 134, 98, if (u > 0.64) '/' else '-')
                    } else {
                        out.set(0.46f, 68, 86, 76, if (belowSpine > 0) '\\' else '/')
                    }
                    return true
                }
                val fringeDrop = leafW + 0.014 * sin(u * 3.1).coerceAtLeast(0.0)
                if (belowSpine in leafW..fringeDrop && u > 0.14 && ((u * 26.0).toInt() % 2 == 0)) {
                    out.set(0.44f, 92, 96, 82, '\'')
                    return true
                }
            }
        }
        return false
    }
}
