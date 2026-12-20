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
 * Photo-grade Aurora Borealis & Night Fjord code-art scene:
 * - Sweeping domain-warped northern-lights curtains with fine vertical ray striations
 *   in emerald, cyan, violet & rose-gold
 * - Starry night sky with a soft diagonal Milky Way dust band
 * - Distant jagged fjord mountain silhouettes rim-lit by the aurora overhead
 * - Calm fjord water reflecting the shimmering aurora curtains horizontally
 */
class AuroraFlowScene : AsciiScene {
    override val id = "aurora"
    override val displayName = "Code-Art Fluss"

    private val auroraRamp = " .,:;~=+*ox08#%@"

    private var cachedCols = -1
    private var mtnY = DoubleArray(0)
    private var mtnSlope = DoubleArray(0)

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        if (cachedCols == cols && mtnY.size == cols) return
        val cCount = cols.coerceAtLeast(1)
        val py = DoubleArray(cCount)
        val ps = DoubleArray(cCount)

        val peaksX = doubleArrayOf(0.06, 0.22, 0.39, 0.54, 0.72, 0.89)
        val peaksH = doubleArrayOf(0.11, 0.14, 0.08, 0.12, 0.15, 0.10)
        val peaksW = doubleArrayOf(0.15, 0.16, 0.12, 0.14, 0.17, 0.15)

        for (c in 0 until cCount) {
            val nx = c.toDouble() / cCount
            var bestH = 0.0
            var slope = 0.0
            for (p in peaksX.indices) {
                val dx = nx - peaksX[p]
                val u = abs(dx) / peaksW[p]
                if (u < 1.3) {
                    val crag = (AsciiMath.fastFbm(nx * 2.8 + p, 1.3 + p * 0.4) - 0.5) * 0.036
                    val h = peaksH[p] * (1.0 - u * 0.86).coerceAtLeast(0.0) + crag
                    if (h > bestH) {
                        bestH = h
                        slope = if (dx >= 0.0) 1.0 else -1.0
                    }
                }
            }
            py[c] = (0.78 - bestH.coerceAtLeast(0.0)).coerceIn(0.60, 0.78)
            ps[c] = slope
        }
        mtnY = py
        mtnSlope = ps
        cachedCols = cCount
    }

    private fun evalAurora(
        nx: Double,
        ny: Double,
        t: Double,
        outCol: DoubleArray
    ): Double {
        // Two sweeping domain-warped northern-lights curtains
        var total = 0.0
        var rAcc = 0.0
        var gAcc = 0.0
        var bAcc = 0.0

        for (band in 0..1) {
            val bShift = band * 1.9
            val baseArc = (if (band == 0) 0.42 else 0.30) +
                0.09 * sin(nx * 4.2 + t * 0.24 + bShift) +
                0.05 * cos(nx * 7.8 - t * 0.18 + bShift)
            val dy = baseArc - ny
            // Curtain rises upward from the glowing lower edge
            if (dy < -0.04 || dy > 0.40) continue

            val vertEnv = AsciiMath.smoothstep(-0.04, 0.035, dy) *
                exp(-dy * (if (band == 0) 4.4 else 5.2))
            val rayWarp = AsciiMath.fastFbm(nx * 3.8 + t * 0.04 + band * 2.1, ny * 0.8 + t * 0.02)
            val rays = AsciiMath.waveSin(nx * (28.0 + band * 12.0) + sin(ny * 3.0 + t * 0.2) * 2.0 + rayWarp * 6.5)
            val curtain = vertEnv * (0.36 + 0.64 * rays * rays) * (0.55 + 0.45 * rayWarp)

            if (curtain > 0.03) {
                // Classic emerald-cyan base transitioning upward into violet & rose-gold tips
                val hNorm = (dy / 0.32).coerceIn(0.0, 1.0)
                val cr: Double
                val cg: Double
                val cb: Double
                if (hNorm < 0.48) {
                    val u = hNorm / 0.48
                    cr = AsciiMath.lerp(56.0, 74.0, u)
                    cg = AsciiMath.lerp(244.0, 224.0, u)
                    cb = AsciiMath.lerp(178.0, 232.0, u)
                } else {
                    val u = (hNorm - 0.48) / 0.52
                    cr = AsciiMath.lerp(74.0, 214.0, u)
                    cg = AsciiMath.lerp(224.0, 118.0, u)
                    cb = AsciiMath.lerp(232.0, 226.0, u)
                }
                rAcc += cr * curtain
                gAcc += cg * curtain
                bAcc += cb * curtain
                total += curtain
            }
        }

        if (total > 0.001) {
            outCol[0] = (rAcc / total).coerceIn(0.0, 255.0)
            outCol[1] = (gAcc / total).coerceIn(0.0, 255.0)
            outCol[2] = (bAcc / total).coerceIn(0.0, 255.0)
        }
        return total.coerceIn(0.0, 1.0)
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
        val t = timeSec * 0.48
        val auroraRgb = colorScratch

        // 1. Calm fjord water reflecting the aurora horizontally (ny >= 0.78)
        if (ny >= 0.78) {
            val depth = (ny - 0.78) / 0.22
            val mirrorNy = (0.78 - (ny - 0.78) * 2.1).coerceIn(0.05, 0.76)
            val ripple = (AsciiMath.fastFbm(nx * 3.2 + t * 0.04, ny * 9.0 - t * 0.08) - 0.5) * 0.032
            val shimmer = AsciiMath.waveSin(t * 1.4 + row * 2.1 + ripple * 36.0)
            val aStr = evalAurora((nx + ripple).coerceIn(0.0, 1.0), mirrorNy, t, auroraRgb)

            val baseR = 34.0
            val baseG = 62.0
            val baseB = 104.0
            val refM = (aStr * (0.42 + 0.58 * shimmer) * (0.95 - depth * 0.30)).coerceIn(0.0, 0.92)
            val r = AsciiMath.lerp(baseR, auroraRgb[0], refM).toInt()
            val g = AsciiMath.lerp(baseG, auroraRgb[1], refM).toInt()
            val b = AsciiMath.lerp(baseB, auroraRgb[2], refM).toInt()
            val inten = (0.24 + refM * 0.66 + shimmer * 0.08).coerceIn(0.20, 0.94)
            val ch = when {
                refM > 0.56 -> '='
                refM > 0.32 -> '~'
                shimmer > 0.6 -> '-'
                else -> '.'
            }
            out.set(inten.toFloat(), r, g, b, ch)
            return
        }

        // 2. Distant jagged fjord mountains rim-lit by the aurora overhead
        val cIdx = col.coerceIn(0, (mtnY.size - 1).coerceAtLeast(0))
        if (mtnY.isNotEmpty() && ny >= mtnY[cIdx]) {
            val topY = mtnY[cIdx]
            val distRim = ny - topY
            val facet = AsciiMath.fastFbm(nx * 5.0 + 0.4, ny * 8.0)
            val aRim = evalAurora(nx, (topY - 0.08).coerceIn(0.05, 0.72), t, auroraRgb)
            val rimFactor = exp(-distRim * distRim / (2.0 * 0.022 * 0.022)) * (0.55 + 0.45 * aRim)
            val snowPatch = facet > 0.60 && distRim < 0.065

            val r = AsciiMath.lerp(if (snowPatch) 96.0 else 44.0, auroraRgb[0], rimFactor * 0.78).toInt()
            val g = AsciiMath.lerp(if (snowPatch) 118.0 else 60.0, auroraRgb[1], rimFactor * 0.78).toInt()
            val b = AsciiMath.lerp(if (snowPatch) 148.0 else 96.0, auroraRgb[2], rimFactor * 0.78).toInt()
            val inten = (0.26 + facet * 0.16 + rimFactor * 0.52).coerceIn(0.22, 0.88)
            val ch = when {
                distRim < 0.011 -> if (mtnSlope[cIdx] >= 0.0) '\\' else '/'
                snowPatch -> ':'
                facet > 0.55 -> ','
                else -> '.'
            }
            out.set(inten.toFloat(), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), ch)
            return
        }

        // 3. Starry night sky + soft diagonal Milky Way band + sweeping Aurora curtains
        val skyT = (ny / 0.78).coerceIn(0.0, 1.0)
        var r = AsciiMath.lerp(22.0, 54.0, skyT)
        var g = AsciiMath.lerp(30.0, 68.0, skyT)
        var b = AsciiMath.lerp(66.0, 114.0, skyT)
        var inten = 0.18 + 0.18 * skyT

        // Diagonal Milky Way dust band
        val mwDist = abs((ny - (0.68 - nx * 0.62)))
        if (mwDist < 0.22) {
            val mwTex = AsciiMath.fastFbm(nx * 2.5 + 1.2, ny * 2.5 + 0.6)
            val mwEnv = AsciiMath.smoothstep(0.22, 0.02, mwDist) * (mwTex - 0.32).coerceAtLeast(0.0) * 1.45
            r += mwEnv * 88.0
            g += mwEnv * 92.0
            b += mwEnv * 136.0
            inten += mwEnv * 0.28
        }

        val aStr = evalAurora(nx, ny, t, auroraRgb)
        if (aStr > 0.04) {
            val am = aStr.coerceIn(0.0, 0.96)
            r = AsciiMath.lerp(r, auroraRgb[0], am * 0.92)
            g = AsciiMath.lerp(g, auroraRgb[1], am * 0.92)
            b = AsciiMath.lerp(b, auroraRgb[2], am * 0.92)
            inten = maxOf(inten, 0.18 + am * 0.80)
            val ch = AsciiMath.charFromRamp(inten.coerceIn(0.0, 1.0).toFloat(), auroraRamp)
            out.set(inten.coerceIn(0.0, 1.0).toFloat(), r.toInt().coerceIn(0, 255), g.toInt().coerceIn(0, 255), b.toInt().coerceIn(0, 255), ch)
            return
        }

        val starHash = AsciiMath.hash2D(col, row, 941)
        if (starHash > 0.974) {
            val twinkle = 0.38 + 0.62 * AsciiMath.waveSin(t * 1.4 + starHash * 40.0)
            val sInt = (0.34 + 0.56 * twinkle).toFloat()
            val warm = starHash > 0.989
            out.set(sInt, if (warm) 252 else 208, if (warm) 232 else 224, if (warm) 204 else 255, if (starHash > 0.994) '+' else if (starHash > 0.984) '*' else '.')
            return
        }

        val ch = if (inten > 0.36) ':' else if (inten > 0.25) ',' else '.'
        out.set(inten.coerceIn(0.16, 0.60).toFloat(), r.toInt().coerceIn(0, 255), g.toInt().coerceIn(0, 255), b.toInt().coerceIn(0, 255), ch)
    }

    private val colorScratch = DoubleArray(3)
}
