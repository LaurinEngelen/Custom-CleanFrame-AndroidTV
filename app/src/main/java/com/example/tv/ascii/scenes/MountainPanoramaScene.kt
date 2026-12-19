package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Alpine mountain panorama with 3 clearly separated, angular (yet naturally
 * sloped, not overly steep) mountain ranges separated by luminous mist bands,
 * crisp left/right facet shading, forested pine hills, lakeside cabin,
 * crescent moon, and a calm reflecting alpine lake.
 */
class MountainPanoramaScene : AsciiScene {
    override val id = "mountains"
    override val displayName = "Berge Panorama"

    private val moonX = 0.80
    private val moonY = 0.16
    private val lakeY = 0.80

    // Asymmetric angular peak profile: (centerX, peakY, leftHalfWidth, rightHalfWidth, shoulderOffset)
    private data class AngularPeak(
        val cx: Double,
        val peakY: Double,
        val leftW: Double,
        val rightW: Double,
        val cragAmp: Double
    )

    // Distant high alpine range (broad, natural slopes with distinct saddles)
    private val farPeaks = listOf(
        AngularPeak(0.14, 0.27, 0.23, 0.25, 0.012),
        AngularPeak(0.42, 0.24, 0.22, 0.24, 0.014),
        AngularPeak(0.68, 0.22, 0.26, 0.22, 0.015),
        AngularPeak(0.95, 0.29, 0.22, 0.20, 0.011)
    )

    // Mid rocky range (clearly offset from far peaks, darker slate-indigo for depth)
    private val midPeaks = listOf(
        AngularPeak(0.03, 0.45, 0.20, 0.24, 0.010),
        AngularPeak(0.28, 0.42, 0.23, 0.25, 0.012),
        AngularPeak(0.56, 0.46, 0.24, 0.22, 0.011),
        AngularPeak(0.83, 0.43, 0.24, 0.25, 0.012)
    )

    // Evaluates piecewise-angular ridge height and stores whether nx is on the right slope of the winning peak
    private fun evalAngularHeight(nx: Double, peaks: List<AngularPeak>, baseY: Double, seed: Double): Double {
        var highest = baseY
        for (p in peaks) {
            val w = if (nx < p.cx) p.leftW else p.rightW
            val d = abs(nx - p.cx) / w
            if (d < 1.0) {
                // Crisp angular slope (gentle break near shoulder at d=0.45)
                val slopeShape = if (d < 0.45) {
                    1.0 - d * 0.92
                } else {
                    0.586 - (d - 0.45) * 1.06
                }
                val h = baseY - (baseY - p.peakY) * slopeShape.coerceAtLeast(0.0)
                if (h < highest) highest = h
            }
        }
        // Subtle crisp crags without turning peaks into rounded blobs
        val crag = 0.010 * (1.0 - abs(sin(nx * 24.0 + seed))) - 0.005 +
            0.007 * sin(nx * 47.0 + seed * 1.7)
        return (highest + crag).coerceIn(0.14, baseY)
    }

    private fun isRightFacet(nx: Double, peaks: List<AngularPeak>, baseY: Double): Boolean {
        var bestIdx = 0
        var highest = baseY + 1.0
        for (i in peaks.indices) {
            val p = peaks[i]
            val w = if (nx < p.cx) p.leftW else p.rightW
            val d = abs(nx - p.cx) / w
            if (d < 1.0) {
                val h = baseY - (baseY - p.peakY) * (1.0 - d)
                if (h < highest) {
                    highest = h
                    bestIdx = i
                }
            }
        }
        val p = peaks[bestIdx]
        val ridgeX = p.cx + 0.010 * sin(nx * 16.0 + bestIdx)
        return nx >= ridgeX
    }

    private fun nearRidge(nx: Double): Double {
        val h1 = 0.055 * (1.0 - abs(sin(nx * 4.5 + 0.7)))
        val h2 = 0.025 * (1.0 - abs(sin(nx * 9.5 + 2.1)))
        return 0.76 - h1 - h2 * 0.65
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
        val t = timeSec * 0.22

        // 1. Calm foreground alpine lake reflecting moon, cabin light & far snow peaks
        if (ny >= lakeY) {
            val lakeDepth = (ny - lakeY) / (1.0 - lakeY)
            val ripple = sin(ny * 74.0 - t * 1.9 + sin(nx * 14.0) * 1.3)
            val moonReflectW = 0.032 + lakeDepth * 0.070
            val onMoonPath = abs(nx - moonX) < moonReflectW * (0.72 + 0.28 * ripple)

            if (onMoonPath && ripple > 0.14) {
                out.set((0.76 + 0.22 * ripple).toFloat(), 246, 238, 204, if (ripple > 0.62) '=' else '~')
                return
            }

            if (abs(nx - 0.24) < 0.013 && ny < 0.94 && ripple > -0.15) {
                val cabinFade = (1.0 - (ny - lakeY) / 0.14).coerceIn(0.0, 1.0)
                out.set((0.52 + 0.30 * cabinFade).toFloat(), 246, 192, 102, if (ripple > 0.42) '=' else '~')
                return
            }

            val mirrorY = lakeY - (ny - lakeY) * 2.2
            val mirrorFar = evalAngularHeight(nx, farPeaks, 0.56, 0.5)
            val isReflectedSnow = mirrorY >= mirrorFar && mirrorY < mirrorFar + 0.08
            if (isReflectedSnow && ripple > -0.22) {
                out.set(0.42f, 154, 184, 218, if (ripple > 0.45) '=' else '~')
            } else {
                val waterInt = (0.28 + 0.12 * (1.0 - lakeDepth) + 0.09 * AsciiMath.waveSin(ripple)).toFloat()
                out.set(waterInt, 32, 58, 92, if (ripple > 0.58) '~' else '-')
            }
            return
        }

        // Cozy lakeside cabin
        if (sampleAlpineCabin(nx, ny, t, out)) return

        val ridgeFar = evalAngularHeight(nx, farPeaks, 0.56, 0.5)
        val ridgeMid = evalAngularHeight(nx, midPeaks, 0.68, 2.7)
        val ridgeNear = nearRidge(nx)
        val mistNoise = AsciiMath.fbm2(nx * 4.0 - t * 0.11, ny * 10.0, seed = 313)

        // 2. Foreground dark-emerald pine hills (ny in ridgeNear..lakeY)
        if (ny >= ridgeNear) {
            val treeSpike = AsciiMath.hash2D(col, 1, 99) * 0.022
            val isEdge = ny < ridgeNear + 0.026 + treeSpike
            val shade = (0.42 + 0.20 * AsciiMath.hash2D(col, row, 17)).toFloat()
            val ch = when {
                isEdge -> '^'
                ny > lakeY - 0.014 -> '_'
                shade > 0.52f -> '#'
                else -> ':'
            }
            out.set(shade, 34, 70, 60, ch)
            return
        }

        // Soft luminous valley mist ribbon separating mid-range from foreground pine hills
        if (ny in 0.63..0.75 && ny >= ridgeMid + 0.06) {
            val band = AsciiMath.smoothstep(0.63, 0.70, ny) * (1.0 - AsciiMath.smoothstep(0.72, 0.76, ny))
            val mStrength = band * (0.52 + 0.48 * mistNoise)
            if (mStrength > 0.24) {
                out.set(
                    (0.42 + mStrength * 0.36).coerceIn(0.0, 0.80).toFloat(),
                    178,
                    202,
                    228,
                    if (mStrength > 0.48) '~' else ':'
                )
                return
            }
        }

        // 3. Mid rocky range: distinctly darker slate-indigo with crisp bright ridge edge & angular facets
        if (ny >= ridgeMid) {
            val distFromPeak = ny - ridgeMid
            val rightFace = isRightFacet(nx, midPeaks, 0.68)
            val relief = AsciiMath.fbm2(nx * 36.0, ny * 26.0, seed = 53)

            // Crisp bright ridge line so mid-range separates sharply from far range behind it
            if (distFromPeak < 0.012) {
                out.set(0.92f, 206, 224, 246, if (rightFace) '\\' else '/')
                return
            }

            // Light valley haze at very bottom behind pines
            val bottomMist = AsciiMath.smoothstep(0.60, 0.71, ny) * 0.45 * (0.6 + 0.4 * mistNoise)
            if (bottomMist > 0.28) {
                out.set((0.40 + bottomMist * 0.35).toFloat(), 156, 184, 214, '~')
                return
            }

            val isSnow = distFromPeak < 0.044 + 0.022 * relief && (rightFace || distFromPeak < 0.020)
            if (isSnow) {
                if (rightFace) {
                    out.set(0.84f, 198, 218, 242, '*')
                } else {
                    out.set(0.58f, 112, 138, 174, '+')
                }
                return
            }

            if (rightFace) {
                val shade = (0.52 + 0.16 * relief).toFloat()
                out.set(shade, 120, 152, 196, if (relief > 0.56) '\\' else ':')
            } else {
                val shade = (0.34 + 0.14 * relief).toFloat()
                out.set(shade, 44, 62, 94, if (relief > 0.56) '/' else '-')
            }
            return
        }

        // 4. Far high alpine range: cooler pale ice-blue fading into mist near the base
        if (ny >= ridgeFar) {
            val distFromPeak = ny - ridgeFar
            val rightFace = isRightFacet(nx, farPeaks, 0.56)
            val relief = AsciiMath.fbm2(nx * 28.0, ny * 22.0, seed = 11)

            // Bright atmospheric mist band along the lower half of the far range so mid-range pops!
            val lowerMist = AsciiMath.smoothstep(ridgeMid - 0.14, ridgeMid - 0.01, ny)
            if (lowerMist > 0.42) {
                val mInt = (0.48 + lowerMist * 0.26 * (0.7 + 0.3 * mistNoise)).toFloat()
                out.set(mInt, 186, 210, 236, if (lowerMist > 0.72) '~' else ':')
                return
            }

            if (distFromPeak < 0.012) {
                out.set(0.95f, 234, 243, 255, if (rightFace) '\\' else '/')
                return
            }

            val isSnow = distFromPeak < 0.082 + 0.030 * relief && (rightFace || distFromPeak < 0.038)
            if (isSnow) {
                if (rightFace) {
                    out.set(0.92f, 234, 243, 255, if (distFromPeak < 0.03) '@' else '*')
                } else {
                    out.set(0.72f, 168, 196, 228, '+')
                }
                return
            }

            // Pale cool ice-blue shaded vs lit facets mixed gently with lower mist
            val mistMix = lowerMist * 0.75
            if (rightFace) {
                val r = AsciiMath.lerp(194.0, 190.0, mistMix).toInt()
                val g = AsciiMath.lerp(216.0, 212.0, mistMix).toInt()
                val b = AsciiMath.lerp(242.0, 238.0, mistMix).toInt()
                out.set((0.68 + 0.12 * relief).toFloat(), r, g, b, if (relief > 0.55) '\\' else ':')
            } else {
                val r = AsciiMath.lerp(124.0, 178.0, mistMix).toInt()
                val g = AsciiMath.lerp(156.0, 204.0, mistMix).toInt()
                val b = AsciiMath.lerp(196.0, 232.0, mistMix).toInt()
                out.set((0.52 + 0.12 * relief).toFloat(), r, g, b, if (relief > 0.55) '/' else '.')
            }
            return
        }

        // 5. Crescent moon in upper right sky
        val mdx = (nx - moonX) * 1.75
        val mdy = ny - moonY
        val mDist = sqrt(mdx * mdx + mdy * mdy)
        val cutDx = (nx - (moonX + 0.02)) * 1.75
        val cutDy = ny - (moonY - 0.015)
        val cutDist = sqrt(cutDx * cutDx + cutDy * cutDy)
        if (mDist < 0.066 && cutDist > 0.054) {
            out.set(0.96f, 250, 242, 206, '@')
            return
        }

        // 6. Starry night sky
        val starHash = AsciiMath.hash2D(col, row, 409)
        if (starHash > 0.974) {
            val twinkle = 0.45 + 0.55 * AsciiMath.waveSin(t * 1.8 + starHash * 35.0)
            out.set((0.38 + 0.50 * twinkle).toFloat(), 214, 226, 250, if (starHash > 0.992) '+' else '.')
            return
        }

        val skyGrad = (1.0 - ny / 0.65) * 0.22
        if (skyGrad > 0.03) {
            out.set(skyGrad.toFloat(), 28, 44, 82, '.')
        } else {
            out.clear()
        }
    }

    private fun sampleAlpineCabin(nx: Double, ny: Double, t: Double, out: CellSample): Boolean {
        val cx = 0.24
        val dx = nx - cx
        if (ny in 0.675..0.752) {
            val smokeX = (cx + 0.015) + sin(t * 1.3 + ny * 38.0) * 0.008 + (0.752 - ny) * 0.14
            if (abs(nx - smokeX) < 0.0065) {
                val fade = ((ny - 0.675) / 0.077).coerceIn(0.0, 1.0)
                out.set((0.34 + 0.24 * fade).toFloat(), 192, 204, 222, if (fade > 0.5) '~' else '.')
                return true
            }
        }
        if (ny in 0.746..0.764 && dx in 0.011..0.018) {
            out.set(0.60f, 126, 102, 92, '|')
            return true
        }
        if (ny in 0.748..0.774) {
            val roofW = 0.006 + ((ny - 0.748) / 0.026) * 0.026
            if (abs(dx) <= roofW) {
                val isEdge = abs(dx) > roofW - 0.005
                out.set(
                    if (isEdge) 0.88f else 0.76f,
                    if (isEdge) 224 else 160,
                    if (isEdge) 234 else 130,
                    if (isEdge) 248 else 110,
                    if (isEdge) (if (dx < 0) '/' else '\\') else '='
                )
                return true
            }
        }
        if (ny in 0.774..0.800 && abs(dx) <= 0.022) {
            if (ny in 0.781..0.793 && abs(dx) < 0.007) {
                val pulse = 0.90 + 0.10 * sin(t * 2.0)
                out.set((0.94 * pulse).toFloat(), 252, 204, 102, '#')
            } else {
                out.set(0.54f, 114, 84, 66, if (abs(dx) > 0.018) '|' else '=')
            }
            return true
        }
        return false
    }
}
