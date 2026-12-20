package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/**
 * Photo-grade misty alpine conifer landscape:
 * - Multi-stop dawn/alpenglow sky with drifting warmly-lit altostratus clouds
 * - Distant jagged snow-dusted alpine peaks catching rose-gold sunrise light
 * - 5 dense depth-layered evergreen fir ridges with 3D volumetric needle-cluster shading
 * - Softly blended rolling valley mist tendrils between ridges and distant gliding birds
 */
class PineCanopyScene : AsciiScene {
    override val id = "pine_canopy"
    override val displayName = "Tannenwipfel"

    private val detailRamp = " .,:;~=+*ox08#%@"
    private val foliageRamp = ".,:;+*xo%#"

    private data class CanopyLayer(
        val ridgeBaseY: Double,
        val treeCount: Int,
        val minHeight: Double,
        val maxHeight: Double,
        val baseHalfW: Double,
        val tierCount: Double,
        val swayAmp: Double,
        val seed: Int,
        val darkR: Int, val darkG: Int, val darkB: Int,
        val midR: Int, val midG: Int, val midB: Int,
        val rimR: Int, val rimG: Int, val rimB: Int,
        val baseIntensity: Double
    )

    // Front-to-back order (index 0 = closest foreground conifers)
    private val layers = arrayOf(
        CanopyLayer(
            ridgeBaseY = 0.90, treeCount = 18, minHeight = 0.25, maxHeight = 0.36,
            baseHalfW = 0.044, tierCount = 7.5, swayAmp = 0.0040, seed = 101,
            darkR = 46, darkG = 98, darkB = 78,
            midR = 72, midG = 148, midB = 108,
            rimR = 166, rimG = 224, rimB = 174,
            baseIntensity = 0.86
        ),
        CanopyLayer(
            ridgeBaseY = 0.80, treeCount = 23, minHeight = 0.22, maxHeight = 0.32,
            baseHalfW = 0.037, tierCount = 7.0, swayAmp = 0.0032, seed = 211,
            darkR = 56, darkG = 112, darkB = 96,
            midR = 88, midG = 158, midB = 132,
            rimR = 182, rimG = 226, rimB = 190,
            baseIntensity = 0.78
        ),
        CanopyLayer(
            ridgeBaseY = 0.70, treeCount = 29, minHeight = 0.19, maxHeight = 0.28,
            baseHalfW = 0.031, tierCount = 6.5, swayAmp = 0.0025, seed = 313,
            darkR = 72, darkG = 122, darkB = 124,
            midR = 112, midG = 168, midB = 162,
            rimR = 198, rimG = 224, rimB = 208,
            baseIntensity = 0.70
        ),
        CanopyLayer(
            ridgeBaseY = 0.60, treeCount = 36, minHeight = 0.16, maxHeight = 0.24,
            baseHalfW = 0.026, tierCount = 6.0, swayAmp = 0.0018, seed = 419,
            darkR = 92, darkG = 132, darkB = 156,
            midR = 136, midG = 174, midB = 194,
            rimR = 214, rimG = 218, rimB = 224,
            baseIntensity = 0.62
        ),
        CanopyLayer(
            ridgeBaseY = 0.51, treeCount = 44, minHeight = 0.13, maxHeight = 0.20,
            baseHalfW = 0.021, tierCount = 5.5, swayAmp = 0.0011, seed = 523,
            darkR = 118, darkG = 148, darkB = 180,
            midR = 158, midG = 182, midB = 208,
            rimR = 228, rimG = 214, rimB = 218,
            baseIntensity = 0.54
        )
    )

    // Precomputed distant jagged alpine peak silhouette per column
    private var cachedCols = -1
    private var peakY = DoubleArray(0)
    private var peakSlope = DoubleArray(0)

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        if (cachedCols == cols && peakY.size == cols) return
        val cCount = cols.coerceAtLeast(1)
        val py = DoubleArray(cCount)
        val ps = DoubleArray(cCount)

        // Peak centers (cx, height, width)
        val peaksX = doubleArrayOf(0.08, 0.24, 0.42, 0.59, 0.77, 0.93)
        val peaksH = doubleArrayOf(0.14, 0.19, 0.15, 0.22, 0.18, 0.13)
        val peaksW = doubleArrayOf(0.14, 0.16, 0.13, 0.17, 0.15, 0.14)

        for (c in 0 until cCount) {
            val nx = c.toDouble() / cCount
            var bestH = 0.0
            var bestSlope = 0.0
            for (p in peaksX.indices) {
                val dx = nx - peaksX[p]
                val u = abs(dx) / peaksW[p]
                if (u < 1.35) {
                    val crag = (AsciiMath.fastFbm(nx * 2.2 + p * 1.3, 0.7 + p * 0.4) - 0.5) * 0.055
                    val h = peaksH[p] * (1.0 - u * 0.84).coerceAtLeast(0.0) + crag * (1.0 - u * 0.5).coerceAtLeast(0.0)
                    if (h > bestH) {
                        bestH = h
                        // Sun rises from upper-right, so right slopes are sunlit (+1), left are shadow (-1)
                        bestSlope = if (dx >= 0.0) 1.0 else -1.0
                    }
                }
            }
            val ridgeBase = 0.48 - bestH.coerceAtLeast(0.0)
            py[c] = ridgeBase.coerceIn(0.24, 0.48)
            ps[c] = bestSlope
        }
        peakY = py
        peakSlope = ps
        cachedCols = cCount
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
        val t = timeSec * 0.34

        // 1. Evaluate 5 depth-layered conifer ridges front-to-back with soft blended valley mist
        var mistAccumR = 0.0
        var mistAccumG = 0.0
        var mistAccumB = 0.0
        var mistAccum = 0.0

        for (li in layers.indices) {
            val layer = layers[li]
            val hit = sampleCanopyLayer(nx, ny, t, layer, out)
            if (hit) {
                if (mistAccum > 0.01) {
                    val m = mistAccum.coerceIn(0.0, 0.72)
                    val r = AsciiMath.lerp(out.r.toDouble(), mistAccumR / mistAccum, m).toInt()
                    val g = AsciiMath.lerp(out.g.toDouble(), mistAccumG / mistAccum, m).toInt()
                    val b = AsciiMath.lerp(out.b.toDouble(), mistAccumB / mistAccum, m).toInt()
                    val inten = AsciiMath.lerp(out.intensity.toDouble(), 0.72, m * 0.65).toFloat()
                    val ch = if (m > 0.50) '~' else if (m > 0.34) ':' else out.charHint
                    out.set(inten, r, g, b, ch)
                }
                return
            }

            // Soft volumetric mist drifting between the ridges
            if (li < 4) {
                val mistCenterY = layer.ridgeBaseY - 0.13 + 0.018 * sin(nx * 5.0 + li * 1.4)
                val mistDist = abs(ny - mistCenterY)
                if (mistDist < 0.125) {
                    val n1 = AsciiMath.fastFbm(nx * 1.15 - t * (0.020 - li * 0.003), ny * 3.1 + li * 1.7)
                    val n2 = AsciiMath.fastFbm(nx * 2.4 - t * 0.032 + 3.1, ny * 4.5 + li * 0.9)
                    val bandEnv = AsciiMath.smoothstep(0.125, 0.008, mistDist)
                    val mDens = ((n1 * 0.68 + n2 * 0.32) - 0.38).coerceAtLeast(0.0) * 1.95 * bandEnv
                    if (mDens > 0.04) {
                        val w = mDens * (0.62 - li * 0.08)
                        val mr = AsciiMath.lerp(186.0, 232.0, nx * 0.6 + 0.2)
                        val mg = AsciiMath.lerp(208.0, 224.0, nx * 0.4 + 0.15)
                        val mb = AsciiMath.lerp(228.0, 232.0, 0.5)
                        mistAccumR += mr * w
                        mistAccumG += mg * w
                        mistAccumB += mb * w
                        mistAccum = (mistAccum + w).coerceAtMost(0.82)
                    }
                }
            }
        }

        // 2. Distant jagged alpine mountain range behind all conifers (alpenglow faces)
        val cIdx = col.coerceIn(0, (peakY.size - 1).coerceAtLeast(0))
        if (peakY.isNotEmpty() && ny >= peakY[cIdx] && ny <= 0.56) {
            val topY = peakY[cIdx]
            val depth = ((ny - topY) / (0.56 - topY).coerceAtLeast(0.05)).coerceIn(0.0, 1.0)
            val facet = AsciiMath.fastFbm(nx * 4.5 + 1.2, ny * 6.5 + 0.4)
            val rockDetail = AsciiMath.fastFbm(nx * 10.0, ny * 11.5)
            val isSunFace = peakSlope[cIdx] > 0.0
            val ridgeEdge = ny - topY < 0.012
            val isSnow = (depth < 0.38 + (facet - 0.5) * 0.22) || (isSunFace && facet > 0.54)

            val mR: Double
            val mG: Double
            val mB: Double
            val mInt: Double
            if (isSnow && isSunFace) {
                mR = AsciiMath.lerp(228.0, 252.0, rockDetail)
                mG = AsciiMath.lerp(196.0, 226.0, rockDetail)
                mB = AsciiMath.lerp(198.0, 224.0, rockDetail)
                mInt = 0.72 + 0.20 * rockDetail
            } else if (isSnow) {
                mR = AsciiMath.lerp(168.0, 212.0, rockDetail)
                mG = AsciiMath.lerp(186.0, 222.0, rockDetail)
                mB = AsciiMath.lerp(222.0, 246.0, rockDetail)
                mInt = 0.56 + 0.18 * rockDetail
            } else if (isSunFace) {
                mR = AsciiMath.lerp(136.0, 188.0, facet)
                mG = AsciiMath.lerp(132.0, 166.0, facet)
                mB = AsciiMath.lerp(158.0, 182.0, facet)
                mInt = 0.44 + 0.20 * rockDetail
            } else {
                mR = AsciiMath.lerp(82.0, 124.0, facet)
                mG = AsciiMath.lerp(100.0, 138.0, facet)
                mB = AsciiMath.lerp(144.0, 176.0, facet)
                mInt = 0.34 + 0.18 * rockDetail
            }

            // Atmospheric perspective haze into the mountain base
            val haze = AsciiMath.smoothstep(0.32, 0.96, depth) * 0.58 + mistAccum * 0.42
            val r = AsciiMath.lerp(mR, 212.0, haze.coerceIn(0.0, 1.0)).toInt()
            val g = AsciiMath.lerp(mG, 214.0, haze.coerceIn(0.0, 1.0)).toInt()
            val b = AsciiMath.lerp(mB, 228.0, haze.coerceIn(0.0, 1.0)).toInt()
            val ch = when {
                ridgeEdge -> if (isSunFace) '\\' else '/'
                isSnow && rockDetail > 0.62 -> '*'
                else -> AsciiMath.charFromRamp(mInt.toFloat(), detailRamp)
            }
            out.set(mInt.coerceIn(0.28, 0.94).toFloat(), r, g, b, ch)
            return
        }

        // 3. Small distant flock of gliding birds
        if (ny < 0.32) {
            for (b in 0 until 4) {
                val bx = ((0.12 + b * 0.042 + t * 0.022) % 1.12) - 0.06
                val by = 0.15 + (b % 2) * 0.030 + 0.009 * sin(t * 1.1 + b * 1.7)
                val bdx = abs(nx - bx)
                val bdy = ny - by
                val flap = sin(t * 2.2 + b * 1.9) * 0.0055
                if (bdx < 0.012 && abs(bdy - (bdx * 0.42 - flap * (bdx / 0.012))) < 0.005) {
                    out.set(0.76f, 64, 78, 108, if (bdx < 0.004) 'v' else if (nx < bx) '\\' else '/')
                    return
                }
            }
        }

        // 4. Multi-stop alpine dawn sky with warm rose-apricot alpenglow & altostratus clouds
        val skyT = (ny / 0.48).coerceIn(0.0, 1.0)
        val starHash = AsciiMath.hash2D(col, row, 887)
        if (ny < 0.22 && starHash > 0.978) {
            val twinkle = 0.48 + 0.52 * AsciiMath.waveSin(t * 1.8 + starHash * 35.0)
            val fade = 1.0 - (ny / 0.22)
            out.set((0.40 + 0.48 * twinkle * fade).toFloat(), 224, 236, 255, if (starHash > 0.993) '+' else '.')
            return
        }

        // Base sky gradient: indigo -> periwinkle -> rose-apricot -> pale gold horizon
        val skyR: Double
        val skyG: Double
        val skyB: Double
        if (skyT < 0.45) {
            val u = skyT / 0.45
            skyR = AsciiMath.lerp(42.0, 104.0, u)
            skyG = AsciiMath.lerp(62.0, 126.0, u)
            skyB = AsciiMath.lerp(118.0, 174.0, u)
        } else if (skyT < 0.78) {
            val u = (skyT - 0.45) / 0.33
            skyR = AsciiMath.lerp(104.0, 212.0, u)
            skyG = AsciiMath.lerp(126.0, 166.0, u)
            skyB = AsciiMath.lerp(174.0, 176.0, u)
        } else {
            val u = (skyT - 0.78) / 0.22
            skyR = AsciiMath.lerp(212.0, 238.0, u)
            skyG = AsciiMath.lerp(166.0, 206.0, u)
            skyB = AsciiMath.lerp(176.0, 196.0, u)
        }

        // Warm sunrise glow off to the right horizon
        val sunDx = (nx - 0.80) * 1.35
        val sunDy = ny - 0.36
        val sunGlow = exp(-(sunDx * sunDx + sunDy * sunDy) / (2.0 * 0.28 * 0.28))

        // Drifting softly lit altostratus cloud wisps
        val c1 = AsciiMath.fastFbm(nx * 1.1 - t * 0.014, ny * 3.8 + 0.5)
        val c2 = AsciiMath.fastFbm(nx * 2.5 - t * 0.022 + 2.4, ny * 6.5)
        val cloud = (c1 * 0.65 + c2 * 0.35 - 0.42).coerceAtLeast(0.0) * 2.0 * AsciiMath.smoothstep(0.02, 0.32, skyT)

        var r = AsciiMath.lerp(skyR, 250.0, sunGlow * 0.46)
        var g = AsciiMath.lerp(skyG, 214.0, sunGlow * 0.38)
        var b = AsciiMath.lerp(skyB, 178.0, sunGlow * 0.28)
        var inten = 0.28 + 0.34 * skyT + sunGlow * 0.24

        if (cloud > 0.08) {
            val cMix = cloud.coerceIn(0.0, 0.85)
            val cR = AsciiMath.lerp(196.0, 252.0, sunGlow * 0.8 + skyT * 0.2)
            val cG = AsciiMath.lerp(182.0, 218.0, sunGlow * 0.7 + skyT * 0.2)
            val cB = AsciiMath.lerp(208.0, 202.0, sunGlow * 0.5)
            r = AsciiMath.lerp(r, cR, cMix * 0.72)
            g = AsciiMath.lerp(g, cG, cMix * 0.72)
            b = AsciiMath.lerp(b, cB, cMix * 0.72)
            inten = (inten + cMix * 0.28).coerceAtMost(0.90)
        }

        val ch = if (cloud > 0.34) {
            AsciiMath.charFromRamp(inten.toFloat(), ".,:;~=+*o")
        } else {
            AsciiMath.charFromRamp(inten.toFloat(), " .,:;~-")
        }
        out.set(inten.coerceIn(0.24, 0.90).toFloat(), r.toInt(), g.toInt(), b.toInt(), ch)
    }

    private fun sampleCanopyLayer(
        nx: Double,
        ny: Double,
        t: Double,
        layer: CanopyLayer,
        out: CellSample
    ): Boolean {
        val ridgeWave = 0.026 * sin(nx * 4.8 + layer.seed * 0.1) +
            (AsciiMath.fastFbm(nx * 1.4 + layer.seed * 0.03, 0.5) - 0.5) * 0.030
        val baseY = layer.ridgeBaseY + ridgeWave
        if (ny < baseY - layer.maxHeight - 0.03) return false

        val slotF = nx * layer.treeCount
        val centerSlot = floor(slotF).toInt()

        var bestHit = false
        var bestDepth = -999.0
        var bestShade = 0.0
        var bestChar = ' '
        var bestR = 0
        var bestG = 0
        var bestB = 0

        for (offset in -1..1) {
            val idx = centerSlot + offset
            val h1 = AsciiMath.hash2D(idx, 1, layer.seed).toDouble()
            val h2 = AsciiMath.hash2D(idx, 2, layer.seed).toDouble()
            val h3 = AsciiMath.hash2D(idx, 3, layer.seed).toDouble()
            val h4 = AsciiMath.hash2D(idx, 4, layer.seed).toDouble()

            val spacing = 1.0 / layer.treeCount
            val treeX = (idx + 0.20 + 0.60 * h1) * spacing
            val treeH = layer.minHeight + (layer.maxHeight - layer.minHeight) * h2
            val treeBaseY = baseY + (h3 - 0.5) * 0.048
            val tipY = treeBaseY - treeH

            if (ny < tipY || ny > 1.0) continue

            val u = ((ny - tipY) / treeH).coerceIn(0.0, 2.2)
            val tipFactor = (1.0 - u).coerceIn(0.0, 1.0)
            val lean = (h4 - 0.5) * 0.010 * (1.0 - u)
            val sway = sin(t * 0.65 + idx * 1.15 + layer.seed) * layer.swayAmp * tipFactor * tipFactor
            val dx = nx - (treeX + lean + sway)

            // Organic scalloped conifer bough whorls modulated by fast 3-octave FBM
            val boughNoise = AsciiMath.fastFbm(nx * 6.5 + idx * 0.37, ny * 9.5 + layer.seed * 0.02)
            val tierPos = u * layer.tierCount + (boughNoise - 0.5) * 0.42
            val tierPhase = ((tierPos % 1.0) + 1.0) % 1.0
            val tierFlare = 0.44 + 0.56 * tierPhase + (boughNoise - 0.5) * 0.26
            val halfW = layer.baseHalfW * (0.09 + u * 0.94) * tierFlare.coerceIn(0.32, 1.18)

            val inCrown = abs(dx) <= halfW
            val inLowerCanopy = ny > treeBaseY && abs(dx) < layer.baseHalfW * 1.05
            if (inCrown || inLowerCanopy) {
                val safeHW = halfW.coerceAtLeast(0.002)
                val xNorm = (dx / safeHW).coerceIn(-1.0, 1.0)
                val needleTex = AsciiMath.fastFbm(nx * 14.0 + idx * 0.19, ny * 18.0 + tierPhase * 0.3)

                // Trunk hint in lower gaps
                val isTrunk = u in 0.58..1.25 && abs(dx) < layer.baseHalfW * 0.10 && needleTex < 0.38
                if (isTrunk) {
                    val depthScore = h3
                    if (!bestHit || depthScore > bestDepth) {
                        bestHit = true
                        bestDepth = depthScore
                        bestShade = (layer.baseIntensity * 0.62).coerceIn(0.30, 0.72)
                        bestChar = if (needleTex < 0.24) '|' else ':'
                        bestR = (layer.darkR * 0.85 + 22).toInt().coerceIn(0, 255)
                        bestG = (layer.darkG * 0.65 + 14).toInt().coerceIn(0, 255)
                        bestB = (layer.darkB * 0.60 + 10).toInt().coerceIn(0, 255)
                    }
                    continue
                }

                // 3D volumetric crown lighting (warm dawn light from upper-right, deep shadow lower-left)
                val cylLight = (xNorm * 0.50 + 0.50) * 0.62 + (1.0 - tierPhase) * 0.24 + (1.0 - u.coerceAtMost(1.0)) * 0.24
                val rimBoost = if (xNorm > 0.48 || u < 0.13) 0.26 else 0.0
                val light = (cylLight * 0.72 + needleTex * 0.42 + rimBoost - 0.16).coerceIn(0.0, 1.0)

                val r: Int
                val g: Int
                val b: Int
                if (light < 0.52) {
                    val m = light / 0.52
                    r = AsciiMath.lerp(layer.darkR.toDouble(), layer.midR.toDouble(), m).toInt()
                    g = AsciiMath.lerp(layer.darkG.toDouble(), layer.midG.toDouble(), m).toInt()
                    b = AsciiMath.lerp(layer.darkB.toDouble(), layer.midB.toDouble(), m).toInt()
                } else {
                    val m = (light - 0.52) / 0.48
                    r = AsciiMath.lerp(layer.midR.toDouble(), layer.rimR.toDouble(), m).toInt()
                    g = AsciiMath.lerp(layer.midG.toDouble(), layer.rimG.toDouble(), m).toInt()
                    b = AsciiMath.lerp(layer.midB.toDouble(), layer.rimB.toDouble(), m).toInt()
                }

                val shade = (layer.baseIntensity * (0.56 + 0.48 * light)).coerceIn(0.28, 0.98)
                val ch = when {
                    u < 0.07 -> '^'
                    abs(xNorm) > 0.76 && needleTex > 0.42 -> if (xNorm < 0.0) '/' else '\\'
                    else -> AsciiMath.charFromRamp((light * 0.85 + needleTex * 0.15).toFloat(), foliageRamp)
                }

                // Prefer nearer tree slot within the same layer (higher baseY = closer to viewer)
                val depthScore = h3 + (if (inCrown) 0.1 else 0.0)
                if (!bestHit || depthScore > bestDepth) {
                    bestHit = true
                    bestDepth = depthScore
                    bestShade = shade
                    bestChar = ch
                    bestR = r
                    bestG = g
                    bestB = b
                }
            }
        }

        if (bestHit) {
            out.set(bestShade.toFloat(), bestR, bestG, bestB, bestChar)
            return true
        }
        return false
    }
}
