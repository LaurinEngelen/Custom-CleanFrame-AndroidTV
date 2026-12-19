package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Natural, asymmetrical Japanese cherry blossom tree with wide, horizontally
 * layered cloud-like bough pads (never spherical/ball-shaped), feathered fbm2
 * edges with subtle sky peeks, gnarled lower trunk, rolling meadow, fallen
 * petals, small stone lantern (toro), and gently drifting blossoms.
 */
class SakuraScene : AsciiScene {
    override val id = "sakura"
    override val displayName = "Kirschblüte"

    private val blossomRamp = " .,:;+*o#@"

    // Wide, flattened elliptical horizontal pads (aspect ~2.2:1 to 3.0:1) arranged asymmetrically:
    // (centerX, centerY, radiusX, radiusY)
    private data class CanopyPad(val cx: Double, val cy: Double, val rx: Double, val ry: Double)

    private val pads = listOf(
        // Sweeping left overhang (lower & wide)
        CanopyPad(0.24, 0.41, 0.16, 0.068),
        CanopyPad(0.34, 0.34, 0.15, 0.062),
        // Upper central-right irregular crown
        CanopyPad(0.49, 0.21, 0.17, 0.064),
        CanopyPad(0.58, 0.27, 0.18, 0.068),
        CanopyPad(0.43, 0.29, 0.16, 0.058),
        // Sweeping right graceful tier (wide, staggered heights with natural gaps)
        CanopyPad(0.73, 0.36, 0.17, 0.065),
        CanopyPad(0.67, 0.44, 0.14, 0.054),
        CanopyPad(0.51, 0.38, 0.15, 0.058),
        // Outer feathery edge tips
        CanopyPad(0.16, 0.47, 0.095, 0.042),
        CanopyPad(0.81, 0.43, 0.105, 0.044),
        CanopyPad(0.39, 0.44, 0.125, 0.048)
    )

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
        val t = timeSec * 0.40

        val breeze = sin(t * 0.88 + ny * 3.8) * 0.011 + sin(t * 0.40 + nx * 2.8) * 0.006

        // 1. Wide, layered asymmetrical blossom canopy evaluated FIRST (no bare sticks over leaves)
        val canopyLight = sampleLayeredCanopy(nx - breeze, ny, t)
        if (canopyLight > 0.05) {
            val windRipple = AsciiMath.waveSin(nx * 7.5 - ny * 4.5 - t * 1.2)
            val depth = AsciiMath.clamp01(canopyLight * (0.78 + 0.22 * windRipple))

            val r: Int
            val g: Int
            val b: Int
            when {
                depth < 0.32 -> {
                    val u = depth / 0.32
                    r = AsciiMath.lerp(112.0, 184.0, u).toInt()
                    g = AsciiMath.lerp(38.0, 76.0, u).toInt()
                    b = AsciiMath.lerp(74.0, 124.0, u).toInt()
                }
                depth < 0.62 -> {
                    val u = (depth - 0.32) / 0.30
                    r = AsciiMath.lerp(184.0, 218.0, u).toInt()
                    g = AsciiMath.lerp(76.0, 108.0, u).toInt()
                    b = AsciiMath.lerp(124.0, 156.0, u).toInt()
                }
                depth < 0.85 -> {
                    val u = (depth - 0.62) / 0.23
                    r = AsciiMath.lerp(218.0, 246.0, u).toInt()
                    g = AsciiMath.lerp(108.0, 178.0, u).toInt()
                    b = AsciiMath.lerp(156.0, 208.0, u).toInt()
                }
                else -> {
                    val u = ((depth - 0.85) / 0.15).coerceIn(0.0, 1.0)
                    r = AsciiMath.lerp(246.0, 255.0, u).toInt()
                    g = AsciiMath.lerp(178.0, 236.0, u).toInt()
                    b = AsciiMath.lerp(208.0, 246.0, u).toInt()
                }
            }
            val ch = AsciiMath.charFromRamp(depth.toFloat(), blossomRamp)
            out.set(AsciiMath.clamp01(0.28 + depth * 0.72).toFloat(), r, g, b, ch)
            return
        }

        // 2. Soft feathery blossom wisps dangling lightly beneath outer tiers
        if (ny in 0.42..0.58 && (nx in 0.12..0.34 || nx in 0.64..0.88)) {
            val strandIdx = (nx * 50.0).toInt()
            val strandSeed = AsciiMath.hash2D(strandIdx, 12, 33)
            if (strandSeed > 0.56) {
                val maxDrop = 0.47 + strandSeed * 0.10
                val sway = sin(t * 1.05 + strandIdx * 0.9 + ny * 6.0) * 0.007 * ((ny - 0.42).coerceAtLeast(0.0) / 0.16)
                val cellCenter = (strandIdx + 0.5) / 50.0 + sway
                if (ny <= maxDrop && abs(nx - cellCenter) < 0.0055) {
                    val fade = 1.0 - ((ny - 0.42) / 0.18).coerceIn(0.0, 0.65)
                    val ch = if (strandSeed > 0.85) '*' else if (strandSeed > 0.70) 'o' else ':'
                    out.set(
                        (0.42 + 0.40 * fade).toFloat(),
                        (218 + 30 * fade).toInt(),
                        (132 + 60 * fade).toInt(),
                        (170 + 46 * fade).toInt(),
                        ch
                    )
                    return
                }
            }
        }

        // 3. Gnarled lower trunk & roots strictly below canopy (ny in 0.52..0.86)
        val trunkChar = sampleTrunkAndRoots(nx, ny, col, row)
        if (trunkChar != '\u0000') {
            val u = ((0.86 - ny) / 0.34).coerceIn(0.0, 1.0)
            val shade = (0.38 + 0.24 * AsciiMath.hash2D(col, row, 19) + (1.0 - u) * 0.12).coerceIn(0.0, 0.85)
            val canopyShadow = AsciiMath.smoothstep(0.50, 0.62, ny)
            val r = (92 + 52 * canopyShadow).toInt()
            val g = (60 + 38 * canopyShadow).toInt()
            val b = (52 + 30 * canopyShadow).toInt()
            out.set(shade.toFloat(), r, g, b, trunkChar)
            return
        }

        // 4. Small Japanese stone garden lantern (toro) on the right side
        if (sampleStoneLantern(nx, ny, timeSec, out)) return

        // 5. Lush rolling grassy meadow with fallen petals
        val hillY = 0.795 + 0.022 * sin(nx * 5.0 + 0.7) + 0.009 * cos(nx * 14.0)
        if (ny >= hillY) {
            val depth = ((ny - hillY) / (1.0 - hillY)).coerceIn(0.0, 1.0)
            val grassNoise = AsciiMath.hash2D(col, row, 71)
            val windDir = sin(t * 1.15 + nx * 9.0)

            val underTree = AsciiMath.smoothstep(0.40, 0.0, abs(nx - 0.50))
            val petalThreshold = 0.91 - underTree * 0.20 - (1.0 - depth) * 0.06
            if (grassNoise > petalThreshold) {
                val bright = grassNoise > 0.93
                out.set(
                    if (bright) 0.72f else 0.54f,
                    if (bright) 250 else 224,
                    if (bright) 190 else 132,
                    if (bright) 216 else 174,
                    if (bright) '*' else if (grassNoise > 0.82) 'o' else ','
                )
                return
            }

            if (ny - hillY < 0.042) {
                val ch = when {
                    grassNoise > 0.70 -> if (windDir > 0.15) '/' else if (windDir < -0.15) '\\' else '|'
                    grassNoise > 0.45 -> '\''
                    else -> '"'
                }
                val r = (46 + 18 * (1.0 - depth)).toInt()
                val g = (118 + 34 * (1.0 - depth)).toInt()
                val b = (72 + 18 * (1.0 - depth)).toInt()
                out.set((0.40 + 0.26 * grassNoise).toFloat(), r, g, b, ch)
                return
            }

            val turfNoise = AsciiMath.fbm2(nx * 18.0, ny * 16.0, 51)
            val ch = when {
                grassNoise > 0.74 -> '"'
                grassNoise > 0.48 -> ','
                grassNoise > 0.22 -> '.'
                else -> '\''
            }
            val shade = (0.28 + 0.26 * (1.0 - depth) + 0.16 * turfNoise).toFloat()
            val underShadow = 1.0 - underTree * 0.22 * (1.0 - depth)
            val r = (36 * underShadow + turfNoise * 16).toInt()
            val g = ((96 + (1.0 - depth) * 34) * underShadow + turfNoise * 24).toInt()
            val b = (62 * underShadow + turfNoise * 14).toInt()
            out.set(shade, r, g, b, ch)
            return
        }

        // 6. Slow, gently drifting sakura petals
        for (layer in 0 until 2) {
            val speedX = 0.036 + layer * 0.016
            val speedY = 0.026 + layer * 0.012
            val sway = sin(t * 1.0 + ny * 4.5 + layer * 2.0) * 0.015
            val pc = ((nx - t * speedX + sway) * cols).toInt()
            val pr = ((ny - t * speedY) * rows).toInt()
            val pHash = AsciiMath.hash2D(pc, pr, 307 + layer * 53)
            if (pHash > 0.974) {
                val pInt = (0.55 + 0.40 * ((pHash - 0.974) / 0.026)).toFloat()
                val ch = if (pHash > 0.990) '*' else if (pHash > 0.982) '+' else ','
                out.set(pInt, 248, 186, 214, ch)
                return
            }
        }

        // 7. Starry twilight sky gradient
        val starHash = AsciiMath.hash2D(col, row, 503)
        if (starHash > 0.978) {
            val twinkle = 0.35 + 0.65 * AsciiMath.waveSin(t * 1.15 + starHash * 45.0)
            val starIntensity = (0.28 + 0.45 * twinkle).toFloat()
            val ch = if (starHash > 0.993) '+' else '.'
            out.set(starIntensity, 204, 216, 242, ch)
            return
        }

        val skyGrad = (1.0 - ny / 0.85).coerceIn(0.0, 1.0) * 0.16
        if (skyGrad > 0.025) {
            out.set(skyGrad.toFloat(), 16, 22, 46, '.')
        } else {
            out.clear()
        }
    }

    private fun sampleLayeredCanopy(nx: Double, ny: Double, t: Double): Double {
        if (ny < 0.08 || ny > 0.56 || nx < 0.04 || nx > 0.96) return 0.0

        // Gentle horizontal domain warping breaks up elliptical uniformity
        val warpX = nx + 0.032 * (AsciiMath.fbm2(nx * 9.0, ny * 11.0, seed = 17) - 0.5)
        val warpY = ny + 0.024 * (AsciiMath.fbm2(nx * 11.0 + 4.0, ny * 9.0, seed = 31) - 0.5)

        var best = 0.0
        for (i in pads.indices) {
            val pad = pads[i]
            val dx = (warpX - pad.cx) / pad.rx
            val dy = (warpY - pad.cy) / pad.ry
            val dist = sqrt(dx * dx + dy * dy)
            if (dist < 1.18) {
                // Strong feathery fbm2 edge breakup so silhouette is irregular with air peeks
                val edgeNoise = AsciiMath.fbm2(nx * 24.0 + t * 0.06, ny * 22.0 + i * 0.8, seed = 42)
                val gapNoise = AsciiMath.valueNoise2D(nx * 36.0, ny * 28.0, seed = 83 + i)
                val shapedDist = dist + (edgeNoise - 0.5) * 0.56
                if (shapedDist < 0.94 && (dist < 0.65 || gapNoise > 0.28)) {
                    val volume = AsciiMath.smoothstep(0.94, 0.10, shapedDist)
                    val dirLight = (0.70 - dy * 0.32 - dx * 0.16).coerceIn(0.18, 1.08)
                    val crownHeight = AsciiMath.smoothstep(0.52, 0.16, ny)
                    val val3D = volume * dirLight * (0.62 + 0.38 * crownHeight) *
                        (0.68 + 0.40 * edgeNoise)
                    if (val3D > best) best = val3D
                }
            }
        }
        return best.coerceIn(0.0, 1.0)
    }

    private fun sampleTrunkAndRoots(nx: Double, ny: Double, col: Int, row: Int): Char {
        if (ny < 0.52 || ny > 0.86) return '\u0000'

        val u = ((0.86 - ny) / 0.34).coerceIn(0.0, 1.0)
        // Slight graceful asymmetric lean toward the right crown
        val centerX = 0.49 - 0.024 * sin(u * 2.5) + u * 0.015
        val rootFlare = if (ny > 0.74) ((ny - 0.74) / 0.12) * 0.044 else 0.0
        val halfWidth = 0.032 * (1.0 - u * 0.36) + rootFlare

        if (abs(nx - centerX) <= halfWidth) {
            val edge = abs(nx - centerX) / halfWidth
            val bark = AsciiMath.hash2D(col, row, 23)
            return when {
                edge > 0.78 -> if (nx < centerX) '/' else '\\'
                bark > 0.72 -> '|'
                bark > 0.42 -> '#'
                else -> ':'
            }
        }
        return '\u0000'
    }

    private fun sampleStoneLantern(
        nx: Double,
        ny: Double,
        timeSec: Double,
        out: CellSample
    ): Boolean {
        val lx = 0.79
        val dx = abs(nx - lx)
        if (dx > 0.035 || ny < 0.67 || ny > 0.83) return false

        val glowPulse = 0.88 + 0.12 * sin(timeSec * 1.4)
        if (ny in 0.67..0.688 && dx < 0.005) {
            out.set(0.55f, 138, 146, 156, '^')
            return true
        }
        if (ny in 0.688..0.715) {
            val roofW = 0.008 + ((ny - 0.688) / 0.027) * 0.024
            if (dx <= roofW) {
                out.set(0.58f, 142, 150, 160, if (dx > roofW * 0.65) '\\' else '=')
                return true
            }
        }
        if (ny in 0.715..0.752 && dx < 0.015) {
            if (dx > 0.010) {
                out.set(0.52f, 132, 138, 148, '|')
            } else {
                out.set((0.92 * glowPulse).toFloat(), 255, 214, 136, if (dx < 0.005) '@' else '#')
            }
            return true
        }
        if (ny in 0.752..0.766 && dx < 0.020) {
            out.set(0.50f, 126, 134, 144, '=')
            return true
        }
        if (ny in 0.766..0.808 && dx < 0.009) {
            out.set(0.46f, 118, 124, 136, '|')
            return true
        }
        if (ny in 0.808..0.826 && dx < 0.024) {
            out.set(0.44f, 112, 118, 128, '=')
            return true
        }
        return false
    }
}
