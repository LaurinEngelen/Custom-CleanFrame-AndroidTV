package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deep, tranquil forest with textured foreground trunks, upper boughs merging into
 * a lush layered canopy, diagonal light shafts, a winding misty forest stream
 * reflecting the light, detailed ferns, mossy stones, and drifting fireflies.
 */
class ForestScene : AsciiScene {
    override val id = "forest"
    override val displayName = "Tiefer Wald"

    private val foliageRamp = " .,:;+*ox0@"

    private val foregroundTrunks = listOf(
        Triple(0.08, 0.026, 1.0),
        Triple(0.23, 0.020, 0.86),
        Triple(0.77, 0.022, 0.88),
        Triple(0.92, 0.028, 1.0)
    )

    private val midTrunks = listOf(
        Pair(0.15, 0.011),
        Pair(0.35, 0.012),
        Pair(0.64, 0.013),
        Pair(0.85, 0.011)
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
        val t = timeSec * 0.34

        // Soft diagonal light shafts filtering through the canopy
        val rayCoord = (nx - 0.14) - ny * 0.42
        val ray1 = AsciiMath.smoothstep(0.11, 0.0, abs(rayCoord - 0.18))
        val ray2 = AsciiMath.smoothstep(0.13, 0.0, abs(rayCoord - 0.48))
        val ray3 = AsciiMath.smoothstep(0.09, 0.0, abs(rayCoord - 0.72))
        val lightBeam = AsciiMath.clamp01((ray1 * 0.9 + ray2 + ray3 * 0.75) * (0.85 + 0.15 * sin(t * 0.55)))

        // 1. Upper lush layered canopy (ny < 0.38)
        if (ny < 0.40) {
            val canopyLimit = 0.27 + 0.075 * sin(nx * 14.0 + 0.5) + 0.04 * sin(nx * 29.0)
            if (ny < canopyLimit) {
                val leafTex = AsciiMath.fbm2(nx * 18.0 + sin(t * 0.45) * 0.14, ny * 15.0, seed = 63)
                if (leafTex > 0.30) {
                    val depthLight = (0.62 + 0.38 * (1.0 - ny / canopyLimit))
                    val inten = AsciiMath.clamp01(leafTex * 0.80 * depthLight + lightBeam * 0.26)
                    val ch = AsciiMath.charFromRamp(inten.toFloat(), foliageRamp)
                    val r = (34 + inten * 40 + lightBeam * 34).toInt()
                    val g = (84 + inten * 82 + lightBeam * 44).toInt()
                    val b = (46 + inten * 34 + lightBeam * 20).toInt()
                    out.set(inten.toFloat(), r, g, b, ch)
                    return
                }
            }
        }

        // 2. Foreground framing tree trunks with detailed bark texture & upper boughs
        for ((tx, halfW, shade) in foregroundTrunks) {
            val sway = sin(t * 0.38 + tx * 10.0) * 0.002 * (1.0 - ny)
            val cx = tx + sway
            val dx = abs(nx - cx)
            val flare = if (ny > 0.76) (ny - 0.76) * 0.09 else 0.0
            if (dx < halfW + flare) {
                val bark = AsciiMath.fbm2(nx * 60.0, ny * 24.0, seed = 17)
                val edge = dx / (halfW + flare)
                val lit = (0.28 + 0.30 * (1.0 - edge) + lightBeam * 0.26) * shade
                val ch = when {
                    edge > 0.80 -> '|'
                    bark > 0.64 -> '#'
                    bark > 0.44 -> ':'
                    else -> '|'
                }
                out.set(lit.toFloat(), (74 + lightBeam * 44).toInt(), (56 + lightBeam * 30).toInt(), 44, ch)
                return
            }
            // Upper boughs curving inward toward the canopy
            if (ny in 0.22..0.44) {
                val bu = (0.44 - ny) / 0.22
                val dir = if (tx < 0.5) 1.0 else -1.0
                val boughX = cx + dir * bu * 0.09
                if (abs(nx - boughX) < 0.008 * (1.0 - bu * 0.4)) {
                    out.set(0.36f, 68, 52, 42, if (dir > 0) '/' else '\\')
                    return
                }
            }
        }

        // 3. Drifting warm fireflies in the mid-ground
        if (ny in 0.30..0.84) {
            for (f in 0 until 10) {
                val fx = 0.12 + 0.76 * AsciiMath.hash2D(f, 1, 909) + 0.048 * sin(t * 0.80 + f * 2.1)
                val fy = 0.40 + 0.36 * AsciiMath.hash2D(f, 2, 909) + 0.036 * sin(t * 1.08 + f * 1.7)
                val fdx = (nx - fx) * 1.75
                val fdy = ny - fy
                val fDist = sqrt(fdx * fdx + fdy * fdy)
                val pulse = 0.32 + 0.68 * AsciiMath.waveSin(t * 1.7 + f * 3.1)
                if (fDist < 0.012 && pulse > 0.34) {
                    out.set((0.90 * pulse).toFloat(), 218, 248, 134, if (fDist < 0.005) '@' else '*')
                    return
                }
            }
        }

        // 4. Winding misty forest stream reflecting the canopy light shafts (ny >= 0.72)
        val streamCenter = 0.50 + 0.065 * sin(ny * 10.0 + 0.5)
        val streamHalfW = 0.022 + ((ny - 0.70).coerceAtLeast(0.0) / 0.30) * 0.095
        if (ny >= 0.70 && abs(nx - streamCenter) < streamHalfW) {
            val edgeDist = abs(nx - streamCenter) / streamHalfW
            val ripple = sin(ny * 64.0 - t * 2.4 + sin(nx * 20.0))
            if (edgeDist > 0.86) {
                // Mossy stream banks
                out.set(0.38f, 52, 96, 68, if (ripple > 0.0) ',' else '_')
            } else {
                val waterLit = (0.28 + lightBeam * 0.46 + 0.16 * AsciiMath.waveSin(ripple)).coerceIn(0.0, 0.92)
                out.set(
                    waterLit.toFloat(),
                    (46 + lightBeam * 92).toInt(),
                    (112 + lightBeam * 88).toInt(),
                    (126 + lightBeam * 68).toInt(),
                    if (ripple > 0.42) '~' else '-'
                )
            }
            return
        }

        // 5. Mossy forest floor, mossy stones, fern fronds & wild grass (ny >= floorY)
        val floorY = 0.785 + 0.018 * sin(nx * 7.0)
        if (ny >= floorY) {
            // Mossy boulders flanking the stream
            for ((sx, sy) in listOf(0.32 to 0.85, 0.67 to 0.86)) {
                val sdx = (nx - sx) * 1.8
                val sdy = ny - sy
                if (sdx * sdx + sdy * sdy < 0.0020) {
                    val mossTop = sdy < -0.004
                    out.set(
                        if (mossTop) 0.48f else 0.36f,
                        if (mossTop) 62 else 82,
                        if (mossTop) 118 else 88,
                        if (mossTop) 68 else 86,
                        if (mossTop) '~' else 'o'
                    )
                    return
                }
            }

            val gHash = AsciiMath.hash2D(col, row, 45)
            val isFern = ny - floorY < 0.044 && gHash > 0.44
            val inten = (0.30 + lightBeam * 0.38 + gHash * 0.18).coerceIn(0.0, 0.92)
            val ch = when {
                isFern && gHash > 0.76 -> '\\'
                isFern && gHash > 0.56 -> '/'
                isFern -> '|'
                gHash > 0.72 -> '"'
                else -> ','
            }
            val r = (34 + lightBeam * 50).toInt()
            val g = (88 + lightBeam * 70 + gHash * 24).toInt()
            val b = (46 + lightBeam * 26).toInt()
            out.set(inten.toFloat(), r, g, b, ch)
            return
        }

        // 6. Mid-ground trunks
        for ((tx, halfW) in midTrunks) {
            if (abs(nx - tx) < halfW && ny > 0.15) {
                val inten = (0.24 + lightBeam * 0.25).toFloat()
                out.set(inten, 54, 60, 52, '|')
                return
            }
        }

        // 7. Soft misty forest depth & light shafts
        val mist = AsciiMath.fbm2(nx * 5.0 - t * 0.06, ny * 4.5, seed = 123)
        val bgInt = (0.12 + mist * 0.18 + lightBeam * 0.26).coerceIn(0.0, 0.68)
        if (bgInt > 0.14) {
            val r = (24 + lightBeam * 82 + mist * 18).toInt()
            val g = (52 + lightBeam * 96 + mist * 32).toInt()
            val b = (46 + lightBeam * 50 + mist * 24).toInt()
            out.set(bgInt.toFloat(), r, g, b, if (lightBeam > 0.42) ':' else '.')
        } else {
            out.clear()
        }
    }
}
